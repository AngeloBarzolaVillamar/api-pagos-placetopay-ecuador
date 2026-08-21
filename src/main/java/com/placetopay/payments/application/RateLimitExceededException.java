package com.placetopay.payments.application;

/**
 * Thrown when a client exceeds the rate limit for an endpoint.
 *
 * <p>Mapped to HTTP 429 Too Many Requests by the global exception handler.
 */
public class RateLimitExceededException extends RuntimeException {

  private final String clientIp;
  private final int maxRequests;
  private final int windowSeconds;

  /**
   * Constructs a rate limit exceeded exception.
   *
   * @param clientIp the client IP that was rate limited
   * @param maxRequests the maximum requests allowed in the window
   * @param windowSeconds the window duration in seconds
   */
  public RateLimitExceededException(String clientIp, int maxRequests, int windowSeconds) {
    super(
        "Rate limit exceeded for "
            + clientIp
            + ": max "
            + maxRequests
            + " requests per "
            + windowSeconds
            + "s");
    this.clientIp = clientIp;
    this.maxRequests = maxRequests;
    this.windowSeconds = windowSeconds;
  }

  public String getClientIp() {
    return clientIp;
  }

  public int getMaxRequests() {
    return maxRequests;
  }

  public int getWindowSeconds() {
    return windowSeconds;
  }
}
