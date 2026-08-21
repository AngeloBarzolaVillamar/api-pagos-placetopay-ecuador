package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Money} value object. */
@DisplayName("Money value object")
class MoneyTest {

  @Test
  @DisplayName("creates valid money with currency and total")
  void createsValidMoney() {
    Money money = new Money("USD", new BigDecimal("100.50"));
    assertThat(money.currency()).isEqualTo("USD");
    assertThat(money.total()).isEqualByComparingTo("100.50");
  }

  @Test
  @DisplayName("allows zero total")
  void allowsZeroTotal() {
    Money money = new Money("EUR", BigDecimal.ZERO);
    assertThat(money.total()).isEqualByComparingTo(BigDecimal.ZERO);
  }

  @Test
  @DisplayName("rejects null currency")
  void rejectsNullCurrency() {
    assertThatThrownBy(() -> new Money(null, BigDecimal.ONE))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("currency");
  }

  @Test
  @DisplayName("rejects blank currency")
  void rejectsBlankCurrency() {
    assertThatThrownBy(() -> new Money("  ", BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("blank");
  }

  @Test
  @DisplayName("rejects currency with wrong length")
  void rejectsWrongLengthCurrency() {
    assertThatThrownBy(() -> new Money("US", BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("3-letter");
    assertThatThrownBy(() -> new Money("USDD", BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("3-letter");
  }

  @Test
  @DisplayName("rejects null total")
  void rejectsNullTotal() {
    assertThatThrownBy(() -> new Money("USD", null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("total");
  }

  @Test
  @DisplayName("rejects negative total")
  void rejectsNegativeTotal() {
    assertThatThrownBy(() -> new Money("USD", new BigDecimal("-1.00")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("negative");
  }
}
