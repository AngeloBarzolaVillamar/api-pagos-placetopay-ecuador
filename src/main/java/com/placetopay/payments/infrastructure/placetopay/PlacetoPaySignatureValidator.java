package com.placetopay.payments.infrastructure.placetopay;

import com.placetopay.payments.domain.gateway.SignatureValidatorPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Validates PlacetoPay webhook notification signatures.
 *
 * <p>PlacetoPay sends a signature in webhook notifications that must be verified
 * to ensure the message is authentic. The signature is generated using:
 * <ul>
 *   <li>SHA-256 (current): {@code SHA-256(requestId + status.status + status.date + secretKey)} —
 *       signature field prefixed with {@code "sha256:"}</li>
 *   <li>SHA-1 (deprecated): {@code SHA-1(requestId + status.status + status.date + secretKey)} —
 *       signature field has no prefix</li>
 * </ul>
 *
 * <p>The generated signature is compared (case-insensitive, hex-encoded) against
 * the received signature after stripping the algorithm prefix.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/notification">PlacetoPay Notification</a>
 */
@Component
public class PlacetoPaySignatureValidator implements SignatureValidatorPort {

  private static final String SHA_256_PREFIX = "sha256:";
  private static final String SHA_256 = "SHA-256";
  private static final String SHA_1 = "SHA-1";

  private final String secretKey;

  public PlacetoPaySignatureValidator(@Value("${placetopay.secret-key:}") String secretKey) {
    this.secretKey = secretKey;
  }

  /**
   * Validates a webhook notification signature.
   *
   * @param requestId the session identifier assigned by PlacetoPay
   * @param status    the status.status field from the notification
   * @param date      the status.date field from the notification (ISO 8601)
   * @param signature the signature field from the notification (may include "sha256:" prefix)
   * @return {@code true} if the signature is valid, {@code false} otherwise
   */
  public boolean validate(long requestId, String status, String date, String signature) {
    if (signature == null || signature.isBlank()) {
      return false;
    }

    String algorithm;
    String receivedSignature;

    if (signature.startsWith(SHA_256_PREFIX)) {
      algorithm = SHA_256;
      receivedSignature = signature.substring(SHA_256_PREFIX.length());
    } else {
      algorithm = SHA_1;
      receivedSignature = signature;
    }

    String data = String.valueOf(requestId) + status + date + secretKey;
    byte[] digest;
    try {
      digest = MessageDigest.getInstance(algorithm).digest(data.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(algorithm + " algorithm not available", e);
    }

    try {
      byte[] receivedBytes = HexFormat.of().parseHex(receivedSignature);
      return MessageDigest.isEqual(digest, receivedBytes);
    } catch (IllegalArgumentException e) {
      return false;
    }
  }
}
