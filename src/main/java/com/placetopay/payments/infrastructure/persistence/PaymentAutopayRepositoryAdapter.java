package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.Autopay;
import com.placetopay.payments.domain.repository.AutopayPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link AutopayPort} using JPA repository.
 *
 * <p>Bridges the domain layer (port) with the infrastructure layer (JPA entity + repository).
 */
@Component
public class PaymentAutopayRepositoryAdapter implements AutopayPort {

  private final PaymentAutopayRepository repository;

  public PaymentAutopayRepositoryAdapter(PaymentAutopayRepository repository) {
    this.repository = repository;
  }

  @Override
  public Autopay save(Autopay autopay) {
    PaymentAutopayEntity entity = toEntity(autopay);
    PaymentAutopayEntity saved = repository.save(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<Autopay> findById(UUID id) {
    return repository.findById(id).map(this::toDomain);
  }

  @Override
  public List<Autopay> findByPaymentSessionId(UUID paymentSessionId) {
    return repository.findByPaymentSessionId(paymentSessionId).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public Optional<Autopay> findByAutopayId(String autopayId) {
    return repository.findByAutopayId(autopayId).map(this::toDomain);
  }

  @Override
  public List<Autopay> findByReference(String reference) {
    return repository.findByReference(reference).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  public Optional<Autopay> findFirstByReference(String reference) {
    return repository.findFirstByReference(reference).map(this::toDomain);
  }

  @Override
  public Page<Autopay> findAll(AutopayQueryFilter filter, Pageable pageable) {
    Specification<PaymentAutopayEntity> spec = AutopaySpecifications.fromFilter(filter);
    if (spec == null) {
      return repository.findAll(pageable).map(this::toDomain);
    }
    return repository.findAll(spec, pageable).map(this::toDomain);
  }

  private PaymentAutopayEntity toEntity(Autopay autopay) {
    return PaymentAutopayEntity.builder()
        .id(autopay.id())
        .paymentSessionId(autopay.paymentSessionId())
        .autopayId(autopay.autopayId())
        .siteId(autopay.siteId())
        .status(autopay.status())
        .statusReason(autopay.statusReason())
        .statusMessage(autopay.statusMessage())
        .statusDate(autopay.statusDate())
        .reference(autopay.reference())
        .description(autopay.description())
        .action(autopay.action())
        .dueDay(autopay.dueDay())
        .recurringType(autopay.recurringType())
        .periodicity(autopay.periodicity())
        .interval(autopay.interval())
        .maxPeriods(autopay.maxPeriods())
        .startDate(autopay.startDate())
        .nextPayment(autopay.nextPayment())
        .dueDate(autopay.dueDate())
        .notificationUrl(autopay.notificationUrl())
        .currency(autopay.currency())
        .amountTotal(autopay.amountTotal())
        .payerData(autopay.payerData())
        .instrumentData(autopay.instrumentData())
        .additionalData(autopay.additionalData())
        .acceptedAt(autopay.acceptedAt())
        .rawResponse(autopay.rawResponse())
        .createdAt(autopay.createdAt())
        .build();
  }

  private Autopay toDomain(PaymentAutopayEntity entity) {
    return new Autopay(
        entity.getId(),
        entity.getPaymentSessionId(),
        entity.getAutopayId(),
        entity.getSiteId(),
        entity.getStatus(),
        entity.getStatusReason(),
        entity.getStatusMessage(),
        entity.getStatusDate(),
        entity.getReference(),
        entity.getDescription(),
        entity.getAction(),
        entity.getDueDay(),
        entity.getRecurringType(),
        entity.getPeriodicity(),
        entity.getInterval(),
        entity.getMaxPeriods(),
        entity.getStartDate(),
        entity.getNextPayment(),
        entity.getDueDate(),
        entity.getNotificationUrl(),
        entity.getCurrency(),
        entity.getAmountTotal(),
        entity.getPayerData(),
        entity.getInstrumentData(),
        entity.getAdditionalData(),
        entity.getAcceptedAt(),
        entity.getRawResponse(),
        entity.getCreatedAt());
  }
}
