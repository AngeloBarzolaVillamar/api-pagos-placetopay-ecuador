package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.TokenCollect;
import com.placetopay.payments.domain.repository.TokenCollectPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link TokenCollectPort} using JPA repository.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class TokenCollectRepositoryAdapter implements TokenCollectPort {

  private final TokenCollectRepository repository;

  public TokenCollectRepositoryAdapter(TokenCollectRepository repository) {
    this.repository = repository;
  }

  @Override
  public TokenCollect save(TokenCollect tokenCollect) {
    TokenCollectEntity entity = toEntity(tokenCollect);
    TokenCollectEntity saved = repository.save(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<TokenCollect> findById(UUID id) {
    return repository.findById(id).map(this::toDomain);
  }

  @Override
  public List<TokenCollect> findByPaymentSubscriptionId(UUID paymentSubscriptionId) {
    return repository.findByPaymentSubscriptionId(paymentSubscriptionId).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public List<TokenCollect> findByReference(String reference) {
    return repository.findByReference(reference).stream()
        .map(this::toDomain)
        .toList();
  }

  private TokenCollectEntity toEntity(TokenCollect tokenCollect) {
    return TokenCollectEntity.builder()
        .id(tokenCollect.id())
        .paymentSubscriptionId(tokenCollect.paymentSubscriptionId())
        .reference(tokenCollect.reference())
        .description(tokenCollect.description())
        .currency(tokenCollect.currency())
        .amountTotal(tokenCollect.amountTotal())
        .status(tokenCollect.status())
        .statusReason(tokenCollect.statusReason())
        .statusMessage(tokenCollect.statusMessage())
        .statusDate(tokenCollect.statusDate())
        .internalReference(tokenCollect.internalReference())
        .authorization(tokenCollect.authorization())
        .receipt(tokenCollect.receipt())
        .franchise(tokenCollect.franchise())
        .paymentMethod(tokenCollect.paymentMethod())
        .payerData(tokenCollect.payerData())
        .rawRequest(tokenCollect.rawRequest())
        .rawResponse(tokenCollect.rawResponse())
        .createdAt(tokenCollect.createdAt())
        .build();
  }

  private TokenCollect toDomain(TokenCollectEntity entity) {
    return new TokenCollect(
        entity.getId(),
        entity.getPaymentSubscriptionId(),
        entity.getReference(),
        entity.getDescription(),
        entity.getCurrency(),
        entity.getAmountTotal(),
        entity.getStatus(),
        entity.getStatusReason(),
        entity.getStatusMessage(),
        entity.getStatusDate(),
        entity.getInternalReference(),
        entity.getAuthorization(),
        entity.getReceipt(),
        entity.getFranchise(),
        entity.getPaymentMethod(),
        entity.getPayerData(),
        entity.getRawRequest(),
        entity.getRawResponse(),
        entity.getCreatedAt());
  }
}
