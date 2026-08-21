package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.TransactionAction;
import com.placetopay.payments.domain.repository.TransactionActionPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link TransactionActionPort} using JPA repository.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class TransactionActionRepositoryAdapter implements TransactionActionPort {

  private final TransactionActionRepository repository;

  public TransactionActionRepositoryAdapter(TransactionActionRepository repository) {
    this.repository = repository;
  }

  @Override
  public TransactionAction save(TransactionAction action) {
    TransactionActionEntity entity = toEntity(action);
    TransactionActionEntity saved = repository.save(entity);
    return toDomain(saved);
  }

  @Override
  public List<TransactionAction> findByPaymentTransactionId(UUID paymentTransactionId) {
    return repository.findByPaymentTransactionIdOrderByCreatedAtAsc(paymentTransactionId).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public List<TransactionAction> findByInternalReference(Long internalReference) {
    return repository.findByInternalReference(internalReference).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public Optional<TransactionAction> findById(UUID id) {
    return repository.findById(id).map(this::toDomain);
  }

  private TransactionActionEntity toEntity(TransactionAction action) {
    return TransactionActionEntity.builder()
        .id(action.id())
        .paymentTransactionId(action.paymentTransactionId())
        .internalReference(action.internalReference())
        .action(action.action())
        .amountCurrency(action.amountCurrency())
        .amountTotal(action.amountTotal())
        .status(action.status())
        .statusReason(action.statusReason())
        .statusMessage(action.statusMessage())
        .statusDate(action.statusDate())
        .authorization(action.authorization())
        .rawRequest(action.rawRequest())
        .rawResponse(action.rawResponse())
        .createdAt(action.createdAt())
        .build();
  }

  private TransactionAction toDomain(TransactionActionEntity entity) {
    return new TransactionAction(
        entity.getId(),
        entity.getPaymentTransactionId(),
        entity.getInternalReference(),
        entity.getAction(),
        entity.getAmountCurrency(),
        entity.getAmountTotal(),
        entity.getStatus(),
        entity.getStatusReason(),
        entity.getStatusMessage(),
        entity.getStatusDate(),
        entity.getAuthorization(),
        entity.getRawRequest(),
        entity.getRawResponse(),
        entity.getCreatedAt());
  }
}
