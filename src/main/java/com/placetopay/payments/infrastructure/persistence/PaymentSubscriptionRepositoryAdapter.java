package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.Subscription;
import com.placetopay.payments.domain.repository.SubscriptionPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link SubscriptionPort} using JPA repository.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class PaymentSubscriptionRepositoryAdapter implements SubscriptionPort {

  private final PaymentSubscriptionRepository repository;

  public PaymentSubscriptionRepositoryAdapter(PaymentSubscriptionRepository repository) {
    this.repository = repository;
  }

  @Override
  public Subscription save(Subscription subscription) {
    PaymentSubscriptionEntity entity = toEntity(subscription);
    PaymentSubscriptionEntity saved = repository.save(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<Subscription> findById(UUID id) {
    return repository.findById(id).map(this::toDomain);
  }

  @Override
  public List<Subscription> findByPaymentSessionId(UUID paymentSessionId) {
    return repository.findByPaymentSessionId(paymentSessionId).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public Optional<Subscription> findByToken(String token) {
    return repository.findByToken(token).map(this::toDomain);
  }

  private PaymentSubscriptionEntity toEntity(Subscription subscription) {
    return PaymentSubscriptionEntity.builder()
        .id(subscription.id())
        .paymentSessionId(subscription.paymentSessionId())
        .status(subscription.status())
        .statusReason(subscription.statusReason())
        .statusMessage(subscription.statusMessage())
        .statusDate(subscription.statusDate())
        .type(subscription.type())
        .token(subscription.token())
        .subtoken(subscription.subtoken())
        .franchise(subscription.franchise())
        .franchiseName(subscription.franchiseName())
        .issuerName(subscription.issuerName())
        .lastDigits(subscription.lastDigits())
        .validUntil(subscription.validUntil())
        .installments(subscription.installments())
        .instrumentData(subscription.instrumentData())
        .createdAt(subscription.createdAt())
        .build();
  }

  private Subscription toDomain(PaymentSubscriptionEntity entity) {
    return new Subscription(
        entity.getId(),
        entity.getPaymentSessionId(),
        entity.getStatus(),
        entity.getStatusReason(),
        entity.getStatusMessage(),
        entity.getStatusDate(),
        entity.getType(),
        entity.getToken(),
        entity.getSubtoken(),
        entity.getFranchise(),
        entity.getFranchiseName(),
        entity.getIssuerName(),
        entity.getLastDigits(),
        entity.getValidUntil(),
        entity.getInstallments(),
        entity.getInstrumentData(),
        entity.getCreatedAt());
  }
}
