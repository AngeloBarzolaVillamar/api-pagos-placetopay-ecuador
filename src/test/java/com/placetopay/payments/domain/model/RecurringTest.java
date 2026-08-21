package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Recurring} record validation. */
@DisplayName("Recurring record")
class RecurringTest {

  @Test
  @DisplayName("creates valid recurring with all fields")
  void createsValidRecurring() {
    Recurring recurring = new Recurring("M", 1, 12, LocalDate.of(2027, 12, 31));

    assertThat(recurring.periodicity()).isEqualTo("M");
    assertThat(recurring.interval()).isEqualTo(1);
    assertThat(recurring.maxPeriods()).isEqualTo(12);
    assertThat(recurring.dueDate()).isEqualTo(LocalDate.of(2027, 12, 31));
  }

  @Test
  @DisplayName("creates valid recurring with optional fields as null")
  void createsRecurringWithNullOptionals() {
    Recurring recurring = new Recurring("D", 7, null, null);

    assertThat(recurring.periodicity()).isEqualTo("D");
    assertThat(recurring.interval()).isEqualTo(7);
    assertThat(recurring.maxPeriods()).isNull();
    assertThat(recurring.dueDate()).isNull();
  }

  @Test
  @DisplayName("rejects null periodicity")
  void rejectsNullPeriodicity() {
    assertThatThrownBy(() -> new Recurring(null, 1, null, null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("periodicity");
  }

  @Test
  @DisplayName("rejects blank periodicity")
  void rejectsBlankPeriodicity() {
    assertThatThrownBy(() -> new Recurring("  ", 1, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("periodicity");
  }

  @Test
  @DisplayName("rejects null interval")
  void rejectsNullInterval() {
    assertThatThrownBy(() -> new Recurring("M", null, null, null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("interval");
  }

  @Test
  @DisplayName("rejects zero interval")
  void rejectsZeroInterval() {
    assertThatThrownBy(() -> new Recurring("M", 0, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interval");
  }

  @Test
  @DisplayName("rejects negative interval")
  void rejectsNegativeInterval() {
    assertThatThrownBy(() -> new Recurring("M", -1, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interval");
  }
}
