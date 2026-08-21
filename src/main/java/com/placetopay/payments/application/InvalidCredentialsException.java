package com.placetopay.payments.application;

/**
 * Thrown when login credentials are invalid.
 *
 * <p>Mapped to HTTP 401 by {@code GlobalExceptionHandler}.
 */
public class InvalidCredentialsException extends RuntimeException {

  public InvalidCredentialsException() {
    super("Invalid username or password");
  }
}
