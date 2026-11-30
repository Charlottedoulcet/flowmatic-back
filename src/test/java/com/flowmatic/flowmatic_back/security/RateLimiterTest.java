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
}
