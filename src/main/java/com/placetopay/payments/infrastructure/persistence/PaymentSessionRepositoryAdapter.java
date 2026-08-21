package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link PaymentSessionPort} using JPA repository and MapStruct mapper.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class PaymentSessionRepositoryAdapter implements PaymentSessionPort {

  private final PaymentSessionRepository repository;
  private final PaymentSessionMapper mapper;

  public PaymentSessionRepositoryAdapter(
      PaymentSessionRepository repository, PaymentSessionMapper mapper) {
    this.repository = repository;
    this.mapper = mapper;
  }

  @Override
  public PaymentSession save(PaymentSession session) {
    PaymentSessionEntity entity = mapper.toEntity(session);
    PaymentSessionEntity saved = repository.save(entity);
    return mapper.toDomain(saved);
  }

  @Override
  public void updateRawData(UUID id, String rawRequest, String rawResponse) {
    repository
        .findById(id)
        .ifPresent(
            entity -> {
              entity.setRawRequest(rawRequest != null ? rawRequest : "{}");
              entity.setRawResponse(rawResponse);
              repository.save(entity);
            });
  }

  @Override
  public Optional<PaymentSession> findByMerchantReference(String merchantReference) {
    return repository.findByMerchantReference(merchantReference).map(mapper::toDomain);
  }

  @Override
  public Optional<PaymentSession> findByRequestId(Long requestId) {
    return repository.findByRequestId(requestId).map(mapper::toDomain);
  }

  @Override
  public List<PaymentSession> findExpiredPendingSessions(OffsetDateTime expirationThreshold) {
    return repository
        .findByStatusAndExpirationAtBefore(PaymentStatus.PENDING.name(), expirationThreshold)
        .stream()
        .map(mapper::toDomain)
        .toList();
  }
}
