package com.placetopay.payments.infrastructure.audit;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Wraps a {@link ClientHttpResponse} to buffer its body in memory, allowing the body to be read
 * multiple times.
 *
 * <p>This is required by {@link AuditInterceptor} to read the response body for audit logging
 * while still allowing the {@code RestClient} to read it for deserialization.
 */
final class BufferedClientHttpResponse implements ClientHttpResponse {

  private final ClientHttpResponse delegate;
  private final byte[] body;

  /**
   * Reads the entire response body into a byte array.
   *
   * @param delegate the original response to wrap
   * @throws IOException if reading the body fails
   */
  BufferedClientHttpResponse(ClientHttpResponse delegate) throws IOException {
    this.delegate = delegate;
    try (InputStream is = delegate.getBody()) {
      this.body = is.readAllBytes();
    }
  }

  @Override
  public InputStream getBody() {
    return new ByteArrayInputStream(body);
  }

  @Override
  public HttpHeaders getHeaders() {
    return delegate.getHeaders();
  }

  @Override
  public HttpStatusCode getStatusCode() throws IOException {
    return delegate.getStatusCode();
  }

  @Override
  public String getStatusText() throws IOException {
    return delegate.getStatusText();
  }

  @Override
  public void close() {
    delegate.close();
  }

  /**
   * Returns the buffered body as a UTF-8 string.
   *
   * @return the response body, or empty string if the body is empty
   */
  String bodyAsString() {
    return new String(body, java.nio.charset.StandardCharsets.UTF_8);
  }
}
