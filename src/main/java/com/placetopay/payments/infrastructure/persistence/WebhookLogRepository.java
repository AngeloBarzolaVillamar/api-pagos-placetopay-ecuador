package com.placetopay.payments.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link WebhookLogEntity}. */
public interface WebhookLogRepository extends JpaRepository<WebhookLogEntity, UUID> {}
