package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.CancelAutopayResult;
import com.placetopay.payments.domain.gateway.AutopayGateway;
import com.placetopay.payments.domain.gateway.AutopayGateway.CancelAutopayRequest;
import com.placetopay.payments.domain.model.Autopay;
import com.placetopay.payments.domain.repository.AutopayPort;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for cancelling an autopay via the PlacetoPay AutoPay API.
 *
 * <p>Orchestrates the cancellation flow:
 * <ol>
 *   <li>Finds the autopay by merchant reference in the local database</li>
 *   <li>Validates that the autopay is in a cancellable status (PENDING or APPROVED)</li>
 *   <li>Verifies that the autopay has a PlacetoPay autopayId (required for API cancellation)</li>
 *   <li>Calls the {@link AutopayGateway} to cancel the autopay in PlacetoPay</li>
 *   <li>Updates the autopay status to CANCELLED in the local database</li>
 * </ol>
 *
 * <p>Once cancelled, an autopay cannot be reactivated — a new one must be created.
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/cancel/">PlacetoPay AutoPay Cancel API</a>
 */
@Service
public class CancelAutopayUseCase {

  private static final Logger log = LoggerFactory.getLogger(CancelAutopayUseCase.class);

  private final AutopayPort autopayPort;
  private final AutopayGateway autopayGateway;

  public CancelAutopayUseCase(AutopayPort autopayPort, AutopayGateway autopayGateway) {
    this.autopayPort = autopayPort;
    this.autopayGateway = autopayGateway;
  }

  /**
   * Cancels an autopay by its merchant reference.
   *
   * @param reference the merchant reference of the autopay to cancel
   * @return the result with the updated autopay details
   * @throws AutopayNotFoundException if no autopay exists with the given reference
   * @throws AutopayNotCancellableException if the autopay is not in a cancellable status
   * @throws AutopayCancellationException if PlacetoPay rejects the cancellation request
   */
  public CancelAutopayResult execute(String reference) {
    Autopay autopay =
        autopayPort
            .findFirstByReference(reference)
            .orElseThrow(() -> new AutopayNotFoundException(reference));

    if (!autopay.isCancellable()) {
      log.warn(
          "Autopay cannot be cancelled: reference={}, currentStatus={}",
          reference,
          autopay.status());
      throw new AutopayNotCancellableException(reference, autopay.status());
    }

    if (autopay.autopayId() == null) {
      log.warn(
          "Autopay has no PlacetoPay autopayId — cannot cancel via API: reference={}", reference);
      throw new AutopayNotCancellableException(
          reference,
          autopay.status(),
          "Autopay with reference '"
              + reference
              + "' has no PlacetoPay autopayId — authorization not completed yet");
    }

    AutopayGateway.CancelAutopayResult gatewayResult =
        autopayGateway.cancelAutopay(
            new CancelAutopayRequest(autopay.autopayId(), null));

    if (!"OK".equals(gatewayResult.status())) {
      log.warn(
          "PlacetoPay rejected autopay cancellation: status={}, reason={}, message={}",
          gatewayResult.status(),
          gatewayResult.reason(),
          gatewayResult.message());
      throw new AutopayCancellationException(gatewayResult.reason(), gatewayResult.message());
    }

    OffsetDateTime statusDate = parseStatusDate(gatewayResult.date());

    autopay =
        autopay.withStatus(
            "CANCELLED",
            gatewayResult.reason(),
            gatewayResult.message(),
            statusDate);
    autopay = autopayPort.save(autopay);

    log.info(
        "Autopay cancelled: id={}, reference={}, autopayId={}, newStatus={}",
        autopay.id(),
        autopay.reference(),
        autopay.autopayId(),
        autopay.status());

    return new CancelAutopayResult(
        autopay.id(),
        autopay.autopayId(),
        autopay.reference(),
        autopay.status(),
        autopay.statusReason(),
        autopay.statusMessage(),
        autopay.statusDate(),
        gatewayResult.reason(),
        gatewayResult.message());
  }

  private OffsetDateTime parseStatusDate(String dateStr) {
    if (dateStr == null || dateStr.isBlank()) {
      return OffsetDateTime.now();
    }
    try {
      return OffsetDateTime.parse(dateStr);
    } catch (Exception e) {
      log.warn("Failed to parse status date from gateway: date={}, error={}", dateStr, e.getMessage());
      return OffsetDateTime.now();
    }
  }
}
