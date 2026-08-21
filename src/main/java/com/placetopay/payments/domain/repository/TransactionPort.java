package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.Transaction;
import java.util.Optional;

/**
 * Domain port for payment transaction persistence operations.
 *
 * <p>Provides read access to payment transactions by PlacetoPay internal reference,
 * which is required for transaction actions (reverse, checkout, reauthorization, confirm, cancel).
 */
public interface TransactionPort {

  /**
   * Finds a payment transaction by its PlacetoPay internal reference.
   *
   * @param internalReference the PlacetoPay internal transaction reference
   * @return the transaction if found, or empty if no transaction exists with that reference
   */
  Optional<Transaction> findByInternalReference(Long internalReference);
}
