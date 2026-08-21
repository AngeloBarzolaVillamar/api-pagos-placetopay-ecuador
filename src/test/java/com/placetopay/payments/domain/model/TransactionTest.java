package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Transaction} entity. */
@DisplayName("Transaction entity")
class TransactionTest {

  @Test
  @DisplayName("fromNotification creates a transaction with generated UUID")
  void fromNotificationCreatesTransaction() {
    UUID sessionId = UUID.randomUUID();
    OffsetDateTime statusDate = OffsetDateTime.now();
    Amount amount =
        new Amount(
            new Money("USD", new BigDecimal("100.00")),
            new Money("USD", new BigDecimal("100.00")),
            BigDecimal.ONE);

    Transaction tx =
        Transaction.fromNotification(
            sessionId,
            12345L,
            "REF-001",
            PaymentStatus.APPROVED,
            "00",
            "Approved",
            statusDate,
            "visa",
            "Visa",
            "JPMORGAN",
            "PS_VS",
            "AUTH123",
            "REC456",
            false,
            amount);

    assertThat(tx.id()).isNotNull();
    assertThat(tx.paymentSessionId()).isEqualTo(sessionId);
    assertThat(tx.internalReference()).isEqualTo(12345L);
    assertThat(tx.reference()).isEqualTo("REF-001");
    assertThat(tx.status()).isEqualTo(PaymentStatus.APPROVED);
    assertThat(tx.paymentMethod()).isEqualTo("visa");
    assertThat(tx.franchise()).isEqualTo("PS_VS");
    assertThat(tx.authorizationCode()).isEqualTo("AUTH123");
    assertThat(tx.receipt()).isEqualTo("REC456");
    assertThat(tx.refunded()).isFalse();
    assertThat(tx.amount()).isEqualTo(amount);
    assertThat(tx.createdAt()).isNotNull();
  }

  @Test
  @DisplayName("rejects null id")
  void rejectsNullId() {
    assertThatThrownBy(
            () ->
                new Transaction(
                    null,
                    UUID.randomUUID(),
                    1L,
                    "REF",
                    PaymentStatus.PENDING,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    null,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("id");
  }

  @Test
  @DisplayName("rejects null paymentSessionId")
  void rejectsNullSessionId() {
    assertThatThrownBy(
            () ->
                new Transaction(
                    UUID.randomUUID(),
                    null,
                    1L,
                    "REF",
                    PaymentStatus.PENDING,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    null,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("paymentSessionId");
  }

  @Test
  @DisplayName("rejects null status")
  void rejectsNullStatus() {
    assertThatThrownBy(
            () ->
                new Transaction(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    1L,
                    "REF",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    null,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("status");
  }

  @Test
  @DisplayName("rejects null amount")
  void rejectsNullAmount() {
    assertThatThrownBy(
            () ->
                new Transaction(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    1L,
                    "REF",
                    PaymentStatus.PENDING,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    null,
                    null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("amount");
  }
}
