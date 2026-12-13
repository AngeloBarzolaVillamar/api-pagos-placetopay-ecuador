package com.placetopay.payments.api;

import com.placetopay.payments.api.dto.AutopaySummaryResponse;
import com.placetopay.payments.api.dto.GetAutopayApiResponse;
import com.placetopay.payments.api.dto.PaginatedAutopayResponse;
import com.placetopay.payments.application.QueryAutopayUseCase;
import com.placetopay.payments.application.dto.AutopaySummaryResult;
import com.placetopay.payments.application.dto.PaginatedAutopayResult;
import com.placetopay.payments.application.dto.QueryAutopayResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for querying autopays.
 *
 * <p>Exposes endpoints for retrieving a single autopay by reference and
 * listing autopays with optional filters and pagination.
 */
@RestController
@RequestMapping("/api/v1/payments/autopays")
@Tag(name = "AutoPay Queries", description = "Query and list PlacetoPay AutoPays")
public class AutopayQueryController {

  private final QueryAutopayUseCase queryUseCase;

  public AutopayQueryController(QueryAutopayUseCase queryUseCase) {
    this.queryUseCase = queryUseCase;
  }

  /**
   * Retrieves a single autopay by its merchant reference.
   *
   * @param reference the merchant reference
   * @return 200 OK with the autopay details
   */
  @GetMapping("/{reference}")
  @Operation(
      summary = "Get an autopay by reference",
      description = "Retrieves a single autopay by its merchant reference.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Autopay found",
        content = @Content(schema = @Schema(implementation = GetAutopayApiResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Autopay not found",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<GetAutopayApiResponse> getByReference(
      @Parameter(description = "Merchant reference", required = true) @PathVariable
          String reference) {
    QueryAutopayResult result = queryUseCase.findByReference(reference);

    GetAutopayApiResponse response =
        new GetAutopayApiResponse(
            result.id(),
            result.paymentSessionId(),
            result.autopayId(),
            result.status(),
            result.statusReason(),
            result.statusMessage(),
            result.statusDate(),
            result.reference(),
            result.description(),
            result.action(),
            result.recurringType(),
            result.periodicity(),
            result.interval(),
            result.maxPeriods(),
            result.startDate(),
            result.nextPayment(),
            result.dueDate(),
            result.currency(),
            result.amountTotal(),
            result.acceptedAt(),
            result.createdAt());

    return ResponseEntity.ok(response);
  }

  /**
   * Lists autopays with optional filters and pagination.
   *
   * @param status    optional status filter
   * @param reference optional reference filter (partial match)
   * @param dateFrom  optional start date filter (inclusive)
   * @param dateTo    optional end date filter (inclusive)
   * @param page      page number (0-based, default 0)
   * @param size      page size (default 20, max 100)
   * @return 200 OK with a paginated list of autopay summaries
   */
  @GetMapping
  @Operation(
      summary = "List autopays with filters and pagination",
      description =
          "Returns a paginated list of autopays. Optional filters: status, reference"
              + " (partial match), date range (based on createdAt).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Paginated list of autopays",
        content = @Content(schema = @Schema(implementation = PaginatedAutopayResponse.class)))
  })
  public ResponseEntity<PaginatedAutopayResponse> list(
      @Parameter(description = "Filter by status (e.g. PENDING, APPROVED)")
          @RequestParam(required = false)
          String status,
      @Parameter(description = "Filter by reference (partial match)")
          @RequestParam(required = false)
          String reference,
      @Parameter(description = "Filter by creation date from (inclusive, YYYY-MM-DD)")
          @RequestParam(required = false)
          LocalDate dateFrom,
      @Parameter(description = "Filter by creation date to (inclusive, YYYY-MM-DD)")
          @RequestParam(required = false)
          LocalDate dateTo,
      @Parameter(description = "Page number (0-based)", example = "0")
          @RequestParam(defaultValue = "0")
          int page,
      @Parameter(description = "Page size (max 100)", example = "20")
          @RequestParam(defaultValue = "20")
          int size) {

    page = Math.max(page, 0);
    size = Math.max(Math.min(size, 100), 1);

    PaginatedAutopayResult result =
        queryUseCase.findAll(
            status,
            reference,
            dateFrom,
            dateTo,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));

    PaginatedAutopayResponse response =
        new PaginatedAutopayResponse(
            result.content().stream().map(this::toSummaryResponse).toList(),
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages());

    return ResponseEntity.ok(response);
  }

  private AutopaySummaryResponse toSummaryResponse(AutopaySummaryResult s) {
    return new AutopaySummaryResponse(
        s.id(),
        s.autopayId(),
        s.status(),
        s.reference(),
        s.recurringType(),
        s.currency(),
        s.amountTotal(),
        s.createdAt());
  }
}
