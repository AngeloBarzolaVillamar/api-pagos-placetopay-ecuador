package com.placetopay.payments.infrastructure.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;

/**
 * Jackson 3 configuration for Spring Boot 4.
 * Customizes the auto-configured JsonMapper with project-specific settings.
 * Java Time support is built into jackson-databind 3.x (no separate module needed).
 * WRITE_DATES_AS_TIMESTAMPS was removed in Jackson 3 — dates are ISO strings by default.
 */
@Configuration
public class JacksonConfig {

  @Bean
  public JsonMapperBuilderCustomizer jacksonCustomizer() {
    return builder ->
        builder
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY);
  }
}
