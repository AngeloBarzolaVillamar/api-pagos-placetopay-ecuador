package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link PaymentStatus} enum. */
@DisplayName("PaymentStatus enum")
class PaymentStatusTest {

  @Test
  @DisplayName("contains all expected status values")
  void containsAllStatuses() {
    assertThat(PaymentStatus.values())
        .containsExactlyInAnyOrder(
            PaymentStatus.PENDING,
            PaymentStatus.APPROVED,
            PaymentStatus.REJECTED,
            PaymentStatus.FAILED,
            PaymentStatus.REFUNDED);
  }

  @Test
  @DisplayName("can be parsed from string")
  void canBeParsedFromString() {
    assertThat(PaymentStatus.valueOf("PENDING")).isEqualTo(PaymentStatus.PENDING);
    assertThat(PaymentStatus.valueOf("APPROVED")).isEqualTo(PaymentStatus.APPROVED);
  }

  @Test
  @DisplayName("fromApiValue parses valid status strings case-insensitively")
  void fromApiValueParsesValidStatuses() {
    assertThat(PaymentStatus.fromApiValue("PENDING")).isEqualTo(PaymentStatus.PENDING);
    assertThat(PaymentStatus.fromApiValue("APPROVED")).isEqualTo(PaymentStatus.APPROVED);
    assertThat(PaymentStatus.fromApiValue("rejected")).isEqualTo(PaymentStatus.REJECTED);
    assertThat(PaymentStatus.fromApiValue("FAILED")).isEqualTo(PaymentStatus.FAILED);
    assertThat(PaymentStatus.fromApiValue("refunded")).isEqualTo(PaymentStatus.REFUNDED);
  }

  @Test
  @DisplayName("fromApiValue returns null for null or blank input")
  void fromApiValueReturnsNullForNullOrBlank() {
    assertThat(PaymentStatus.fromApiValue(null)).isNull();
    assertThat(PaymentStatus.fromApiValue("")).isNull();
    assertThat(PaymentStatus.fromApiValue("   ")).isNull();
  }

  @Test
  @DisplayName("fromApiValue returns null for unrecognized status strings")
  void fromApiValueReturnsNullForUnrecognized() {
    assertThat(PaymentStatus.fromApiValue("OK")).isNull();
    assertThat(PaymentStatus.fromApiValue("CANCELLED")).isNull();
    assertThat(PaymentStatus.fromApiValue("UNKNOWN_STATUS")).isNull();
  }
}
