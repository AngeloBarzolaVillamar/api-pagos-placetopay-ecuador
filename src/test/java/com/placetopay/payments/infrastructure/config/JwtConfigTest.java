package com.placetopay.payments.infrastructure.config;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;

/**
 * Integration test for JwtConfig — verifies JwtEncoder and JwtDecoder beans
 * work together with the configured secret key.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("JwtConfig — JWT encode/decode with symmetric key")
class JwtConfigTest {

  @Autowired private JwtEncoder jwtEncoder;

  @Autowired private JwtDecoder jwtDecoder;

  @Autowired private SecretKey jwtSecretKey;

  @Test
  @DisplayName("JwtEncoder and JwtDecoder beans are present")
  void beansArePresent() {
    assertNotNull(jwtEncoder);
    assertNotNull(jwtDecoder);
  }

  @Test
  @DisplayName("encoded JWT can be decoded back")
  void encodedJwtCanBeDecoded() {
    var claims =
        JwtClaimsSet.builder()
            .issuer("https://test.placetopay.ec")
            .subject("user123")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

    var jwsHeader = JwsHeader.with(MacAlgorithm.HS256).build();
    var encoded = jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claims));
    Jwt decoded = jwtDecoder.decode(encoded.getTokenValue());

    assertEquals("https://test.placetopay.ec", decoded.getIssuer().toString());
    assertEquals("user123", decoded.getSubject());
  }

  @Test
  @DisplayName("secret key is HmacSHA256")
  void secretKeyIsHmacSha256() {
    assertEquals("HmacSHA256", jwtSecretKey.getAlgorithm());
  }
}
