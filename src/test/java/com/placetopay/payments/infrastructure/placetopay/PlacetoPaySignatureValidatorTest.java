package com.placetopay.payments.infrastructure.placetopay;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("PlacetoPaySignatureValidator — webhook signature validation")
class PlacetoPaySignatureValidatorTest {

  private static final String TEST_SECRET = "testSecretKey456";
  private static final long REQUEST_ID = 1234L;
  private static final String STATUS = "APPROVED";
  private static final String DATE = "2019-01-01T12:00:00-05:00";

  private PlacetoPaySignatureValidator validator() {
    return new PlacetoPaySignatureValidator(TEST_SECRET);
  }

  private String sha256Hex(String data) throws NoSuchAlgorithmException {
    byte[] digest =
        MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(digest);
  }

  private String sha1Hex(String data) throws NoSuchAlgorithmException {
    byte[] digest =
        MessageDigest.getInstance("SHA-1").digest(data.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(digest);
  }

  @Nested
  @DisplayName("validate() with SHA-256")
  class Sha256 {

    @Test
    @DisplayName("valid signature with sha256: prefix is accepted")
    void validSignatureWithPrefix() throws NoSuchAlgorithmException {
      String data = REQUEST_ID + STATUS + DATE + TEST_SECRET;
      String sig = "sha256:" + sha256Hex(data);
      assertTrue(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }

    @Test
    @DisplayName("invalid signature with sha256: prefix is rejected")
    void invalidSignatureWithPrefix() {
      String sig = "sha256:deadbeef0000000000000000000000000000000000000000000000000000ffff";
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }

    @Test
    @DisplayName("signature without sha256: prefix is treated as SHA-1 and validated")
    void validSha1SignatureWithoutPrefix() throws NoSuchAlgorithmException {
      String data = REQUEST_ID + STATUS + DATE + TEST_SECRET;
      String sig = sha1Hex(data);
      assertTrue(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }

    @Test
    @DisplayName("invalid SHA-1 signature without prefix is rejected")
    void invalidSha1SignatureWithoutPrefix() {
      String sig = "0000000000000000000000000000000000000000";
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }

    @Test
    @DisplayName("case-insensitive hex comparison")
    void caseInsensitiveComparison() throws NoSuchAlgorithmException {
      String data = REQUEST_ID + STATUS + DATE + TEST_SECRET;
      String sig = "sha256:" + sha256Hex(data).toUpperCase();
      assertTrue(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }
  }

  @Nested
  @DisplayName("validate() edge cases")
  class EdgeCases {

    @Test
    @DisplayName("null signature is rejected")
    void nullSignature() {
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, null));
    }

    @Test
    @DisplayName("blank signature is rejected")
    void blankSignature() {
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, "  "));
    }

    @Test
    @DisplayName("empty signature is rejected")
    void emptySignature() {
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, ""));
    }

    @Test
    @DisplayName("wrong requestId produces invalid signature")
    void wrongRequestId() throws NoSuchAlgorithmException {
      String data = 9999L + STATUS + DATE + TEST_SECRET;
      String sig = "sha256:" + sha256Hex(data);
      assertFalse(validator().validate(REQUEST_ID, STATUS, DATE, sig));
    }

    @Test
    @DisplayName("wrong secretKey produces invalid signature")
    void wrongSecretKey() {
      PlacetoPaySignatureValidator wrongValidator = new PlacetoPaySignatureValidator("wrongSecret");
      String data = REQUEST_ID + STATUS + DATE + TEST_SECRET;
      try {
        String sig = "sha256:" + sha256Hex(data);
        assertFalse(wrongValidator.validate(REQUEST_ID, STATUS, DATE, sig));
      } catch (NoSuchAlgorithmException e) {
        fail("SHA-256 not available", e);
      }
    }
  }
}
