package com.placetopay.payments.infrastructure.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for rate limiting.
 *
 * <p>Bound to the {@code ratelimit} prefix in application properties.
 * Uses record constructor binding with {@code @DefaultValue} for sensible defaults.
 *
 * @param maxRequests maximum requests allowed per window per client
 * @param windowSeconds the time window in seconds
 * @param enabled whether rate limiting is enabled
 */
@ConfigurationProperties(prefix = "ratelimit")
public record RateLimitProperties(
    @DefaultValue("10") int maxRequests,
    @DefaultValue("60") int windowSeconds,
    @DefaultValue("true") boolean enabled) {
}
