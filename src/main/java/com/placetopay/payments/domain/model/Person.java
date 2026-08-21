package com.placetopay.payments.domain.model;

/**
 * Value object representing a person involved in a transaction (buyer, payer, or shipping contact).
 *
 * <p>Maps to the PlacetoPay {@code buyer}, {@code payer}, and {@code shipping} structures.
 * All fields are optional except {@code name} and {@code surname} when the person is provided.
 *
 * @param document     identity document number
 * @param documentType document type code (e.g. "CC", "CE", "NIT", "PASSPORT")
 * @param name         given name
 * @param surname      family name
 * @param company      company name (optional)
 * @param email        email address
 * @param mobile       mobile phone number
 * @param address      postal address (optional)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record Person(
    String document,
    String documentType,
    String name,
    String surname,
    String company,
    String email,
    String mobile,
    Address address) {

  /**
   * Compact constructor with validation.
   *
   * @throws IllegalArgumentException if name is blank or surname is blank
   */
  public Person {
    if (name != null && name.isBlank()) {
      throw new IllegalArgumentException("name must not be blank");
    }
    if (surname != null && surname.isBlank()) {
      throw new IllegalArgumentException("surname must not be blank");
    }
  }
}
