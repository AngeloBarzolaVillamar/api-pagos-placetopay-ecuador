package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Dispersion} record validation. */
@DisplayName("Dispersion record")
class DispersionTest {

  private static final Money VALID_AMOUNT = new Money("USD", new BigDecimal("100.00"));

  @Test
  @DisplayName("creates valid dispersion with all fields")
  void createsValidDispersion() {
    Dispersion dispersion = new Dispersion("1299", "MERCHANT", VALID_AMOUNT);

    assertThat(dispersion.agreement()).isEqualTo("1299");
    assertThat(dispersion.agreementType()).isEqualTo("MERCHANT");
    assertThat(dispersion.amount()).isEqualTo(VALID_AMOUNT);
  }

  @Test
  @DisplayName("rejects null agreement")
  void rejectsNullAgreement() {
    assertThatThrownBy(() -> new Dispersion(null, "MERCHANT", VALID_AMOUNT))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("agreement");
  }

  @Test
  @DisplayName("rejects blank agreement")
  void rejectsBlankAgreement() {
    assertThatThrownBy(() -> new Dispersion("  ", "MERCHANT", VALID_AMOUNT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("agreement");
  }

  @Test
  @DisplayName("rejects null agreementType")
  void rejectsNullAgreementType() {
    assertThatThrownBy(() -> new Dispersion("1299", null, VALID_AMOUNT))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("agreementType");
  }

  @Test
  @DisplayName("rejects blank agreementType")
  void rejectsBlankAgreementType() {
    assertThatThrownBy(() -> new Dispersion("1299", "  ", VALID_AMOUNT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("agreementType");
  }

  @Test
  @DisplayName("rejects null amount")
  void rejectsNullAmount() {
    assertThatThrownBy(() -> new Dispersion("1299", "MERCHANT", null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("amount");
  }
}
