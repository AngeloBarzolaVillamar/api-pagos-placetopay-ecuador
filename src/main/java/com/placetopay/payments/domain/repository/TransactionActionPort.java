package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.TransactionAction;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain port for transaction action persistence.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete JPA repository in infrastructure.
 */
public interface TransactionActionPort {

  /**
   * Persists a transaction action (insert).
   *
   * @param action the transaction action to persist
   * @return the persisted transaction action
   */
  TransactionAction save(TransactionAction action);

  /**
   * Finds all actions for a given payment transaction.
   *
   * @param paymentTransactionId the parent transaction identifier
   * @return list of actions ordered by creation time
   */
  List<TransactionAction> findByPaymentTransactionId(UUID paymentTransactionId);

  /**
   * Finds all actions for a given PlacetoPay internal reference.
   *
   * @param internalReference the PlacetoPay internal transaction reference
   * @return list of actions for that reference
   */
  List<TransactionAction> findByInternalReference(Long internalReference);

  /**
   * Finds a transaction action by its identifier.
   *
   * @param id the action identifier
   * @return the action if found, empty otherwise
   */
  Optional<TransactionAction> findById(UUID id);
}
