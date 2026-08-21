package com.placetopay.payments.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link ApiAuditLogEntity}. */
public interface ApiAuditLogRepository extends JpaRepository<ApiAuditLogEntity, UUID> {}
