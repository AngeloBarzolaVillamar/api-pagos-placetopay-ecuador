package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link PaymentSession} aggregate root. */
@DisplayName("PaymentSession aggregate root")
class PaymentSessionTest {

  private static final Money VALID_AMOUNT = new Money("USD", new BigDecimal("100.00"));
  private static final OffsetDateTime FUTURE_EXPIRATION = OffsetDateTime.now().plusMinutes(15);

  @Test
  @DisplayName("create() produces a PENDING session with generated UUID")
  void createProducesPendingSession() {
    PaymentSession session =
        PaymentSession.create(
            "REF-001",
            VALID_AMOUNT,
            "Test payment",
            false,
            null,
            null,
            "https://example.com/return",
            null,
            "127.0.0.1",
            "Mozilla/5.0",
            null,
            FUTURE_EXPIRATION);

    assertThat(session.id()).isNotNull();
    assertThat(session.merchantReference()).isEqualTo("REF-001");
    assertThat(session.status()).isEqualTo(PaymentStatus.PENDING);
    assertThat(session.sessionType()).isEqualTo(SessionType.PAYMENT);
    assertThat(session.requestId()).isNull();
    assertThat(session.processUrl()).isNull();
    assertThat(session.amount()).isEqualTo(VALID_AMOUNT);
    assertThat(session.transactions()).isEmpty();
    assertThat(session.createdAt()).isNotNull();
    assertThat(session.updatedAt()).isEqualTo(session.createdAt());
  }

  @Test
  @DisplayName("create() rejects blank merchantReference")
  void createRejectsBlankReference() {
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    "  ",
                    VALID_AMOUNT,
                    "Test",
                    false,
                    null,
                    null,
                    "https://example.com/return",
                    null,
                    "127.0.0.1",
                    "Mozilla/5.0",
                    null,
                    FUTURE_EXPIRATION))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("merchantReference");
  }

  @Test
  @DisplayName("create() rejects merchantReference exceeding 64 characters")
  void createRejectsTooLongReference() {
    String tooLong = "a".repeat(65);
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    tooLong,
                    VALID_AMOUNT,
                    "Test",
                    false,
                    null,
                    null,
                    "https://example.com/return",
                    null,
                    "127.0.0.1",
                    "Mozilla/5.0",
                    null,
                    FUTURE_EXPIRATION))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("64 characters");
  }

  @Test
  @DisplayName("create() rejects null amount")
  void createRejectsNullAmount() {
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    "REF-001",
                    null,
                    "Test",
                    false,
                    null,
                    null,
                    "https://example.com/return",
                    null,
                    "127.0.0.1",
                    "Mozilla/5.0",
                    null,
                    FUTURE_EXPIRATION))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("amount");
  }

  @Test
  @DisplayName("create() rejects blank returnUrl")
  void createRejectsBlankReturnUrl() {
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    "REF-001",
                    VALID_AMOUNT,
                    "Test",
                    false,
                    null,
                    null,
                    "  ",
                    null,
                    "127.0.0.1",
                    "Mozilla/5.0",
                    null,
                    FUTURE_EXPIRATION))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("returnUrl");
  }

  @Test
  @DisplayName("create() rejects blank ipAddress")
  void createRejectsBlankIpAddress() {
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    "REF-001",
                    VALID_AMOUNT,
                    "Test",
                    false,
                    null,
                    null,
                    "https://example.com/return",
                    null,
                    "",
                    "Mozilla/5.0",
                    null,
                    FUTURE_EXPIRATION))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("ipAddress");
  }

  @Test
  @DisplayName("create() rejects null expirationAt")
  void createRejectsNullExpiration() {
    assertThatThrownBy(
            () ->
                PaymentSession.create(
                    "REF-001",
                    VALID_AMOUNT,
                    "Test",
                    false,
                    null,
                    null,
                    "https://example.com/return",
                    null,
                    "127.0.0.1",
                    "Mozilla/5.0",
                    null,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("expirationAt");
  }

  @Test
  @DisplayName("create() sets cancelUrl and locale when provided")
  void createSetsOptionalFields() {
    PaymentSession session =
        PaymentSession.create(
            "REF-OPT",
            VALID_AMOUNT,
            "Test payment",
            false,
            null,
            null,
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "Mozilla/5.0",
            "es_EC",
            FUTURE_EXPIRATION);

    assertThat(session.cancelUrl()).isEqualTo("https://example.com/cancel");
    assertThat(session.locale()).isEqualTo("es_EC");
  }

  @Nested
  @DisplayName("withPlacetoPayResponse()")
  class WithPlacetoPayResponse {

    @Test
    @DisplayName("sets requestId and processUrl")
    void setsResponseData() {
      PaymentSession session = createValidSession();
      PaymentSession updated =
          session.withPlacetoPayResponse(12345L, "https://checkout.placetopay.ec/session/12345");

      assertThat(updated.requestId()).isEqualTo(12345L);
      assertThat(updated.processUrl()).isEqualTo("https://checkout.placetopay.ec/session/12345");
      assertThat(updated.status()).isEqualTo(PaymentStatus.PENDING);
      assertThat(updated.updatedAt()).isAfterOrEqualTo(session.createdAt());
    }
  }

  @Nested
  @DisplayName("withStatus()")
  class WithStatus {

    @Test
    @DisplayName("updates status and related fields")
    void updatesStatus() {
      PaymentSession session = createValidSession();
      OffsetDateTime statusDate = OffsetDateTime.now();
      PaymentSession updated =
          session.withStatus(PaymentStatus.APPROVED, "00", "Approved", statusDate, "visa");

      assertThat(updated.status()).isEqualTo(PaymentStatus.APPROVED);
      assertThat(updated.statusReason()).isEqualTo("00");
      assertThat(updated.statusMessage()).isEqualTo("Approved");
      assertThat(updated.statusDate()).isEqualTo(statusDate);
      assertThat(updated.paymentMethod()).isEqualTo("visa");
    }

    @Test
    @DisplayName("preserves existing paymentMethod when null is passed")
    void preservesPaymentMethod() {
      PaymentSession session =
          createValidSession()
              .withStatus(PaymentStatus.APPROVED, "00", "Approved", OffsetDateTime.now(), "visa");
      PaymentSession updated =
          session.withStatus(PaymentStatus.REFUNDED, "10", "Refunded", OffsetDateTime.now(), null);

      assertThat(updated.paymentMethod()).isEqualTo("visa");
    }
  }

  @Nested
  @DisplayName("withTransaction()")
  class WithTransaction {

    @Test
    @DisplayName("appends transaction to the list")
    void appendsTransaction() {
      PaymentSession session = createValidSession();
      Transaction tx = createValidTransaction(session.id());

      PaymentSession updated = session.withTransaction(tx);

      assertThat(updated.transactions()).hasSize(1);
      assertThat(updated.transactions().get(0)).isEqualTo(tx);
    }

    @Test
    @DisplayName("rejects null transaction")
    void rejectsNullTransaction() {
      PaymentSession session = createValidSession();
      assertThatThrownBy(() -> session.withTransaction(null))
          .isInstanceOf(NullPointerException.class)
          .hasMessageContaining("transaction");
    }

    @Test
    @DisplayName("transactions list is immutable")
    void transactionsAreImmutable() {
      PaymentSession session = createValidSession();
      Transaction tx = createValidTransaction(session.id());
      PaymentSession updated = session.withTransaction(tx);

      assertThatThrownBy(() -> updated.transactions().add(tx))
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Nested
  @DisplayName("state checks")
  class StateChecks {

    @Test
    @DisplayName("isPending returns true for PENDING status")
    void isPending() {
      PaymentSession session = createValidSession();
      assertThat(session.isPending()).isTrue();
      assertThat(session.isApproved()).isFalse();
    }

    @Test
    @DisplayName("isApproved returns true for APPROVED status")
    void isApproved() {
      PaymentSession session =
          createValidSession()
              .withStatus(PaymentStatus.APPROVED, "00", "Approved", OffsetDateTime.now(), null);
      assertThat(session.isApproved()).isTrue();
      assertThat(session.isPending()).isFalse();
    }
  }

  @Nested
  @DisplayName("partial, recurring, and dispersion fields")
  class AdvancedPaymentFields {

    @Test
    @DisplayName("create() sets allowPartial=true")
    void createSetsAllowPartial() {
      PaymentSession session =
          PaymentSession.create(
              "REF-PARTIAL",
              VALID_AMOUNT,
              "Partial payment",
              true,
              null,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      assertThat(session.allowPartial()).isTrue();
    }

    @Test
    @DisplayName("create() sets recurring when provided")
    void createSetsRecurring() {
      Recurring recurring = new Recurring("M", 1, 12, LocalDate.of(2027, 12, 31));
      PaymentSession session =
          PaymentSession.create(
              "REF-RECURRING",
              VALID_AMOUNT,
              "Recurring payment",
              false,
              recurring,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      assertThat(session.recurring()).isEqualTo(recurring);
    }

    @Test
    @DisplayName("create() sets dispersion when provided")
    void createSetsDispersion() {
      Dispersion dispersion =
          new Dispersion("1299", "MERCHANT", new Money("USD", new BigDecimal("80.00")));
      PaymentSession session =
          PaymentSession.create(
              "REF-DISPERSION",
              VALID_AMOUNT,
              "Split payment",
              false,
              null,
              List.of(dispersion),
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      assertThat(session.dispersion()).hasSize(1);
      assertThat(session.dispersion().get(0).agreement()).isEqualTo("1299");
    }

    @Test
    @DisplayName("create() converts null dispersion to empty list")
    void createConvertsNullDispersionToEmpty() {
      PaymentSession session =
          PaymentSession.create(
              "REF-NULL-DISP",
              VALID_AMOUNT,
              "Test",
              false,
              null,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      assertThat(session.dispersion()).isEmpty();
    }

    @Test
    @DisplayName("withPlacetoPayResponse preserves allowPartial, recurring, and dispersion")
    void withPlacetoPayResponsePreservesAdvancedFields() {
      Recurring recurring = new Recurring("W", 2, null, null);
      Dispersion dispersion =
          new Dispersion("1300", "MERCHANT", new Money("USD", new BigDecimal("50.00")));
      PaymentSession session =
          PaymentSession.create(
              "REF-ADV",
              VALID_AMOUNT,
              "Advanced",
              true,
              recurring,
              List.of(dispersion),
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      PaymentSession updated =
          session.withPlacetoPayResponse(999L, "https://checkout.placetopay.ec/session/999");

      assertThat(updated.allowPartial()).isTrue();
      assertThat(updated.recurring()).isEqualTo(recurring);
      assertThat(updated.dispersion()).hasSize(1);
      assertThat(updated.dispersion().get(0).agreement()).isEqualTo("1300");
    }

    @Test
    @DisplayName("withStatus preserves allowPartial, recurring, and dispersion")
    void withStatusPreservesAdvancedFields() {
      Recurring recurring = new Recurring("Y", 1, 5, null);
      PaymentSession session =
          PaymentSession.create(
              "REF-ADV2",
              VALID_AMOUNT,
              "Advanced",
              true,
              recurring,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      PaymentSession updated =
          session.withStatus(
              PaymentStatus.APPROVED, "00", "Approved", OffsetDateTime.now(), "visa");

      assertThat(updated.allowPartial()).isTrue();
      assertThat(updated.recurring()).isEqualTo(recurring);
    }

    @Test
    @DisplayName("withTransaction preserves allowPartial, recurring, and dispersion")
    void withTransactionPreservesAdvancedFields() {
      Recurring recurring = new Recurring("D", 30, null, null);
      Dispersion dispersion =
          new Dispersion("1400", "MERCHANT", new Money("USD", new BigDecimal("25.00")));
      PaymentSession session =
          PaymentSession.create(
              "REF-ADV3",
              VALID_AMOUNT,
              "Advanced",
              true,
              recurring,
              List.of(dispersion),
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      Transaction tx = createValidTransaction(session.id());
      PaymentSession updated = session.withTransaction(tx);

      assertThat(updated.allowPartial()).isTrue();
      assertThat(updated.recurring()).isEqualTo(recurring);
      assertThat(updated.dispersion()).hasSize(1);
    }
  }

  @Nested
  @DisplayName("preauthorization (CHECKIN) sessions")
  class CheckinSessions {

    @Test
    @DisplayName("create() with SessionType.CHECKIN produces a CHECKIN session")
    void createProducesCheckinSession() {
      PaymentSession session =
          PaymentSession.create(
              "REF-CHECKIN-001",
              VALID_AMOUNT,
              "Preauthorization",
              false,
              null,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION,
              SessionType.CHECKIN);

      assertThat(session.sessionType()).isEqualTo(SessionType.CHECKIN);
      assertThat(session.status()).isEqualTo(PaymentStatus.PENDING);
      assertThat(session.merchantReference()).isEqualTo("REF-CHECKIN-001");
    }

    @Test
    @DisplayName("create() without SessionType defaults to PAYMENT")
    void createWithoutSessionTypeDefaultsToPayment() {
      PaymentSession session =
          PaymentSession.create(
              "REF-PAYMENT-DEFAULT",
              VALID_AMOUNT,
              "Standard payment",
              false,
              null,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION);

      assertThat(session.sessionType()).isEqualTo(SessionType.PAYMENT);
    }

    @Test
    @DisplayName("withPlacetoPayResponse preserves CHECKIN session type")
    void withPlacetoPayResponsePreservesCheckinType() {
      PaymentSession session =
          PaymentSession.create(
              "REF-CHECKIN-PRESERVE",
              VALID_AMOUNT,
              "Preauthorization",
              false,
              null,
              null,
              "https://example.com/return",
              null,
              "127.0.0.1",
              "Mozilla/5.0",
              null,
              FUTURE_EXPIRATION,
              SessionType.CHECKIN);

      PaymentSession updated =
          session.withPlacetoPayResponse(500L, "https://checkout.placetopay.ec/session/500");

      assertThat(updated.sessionType()).isEqualTo(SessionType.CHECKIN);
      assertThat(updated.requestId()).isEqualTo(500L);
    }
  }

  private PaymentSession createValidSession() {
    return PaymentSession.create(
        "REF-001",
        VALID_AMOUNT,
        "Test payment",
        false,
        null,
        null,
        "https://example.com/return",
        null,
        "127.0.0.1",
        "Mozilla/5.0",
        null,
        FUTURE_EXPIRATION);
  }

  private Transaction createValidTransaction(UUID sessionId) {
    return Transaction.fromNotification(
        sessionId,
        12345L,
        "REF-001",
        PaymentStatus.APPROVED,
        "00",
        "Approved",
        OffsetDateTime.now(),
        "visa",
        "Visa",
        "Bank",
        "PS_VS",
        "AUTH123",
        "REC456",
        false,
        new Amount(
            new Money("USD", new BigDecimal("100.00")),
            new Money("USD", new BigDecimal("100.00")),
            BigDecimal.ONE));
  }
}
