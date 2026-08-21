package com.placetopay.payments.test;

import com.placetopay.payments.domain.gateway.RateLimiterPort;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * In-memory implementation of {@link RateLimiterPort} for tests.
 *
 * <p>Activated under the {@code test} and {@code testcontainers} profiles, where
 * Redis autoconfiguration is excluded. Uses a {@link ConcurrentHashMap} with
 * window-based counters to simulate Redis fixed-window counter behavior.
 */
@Component
@Profile({"test", "testcontainers", "testcontainers-amqp"})
public class InMemoryRateLimiterAdapter implements RateLimiterPort {

  private final Map<String, AtomicInteger> counters = new ConcurrentHashMap<>();
  private final Map<String, Long> windowExpiry = new ConcurrentHashMap<>();

  @Override
  public boolean tryConsume(String key, int maxRequests, Duration window) {
    long windowStart = System.currentTimeMillis() / window.toMillis();
    String compositeKey = key + ":" + windowStart;

    long now = System.currentTimeMillis();
    Long expiry = windowExpiry.get(compositeKey);
    if (expiry != null && expiry < now) {
      counters.remove(compositeKey);
      windowExpiry.remove(compositeKey);
    }

    AtomicInteger counter = counters.computeIfAbsent(compositeKey, k -> new AtomicInteger(0));
    int current = counter.incrementAndGet();
    windowExpiry.computeIfAbsent(compositeKey, k -> now + window.toMillis());

    return current <= maxRequests;
  }

  /** Clears all in-memory counters. For test setup only. */
  public void clear() {
    counters.clear();
    windowExpiry.clear();
  }
}
