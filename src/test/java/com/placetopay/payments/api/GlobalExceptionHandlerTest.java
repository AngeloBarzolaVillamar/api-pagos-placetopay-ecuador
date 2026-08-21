package com.placetopay.payments.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for GlobalExceptionHandler — verifies RFC 7807 Problem Details
 * are returned for validation errors, illegal arguments, and generic exceptions.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("GlobalExceptionHandler — RFC 7807 Problem Details")
class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @Autowired private WebApplicationContext webApplicationContext;

  @Autowired private FilterChainProxy springSecurityFilterChain;

  @Autowired private JwtEncoder jwtEncoder;

  private String generateToken() {
    var claims =
        JwtClaimsSet.builder()
            .issuer("https://test.placetopay.ec")
            .subject("test-user")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
  }

  @TestConfiguration
  static class TestControllerConfig {

    @Bean
    TestController testController() {
      return new TestController();
    }
  }

  @RestController
  static class TestController {

    @GetMapping("/api/test-protected")
    public String protectedGet() {
      return "should require auth";
    }

    @PostMapping("/api/test/validation")
    public String validationEndpoint(@Valid @RequestBody TestRequest req) {
      return "ok";
    }

    @GetMapping("/api/test/illegal-arg")
    public String illegalArgEndpoint() {
      throw new IllegalArgumentException("Invalid parameter value");
    }

    @GetMapping("/api/test/generic-error")
    public String genericErrorEndpoint() {
      throw new RuntimeException("Something went wrong");
    }

    @GetMapping("/api/test/method-validation")
    public String methodValidationEndpoint(@jakarta.validation.constraints.NotBlank String name) {
      return "ok: " + name;
    }
  }

  record TestRequest(@NotBlank String name) {}

  @Test
  @DisplayName("unauthenticated request produces 401 Problem Detail (security layer)")
  void unauthenticatedProducesProblemDetail() throws Exception {
    mockMvc
        .perform(get("/api/test-protected"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("validation error produces 400 Problem Detail with fieldErrors")
  void validationErrorProducesProblemDetail() throws Exception {
    mockMvc
        .perform(
            post("/api/test/validation")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Validation Error"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  @Test
  @DisplayName("illegal argument produces 400 Problem Detail")
  void illegalArgumentProducesProblemDetail() throws Exception {
    mockMvc
        .perform(
            get("/api/test/illegal-arg")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Bad Request"))
        .andExpect(jsonPath("$.detail").value("Invalid parameter value"));
  }

  @Test
  @DisplayName("generic exception produces 500 Problem Detail")
  void genericExceptionProducesProblemDetail() throws Exception {
    mockMvc
        .perform(
            get("/api/test/generic-error")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Internal Server Error"));
  }

  @Test
  @DisplayName("actuator health returns 200")
  void actuatorHealthOk() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  @Test
  @DisplayName("method validation error produces 400 Problem Detail with fieldErrors")
  void methodValidationProducesProblemDetail() throws Exception {
    mockMvc
        .perform(
            get("/api/test/method-validation")
                .param("name", "")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Validation Error"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }
}
