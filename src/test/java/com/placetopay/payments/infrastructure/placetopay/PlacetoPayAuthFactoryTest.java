package com.placetopay.payments.infrastructure.placetopay;

import static org.junit.jupiter.api.Assertions.*;

import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAuth;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("PlacetoPayAuthFactory — WSSE auth generation")
class PlacetoPayAuthFactoryTest {

  private static final String TEST_LOGIN = "testLogin123";
  private static final String TEST_SECRET = "testSecretKey456";

  private PlacetoPayAuthFactory factory() {
    return new PlacetoPayAuthFactory(TEST_LOGIN, TEST_SECRET);
  }

  @Nested
  @DisplayName("create()")
  class Create {

    @Test
    @DisplayName("returns auth with configured login")
    void returnsAuthWithLogin() {
      PlacetoPayAuth auth = factory().create();
      assertEquals(TEST_LOGIN, auth.login());
    }

    @Test
    @DisplayName("returns auth with all four fields populated")
    void returnsAllFieldsPopulated() {
      PlacetoPayAuth auth = factory().create();
      assertNotNull(auth.tranKey());
      assertNotNull(auth.nonce());
      assertNotNull(auth.seed());
      assertFalse(auth.tranKey().isBlank());
      assertFalse(auth.nonce().isBlank());
      assertFalse(auth.seed().isBlank());
    }

    @Test
    @DisplayName("nonce is Base64-decodable to 16 bytes")
    void nonceDecodesTo16Bytes() {
      PlacetoPayAuth auth = factory().create();
      byte[] decoded = Base64.getDecoder().decode(auth.nonce());
      assertEquals(16, decoded.length);
    }

    @Test
    @DisplayName("seed is valid ISO 8601 offset date-time")
    void seedIsValidIso8601() {
      PlacetoPayAuth auth = factory().create();
      assertDoesNotThrow(
          () -> OffsetDateTime.parse(auth.seed(), DateTimeFormatter.ISO_OFFSET_DATE_TIME));
    }

    @Test
    @DisplayName("tranKey is Base64-decodable to 32 bytes (SHA-256 output)")
    void tranKeyDecodesTo32Bytes() {
      PlacetoPayAuth auth = factory().create();
      byte[] decoded = Base64.getDecoder().decode(auth.tranKey());
      assertEquals(32, decoded.length);
    }

    @Test
    @DisplayName("tranKey matches Base64(SHA-256(nonceRaw + seed + secretKey))")
    void tranKeyMatchesFormula() throws NoSuchAlgorithmException {
      PlacetoPayAuthFactory f = factory();
      PlacetoPayAuth auth = f.create();

      byte[] nonceRaw = Base64.getDecoder().decode(auth.nonce());
      byte[] seedBytes = auth.seed().getBytes(StandardCharsets.UTF_8);
      byte[] secretBytes = TEST_SECRET.getBytes(StandardCharsets.UTF_8);

      byte[] combined = new byte[nonceRaw.length + seedBytes.length + secretBytes.length];
      System.arraycopy(nonceRaw, 0, combined, 0, nonceRaw.length);
      System.arraycopy(seedBytes, 0, combined, nonceRaw.length, seedBytes.length);
      System.arraycopy(
          secretBytes, 0, combined, nonceRaw.length + seedBytes.length, secretBytes.length);

      byte[] expectedDigest = MessageDigest.getInstance("SHA-256").digest(combined);
      String expectedTranKey = Base64.getEncoder().encodeToString(expectedDigest);

      assertEquals(expectedTranKey, auth.tranKey());
    }

    @Test
    @DisplayName("each call generates different nonce and tranKey")
    void eachCallGeneratesDifferentValues() {
      PlacetoPayAuthFactory f = factory();
      PlacetoPayAuth auth1 = f.create();
      PlacetoPayAuth auth2 = f.create();

      assertNotEquals(auth1.nonce(), auth2.nonce());
      assertNotEquals(auth1.tranKey(), auth2.tranKey());
    }

    @Test
    @DisplayName("seed is close to current time (within 5-minute window)")
    void seedIsCloseToNow() {
      PlacetoPayAuth auth = factory().create();
      OffsetDateTime seedTime =
          OffsetDateTime.parse(auth.seed(), DateTimeFormatter.ISO_OFFSET_DATE_TIME);
      OffsetDateTime now = OffsetDateTime.now();
      long diffSeconds = Math.abs(now.toEpochSecond() - seedTime.toEpochSecond());
      assertTrue(
          diffSeconds < 10, "seed should be within 10 seconds of now, was " + diffSeconds + "s");
    }
  }
}
