package com.placetopay.payments.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link PaymentTransactionEntity}. */
public interface PaymentTransactionRepository
    extends JpaRepository<PaymentTransactionEntity, UUID> {

  List<PaymentTransactionEntity> findByPaymentSessionId(UUID paymentSessionId);

  Optional<PaymentTransactionEntity> findByInternalReference(Long internalReference);
}
