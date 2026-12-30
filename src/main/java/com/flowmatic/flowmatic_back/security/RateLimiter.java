package com.flowmatic.flowmatic_back.security;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Sliding-window limiter: at most {@code max} hits per key within {@code windowMs}. */
public class RateLimiter {

  private final int max;
  private final long windowMs;
  private final LongSupplier clock;
  private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
  private final int maxKeys;
  private final boolean failClosedAtCapacity;
  private volatile long lastSweep;

  public RateLimiter(int max, long windowMs, LongSupplier clock) {
    this(max, windowMs, clock, 100_000);
  }

  /** {@code maxKeys} caps distinct keys held in memory; at the cap, new keys are allowed but untracked. */
  public RateLimiter(int max, long windowMs, LongSupplier clock, int maxKeys) {
    this(max, windowMs, clock, maxKeys, false);
  }

  /**
   * With {@code failClosedAtCapacity}, a new key arriving while the table is full of live keys is REJECTED instead
   * of allowed. Only for endpoints where being unthrottled is worse than refusing newcomers for one window (public,
   * unauthenticated, token-guessable). Login keeps the fail-open default: failing closed there would let a flood of
   * fake IPs/emails lock real users out.
   */
  public RateLimiter(int max, long windowMs, LongSupplier clock, int maxKeys, boolean failClosedAtCapacity) {
    this.failClosedAtCapacity = failClosedAtCapacity;
    this.maxKeys = maxKeys;
    this.max = max;
    this.windowMs = windowMs;
    this.clock = clock;
    this.lastSweep = clock.getAsLong();
  }

  int maxKeyLength() {
    return hits.keySet().stream().mapToInt(String::length).max().orElse(0);
  }

  public boolean tryAcquire(String key) {
    long now = clock.getAsLong();
    sweep(now, false);
    if (!hits.containsKey(key) && hits.size() >= maxKeys) {
      sweep(now, true);
      // Still full of live keys: do NOT reject (a flood of fake keys would black out real clients). Stop tracking
      // this new key instead, i.e. this limiter is skipped for it; other limiters on the request still apply.
      // ponytail: ceiling = maxKeys live keys per window; beyond it new keys go untracked until the next sweep
      // (also a soft cap: the size check is not atomic with insert). Shared store (Redis/Bucket4j) if that matters.
      // Counters are per JVM instance: with N instances the effective limit is N times higher.
      if (hits.size() >= maxKeys) {
        return !failClosedAtCapacity;
      }
    }
    boolean[] allowed = new boolean[1];
    // compute() is atomic per key: the sweep cannot drop this deque between reading it and recording the hit.
    hits.compute(key, (k, existing) -> {
      Deque<Long> timestamps = existing != null ? existing : new ArrayDeque<>();
      // Read under the key's lock: hits are then appended in time order, which the sweep (peekLast) relies on.
      long time = clock.getAsLong();
      while (!timestamps.isEmpty() && time - timestamps.peekFirst() > windowMs) {
        timestamps.pollFirst();
      }
      allowed[0] = timestamps.size() < max;
      if (allowed[0]) {
        timestamps.addLast(time);
      }
      return timestamps;
    });
    return allowed[0];
  }

  int size() {
    return hits.size();
  }

  // ponytail: in-memory, per-instance, memory bounded by distinct keys seen in one window (swept once per
  // window). Swap for a shared store (Redis/Bucket4j) when running several instances.
  private void sweep(long now, boolean force) {
    if (!force && now - lastSweep <= windowMs) {
      return;
    }
    lastSweep = now;
    for (String key : hits.keySet()) {
      hits.computeIfPresent(key,
          (k, timestamps) -> timestamps.isEmpty() || now - timestamps.peekLast() > windowMs ? null : timestamps);
    }
  }
}
