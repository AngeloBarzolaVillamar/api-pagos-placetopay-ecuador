package com.placetopay.payments.infrastructure.ratelimit;

import com.placetopay.payments.domain.gateway.RateLimiterPort;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis-based implementation of {@link RateLimiterPort}.
 *
 * <p>Uses a fixed-window counter algorithm: the key includes a time-window identifier
 * so counters reset naturally at each window boundary. A Redis INCR is used to atomically
 * increment the counter, and the key is set to expire after the window duration.
 *
 * <p>Registered via {@link RateLimiterAutoConfiguration} so that
 * {@code @ConditionalOnBean(StringRedisTemplate.class)} is evaluated after
 * Redis autoconfiguration, not during component scanning.
 */
public class RedisRateLimiterAdapter implements RateLimiterPort {

  private static final Logger log = LoggerFactory.getLogger(RedisRateLimiterAdapter.class);

  private static final String KEY_PREFIX = "ratelimit:";

  private final StringRedisTemplate redisTemplate;

  public RedisRateLimiterAdapter(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  @Override
  public boolean tryConsume(String key, int maxRequests, Duration window) {
    long windowStart = System.currentTimeMillis() / window.toMillis();
    String redisKey = KEY_PREFIX + key + ":" + windowStart;

    Long count = redisTemplate.opsForValue().increment(redisKey);

    if (count != null && count == 1) {
      redisTemplate.expire(redisKey, window);
    }

    boolean allowed = count != null && count <= maxRequests;
    log.debug(
        "RateLimit tryConsume key={} count={} max={} allowed={}",
        key,
        count,
        maxRequests,
        allowed);
    return allowed;
  }
}
