package com.placetopay.payments.infrastructure.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placetopay.payments.domain.gateway.RateLimiterPort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Servlet filter that applies rate limiting to the webhook endpoint.
 *
 * <p>Only applies to {@code /api/v1/payments/webhooks/**} requests. Uses the
 * client IP address as the rate limit key. When the rate limit is exceeded,
 * writes a 429 Too Many Requests response directly to the HttpServletResponse
 * in RFC 7807 Problem Details JSON format.
 *
 * <p>Exceptions thrown from servlet filters are NOT handled by
 * {@code @ControllerAdvice} (see Spring issue #3057), so the response must be
 * written directly in the filter.
 *
 * <p>The filter is registered as a Spring {@code @Component}.
 */
@Component
public class WebhookRateLimitFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(WebhookRateLimitFilter.class);

  private static final String WEBHOOK_PATH = "/api/v1/payments/webhooks/";
  private static final String UNKNOWN_IP = "unknown";
  private static final String PROBLEM_CONTENT_TYPE = "application/problem+json";

  private final RateLimiterPort rateLimiterPort;
  private final RateLimitProperties properties;
  private final ObjectMapper objectMapper;

  public WebhookRateLimitFilter(
      RateLimiterPort rateLimiterPort, RateLimitProperties properties, ObjectMapper objectMapper) {
    this.rateLimiterPort = rateLimiterPort;
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    if (!properties.enabled()) {
      filterChain.doFilter(request, response);
      return;
    }

    String requestUri = request.getRequestURI();
    if (requestUri == null || !requestUri.startsWith(WEBHOOK_PATH)) {
      filterChain.doFilter(request, response);
      return;
    }

    String clientIp = extractClientIp(request);
    String rateLimitKey = "webhook:" + clientIp;

    boolean allowed =
        rateLimiterPort.tryConsume(
            rateLimitKey, properties.maxRequests(), Duration.ofSeconds(properties.windowSeconds()));

    if (!allowed) {
      log.warn(
          "Rate limit exceeded for webhook endpoint: clientIp={}, max={}, window={}s",
          clientIp,
          properties.maxRequests(),
          properties.windowSeconds());
      writeRateLimitExceededResponse(response, request.getRequestURI(), clientIp);
      return;
    }

    filterChain.doFilter(request, response);
  }

  /**
   * Writes a 429 Too Many Requests response in RFC 7807 Problem Details format.
   *
   * <p>Since filter exceptions are not handled by {@code @ControllerAdvice}, the
   * response must be written directly.
   *
   * @param response the HTTP response
   * @param requestUri the request URI for the instance field
   * @param clientIp the client IP that was rate limited
   */
  private void writeRateLimitExceededResponse(
      HttpServletResponse response, String requestUri, String clientIp) throws IOException {
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setContentType(PROBLEM_CONTENT_TYPE);

    Map<String, Object> problemDetail = new LinkedHashMap<>();
    problemDetail.put("type", "https://placetopay.ec/errors/rate-limit-exceeded");
    problemDetail.put("title", "Too Many Requests");
    problemDetail.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
    problemDetail.put(
        "detail",
        "Rate limit exceeded for "
            + clientIp
            + ": max "
            + properties.maxRequests()
            + " requests per "
            + properties.windowSeconds()
            + "s");
    problemDetail.put("instance", requestUri);
    problemDetail.put("clientIp", clientIp);
    problemDetail.put("maxRequests", properties.maxRequests());
    problemDetail.put("windowSeconds", properties.windowSeconds());

    response.getWriter().write(objectMapper.writeValueAsString(problemDetail));
  }

  /**
   * Extracts the client IP address from the request.
   *
   * <p>Checks X-Forwarded-For and X-Real-IP headers first (for reverse proxy setups),
   * falling back to the remote address.
   *
   * @param request the HTTP request
   * @return the client IP, or "unknown" if it cannot be determined
   */
  private String extractClientIp(HttpServletRequest request) {
    String xForwardedFor = request.getHeader("X-Forwarded-For");
    if (xForwardedFor != null && !xForwardedFor.isBlank()) {
      return xForwardedFor.split(",")[0].trim();
    }

    String xRealIp = request.getHeader("X-Real-IP");
    if (xRealIp != null && !xRealIp.isBlank()) {
      return xRealIp.trim();
    }

    String remoteAddr = request.getRemoteAddr();
    return remoteAddr != null ? remoteAddr : UNKNOWN_IP;
  }
}
