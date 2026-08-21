package com.placetopay.payments.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Repository for {@link PaymentAutopayEntity}. */
public interface PaymentAutopayRepository
    extends JpaRepository<PaymentAutopayEntity, UUID>,
        JpaSpecificationExecutor<PaymentAutopayEntity> {

  List<PaymentAutopayEntity> findByPaymentSessionId(UUID paymentSessionId);

  Optional<PaymentAutopayEntity> findByAutopayId(String autopayId);

  List<PaymentAutopayEntity> findByReference(String reference);

  Optional<PaymentAutopayEntity> findFirstByReference(String reference);
}
