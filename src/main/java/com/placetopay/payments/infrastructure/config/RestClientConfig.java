package com.placetopay.payments.infrastructure.config;

import com.placetopay.payments.infrastructure.audit.AuditInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures {@link RestClient} beans for PlacetoPay API calls.
 *
 * <p>Two beans are configured:
 * <ul>
 *   <li>{@code placetopayRestClient} — for the Checkout API (base URL: checkout-test.placetopay.ec)
 *   <li>{@code placetopayAutopayRestClient} — for the AutoPay API (base URL: api-test.placetopay.com)
 * </ul>
 *
 * <p>Base URLs and timeouts are sourced from application properties.
 * Connect timeout defaults to 5s, read timeout to 10s.
 * Resilience4j circuit breaker and retry are applied via annotations on
 * {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayClient} and
 * {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayAutopayClient}.
 *
 * <p>Both beans register {@link AuditInterceptor} to audit every outbound PlacetoPay API call
 * to the {@code api_audit_log} table.
 */
@Configuration
public class RestClientConfig {

  @Bean
  public RestClient placetopayRestClient(
      @Value("${placetopay.base-url:https://checkout-test.placetopay.ec}") String baseUrl,
      @Value("${placetopay.connect-timeout:5000}") int connectTimeout,
      @Value("${placetopay.read-timeout:10000}") int readTimeout,
      AuditInterceptor auditInterceptor) {

    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(connectTimeout);
    factory.setReadTimeout(readTimeout);

    return RestClient.builder()
        .baseUrl(baseUrl)
        .requestFactory(factory)
        .requestInterceptor(auditInterceptor)
        .defaultHeader("Content-Type", "application/json")
        .defaultHeader("Accept", "application/json")
        .build();
  }

  @Bean
  public RestClient placetopayAutopayRestClient(
      @Value("${placetopay.autopay-base-url:https://api-test.placetopay.com}")
          String autopayBaseUrl,
      @Value("${placetopay.connect-timeout:5000}") int connectTimeout,
      @Value("${placetopay.read-timeout:10000}") int readTimeout,
      AuditInterceptor auditInterceptor) {

    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(connectTimeout);
    factory.setReadTimeout(readTimeout);

    return RestClient.builder()
        .baseUrl(autopayBaseUrl)
        .requestFactory(factory)
        .requestInterceptor(auditInterceptor)
        .defaultHeader("Content-Type", "application/json")
        .defaultHeader("Accept", "application/json")
        .build();
  }
}
