package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link SessionType} enum. */
@DisplayName("SessionType enum")
class SessionTypeTest {

  @Test
  @DisplayName("contains PAYMENT, CHECKIN, and AUTOPAY values")
  void containsExpectedValues() {
    assertThat(SessionType.values())
        .containsExactlyInAnyOrder(SessionType.PAYMENT, SessionType.CHECKIN, SessionType.AUTOPAY);
  }

  @Test
  @DisplayName("PAYMENT apiValue is null (default)")
  void paymentApiValueIsNull() {
    assertThat(SessionType.PAYMENT.apiValue()).isNull();
  }

  @Test
  @DisplayName("CHECKIN apiValue is 'checkin'")
  void checkinApiValue() {
    assertThat(SessionType.CHECKIN.apiValue()).isEqualTo("checkin");
  }

  @Test
  @DisplayName("fromApiValue parses 'checkin' to CHECKIN")
  void fromApiValueParsesCheckin() {
    assertThat(SessionType.fromApiValue("checkin")).isEqualTo(SessionType.CHECKIN);
  }

  @Test
  @DisplayName("fromApiValue parses null/blank to PAYMENT")
  void fromApiValueParsesNullToPayment() {
    assertThat(SessionType.fromApiValue(null)).isEqualTo(SessionType.PAYMENT);
    assertThat(SessionType.fromApiValue("")).isEqualTo(SessionType.PAYMENT);
    assertThat(SessionType.fromApiValue("  ")).isEqualTo(SessionType.PAYMENT);
  }

  @Test
  @DisplayName("fromApiValue parses unknown values to PAYMENT")
  void fromApiValueParsesUnknownToPayment() {
    assertThat(SessionType.fromApiValue("unknown")).isEqualTo(SessionType.PAYMENT);
  }

  @Test
  @DisplayName("AUTOPAY apiValue is 'autopay'")
  void autopayApiValue() {
    assertThat(SessionType.AUTOPAY.apiValue()).isEqualTo("autopay");
  }

  @Test
  @DisplayName("fromApiValue parses 'autopay' to AUTOPAY")
  void fromApiValueParsesAutopay() {
    assertThat(SessionType.fromApiValue("autopay")).isEqualTo(SessionType.AUTOPAY);
  }
}
