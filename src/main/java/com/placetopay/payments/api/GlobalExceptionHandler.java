package com.placetopay.payments.api;

import com.placetopay.payments.application.AutopayCancellationException;
import com.placetopay.payments.application.AutopayNotCancellableException;
import com.placetopay.payments.application.AutopayNotFoundException;
import com.placetopay.payments.application.AutopaySessionException;
import com.placetopay.payments.application.CollectWithTokenException;
import com.placetopay.payments.application.DuplicateSessionException;
import com.placetopay.payments.application.InvalidateTokenException;
import com.placetopay.payments.application.InvalidCredentialsException;
import com.placetopay.payments.application.InvalidSignatureException;
import com.placetopay.payments.application.RateLimitExceededException;
import com.placetopay.payments.application.SessionCancellationException;
import com.placetopay.payments.application.SessionCreationException;
import com.placetopay.payments.application.SessionNotFoundException;
import com.placetopay.payments.application.SessionNotPendingException;
import com.placetopay.payments.application.SubscriptionNotFoundException;
import com.placetopay.payments.application.TransactionActionException;
import com.placetopay.payments.application.TransactionNotFoundException;
import com.placetopay.payments.infrastructure.placetopay.PlacetoPayCircuitOpenException;
import com.placetopay.payments.infrastructure.placetopay.PlacetoPayClientException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import tools.jackson.core.JacksonException;

/**
 * Global exception handler — RFC 7807 Problem Details for all API errors.
 * Uses @Order(HIGHEST_PRECEDENCE) to take precedence over the auto-configured
 * ProblemDetailsExceptionHandler (order=0) in Spring Boot 4.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidationException(
      MethodArgumentNotValidException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");

    problem.setTitle("Validation Error");
    problem.setType(URI.create("https://placetopay.ec/errors/validation"));
    problem.setInstance(URI.create(request.getRequestURI()));

    Map<String, String> fieldErrors =
        ex.getBindingResult().getFieldErrors().stream()
            .collect(
                Collectors.toMap(
                    error -> error.getField(),
                    error ->
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "invalid",
                    (existing, replacement) -> existing));

    problem.setProperty("fieldErrors", fieldErrors);

    return problem;
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ProblemDetail handleMethodValidationException(
      HandlerMethodValidationException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");

    problem.setTitle("Validation Error");
    problem.setType(URI.create("https://placetopay.ec/errors/validation"));
    problem.setInstance(URI.create(request.getRequestURI()));

    Map<String, String> fieldErrors = new LinkedHashMap<>();
    ex.getParameterValidationResults()
        .forEach(
            paramResult ->
                paramResult
                    .getResolvableErrors()
                    .forEach(
                        error -> {
                          String code =
                              error.getDefaultMessage() != null
                                  ? error.getDefaultMessage()
                                  : "invalid";
                          fieldErrors.put(
                              paramResult.getMethodParameter().getParameterName(), code);
                        }));

    problem.setProperty("fieldErrors", fieldErrors);

    return problem;
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ProblemDetail handleIllegalArgument(
      IllegalArgumentException ex, HttpServletRequest request) {

    String detail = ex.getMessage() != null ? ex.getMessage() : "Invalid argument";
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);

    problem.setTitle("Bad Request");
    problem.setType(URI.create("https://placetopay.ec/errors/bad-request"));
    problem.setInstance(URI.create(request.getRequestURI()));

    return problem;
  }

  @ExceptionHandler(SessionCreationException.class)
  public ProblemDetail handleSessionCreation(
      SessionCreationException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/gateway-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(AutopaySessionException.class)
  public ProblemDetail handleAutopaySessionCreation(
      AutopaySessionException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/autopay-session-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(AutopayNotFoundException.class)
  public ProblemDetail handleAutopayNotFound(
      AutopayNotFoundException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());

    problem.setTitle("Not Found");
    problem.setType(URI.create("https://placetopay.ec/errors/autopay-not-found"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reference", ex.getReference());

    return problem;
  }

  @ExceptionHandler(AutopayCancellationException.class)
  public ProblemDetail handleAutopayCancellation(
      AutopayCancellationException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/autopay-cancellation-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(AutopayNotCancellableException.class)
  public ProblemDetail handleAutopayNotCancellable(
      AutopayNotCancellableException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());

    problem.setTitle("Conflict");
    problem.setType(URI.create("https://placetopay.ec/errors/autopay-not-cancellable"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reference", ex.getReference());
    problem.setProperty("currentStatus", ex.getCurrentStatus());

    return problem;
  }

  @ExceptionHandler(SessionNotPendingException.class)
  public ProblemDetail handleSessionNotPending(
      SessionNotPendingException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());

    problem.setTitle("Conflict");
    problem.setType(URI.create("https://placetopay.ec/errors/session-not-pending"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reference", ex.getMerchantReference());
    problem.setProperty("currentStatus", ex.getCurrentStatus());

    return problem;
  }

  @ExceptionHandler(SessionCancellationException.class)
  public ProblemDetail handleSessionCancellation(
      SessionCancellationException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/cancellation-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(DuplicateSessionException.class)
  public ProblemDetail handleDuplicateSession(
      DuplicateSessionException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());

    problem.setTitle("Conflict");
    problem.setType(URI.create("https://placetopay.ec/errors/duplicate-session"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reference", ex.getMerchantReference());

    return problem;
  }

  @ExceptionHandler(SessionNotFoundException.class)
  public ProblemDetail handleSessionNotFound(
      SessionNotFoundException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());

    problem.setTitle("Not Found");
    problem.setType(URI.create("https://placetopay.ec/errors/not-found"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reference", ex.getMerchantReference());

    return problem;
  }

  @ExceptionHandler(InvalidSignatureException.class)
  public ProblemDetail handleInvalidSignature(
      InvalidSignatureException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());

    problem.setTitle("Unauthorized");
    problem.setType(URI.create("https://placetopay.ec/errors/invalid-signature"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("requestId", ex.getRequestId());

    return problem;
  }

  @ExceptionHandler(TransactionNotFoundException.class)
  public ProblemDetail handleTransactionNotFound(
      TransactionNotFoundException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());

    problem.setTitle("Not Found");
    problem.setType(URI.create("https://placetopay.ec/errors/transaction-not-found"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("internalReference", ex.getInternalReference());

    return problem;
  }

  @ExceptionHandler(TransactionActionException.class)
  public ProblemDetail handleTransactionAction(
      TransactionActionException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/transaction-action-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("action", ex.getAction());
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(SubscriptionNotFoundException.class)
  public ProblemDetail handleSubscriptionNotFound(
      SubscriptionNotFoundException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());

    problem.setTitle("Not Found");
    problem.setType(URI.create("https://placetopay.ec/errors/subscription-not-found"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("token", ex.getToken());

    return problem;
  }

  @ExceptionHandler(CollectWithTokenException.class)
  public ProblemDetail handleCollectWithToken(
      CollectWithTokenException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/collect-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(InvalidateTokenException.class)
  public ProblemDetail handleInvalidateToken(
      InvalidateTokenException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/invalidate-token-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("reason", ex.getReason());

    return problem;
  }

  @ExceptionHandler(PlacetoPayClientException.class)
  public ProblemDetail handlePlacetoPayClient(
      PlacetoPayClientException ex, HttpServletRequest request) {

    HttpStatus status = HttpStatus.BAD_GATEWAY;

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(status, "PlacetoPay API request failed");

    problem.setTitle("Gateway Error");
    problem.setType(URI.create("https://placetopay.ec/errors/gateway-error"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("upstreamStatus", ex.getStatusCode());

    return problem;
  }

  @ExceptionHandler(PlacetoPayCircuitOpenException.class)
  public ProblemDetail handleCircuitOpen(
      PlacetoPayCircuitOpenException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.SERVICE_UNAVAILABLE, "Payment gateway temporarily unavailable");

    problem.setTitle("Service Unavailable");
    problem.setType(URI.create("https://placetopay.ec/errors/circuit-open"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("operation", ex.getOperation());

    return problem;
  }

  @ExceptionHandler(RateLimitExceededException.class)
  public ProblemDetail handleRateLimitExceeded(
      RateLimitExceededException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());

    problem.setTitle("Too Many Requests");
    problem.setType(URI.create("https://placetopay.ec/errors/rate-limit-exceeded"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("clientIp", ex.getClientIp());
    problem.setProperty("maxRequests", ex.getMaxRequests());
    problem.setProperty("windowSeconds", ex.getWindowSeconds());

    return problem;
  }

  @ExceptionHandler(JacksonException.class)
  public ProblemDetail handleJacksonException(
      JacksonException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed JSON request");

    problem.setTitle("Bad Request");
    problem.setType(URI.create("https://placetopay.ec/errors/malformed-json"));
    problem.setInstance(URI.create(request.getRequestURI()));

    return problem;
  }

  @ExceptionHandler(InvalidCredentialsException.class)
  public ProblemDetail handleInvalidCredentials(
      InvalidCredentialsException ex, HttpServletRequest request) {

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());

    problem.setTitle("Unauthorized");
    problem.setType(URI.create("https://placetopay.ec/errors/invalid-credentials"));
    problem.setInstance(URI.create(request.getRequestURI()));

    return problem;
  }

  @ExceptionHandler(IllegalStateException.class)
  public ProblemDetail handleIllegalState(
      IllegalStateException ex, HttpServletRequest request) {

    log.error("Illegal state on {}: {}", request.getRequestURI(), ex.getMessage());

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());

    problem.setTitle("Internal Server Error");
    problem.setType(URI.create("https://placetopay.ec/errors/internal-error"));
    problem.setInstance(URI.create(request.getRequestURI()));

    return problem;
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleGenericException(Exception ex, HttpServletRequest request) {

    log.error("Unhandled exception on {}: {}", request.getRequestURI(), ex.getMessage(), ex);

    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");

    problem.setTitle("Internal Server Error");
    problem.setType(URI.create("https://placetopay.ec/errors/internal-error"));
    problem.setInstance(URI.create(request.getRequestURI()));

    return problem;
  }
}
