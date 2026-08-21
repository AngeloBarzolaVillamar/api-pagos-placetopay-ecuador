package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.Amount;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.model.Transaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

/**
 * MapStruct mapper for {@link Transaction} <-> {@link PaymentTransactionEntity}.
 *
 * <p>Handles the decomposition of {@code Amount} (from/to Money + factor) into 5 flat columns.
 */
@Mapper(componentModel = "spring")
public interface TransactionMapper {

  @Mapping(target = "status", source = "status", qualifiedByName = "paymentStatusToString")
  @Mapping(target = "amountFromCurrency", source = "amount.from.currency")
  @Mapping(target = "amountFromTotal", source = "amount.from.total")
  @Mapping(target = "amountToCurrency", source = "amount.to.currency")
  @Mapping(target = "amountToTotal", source = "amount.to.total")
  @Mapping(target = "amountFactor", source = "amount.factor")
  @Mapping(target = "rawResponse", constant = "{}")
  @Mapping(target = "paymentSessionId", source = "paymentSessionId")
  PaymentTransactionEntity toEntity(Transaction transaction);

  @Mapping(target = "status", source = "status", qualifiedByName = "stringToPaymentStatus")
  @Mapping(target = "amount", source = ".", qualifiedByName = "flatToAmount")
  @Mapping(target = "paymentSessionId", source = "paymentSessionId")
  Transaction toDomain(PaymentTransactionEntity entity);

  @Named("paymentStatusToString")
  default String paymentStatusToString(PaymentStatus status) {
    return status != null ? status.name() : null;
  }

  @Named("stringToPaymentStatus")
  default PaymentStatus stringToPaymentStatus(String value) {
    return value != null ? PaymentStatus.valueOf(value) : null;
  }

  @Named("flatToAmount")
  default Amount flatToAmount(PaymentTransactionEntity entity) {
    if (entity.getAmountFromCurrency() == null && entity.getAmountToCurrency() == null) {
      throw new IllegalStateException(
          "Transaction " + entity.getId() + " has no amount data in database");
    }
    Money from =
        entity.getAmountFromCurrency() != null
            ? new Money(entity.getAmountFromCurrency(), entity.getAmountFromTotal())
            : null;
    Money to =
        entity.getAmountToCurrency() != null
            ? new Money(entity.getAmountToCurrency(), entity.getAmountToTotal())
            : null;
    if (from == null || to == null) {
      throw new IllegalStateException(
          "Transaction " + entity.getId() + " has partial amount data in database");
    }
    return new Amount(from, to, entity.getAmountFactor());
  }
}
