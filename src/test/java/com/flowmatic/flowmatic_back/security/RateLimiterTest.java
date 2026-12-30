package com.flowmatic.flowmatic_back.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

  private final AtomicLong now = new AtomicLong(1_000);
  private final RateLimiter limiter = new RateLimiter(3, 60_000, now::get);

  @Test
  void blocksAfterMaxWithinWindow() {
    assertThat(limiter.tryAcquire("k")).isTrue();
    assertThat(limiter.tryAcquire("k")).isTrue();
    assertThat(limiter.tryAcquire("k")).isTrue();
    assertThat(limiter.tryAcquire("k")).isFalse();
  }

  @Test
  void keysAreIndependent() {
    for (int i = 0; i < 3; i++) limiter.tryAcquire("a");
    assertThat(limiter.tryAcquire("a")).isFalse();
    assertThat(limiter.tryAcquire("b")).isTrue();
  }

  @Test
  void allowsAgainAfterWindow() {
    for (int i = 0; i < 3; i++) limiter.tryAcquire("k");
    now.addAndGet(60_001);
    assertThat(limiter.tryAcquire("k")).isTrue();
  }

  @Test
  void evictsExpiredKeys() {
    for (int i = 0; i < 100; i++) limiter.tryAcquire("ip" + i);
    assertThat(limiter.size()).isEqualTo(100);
    now.addAndGet(120_000);
    limiter.tryAcquire("fresh");
    assertThat(limiter.size()).isEqualTo(1);
  }

  @Test
  void atCapacity_newKeysAreAllowedUntracked_knownKeysStayEnforced() {
    RateLimiter capped = new RateLimiter(1, 60_000, now::get, 2);
    assertThat(capped.tryAcquire("a")).isTrue();
    assertThat(capped.tryAcquire("b")).isTrue();
    assertThat(capped.tryAcquire("c")).isTrue(); // full of live keys: not tracked, not rejected
    assertThat(capped.tryAcquire("c")).isTrue();
    assertThat(capped.size()).isEqualTo(2);
    assertThat(capped.tryAcquire("a")).isFalse(); // tracked keys are still limited
  }

  @Test
  void atCapacity_expiredKeysAreSweptAndTrackingResumes() {
    RateLimiter capped = new RateLimiter(1, 60_000, now::get, 2);
    capped.tryAcquire("a");
    capped.tryAcquire("b");
    now.addAndGet(60_001);
    assertThat(capped.tryAcquire("c")).isTrue();
    assertThat(capped.tryAcquire("c")).isFalse(); // tracked again
    assertThat(capped.size()).isEqualTo(1);
  }

  @Test
  void failClosed_atCapacity_rejectsNewKeys_butKnownKeysAndLaterWindowsWork() {
    RateLimiter capped = new RateLimiter(2, 60_000, now::get, 2, true);
    assertThat(capped.tryAcquire("a")).isTrue();
    assertThat(capped.tryAcquire("b")).isTrue();

    assertThat(capped.tryAcquire("c")).isFalse(); // full of live keys: new key refused, not tracked
    assertThat(capped.size()).isEqualTo(2);
    assertThat(capped.tryAcquire("a")).isTrue(); // tracked keys keep their normal quota
    assertThat(capped.tryAcquire("a")).isFalse();

    now.addAndGet(60_001); // expired buckets are evicted first, so real clients are served again
    assertThat(capped.tryAcquire("c")).isTrue();
  }

  @Test
  void failClosed_belowCapacity_behavesLikeTheDefault() {
    RateLimiter capped = new RateLimiter(1, 60_000, now::get, 5, true);
    assertThat(capped.tryAcquire("a")).isTrue();
    assertThat(capped.tryAcquire("a")).isFalse();
    assertThat(capped.tryAcquire("b")).isTrue();
  }

  // A sweep running next to a request for an expired key must not drop the hit that request records.
  @Test
  void hitRecordedWhileTheKeyIsBeingSwept_isNotLost() throws Exception {
    var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
    try {
      for (int i = 0; i < 20_000; i++) {
        AtomicLong time = new AtomicLong(0);
        RateLimiter one = new RateLimiter(1, 10, time::get);
        one.tryAcquire("k");
        time.set(100); // "k" is expired: the next call, on any key, sweeps
        var start = new java.util.concurrent.CyclicBarrier(2);
        var hit = pool.submit(() -> { start.await(); return one.tryAcquire("k"); });
        var sweeper = pool.submit(() -> { start.await(); return one.tryAcquire("other"); });
        assertThat(hit.get()).isTrue();
        sweeper.get();

        assertThat(one.tryAcquire("k")).as("iteration %d", i).isFalse();
      }
    } finally {
      pool.shutdownNow();
    }
  }

  // A request can be overtaken between reading the clock and recording its hit: the older time must not end up last,
  // or the sweep judges the whole key expired. The clock lambda plays the overtaking request, so no threads needed.
  @Test
  void overtakenRequest_doesNotMakeTheSweepDropALiveCounter() {
    AtomicLong time = new AtomicLong(0);
    java.util.concurrent.atomic.AtomicBoolean overtake = new java.util.concurrent.atomic.AtomicBoolean();
    RateLimiter[] two = new RateLimiter[1];
    two[0] = new RateLimiter(2, 10, () -> {
      long read = time.get();
      if (overtake.getAndSet(false)) {
        time.set(5);
        two[0].tryAcquire("k");
      }
      return read;
    });
    overtake.set(true);
    assertThat(two[0].tryAcquire("k")).isTrue();

    time.set(12); // the hit made at 5 is still inside the window
    two[0].tryAcquire("other"); // sweeps

    assertThat(two[0].tryAcquire("k")).isFalse();
  }
}
