package com.placetopay.payments.infrastructure.idempotency;

import com.placetopay.payments.domain.gateway.IdempotencyPort;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis-based implementation of {@link IdempotencyPort}.
 *
 * <p>Uses Redis {@code SETNX} (via {@code setIfAbsent}) to acquire a distributed
 * lock with a TTL. This prevents duplicate payment session creation across
 * multiple service instances.
 *
 * <p>Registered via {@link IdempotencyAutoConfiguration} so that
 * {@code @ConditionalOnBean(StringRedisTemplate.class)} is evaluated after
 * Redis autoconfiguration, not during component scanning.
 */
public class RedisIdempotencyAdapter implements IdempotencyPort {

  private static final Logger log = LoggerFactory.getLogger(RedisIdempotencyAdapter.class);

  private static final String KEY_PREFIX = "idem:session:";

  private final StringRedisTemplate redisTemplate;

  public RedisIdempotencyAdapter(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  @Override
  public boolean tryAcquire(String key, Duration ttl) {
    String redisKey = KEY_PREFIX + key;
    Boolean acquired = redisTemplate.opsForValue().setIfAbsent(redisKey, "1", ttl);
    boolean result = Boolean.TRUE.equals(acquired);
    log.debug("Idempotency tryAcquire key={} acquired={}", key, result);
    return result;
  }

  @Override
  public void release(String key) {
    String redisKey = KEY_PREFIX + key;
    Boolean deleted = redisTemplate.delete(redisKey);
    log.debug("Idempotency release key={} deleted={}", key, deleted);
  }
}
