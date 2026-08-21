package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.Transaction;
import com.placetopay.payments.domain.repository.TransactionPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link TransactionPort} using JPA repository and MapStruct mapper.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class TransactionRepositoryAdapter implements TransactionPort {

  private final PaymentTransactionRepository repository;
  private final TransactionMapper mapper;

  public TransactionRepositoryAdapter(
      PaymentTransactionRepository repository, TransactionMapper mapper) {
    this.repository = repository;
    this.mapper = mapper;
  }

  @Override
  public Optional<Transaction> findByInternalReference(Long internalReference) {
    return repository.findByInternalReference(internalReference).map(mapper::toDomain);
  }
}
