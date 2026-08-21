package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.repository.WebhookLogPort;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link WebhookLogPort} using JPA repository.
 *
 * <p>Bridges the domain port with the infrastructure JPA entity for webhook log persistence.
 */
@Component
public class WebhookLogRepositoryAdapter implements WebhookLogPort {

  private final WebhookLogRepository repository;

  public WebhookLogRepositoryAdapter(WebhookLogRepository repository) {
    this.repository = repository;
  }

  @Override
  public void save(WebhookLogEntry entry) {
    WebhookLogEntity entity =
        WebhookLogEntity.builder()
            .id(entry.id())
            .requestId(entry.requestId())
            .reference(entry.reference())
            .status(entry.status())
            .statusReason(entry.statusReason())
            .statusMessage(entry.statusMessage())
            .statusDate(entry.statusDate())
            .signature(entry.signature())
            .signatureValid(entry.signatureValid())
            .signatureAlgorithm(entry.signatureAlgorithm())
            .processed(entry.processed())
            .processedAt(entry.processedAt())
            .payload(entry.payload())
            .receivedAt(entry.receivedAt())
            .build();
    repository.save(entity);
  }
}
