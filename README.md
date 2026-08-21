# Payments Service — PlacetoPay Integration

Backend de procesamiento de pagos con PlacetoPay (Spring Boot + Docker Compose).

## Stack
- Java 21 + Spring Boot 4.0.7
- PostgreSQL 16, Redis 7, RabbitMQ 3
- Clean/Hexagonal Architecture
- Flyway migrations
- Resilience4j (Circuit Breaker + Retry)
- SpringDoc OpenAPI
- Micrometer + Prometheus

## Estructura
Proyecto en fase de diseño. Ver blueprint en framework JCBV-SkyNet.

## Desarrollo
```bash
# Levantar infraestructura
docker-compose up -d postgres redis rabbitmq

# Compilar
mvn clean compile

# Tests
mvn test
```
