package com.placetopay.payments.infrastructure.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Integration test for JacksonConfig — verifies the auto-configured JsonMapper
 * has the custom settings applied: FAIL_ON_UNKNOWN_PROPERTIES disabled and
 * ACCEPT_SINGLE_VALUE_AS_ARRAY enabled.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("JacksonConfig — Jackson 3 customization")
class JacksonConfigTest {

  @Autowired private JsonMapper jsonMapper;

  @Test
  @DisplayName("FAIL_ON_UNKNOWN_PROPERTIES is disabled")
  void disablesFailOnUnknownProperties() {
    assertFalse(jsonMapper.isEnabled(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));
  }

  @Test
  @DisplayName("ACCEPT_SINGLE_VALUE_AS_ARRAY is enabled")
  void enablesAcceptSingleValueAsArray() {
    assertTrue(jsonMapper.isEnabled(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY));
  }
}
