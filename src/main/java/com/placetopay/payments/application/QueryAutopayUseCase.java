package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.AutopaySummaryResult;
import com.placetopay.payments.application.dto.PaginatedAutopayResult;
import com.placetopay.payments.application.dto.QueryAutopayResult;
import com.placetopay.payments.domain.model.Autopay;
import com.placetopay.payments.domain.repository.AutopayPort;
import com.placetopay.payments.domain.repository.AutopayPort.AutopayQueryFilter;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Use case for querying autopays.
 *
 * <p>Provides two operations:
 * <ul>
 *   <li>{@link #findByReference(String)} — retrieves a single autopay by merchant reference</li>
 *   <li>{@link #findAll(String, String, LocalDate, LocalDate, Pageable)} — lists autopays
 *       with optional filters (status, reference, date range) and pagination</li>
 * </ul>
 */
@Service
public class QueryAutopayUseCase {

  private final AutopayPort autopayPort;

  public QueryAutopayUseCase(AutopayPort autopayPort) {
    this.autopayPort = autopayPort;
  }

  /**
   * Retrieves a single autopay by its merchant reference.
   *
   * @param reference the merchant reference to look up
   * @return the autopay details
   * @throws AutopayNotFoundException if no autopay exists with the given reference
   */
  public QueryAutopayResult findByReference(String reference) {
    Autopay autopay =
        autopayPort
            .findFirstByReference(reference)
            .orElseThrow(() -> new AutopayNotFoundException(reference));

    return toDetailResult(autopay);
  }

  /**
   * Lists autopays with optional filters and pagination.
   *
   * @param status    optional status filter (e.g. "PENDING", "APPROVED")
   * @param reference optional reference filter (partial match)
   * @param dateFrom  optional start date filter (inclusive, based on createdAt)
   * @param dateTo    optional end date filter (inclusive, based on createdAt)
   * @param pageable  pagination information
   * @return a paginated result of autopay summaries
   */
  public PaginatedAutopayResult findAll(
      String status, String reference, LocalDate dateFrom, LocalDate dateTo, Pageable pageable) {

    AutopayQueryFilter filter = new AutopayQueryFilter(status, reference, dateFrom, dateTo);
    Page<Autopay> page = autopayPort.findAll(filter, pageable);

    return new PaginatedAutopayResult(
        page.getContent().stream().map(this::toSummaryResult).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }

  private QueryAutopayResult toDetailResult(Autopay a) {
    return new QueryAutopayResult(
        a.id(),
        a.paymentSessionId(),
        a.autopayId(),
        a.status(),
        a.statusReason(),
        a.statusMessage(),
        a.statusDate(),
        a.reference(),
        a.description(),
        a.action(),
        a.recurringType(),
        a.periodicity(),
        a.interval(),
        a.maxPeriods(),
        a.startDate(),
        a.nextPayment(),
        a.dueDate(),
        a.currency(),
        a.amountTotal(),
        a.acceptedAt(),
        a.createdAt());
  }

  private AutopaySummaryResult toSummaryResult(Autopay a) {
    return new AutopaySummaryResult(
        a.id(),
        a.autopayId(),
        a.status(),
        a.reference(),
        a.recurringType(),
        a.currency(),
        a.amountTotal(),
        a.createdAt());
  }
}
