package com.placetopay.payments.infrastructure.config;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base security configuration — JWT resource server with stateless sessions.
 * Permits Swagger UI, actuator health and OpenAPI docs without authentication.
 * Returns RFC 7807 Problem Details for 401 and 403 responses.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  private final JsonMapper jsonMapper;

  public SecurityConfig(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/actuator/health",
                        "/actuator/health/**",
                        "/actuator/info",
                        "/actuator/prometheus",
                        "/actuator/metrics",
                        "/test.html",
                        "/css/**",
                        "/js/**",
                        "/favicon.ico",
                        "/api/v1/auth/**",
                        "/api/v1/payments/webhooks/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
        .exceptionHandling(
            exceptions ->
                exceptions
                    .authenticationEntryPoint(problemDetailEntryPoint())
                    .accessDeniedHandler(problemDetailAccessDeniedHandler()));

    return http.build();
  }

  private AuthenticationEntryPoint problemDetailEntryPoint() {
    return (request, response, authException) -> {
      ProblemDetail problem =
          ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Authentication required");
      problem.setTitle("Unauthorized");
      problem.setType(URI.create("https://placetopay.ec/errors/unauthorized"));
      problem.setInstance(URI.create(request.getRequestURI()));
      writeProblemDetail(response, problem);
    };
  }

  private AccessDeniedHandler problemDetailAccessDeniedHandler() {
    return (request, response, accessDeniedException) -> {
      ProblemDetail problem =
          ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Insufficient permissions");
      problem.setTitle("Forbidden");
      problem.setType(URI.create("https://placetopay.ec/errors/forbidden"));
      problem.setInstance(URI.create(request.getRequestURI()));
      writeProblemDetail(response, problem);
    };
  }

  private void writeProblemDetail(HttpServletResponse response, ProblemDetail problem)
      throws IOException {
    response.setStatus(problem.getStatus());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    jsonMapper.writeValue(response.getOutputStream(), problem);
  }
}
