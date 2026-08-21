package com.placetopay.payments.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placetopay.payments.infrastructure.config.JwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for POST /api/v1/auth/login.
 *
 * <p>Uses MockMvc with real Spring context and H2 in-memory database.
 * The auth endpoint is public (no JWT required to access it).
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("AuthController — POST /api/v1/auth/login")
class AuthControllerIntegrationTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
  }

  @Test
  @DisplayName("login with valid credentials returns 200 and JWT token")
  void loginWithValidCredentialsReturnsToken() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"test-merchant","password":"test-pass-123"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isString())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").isNumber());
  }

  @Test
  @DisplayName("login with invalid credentials returns 401")
  void loginWithInvalidCredentialsReturns401() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"wrong","password":"wrong"}
                    """))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.title").value("Unauthorized"));
  }

  @Test
  @DisplayName("login with blank username returns 400")
  void loginWithBlankUsernameReturns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"","password":"test-pass-123"}
                    """))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("login with blank password returns 400")
  void loginWithBlankPasswordReturns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"test-merchant","password":""}
                    """))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("login endpoint is accessible without JWT (public)")
  void loginEndpointIsPublic() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"test-merchant","password":"test-pass-123"}
                    """))
        .andExpect(status().isOk());
  }
}
