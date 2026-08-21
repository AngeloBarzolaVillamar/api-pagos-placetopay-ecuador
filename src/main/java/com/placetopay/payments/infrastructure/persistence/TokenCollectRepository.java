package com.placetopay.payments.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link TokenCollectEntity}. */
public interface TokenCollectRepository
    extends JpaRepository<TokenCollectEntity, UUID> {

  List<TokenCollectEntity> findByPaymentSubscriptionId(UUID paymentSubscriptionId);

  List<TokenCollectEntity> findByReference(String reference);
}
