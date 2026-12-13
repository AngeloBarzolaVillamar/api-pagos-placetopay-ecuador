package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.model.Dispersion;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.model.Person;
import com.placetopay.payments.domain.model.Recurring;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.domain.model.SubscriptionDetails;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * MapStruct mapper for {@link PaymentSession} <-> {@link PaymentSessionEntity}.
 *
 * <p>Handles the decomposition of {@code Money} into {@code currency} + {@code amountTotal}
 * columns, and serialization of {@code Person} to/from JSONB.
 */
@Mapper(componentModel = "spring")
public abstract class PaymentSessionMapper {

  @Autowired protected JsonMapper jsonMapper;

  @Mapping(target = "currency", source = "amount.currency")
  @Mapping(target = "amountTotal", source = "amount.total")
  @Mapping(target = "sessionType", source = "sessionType", qualifiedByName = "sessionTypeToString")
  @Mapping(target = "status", source = "status", qualifiedByName = "paymentStatusToString")
  @Mapping(target = "buyerData", source = "buyer", qualifiedByName = "personToJson")
  @Mapping(target = "payerData", source = "payer", qualifiedByName = "personToJson")
  @Mapping(target = "recurringData", source = "recurring", qualifiedByName = "recurringToJson")
  @Mapping(target = "dispersionData", source = "dispersion", qualifiedByName = "dispersionToJson")
  @Mapping(
      target = "subscriptionData",
      source = "subscription",
      qualifiedByName = "subscriptionToJson")
  @Mapping(target = "rawRequest", constant = "{}")
  @Mapping(target = "rawResponse", ignore = true)
  public abstract PaymentSessionEntity toEntity(PaymentSession session);

  @Mapping(target = "amount.currency", source = "currency")
  @Mapping(target = "amount.total", source = "amountTotal")
  @Mapping(target = "sessionType", source = "sessionType", qualifiedByName = "stringToSessionType")
  @Mapping(target = "status", source = "status", qualifiedByName = "stringToPaymentStatus")
  @Mapping(target = "buyer", source = "buyerData", qualifiedByName = "jsonToPerson")
  @Mapping(target = "payer", source = "payerData", qualifiedByName = "jsonToPerson")
  @Mapping(target = "recurring", source = "recurringData", qualifiedByName = "jsonToRecurring")
  @Mapping(target = "dispersion", source = "dispersionData", qualifiedByName = "jsonToDispersion")
  @Mapping(
      target = "subscription",
      source = "subscriptionData",
      qualifiedByName = "jsonToSubscription")
  @Mapping(target = "transactions", ignore = true)
  public abstract PaymentSession toDomain(PaymentSessionEntity entity);

  @Named("sessionTypeToString")
  protected String sessionTypeToString(SessionType type) {
    return type != null ? type.name() : null;
  }

  @Named("stringToSessionType")
  protected SessionType stringToSessionType(String value) {
    return value != null ? SessionType.valueOf(value) : null;
  }

  @Named("paymentStatusToString")
  protected String paymentStatusToString(PaymentStatus status) {
    return status != null ? status.name() : null;
  }

  @Named("stringToPaymentStatus")
  protected PaymentStatus stringToPaymentStatus(String value) {
    return value != null ? PaymentStatus.valueOf(value) : null;
  }

  @Named("personToJson")
  protected String personToJson(Person person) {
    if (person == null) return null;
    try {
      return jsonMapper.writeValueAsString(person);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to serialize Person to JSON", e);
    }
  }

  @Named("jsonToPerson")
  protected Person jsonToPerson(String json) {
    if (json == null || json.isBlank()) return null;
    try {
      return jsonMapper.readValue(json, Person.class);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to deserialize Person from JSON", e);
    }
  }

  @Named("recurringToJson")
  protected String recurringToJson(Recurring recurring) {
    if (recurring == null) return null;
    try {
      return jsonMapper.writeValueAsString(recurring);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to serialize Recurring to JSON", e);
    }
  }

  @Named("jsonToRecurring")
  protected Recurring jsonToRecurring(String json) {
    if (json == null || json.isBlank()) return null;
    try {
      return jsonMapper.readValue(json, Recurring.class);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to deserialize Recurring from JSON", e);
    }
  }

  @Named("dispersionToJson")
  protected String dispersionToJson(List<Dispersion> dispersion) {
    if (dispersion == null || dispersion.isEmpty()) return null;
    try {
      return jsonMapper.writeValueAsString(dispersion);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to serialize Dispersion to JSON", e);
    }
  }

  @Named("jsonToDispersion")
  protected List<Dispersion> jsonToDispersion(String json) {
    if (json == null || json.isBlank()) return List.of();
    try {
      return jsonMapper.readValue(json, new TypeReference<List<Dispersion>>() {});
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to deserialize Dispersion from JSON", e);
    }
  }

  @Named("subscriptionToJson")
  protected String subscriptionToJson(SubscriptionDetails subscription) {
    if (subscription == null) return null;
    try {
      return jsonMapper.writeValueAsString(subscription);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to serialize SubscriptionDetails to JSON", e);
    }
  }

  @Named("jsonToSubscription")
  protected SubscriptionDetails jsonToSubscription(String json) {
    if (json == null || json.isBlank()) return null;
    try {
      return jsonMapper.readValue(json, SubscriptionDetails.class);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to deserialize SubscriptionDetails from JSON", e);
    }
  }
}
