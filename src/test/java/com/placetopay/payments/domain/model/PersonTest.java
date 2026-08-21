package com.placetopay.payments.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Person} value object. */
@DisplayName("Person value object")
class PersonTest {

  @Test
  @DisplayName("creates valid person with all fields")
  void createsValidPerson() {
    Address address =
        new Address("123 Main St", "Quito", "Pichincha", "170101", "EC", "+593 999 123 456");
    Person person =
        new Person(
            "1712345678",
            "CI",
            "John",
            "Doe",
            "Acme Corp",
            "[email protected]",
            "+593999123456",
            address);
    assertThat(person.name()).isEqualTo("John");
    assertThat(person.surname()).isEqualTo("Doe");
    assertThat(person.document()).isEqualTo("1712345678");
    assertThat(person.address()).isEqualTo(address);
  }

  @Test
  @DisplayName("creates person with minimal fields (null optionals)")
  void createsMinimalPerson() {
    Person person = new Person(null, null, "Jane", "Smith", null, null, null, null);
    assertThat(person.name()).isEqualTo("Jane");
    assertThat(person.address()).isNull();
  }

  @Test
  @DisplayName("rejects blank name")
  void rejectsBlankName() {
    assertThatThrownBy(() -> new Person(null, null, "  ", "Doe", null, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("name");
  }

  @Test
  @DisplayName("rejects blank surname")
  void rejectsBlankSurname() {
    assertThatThrownBy(() -> new Person(null, null, "John", "", null, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("surname");
  }
}
