package com.placetopay.payments.application;

import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Use case for authenticating users and issuing JWT tokens.
 *
 * <p>Validates credentials against configured values from environment variables
 * ({@code AUTH_USERNAME} and {@code AUTH_PASSWORD}). On success, issues a JWT
 * signed with HMAC-SHA256 using the shared {@link JwtEncoder}.
 *
 * <p>In production, replace this with a proper identity store (database, LDAP, or
 * an external IdP like Keycloak). This implementation is suitable for development
 * and single-merchant deployments.
 */
@Service
public class AuthenticateUseCase {

  private static final MacAlgorithm MAC_ALGORITHM = MacAlgorithm.HS256;

  private final JwtEncoder jwtEncoder;
  private final String configuredUsername;
  private final String configuredPassword;
  private final long expirationSeconds;

  /**
   * @param jwtEncoder the JWT encoder bean from {@code JwtConfig}
   * @param configuredUsername username from {@code auth.username} property
   * @param configuredPassword password from {@code auth.password} property
   * @param expirationSeconds token expiration in seconds from {@code jwt.expiration} (ms / 1000)
   */
  public AuthenticateUseCase(
      JwtEncoder jwtEncoder,
      @Value("${auth.username:}") String configuredUsername,
      @Value("${auth.password:}") String configuredPassword,
      @Value("${jwt.expiration:86400000}") long expirationMillis) {
    this.jwtEncoder = jwtEncoder;
    this.configuredUsername = configuredUsername;
    this.configuredPassword = configuredPassword;
    this.expirationSeconds = expirationMillis / 1000;
  }

  /**
   * Authenticates the user and returns a JWT token.
   *
   * @param username the username credential
   * @param password the password credential
   * @return the signed JWT token string
   * @throws InvalidCredentialsException if credentials are invalid
   */
  public String execute(String username, String password) {
    if (configuredUsername.isBlank() || configuredPassword.isBlank()) {
      throw new IllegalStateException(
          "Auth credentials not configured. Set AUTH_USERNAME and AUTH_PASSWORD environment"
              + " variables.");
    }
    if (!configuredUsername.equals(username) || !configuredPassword.equals(password)) {
      throw new InvalidCredentialsException();
    }

    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(username)
            .issuer("payments-service")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(expirationSeconds))
            .claim("roles", List.of("MERCHANT"))
            .build();

    JwsHeader header = JwsHeader.with(MAC_ALGORITHM).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  /** Returns the token expiration in seconds. */
  public long expirationSeconds() {
    return expirationSeconds;
  }
}
