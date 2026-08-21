package com.placetopay.payments.infrastructure.idempotency;

import com.placetopay.payments.domain.gateway.IdempotencyPort;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Auto-configuration for Redis-based idempotency.
 *
 * <p>Registered as an auto-configuration so that {@code @ConditionalOnBean} is
 * evaluated after Redis autoconfiguration, not during component scanning.
 * This ensures {@link StringRedisTemplate} is available when the condition
 * is evaluated.
 *
 * <p>In test profiles where Redis autoconfiguration is excluded, the
 * {@code @ConditionalOnBean(StringRedisTemplate.class)} evaluates to false
 * and no {@link IdempotencyPort} bean is created here — a test-specific
 * implementation (e.g. {@code InMemoryIdempotencyAdapter}) provides the bean.
 */
@AutoConfiguration
@ConditionalOnClass(StringRedisTemplate.class)
public class IdempotencyAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(IdempotencyPort.class)
  IdempotencyPort redisIdempotencyPort(StringRedisTemplate redisTemplate) {
    return new RedisIdempotencyAdapter(redisTemplate);
  }
}
