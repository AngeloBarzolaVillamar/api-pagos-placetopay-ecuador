package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.Autopay;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Domain port for autopay persistence.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete JPA repository in infrastructure.
 */
public interface AutopayPort {

  /**
   * Persists an autopay (insert or update).
   *
   * @param autopay the autopay to persist
   * @return the persisted autopay with any generated values
   */
  Autopay save(Autopay autopay);

  /**
   * Finds an autopay by its unique identifier.
   *
   * @param id the autopay identifier
   * @return the autopay if found, empty otherwise
   */
  Optional<Autopay> findById(UUID id);

  /**
   * Finds all autopays associated with a payment session.
   *
   * @param paymentSessionId the payment session identifier
   * @return list of autopays for the session, empty if none found
   */
  List<Autopay> findByPaymentSessionId(UUID paymentSessionId);

  /**
   * Finds an autopay by its PlacetoPay autopay identifier.
   *
   * @param autopayId the PlacetoPay autopay identifier (UUID string)
   * @return the autopay if found, empty otherwise
   */
  Optional<Autopay> findByAutopayId(String autopayId);

  /**
   * Finds autopays by merchant reference.
   *
   * @param reference the merchant reference
   * @return list of autopays with that reference
   */
  List<Autopay> findByReference(String reference);

  /**
   * Finds a single autopay by merchant reference (first match).
   *
   * @param reference the merchant reference
   * @return the first autopay with that reference, empty if none found
   */
  Optional<Autopay> findFirstByReference(String reference);

  /**
   * Queries autopays with optional filters and pagination.
   *
   * @param filter the query filter containing optional status, reference, and date range
   * @param pageable the pagination information
   * @return a page of autopays matching the filter criteria
   */
  Page<Autopay> findAll(AutopayQueryFilter filter, Pageable pageable);

  /**
   * Filter criteria for querying autopays.
   *
   * <p>All fields are optional — null values are ignored in the query.
   *
   * @param status     autopay status (e.g. "PENDING", "APPROVED", "CANCELLED")
   * @param reference  merchant reference (partial match)
   * @param dateFrom   filter autopays created on or after this date
   * @param dateTo     filter autopays created on or before this date
   */
  record AutopayQueryFilter(String status, String reference, LocalDate dateFrom, LocalDate dateTo) {

    public static AutopayQueryFilter empty() {
      return new AutopayQueryFilter(null, null, null, null);
    }
  }
}
