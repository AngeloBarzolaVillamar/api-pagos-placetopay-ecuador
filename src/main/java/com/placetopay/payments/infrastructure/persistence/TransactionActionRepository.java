package com.placetopay.payments.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link TransactionActionEntity}. */
public interface TransactionActionRepository
    extends JpaRepository<TransactionActionEntity, UUID> {

  List<TransactionActionEntity> findByPaymentTransactionIdOrderByCreatedAtAsc(
      UUID paymentTransactionId);

  List<TransactionActionEntity> findByInternalReference(Long internalReference);
}
