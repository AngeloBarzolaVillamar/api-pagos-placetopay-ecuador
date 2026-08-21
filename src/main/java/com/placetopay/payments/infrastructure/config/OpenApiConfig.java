package com.placetopay.payments.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI customOpenAPI(
      @Value("${placetopay.base-url:https://checkout-test.placetopay.ec}") String baseUrl) {
    return new OpenAPI()
        .info(
            new Info()
                .title("PlacetoPay Payments Service API")
                .version("0.1.0")
                .description(
                    "Backend de procesamiento de pagos con PlacetoPay (Ecuador). "
                        + "Integracion con WSSE UsernameToken Profile para autenticacion.")
                .contact(
                    new Contact()
                        .name("PlacetoPay Payments Team")
                        .url("https://placetopay.ec")
                        .email("dev@placetopay.ec"))
                .license(new License().name("Proprietary").url("https://placetopay.ec/terms")))
        .servers(
            List.of(
                new Server().url("http://localhost:8080").description("Local development"),
                new Server().url(baseUrl).description("PlacetoPay gateway")))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearer-jwt",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("JWT Bearer token authentication")));
  }
}
