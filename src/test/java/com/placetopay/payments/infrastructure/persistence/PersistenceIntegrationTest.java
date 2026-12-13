package com.placetopay.payments.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.placetopay.payments.domain.model.Amount;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.domain.model.Transaction;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Integration test for JPA entities and repositories using Testcontainers PostgreSQL.
 *
 * <p>Verifies CRUD operations on payment_session, payment_transaction, webhook_log, and
 * transaction_action tables with real PostgreSQL (including JSONB columns and Flyway migrations).
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Transactional
@DisplayName("Persistence — CRUD integration with Testcontainers PostgreSQL")
class PersistenceIntegrationTest {

  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private WebhookLogRepository webhookLogRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private TokenCollectRepository tokenCollectRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentSessionMapper sessionMapper;
  @Autowired private TransactionMapper transactionMapper;

  private PaymentSession createSampleSession() {
    return PaymentSession.create(
        "ORDER-" + UUID.randomUUID().toString().substring(0, 8),
        new Money("USD", new BigDecimal("100.00")),
        "Test payment",
        false,
        null,
        null,
        "https://example.com/return",
        null,
        "127.0.0.1",
        "Mozilla/5.0",
        null,
        OffsetDateTime.now().plusMinutes(15));
  }

  @Nested
  @DisplayName("payment_session table")
  class PaymentSessionCrud {

    @Test
    @DisplayName("save and findById — persisted session is retrievable")
    void saveAndFindById() {
      PaymentSession domain = createSampleSession();
      PaymentSessionEntity entity = sessionMapper.toEntity(domain);

      PaymentSessionEntity saved = sessionRepository.save(entity);

      Optional<PaymentSessionEntity> found = sessionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getMerchantReference()).isEqualTo(domain.merchantReference());
      assertThat(found.get().getCurrency()).isEqualTo("USD");
      assertThat(found.get().getAmountTotal()).isEqualByComparingTo(new BigDecimal("100.00"));
      assertThat(found.get().getStatus()).isEqualTo("PENDING");
      assertThat(found.get().getSessionType()).isEqualTo("PAYMENT");
    }

    @Test
    @DisplayName("findByMerchantReference — finds session by business reference")
    void findByMerchantReference() {
      PaymentSession domain = createSampleSession();
      PaymentSessionEntity entity = sessionMapper.toEntity(domain);
      sessionRepository.save(entity);

      Optional<PaymentSessionEntity> found =
          sessionRepository.findByMerchantReference(domain.merchantReference());

      assertThat(found).isPresent();
      assertThat(found.get().getId()).isEqualTo(domain.id());
    }

    @Test
    @DisplayName("update — status changes are persisted")
    void updateStatus() {
      PaymentSession domain = createSampleSession();
      PaymentSessionEntity entity = sessionMapper.toEntity(domain);
      PaymentSessionEntity saved = sessionRepository.save(entity);

      saved.setStatus("APPROVED");
      saved.setStatusReason("00");
      saved.setStatusMessage("Approved");
      sessionRepository.save(saved);

      Optional<PaymentSessionEntity> found = sessionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getStatus()).isEqualTo("APPROVED");
      assertThat(found.get().getStatusReason()).isEqualTo("00");
    }

    @Test
    @DisplayName("delete — removed session is no longer found")
    void deleteSession() {
      PaymentSession domain = createSampleSession();
      PaymentSessionEntity entity = sessionMapper.toEntity(domain);
      PaymentSessionEntity saved = sessionRepository.save(entity);

      sessionRepository.delete(saved);

      assertThat(sessionRepository.findById(saved.getId())).isEmpty();
    }
  }

  @Nested
  @DisplayName("payment_transaction table")
  class PaymentTransactionCrud {

    @Test
    @DisplayName("save and findByPaymentSessionId — transaction linked to session")
    void saveAndFindByPaymentSessionId() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);

      Transaction txn =
          Transaction.fromNotification(
              session.id(),
              12345L,
              session.merchantReference(),
              PaymentStatus.APPROVED,
              "00",
              "Approved",
              OffsetDateTime.now(),
              "visa",
              "Visa",
              "Bank",
              "PS_VS",
              "AUTH123",
              "RCP456",
              false,
              new Amount(
                  new Money("USD", new BigDecimal("100.00")),
                  new Money("USD", new BigDecimal("100.00")),
                  BigDecimal.ONE));

      PaymentTransactionEntity txnEntity = transactionMapper.toEntity(txn);
      PaymentTransactionEntity saved = transactionRepository.save(txnEntity);

      var found = transactionRepository.findByPaymentSessionId(session.id());
      assertThat(found).hasSize(1);
      assertThat(found.get(0).getInternalReference()).isEqualTo(12345L);
      assertThat(found.get(0).getStatus()).isEqualTo("APPROVED");
      assertThat(found.get(0).getAmountFromCurrency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("findByInternalReference — finds by PlacetoPay internal ref")
    void findByInternalReference() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);

      Transaction txn =
          Transaction.fromNotification(
              session.id(),
              99999L,
              session.merchantReference(),
              PaymentStatus.PENDING,
              null,
              null,
              OffsetDateTime.now(),
              null,
              null,
              null,
              null,
              null,
              null,
              false,
              new Amount(
                  new Money("USD", new BigDecimal("50.00")),
                  new Money("USD", new BigDecimal("50.00")),
                  BigDecimal.ONE));

      PaymentTransactionEntity txnEntity = transactionMapper.toEntity(txn);
      transactionRepository.save(txnEntity);

      Optional<PaymentTransactionEntity> found =
          transactionRepository.findByInternalReference(99999L);
      assertThat(found).isPresent();
      assertThat(found.get().getReference()).isEqualTo(session.merchantReference());
    }
  }

  @Nested
  @DisplayName("webhook_log table")
  class WebhookLogCrud {

    @Test
    @DisplayName("save and findById — webhook log is persisted with JSONB payload")
    void saveAndFindById() {
      WebhookLogEntity log =
          WebhookLogEntity.builder()
              .id(UUID.randomUUID())
              .requestId(12345L)
              .reference("ORDER-ABC123")
              .status("APPROVED")
              .statusReason("00")
              .statusMessage("Approved")
              .statusDate(OffsetDateTime.now())
              .signature("abc123signature")
              .signatureValid(true)
              .signatureAlgorithm("SHA256")
              .processed(false)
              .payload("{\"status\":\"APPROVED\",\"requestId\":12345}")
              .receivedAt(OffsetDateTime.now())
              .build();

      WebhookLogEntity saved = webhookLogRepository.save(log);

      Optional<WebhookLogEntity> found = webhookLogRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getRequestId()).isEqualTo(12345L);
      assertThat(found.get().isSignatureValid()).isTrue();
      assertThat(found.get().getPayload()).contains("APPROVED");
    }

    @Test
    @DisplayName("update — mark as processed")
    void markAsProcessed() {
      WebhookLogEntity log =
          WebhookLogEntity.builder()
              .id(UUID.randomUUID())
              .reference("ORDER-XYZ")
              .signatureValid(false)
              .processed(false)
              .payload("{}")
              .receivedAt(OffsetDateTime.now())
              .build();

      WebhookLogEntity saved = webhookLogRepository.save(log);
      saved.setProcessed(true);
      saved.setProcessedAt(OffsetDateTime.now());
      webhookLogRepository.save(saved);

      Optional<WebhookLogEntity> found = webhookLogRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().isProcessed()).isTrue();
      assertThat(found.get().getProcessedAt()).isNotNull();
    }
  }

  @Nested
  @DisplayName("transaction_action table")
  class TransactionActionCrud {

    private UUID seedTransaction() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);

      Transaction txn =
          Transaction.fromNotification(
              session.id(),
              100001L,
              session.merchantReference(),
              PaymentStatus.APPROVED,
              "00",
              "Approved",
              OffsetDateTime.now(),
              "visa",
              "Visa",
              "Bank",
              "PS_VS",
              "AUTH123",
              "RCP456",
              false,
              new Amount(
                  new Money("USD", new BigDecimal("100.00")),
                  new Money("USD", new BigDecimal("100.00")),
                  BigDecimal.ONE));

      PaymentTransactionEntity txnEntity = transactionMapper.toEntity(txn);
      PaymentTransactionEntity savedTxn = transactionRepository.save(txnEntity);
      return savedTxn.getId();
    }

    @Test
    @DisplayName("save and findById — action is persisted with JSONB payload")
    void saveAndFindById() {
      UUID txnId = seedTransaction();

      TransactionActionEntity action =
          TransactionActionEntity.builder()
              .id(UUID.randomUUID())
              .paymentTransactionId(txnId)
              .internalReference(100001L)
              .action("reverse")
              .amountCurrency("USD")
              .amountTotal(new BigDecimal("100.00"))
              .status("OK")
              .statusReason("00")
              .statusMessage("Reversed")
              .statusDate(OffsetDateTime.now())
              .authorization("AUTH123")
              .rawRequest("{\"action\":\"reverse\"}")
              .rawResponse("{\"status\":\"OK\"}")
              .createdAt(OffsetDateTime.now())
              .build();

      TransactionActionEntity saved = transactionActionRepository.save(action);

      Optional<TransactionActionEntity> found = transactionActionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getAction()).isEqualTo("reverse");
      assertThat(found.get().getInternalReference()).isEqualTo(100001L);
      assertThat(found.get().getStatus()).isEqualTo("OK");
      assertThat(found.get().getAmountCurrency()).isEqualTo("USD");
      assertThat(found.get().getAmountTotal()).isEqualByComparingTo(new BigDecimal("100.00"));
      assertThat(found.get().getRawRequest()).contains("reverse");
      assertThat(found.get().getRawResponse()).contains("OK");
    }

    @Test
    @DisplayName("findByPaymentTransactionId — finds actions by parent transaction")
    void findByPaymentTransactionId() {
      UUID txnId = seedTransaction();

      for (int i = 0; i < 2; i++) {
        TransactionActionEntity action =
            TransactionActionEntity.builder()
                .id(UUID.randomUUID())
                .paymentTransactionId(txnId)
                .internalReference(100001L)
                .action(i == 0 ? "reverse" : "checkout")
                .status("OK")
                .rawRequest("{}")
                .rawResponse("{}")
                .createdAt(OffsetDateTime.now())
                .build();
        transactionActionRepository.save(action);
      }

      List<TransactionActionEntity> found =
          transactionActionRepository.findByPaymentTransactionIdOrderByCreatedAtAsc(txnId);
      assertThat(found).hasSize(2);
      assertThat(found)
          .extracting(TransactionActionEntity::getAction)
          .contains("reverse", "checkout");
    }

    @Test
    @DisplayName("findByInternalReference — finds actions by PlacetoPay internal ref")
    void findByInternalReference() {
      UUID txnId = seedTransaction();

      TransactionActionEntity action =
          TransactionActionEntity.builder()
              .id(UUID.randomUUID())
              .paymentTransactionId(txnId)
              .internalReference(200002L)
              .action("reauthorization")
              .status("PENDING")
              .rawRequest("{\"action\":\"reauthorization\"}")
              .rawResponse("{\"status\":\"PENDING\"}")
              .createdAt(OffsetDateTime.now())
              .build();
      transactionActionRepository.save(action);

      List<TransactionActionEntity> found =
          transactionActionRepository.findByInternalReference(200002L);
      assertThat(found).hasSize(1);
      assertThat(found.get(0).getAction()).isEqualTo("reauthorization");
    }

    @Test
    @DisplayName("update — status change is persisted")
    void updateStatus() {
      UUID txnId = seedTransaction();

      TransactionActionEntity action =
          TransactionActionEntity.builder()
              .id(UUID.randomUUID())
              .paymentTransactionId(txnId)
              .internalReference(300003L)
              .action("confirm")
              .status("PENDING")
              .rawRequest("{}")
              .rawResponse("{}")
              .createdAt(OffsetDateTime.now())
              .build();
      TransactionActionEntity saved = transactionActionRepository.save(action);

      saved.setStatus("APPROVED");
      saved.setStatusReason("00");
      saved.setStatusMessage("Confirmed");
      transactionActionRepository.save(saved);

      Optional<TransactionActionEntity> found = transactionActionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getStatus()).isEqualTo("APPROVED");
      assertThat(found.get().getStatusMessage()).isEqualTo("Confirmed");
    }

    @Test
    @DisplayName("delete — removed action is no longer found")
    void deleteAction() {
      UUID txnId = seedTransaction();

      TransactionActionEntity action =
          TransactionActionEntity.builder()
              .id(UUID.randomUUID())
              .paymentTransactionId(txnId)
              .internalReference(400004L)
              .action("cancel")
              .status("OK")
              .rawRequest("{}")
              .rawResponse("{}")
              .createdAt(OffsetDateTime.now())
              .build();
      TransactionActionEntity saved = transactionActionRepository.save(action);

      transactionActionRepository.delete(saved);

      assertThat(transactionActionRepository.findById(saved.getId())).isEmpty();
    }
  }

  @Nested
  @DisplayName("payment_subscription table")
  class PaymentSubscriptionCrud {

    private UUID seedSession() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);
      return session.id();
    }

    private PaymentSubscriptionEntity buildSubscription(UUID sessionId) {
      return PaymentSubscriptionEntity.builder()
          .id(UUID.randomUUID())
          .paymentSessionId(sessionId)
          .status("OK")
          .statusReason("00")
          .statusMessage("Approved")
          .statusDate(OffsetDateTime.now())
          .type("token")
          .token("a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a")
          .subtoken("8740257204881111")
          .franchise("visa")
          .franchiseName("Visa")
          .issuerName("JPMORGAN CHASE BANK, N.A.")
          .lastDigits("1111")
          .validUntil(LocalDate.of(2029, 12, 31))
          .installments(null)
          .instrumentData("{\"token\":\"abc123\",\"subtoken\":\"8740257204881111\"}")
          .createdAt(OffsetDateTime.now())
          .build();
    }

    @Test
    @DisplayName("save and findById — subscription is persisted with all fields")
    void saveAndFindById() {
      UUID sessionId = seedSession();

      PaymentSubscriptionEntity entity = buildSubscription(sessionId);
      PaymentSubscriptionEntity saved = subscriptionRepository.save(entity);

      Optional<PaymentSubscriptionEntity> found = subscriptionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getPaymentSessionId()).isEqualTo(sessionId);
      assertThat(found.get().getStatus()).isEqualTo("OK");
      assertThat(found.get().getType()).isEqualTo("token");
      assertThat(found.get().getToken())
          .isEqualTo("a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a");
      assertThat(found.get().getSubtoken()).isEqualTo("8740257204881111");
      assertThat(found.get().getFranchise()).isEqualTo("visa");
      assertThat(found.get().getFranchiseName()).isEqualTo("Visa");
      assertThat(found.get().getIssuerName()).isEqualTo("JPMORGAN CHASE BANK, N.A.");
      assertThat(found.get().getLastDigits()).isEqualTo("1111");
      assertThat(found.get().getValidUntil()).isEqualTo(LocalDate.of(2029, 12, 31));
      assertThat(found.get().getInstrumentData()).contains("abc123");
    }

    @Test
    @DisplayName("findByPaymentSessionId — finds subscriptions by parent session")
    void findByPaymentSessionId() {
      UUID sessionId = seedSession();

      PaymentSubscriptionEntity sub1 = buildSubscription(sessionId);
      PaymentSubscriptionEntity sub2 = buildSubscription(sessionId);
      sub2.setToken("different_token_456");
      subscriptionRepository.save(sub1);
      subscriptionRepository.save(sub2);

      List<PaymentSubscriptionEntity> found =
          subscriptionRepository.findByPaymentSessionId(sessionId);
      assertThat(found).hasSize(2);
      assertThat(found)
          .extracting(PaymentSubscriptionEntity::getToken)
          .contains(
              "a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a",
              "different_token_456");
    }

    @Test
    @DisplayName("findByToken — finds subscription by token string")
    void findByToken() {
      UUID sessionId = seedSession();

      PaymentSubscriptionEntity entity = buildSubscription(sessionId);
      entity.setToken("unique_token_search_789");
      subscriptionRepository.save(entity);

      Optional<PaymentSubscriptionEntity> found =
          subscriptionRepository.findByToken("unique_token_search_789");
      assertThat(found).isPresent();
      assertThat(found.get().getPaymentSessionId()).isEqualTo(sessionId);
      assertThat(found.get().getLastDigits()).isEqualTo("1111");
    }

    @Test
    @DisplayName("update — status change is persisted")
    void updateStatus() {
      UUID sessionId = seedSession();

      PaymentSubscriptionEntity entity = buildSubscription(sessionId);
      PaymentSubscriptionEntity saved = subscriptionRepository.save(entity);

      saved.setStatus("REJECTED");
      saved.setStatusReason("50");
      saved.setStatusMessage("Token invalidated");
      subscriptionRepository.save(saved);

      Optional<PaymentSubscriptionEntity> found = subscriptionRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getStatus()).isEqualTo("REJECTED");
      assertThat(found.get().getStatusReason()).isEqualTo("50");
      assertThat(found.get().getStatusMessage()).isEqualTo("Token invalidated");
    }

    @Test
    @DisplayName("delete — removed subscription is no longer found")
    void deleteSubscription() {
      UUID sessionId = seedSession();

      PaymentSubscriptionEntity entity = buildSubscription(sessionId);
      PaymentSubscriptionEntity saved = subscriptionRepository.save(entity);

      subscriptionRepository.delete(saved);
      assertThat(subscriptionRepository.findById(saved.getId())).isEmpty();
    }
  }

  @Nested
  @DisplayName("token_collect table")
  class TokenCollectCrud {

    private UUID seedSubscription() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);
      UUID sessionId = session.id();

      PaymentSubscriptionEntity sub =
          PaymentSubscriptionEntity.builder()
              .id(UUID.randomUUID())
              .paymentSessionId(sessionId)
              .status("OK")
              .type("token")
              .token("collect_token_" + UUID.randomUUID().toString().substring(0, 8))
              .subtoken("8740257204881111")
              .franchise("visa")
              .franchiseName("Visa")
              .lastDigits("1111")
              .createdAt(OffsetDateTime.now())
              .build();
      PaymentSubscriptionEntity savedSub = subscriptionRepository.save(sub);
      return savedSub.getId();
    }

    private TokenCollectEntity buildTokenCollect(UUID subscriptionId) {
      return TokenCollectEntity.builder()
          .id(UUID.randomUUID())
          .paymentSubscriptionId(subscriptionId)
          .reference("COLLECT-" + UUID.randomUUID().toString().substring(0, 8))
          .description("Monthly subscription charge")
          .currency("USD")
          .amountTotal(new BigDecimal("50.00"))
          .status("APPROVED")
          .statusReason("00")
          .statusMessage("Approved")
          .statusDate(OffsetDateTime.now())
          .internalReference(500001L)
          .authorization("AUTH123")
          .receipt("RCP789")
          .franchise("visa")
          .paymentMethod("card")
          .payerData("{\"name\":\"John Doe\"}")
          .rawRequest("{\"action\":\"collect\",\"token\":\"abc123\"}")
          .rawResponse("{\"status\":\"APPROVED\",\"internalReference\":500001}")
          .createdAt(OffsetDateTime.now())
          .build();
    }

    @Test
    @DisplayName("save and findById — token collect is persisted with all fields")
    void saveAndFindById() {
      UUID subscriptionId = seedSubscription();

      TokenCollectEntity entity = buildTokenCollect(subscriptionId);
      TokenCollectEntity saved = tokenCollectRepository.save(entity);

      Optional<TokenCollectEntity> found = tokenCollectRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getPaymentSubscriptionId()).isEqualTo(subscriptionId);
      assertThat(found.get().getReference()).isEqualTo(entity.getReference());
      assertThat(found.get().getCurrency()).isEqualTo("USD");
      assertThat(found.get().getAmountTotal()).isEqualByComparingTo(new BigDecimal("50.00"));
      assertThat(found.get().getStatus()).isEqualTo("APPROVED");
      assertThat(found.get().getInternalReference()).isEqualTo(500001L);
      assertThat(found.get().getAuthorization()).isEqualTo("AUTH123");
      assertThat(found.get().getReceipt()).isEqualTo("RCP789");
      assertThat(found.get().getFranchise()).isEqualTo("visa");
      assertThat(found.get().getPaymentMethod()).isEqualTo("card");
      assertThat(found.get().getPayerData()).contains("John Doe");
      assertThat(found.get().getRawRequest()).contains("collect");
      assertThat(found.get().getRawResponse()).contains("APPROVED");
    }

    @Test
    @DisplayName("findByPaymentSubscriptionId — finds collects by parent subscription")
    void findByPaymentSubscriptionId() {
      UUID subscriptionId = seedSubscription();

      TokenCollectEntity collect1 = buildTokenCollect(subscriptionId);
      TokenCollectEntity collect2 = buildTokenCollect(subscriptionId);
      tokenCollectRepository.save(collect1);
      tokenCollectRepository.save(collect2);

      List<TokenCollectEntity> found =
          tokenCollectRepository.findByPaymentSubscriptionId(subscriptionId);
      assertThat(found).hasSize(2);
      assertThat(found)
          .extracting(TokenCollectEntity::getReference)
          .contains(collect1.getReference(), collect2.getReference());
    }

    @Test
    @DisplayName("findByReference — finds collects by merchant reference")
    void findByReference() {
      UUID subscriptionId = seedSubscription();

      TokenCollectEntity entity = buildTokenCollect(subscriptionId);
      entity.setReference("UNIQUE-COLLECT-REF-001");
      tokenCollectRepository.save(entity);

      List<TokenCollectEntity> found =
          tokenCollectRepository.findByReference("UNIQUE-COLLECT-REF-001");
      assertThat(found).hasSize(1);
      assertThat(found.get(0).getPaymentSubscriptionId()).isEqualTo(subscriptionId);
      assertThat(found.get(0).getAmountTotal()).isEqualByComparingTo(new BigDecimal("50.00"));
    }

    @Test
    @DisplayName("update — status change is persisted")
    void updateStatus() {
      UUID subscriptionId = seedSubscription();

      TokenCollectEntity entity = buildTokenCollect(subscriptionId);
      TokenCollectEntity saved = tokenCollectRepository.save(entity);

      saved.setStatus("REJECTED");
      saved.setStatusReason("51");
      saved.setStatusMessage("Insufficient funds");
      tokenCollectRepository.save(saved);

      Optional<TokenCollectEntity> found = tokenCollectRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getStatus()).isEqualTo("REJECTED");
      assertThat(found.get().getStatusReason()).isEqualTo("51");
      assertThat(found.get().getStatusMessage()).isEqualTo("Insufficient funds");
    }

    @Test
    @DisplayName("delete — removed collect is no longer found")
    void deleteCollect() {
      UUID subscriptionId = seedSubscription();

      TokenCollectEntity entity = buildTokenCollect(subscriptionId);
      TokenCollectEntity saved = tokenCollectRepository.save(entity);

      tokenCollectRepository.delete(saved);
      assertThat(tokenCollectRepository.findById(saved.getId())).isEmpty();
    }
  }

  @Nested
  @DisplayName("payment_autopay table")
  class PaymentAutopayCrud {

    private UUID seedSession() {
      PaymentSession session = createSampleSession();
      PaymentSessionEntity sessionEntity = sessionMapper.toEntity(session);
      sessionRepository.save(sessionEntity);
      return session.id();
    }

    private PaymentAutopayEntity buildAutopay(UUID sessionId) {
      return PaymentAutopayEntity.builder()
          .id(UUID.randomUUID())
          .paymentSessionId(sessionId)
          .autopayId(UUID.randomUUID().toString())
          .siteId("100200300")
          .status("APPROVED")
          .statusReason("00")
          .statusMessage("Approved")
          .statusDate(OffsetDateTime.now())
          .reference("AUTOPAY-" + UUID.randomUUID().toString().substring(0, 8))
          .description("Monthly subscription autopay")
          .action("CREATE")
          .dueDay(15)
          .recurringType("FIXED")
          .periodicity("M")
          .interval(1)
          .maxPeriods(12)
          .startDate(LocalDate.of(2026, 1, 1))
          .nextPayment(LocalDate.of(2026, 2, 1))
          .dueDate(LocalDate.of(2027, 1, 1))
          .notificationUrl("https://merchant.test/notification")
          .currency("USD")
          .amountTotal(new BigDecimal("100.00"))
          .payerData("{\"name\":\"John Doe\"}")
          .instrumentData("{\"token\":\"abc123\",\"franchise\":\"visa\"}")
          .additionalData("{\"customerAccountNumber\":\"1232312323\"}")
          .acceptedAt(OffsetDateTime.now())
          .rawResponse("{\"status\":\"APPROVED\",\"id\":\"autopay-001\"}")
          .createdAt(OffsetDateTime.now())
          .build();
    }

    @Test
    @DisplayName("save and findById — autopay is persisted with all fields")
    void saveAndFindById() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity entity = buildAutopay(sessionId);
      PaymentAutopayEntity saved = autopayRepository.save(entity);

      Optional<PaymentAutopayEntity> found = autopayRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getPaymentSessionId()).isEqualTo(sessionId);
      assertThat(found.get().getAutopayId()).isEqualTo(entity.getAutopayId());
      assertThat(found.get().getSiteId()).isEqualTo("100200300");
      assertThat(found.get().getStatus()).isEqualTo("APPROVED");
      assertThat(found.get().getStatusReason()).isEqualTo("00");
      assertThat(found.get().getStatusMessage()).isEqualTo("Approved");
      assertThat(found.get().getReference()).isEqualTo(entity.getReference());
      assertThat(found.get().getAction()).isEqualTo("CREATE");
      assertThat(found.get().getDueDay()).isEqualTo(15);
      assertThat(found.get().getRecurringType()).isEqualTo("FIXED");
      assertThat(found.get().getPeriodicity()).isEqualTo("M");
      assertThat(found.get().getInterval()).isEqualTo(1);
      assertThat(found.get().getMaxPeriods()).isEqualTo(12);
      assertThat(found.get().getStartDate()).isEqualTo(LocalDate.of(2026, 1, 1));
      assertThat(found.get().getNextPayment()).isEqualTo(LocalDate.of(2026, 2, 1));
      assertThat(found.get().getDueDate()).isEqualTo(LocalDate.of(2027, 1, 1));
      assertThat(found.get().getNotificationUrl()).isEqualTo("https://merchant.test/notification");
      assertThat(found.get().getCurrency()).isEqualTo("USD");
      assertThat(found.get().getAmountTotal()).isEqualByComparingTo(new BigDecimal("100.00"));
      assertThat(found.get().getPayerData()).contains("John Doe");
      assertThat(found.get().getInstrumentData()).contains("abc123");
      assertThat(found.get().getAdditionalData()).contains("1232312323");
      assertThat(found.get().getAcceptedAt()).isNotNull();
      assertThat(found.get().getRawResponse()).contains("APPROVED");
    }

    @Test
    @DisplayName("findByPaymentSessionId — finds autopays by parent session")
    void findByPaymentSessionId() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity autopay1 = buildAutopay(sessionId);
      PaymentAutopayEntity autopay2 = buildAutopay(sessionId);
      autopayRepository.save(autopay1);
      autopayRepository.save(autopay2);

      List<PaymentAutopayEntity> found = autopayRepository.findByPaymentSessionId(sessionId);
      assertThat(found).hasSize(2);
      assertThat(found)
          .extracting(PaymentAutopayEntity::getAutopayId)
          .contains(autopay1.getAutopayId(), autopay2.getAutopayId());
    }

    @Test
    @DisplayName("findByAutopayId — finds autopay by PlacetoPay autopay identifier")
    void findByAutopayId() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity entity = buildAutopay(sessionId);
      entity.setAutopayId("unique-autopay-id-789");
      autopayRepository.save(entity);

      Optional<PaymentAutopayEntity> found =
          autopayRepository.findByAutopayId("unique-autopay-id-789");
      assertThat(found).isPresent();
      assertThat(found.get().getPaymentSessionId()).isEqualTo(sessionId);
      assertThat(found.get().getRecurringType()).isEqualTo("FIXED");
    }

    @Test
    @DisplayName("findByReference — finds autopays by merchant reference")
    void findByReference() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity entity = buildAutopay(sessionId);
      entity.setReference("UNIQUE-AUTOPAY-REF-001");
      autopayRepository.save(entity);

      List<PaymentAutopayEntity> found =
          autopayRepository.findByReference("UNIQUE-AUTOPAY-REF-001");
      assertThat(found).hasSize(1);
      assertThat(found.get(0).getPaymentSessionId()).isEqualTo(sessionId);
      assertThat(found.get(0).getAmountTotal()).isEqualByComparingTo(new BigDecimal("100.00"));
    }

    @Test
    @DisplayName("update — status change is persisted")
    void updateStatus() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity entity = buildAutopay(sessionId);
      PaymentAutopayEntity saved = autopayRepository.save(entity);

      saved.setStatus("CANCELLED");
      saved.setStatusReason("CXL");
      saved.setStatusMessage("Autopay cancelled by merchant");
      autopayRepository.save(saved);

      Optional<PaymentAutopayEntity> found = autopayRepository.findById(saved.getId());
      assertThat(found).isPresent();
      assertThat(found.get().getStatus()).isEqualTo("CANCELLED");
      assertThat(found.get().getStatusReason()).isEqualTo("CXL");
      assertThat(found.get().getStatusMessage()).isEqualTo("Autopay cancelled by merchant");
    }

    @Test
    @DisplayName("delete — removed autopay is no longer found")
    void deleteAutopay() {
      UUID sessionId = seedSession();

      PaymentAutopayEntity entity = buildAutopay(sessionId);
      PaymentAutopayEntity saved = autopayRepository.save(entity);

      autopayRepository.delete(saved);
      assertThat(autopayRepository.findById(saved.getId())).isEmpty();
    }
  }

  @Nested
  @DisplayName("MapStruct mappers")
  class MapperTests {

    @Test
    @DisplayName("sessionMapper — round trip: domain -> entity -> domain preserves data")
    void sessionRoundTrip() {
      PaymentSession original = createSampleSession();
      PaymentSessionEntity entity = sessionMapper.toEntity(original);
      sessionRepository.save(entity);

      PaymentSessionEntity retrieved = sessionRepository.findById(original.id()).orElseThrow();
      PaymentSession mapped = sessionMapper.toDomain(retrieved);

      assertThat(mapped.id()).isEqualTo(original.id());
      assertThat(mapped.merchantReference()).isEqualTo(original.merchantReference());
      assertThat(mapped.amount().currency()).isEqualTo("USD");
      assertThat(mapped.amount().total()).isEqualByComparingTo(new BigDecimal("100.00"));
      assertThat(mapped.status()).isEqualTo(PaymentStatus.PENDING);
      assertThat(mapped.sessionType()).isEqualTo(SessionType.PAYMENT);
    }

    @Test
    @DisplayName("transactionMapper — round trip: domain -> entity -> domain preserves data")
    void transactionRoundTrip() {
      UUID sessionId = UUID.randomUUID();
      Transaction original =
          Transaction.fromNotification(
              sessionId,
              55555L,
              "REF-123",
              PaymentStatus.APPROVED,
              "00",
              "Approved",
              OffsetDateTime.now(),
              "mastercard",
              "Mastercard",
              "Bank",
              "PS_MC",
              "AUTH789",
              "RCP012",
              false,
              new Amount(
                  new Money("USD", new BigDecimal("200.00")),
                  new Money("USD", new BigDecimal("200.00")),
                  BigDecimal.ONE));

      PaymentTransactionEntity entity = transactionMapper.toEntity(original);
      Transaction mapped = transactionMapper.toDomain(entity);

      assertThat(mapped.id()).isEqualTo(original.id());
      assertThat(mapped.internalReference()).isEqualTo(55555L);
      assertThat(mapped.status()).isEqualTo(PaymentStatus.APPROVED);
      assertThat(mapped.amount().from().currency()).isEqualTo("USD");
      assertThat(mapped.amount().from().total()).isEqualByComparingTo(new BigDecimal("200.00"));
      assertThat(mapped.paymentMethod()).isEqualTo("mastercard");
    }
  }
}
