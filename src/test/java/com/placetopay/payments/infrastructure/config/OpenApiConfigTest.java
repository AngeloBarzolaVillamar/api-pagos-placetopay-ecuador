package com.placetopay.payments.infrastructure.config;

import static org.junit.jupiter.api.Assertions.*;

import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit test for OpenApiConfig — verifies the OpenAPI bean has correct metadata,
 * servers, and security scheme.
 */
@DisplayName("OpenApiConfig — Swagger/OpenAPI metadata")
class OpenApiConfigTest {

  private OpenAPI buildOpenAPI() {
    return new OpenApiConfig().customOpenAPI("https://checkout-test.placetopay.ec");
  }

  @Test
  @DisplayName("OpenAPI has correct title and version")
  void hasCorrectTitleAndVersion() {
    OpenAPI api = buildOpenAPI();
    assertEquals("PlacetoPay Payments Service API", api.getInfo().getTitle());
    assertEquals("0.1.0", api.getInfo().getVersion());
  }

  @Test
  @DisplayName("OpenAPI declares MIT without an unverified contact")
  void hasVerifiedLicenseMetadata() {
    OpenAPI api = buildOpenAPI();
    assertNull(api.getInfo().getContact());
    assertEquals("MIT", api.getInfo().getLicense().getName());
  }

  @Test
  @DisplayName("OpenAPI has two servers configured")
  void hasTwoServers() {
    OpenAPI api = buildOpenAPI();
    assertNotNull(api.getServers());
    assertEquals(2, api.getServers().size());
  }

  @Test
  @DisplayName("OpenAPI has bearer-jwt security scheme")
  void hasBearerJwtSecurityScheme() {
    OpenAPI api = buildOpenAPI();
    assertNotNull(api.getComponents().getSecuritySchemes());
    assertNotNull(api.getComponents().getSecuritySchemes().get("bearer-jwt"));
  }

  @Test
  @DisplayName("second server URL matches base-url parameter")
  void secondServerMatchesBaseUrl() {
    OpenAPI api = buildOpenAPI();
    assertEquals("https://checkout-test.placetopay.ec", api.getServers().get(1).getUrl());
  }
}
