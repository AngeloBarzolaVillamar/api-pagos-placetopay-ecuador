package com.placetopay.payments.infrastructure.placetopay;

import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAuth;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Generates WSSE UsernameToken Profile auth objects for PlacetoPay API requests.
 *
 * <p>Each call to {@link #create()} produces a fresh nonce, seed, and tranKey —
 * never reuse across requests. The seed has a 5-minute validity window (error 103
 * if exceeded), so generate the auth immediately before each API call.
 *
 * <p>Formula: {@code tranKey = Base64(SHA-256(nonceRaw + seed + secretKey))}
 * where {@code nonceRaw} is 16 random bytes, {@code seed} is ISO 8601 date-time,
 * and {@code nonce = Base64(nonceRaw)}.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/authentication">PlacetoPay Authentication</a>
 */
@Component
public class PlacetoPayAuthFactory {

  private static final int NONCE_SIZE_BYTES = 16;
  private static final String SHA_256 = "SHA-256";
  private static final DateTimeFormatter ISO_OFFSET_DATE_TIME =
      DateTimeFormatter.ISO_OFFSET_DATE_TIME;

  private final String login;
  private final String secretKey;
  private final SecureRandom secureRandom;

  public PlacetoPayAuthFactory(
      @Value("${placetopay.login:}") String login,
      @Value("${placetopay.secret-key:}") String secretKey) {
    this.login = login;
    this.secretKey = secretKey;
    this.secureRandom = new SecureRandom();
  }

  /**
   * Creates a new PlacetoPay auth object with fresh nonce, seed, and tranKey.
   *
   * @return a {@link PlacetoPayAuth} with login, tranKey, nonce, and seed
   */
  public PlacetoPayAuth create() {
    byte[] nonceRaw = new byte[NONCE_SIZE_BYTES];
    secureRandom.nextBytes(nonceRaw);

    String nonce = Base64.getEncoder().encodeToString(nonceRaw);
    String seed = OffsetDateTime.now().format(ISO_OFFSET_DATE_TIME);
    String tranKey = generateTranKey(nonceRaw, seed, secretKey);

    return new PlacetoPayAuth(login, tranKey, nonce, seed);
  }

  /**
   * Computes tranKey = Base64(SHA-256(nonceRaw + seed + secretKey)).
   *
   * @param nonceRaw  raw nonce bytes
   * @param seed      ISO 8601 date-time string
   * @param secretKey PlacetoPay secret key
   * @return Base64-encoded SHA-256 digest
   */
  private String generateTranKey(byte[] nonceRaw, String seed, String secretKey) {
    byte[] seedBytes = seed.getBytes(StandardCharsets.UTF_8);
    byte[] secretKeyBytes = secretKey.getBytes(StandardCharsets.UTF_8);

    byte[] combined = new byte[nonceRaw.length + seedBytes.length + secretKeyBytes.length];
    System.arraycopy(nonceRaw, 0, combined, 0, nonceRaw.length);
    System.arraycopy(seedBytes, 0, combined, nonceRaw.length, seedBytes.length);
    System.arraycopy(
        secretKeyBytes, 0, combined, nonceRaw.length + seedBytes.length, secretKeyBytes.length);

    try {
      byte[] digest = MessageDigest.getInstance(SHA_256).digest(combined);
      return Base64.getEncoder().encodeToString(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 algorithm not available", e);
    }
  }
}
