package com.placetopay.payments;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test — verifies the Spring Boot application context loads successfully
 * with the test profile (H2, no Redis/RabbitMQ).
 */
@SpringBootTest
@ActiveProfiles("test")
class PaymentsServiceApplicationTest {

  @Test
  @DisplayName("application context loads successfully")
  void contextLoads() {
    assertNotNull(PaymentsServiceApplication.class);
  }

  @Test
  @DisplayName("main method does not throw during class loading")
  void mainClassIsLoadable() {
    assertDoesNotThrow(() -> Class.forName("com.placetopay.payments.PaymentsServiceApplication"));
  }
}
