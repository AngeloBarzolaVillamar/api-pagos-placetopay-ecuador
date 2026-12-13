package com.placetopay.payments.domain.gateway;

import java.time.Duration;

/**
 * Domain port for rate limiting via distributed counter.
 *
 * <p>Abstracts the rate limiting mechanism (Redis fixed-window counter in production,
 * in-memory in tests) so the webhook filter depends on this interface, not on the
 * concrete implementation.
 *
 * <p>Uses a fixed-window algorithm: the key includes a time-window identifier so
 * counters reset naturally at each window boundary.
 */
public interface RateLimiterPort {

  /**
   * Attempts to consume one unit from the rate limit bucket for the given key.
   *
   * <p>Implements fixed-window counter semantics: increments a counter for the current
   * window and returns {@code true} if the counter is within the allowed limit.
   *
   * @param key the rate limit key (typically endpoint + client IP + window)
   * @param maxRequests maximum requests allowed in the window
   * @param window the time window duration
   * @return {@code true} if the request is allowed, {@code false} if rate limit exceeded
   */
  boolean tryConsume(String key, int maxRequests, Duration window);
}
