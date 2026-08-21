package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Amount} value object. */
@DisplayName("Amount value object")
class AmountTest {

  @Test
  @DisplayName("creates valid amount with from, to, and factor")
  void createsValidAmount() {
    Money from = new Money("COP", new BigDecimal("10000"));
    Money to = new Money("USD", new BigDecimal("2.50"));
    Amount amount = new Amount(from, to, new BigDecimal("0.00025"));

    assertThat(amount.from()).isEqualTo(from);
    assertThat(amount.to()).isEqualTo(to);
    assertThat(amount.factor()).isEqualByComparingTo("0.00025");
  }

  @Test
  @DisplayName("rejects null from")
  void rejectsNullFrom() {
    assertThatThrownBy(() -> new Amount(null, new Money("USD", BigDecimal.ONE), BigDecimal.ONE))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("from");
  }

  @Test
  @DisplayName("rejects null to")
  void rejectsNullTo() {
    assertThatThrownBy(() -> new Amount(new Money("USD", BigDecimal.ONE), null, BigDecimal.ONE))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("to");
  }
}
