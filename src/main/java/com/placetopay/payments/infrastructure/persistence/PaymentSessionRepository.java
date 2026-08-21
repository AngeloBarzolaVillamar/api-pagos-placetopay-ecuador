package com.placetopay.payments.infrastructure.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link PaymentSessionEntity}. */
public interface PaymentSessionRepository extends JpaRepository<PaymentSessionEntity, UUID> {

  Optional<PaymentSessionEntity> findByMerchantReference(String merchantReference);

  Optional<PaymentSessionEntity> findByRequestId(Long requestId);

  List<PaymentSessionEntity> findByStatusAndExpirationAtBefore(
      String status, OffsetDateTime expirationAt);
}
