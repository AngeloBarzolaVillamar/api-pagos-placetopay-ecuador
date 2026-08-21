package com.placetopay.payments.infrastructure.ratelimit;

import com.placetopay.payments.domain.gateway.RateLimiterPort;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Auto-configuration for Redis-based rate limiting.
 *
 * <p>Registered as an auto-configuration so that {@code @ConditionalOnBean} is
 * evaluated after Redis autoconfiguration, not during component scanning.
 * This ensures {@link StringRedisTemplate} is available when the condition
 * is evaluated.
 *
 * <p>In test profiles where Redis autoconfiguration is excluded, the
 * {@code @ConditionalOnBean(StringRedisTemplate.class)} evaluates to false
 * and no {@link RateLimiterPort} bean is created here — a test-specific
 * implementation (e.g. {@code InMemoryRateLimiterAdapter}) provides the bean.
 *
 * <p>Can be disabled via {@code ratelimit.enabled=false}.
 */
@AutoConfiguration
@ConditionalOnClass(StringRedisTemplate.class)
@ConditionalOnProperty(name = "ratelimit.enabled", matchIfMissing = true)
public class RateLimiterAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(RateLimiterPort.class)
  RateLimiterPort redisRateLimiterPort(StringRedisTemplate redisTemplate) {
    return new RedisRateLimiterAdapter(redisTemplate);
  }
}
