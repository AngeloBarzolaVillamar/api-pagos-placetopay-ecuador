package com.placetopay.payments.infrastructure.ratelimit;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers {@link RateLimitProperties} as a bean.
 *
 * <p>This configuration is always active (not conditional on Redis), ensuring
 * that {@link WebhookRateLimitFilter} can resolve {@link RateLimitProperties}
 * in all profiles, including test profiles where Redis is excluded.
 */
@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitPropertiesConfig {
}
