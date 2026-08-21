package com.placetopay.payments.infrastructure.config;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * JWT configuration using symmetric key (HMAC-SHA256).
 * The secret is read from jwt.secret property (environment variable JWT_SECRET).
 */
@Configuration
public class JwtConfig {

  @Value("${jwt.secret:change-me-in-production}")
  private String jwtSecret;

  @Bean
  public SecretKey jwtSecretKey() {
    byte[] keyBytes = Base64.getEncoder().encode(jwtSecret.getBytes(StandardCharsets.UTF_8));
    return new SecretKeySpec(keyBytes, "HmacSHA256");
  }

  @Bean
  public JwtDecoder jwtDecoder() {
    return NimbusJwtDecoder.withSecretKey(jwtSecretKey()).build();
  }

  @Bean
  public JwtEncoder jwtEncoder() {
    return NimbusJwtEncoder.withSecretKey(jwtSecretKey()).build();
  }
}
