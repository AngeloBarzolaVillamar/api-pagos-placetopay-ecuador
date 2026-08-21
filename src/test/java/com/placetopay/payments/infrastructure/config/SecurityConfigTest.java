package com.placetopay.payments.infrastructure.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for SecurityConfig — verifies that unauthenticated requests
 * to protected endpoints return 401, and public endpoints (Swagger, actuator)
 * are accessible without auth.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("SecurityConfig — JWT security rules")
class SecurityConfigTest {

  private MockMvc mockMvc;

  @Autowired private WebApplicationContext webApplicationContext;

  @Autowired private FilterChainProxy springSecurityFilterChain;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
  }

  @Nested
  @DisplayName("public endpoints")
  class PublicEndpoints {

    @Test
    @DisplayName("Swagger UI is accessible without auth (redirects to swagger-ui/)")
    void swaggerUiAccessible() throws Exception {
      mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("OpenAPI docs are accessible without auth")
    void openApiDocsAccessible() throws Exception {
      mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Actuator health is accessible without auth")
    void actuatorHealthAccessible() throws Exception {
      mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
  }

  @Nested
  @DisplayName("protected endpoints")
  class ProtectedEndpoints {

    @Test
    @DisplayName("unauthenticated GET to non-permitted path returns 401")
    void unauthenticatedReturns401() throws Exception {
      mockMvc.perform(get("/api/test-protected")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("unauthenticated POST to non-permitted path returns 401")
    void unauthenticatedPostReturns401() throws Exception {
      mockMvc
          .perform(post("/api/test-protected").contentType("application/json").content("{}"))
          .andExpect(status().isUnauthorized());
    }
  }
}
