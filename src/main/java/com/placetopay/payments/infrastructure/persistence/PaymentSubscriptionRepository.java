package com.placetopay.payments.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link PaymentSubscriptionEntity}. */
public interface PaymentSubscriptionRepository
    extends JpaRepository<PaymentSubscriptionEntity, UUID> {

  List<PaymentSubscriptionEntity> findByPaymentSessionId(UUID paymentSessionId);

  Optional<PaymentSubscriptionEntity> findByToken(String token);
}
