# Payments Service — PlacetoPay Integration

Backend de procesamiento de pagos con PlacetoPay (Ecuador) construido con Spring Boot 4 y arquitectura Clean/Hexagonal.

## Stack

- **Java 21** + **Spring Boot 4.0.7**
- **PostgreSQL 16** — persistencia de dominio
- **Redis 7** — rate limiting + idempotencia
- **RabbitMQ 3** — eventos de dominio (async)
- **Resilience4j** — Circuit Breaker + Retry + Time Limiter
- **Flyway** — migraciones versionadas (9 migraciones)
- **SpringDoc OpenAPI** — documentacion API en `/swagger-ui.html`
- **Micrometer + Prometheus** — metricas en `/actuator/prometheus`
- **JWT** — autenticacion stateless
- **Testcontainers + WireMock** — tests de integracion

## Arquitectura

Patron Clean/Hexagonal por paquetes:

```
com.placetopay.payments
├── domain          # Entidades, value objects, ports (interfaces)
├── application     # Use cases (orquestacion de dominio)
├── infrastructure  # Adaptadores: JPA, Redis, RabbitMQ, PlacetoPay clients
└── api             # REST controllers, DTOs, GlobalExceptionHandler
```

## Endpoints REST

### Payment Sessions
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/payments/sessions` | Crear sesion de pago (simple, recurrente, dispersion, preautorizacion) |
| `GET` | `/api/v1/payments/sessions/{reference}` | Consultar sesion por referencia |
| `POST` | `/api/v1/payments/sessions/{reference}/cancel` | Cancelar sesion de pago |

### Transaction Actions
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/payments/transactions/{internalReference}/{action}` | Ejecutar accion sobre transaccion (`reverse`, `checkout`, `reauthorization`, `confirm`, `cancel`) |

### Token Collection
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/payments/collect` | Cobro con token (sin interaccion del usuario) |
| `POST` | `/api/v1/payments/tokens/{token}/invalidate` | Invalidar token de suscripcion |

### AutoPay
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/payments/autopays/sessions` | Crear sesion AutoPay (autorizacion de cobros recurrentes) |
| `GET` | `/api/v1/payments/autopays/{reference}` | Consultar AutoPay por referencia |
| `GET` | `/api/v1/payments/autopays` | Listar AutoPays con filtros (status, reference, dateFrom, dateTo) y paginacion |
| `POST` | `/api/v1/payments/autopays/{reference}/cancel` | Cancelar AutoPay |

### Webhooks
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/payments/webhooks/placetopay` | Recibir notificaciones de PlacetoPay (sin JWT, validacion por signature) |

### Authentication
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `POST` | `/api/v1/auth/login` | Autenticar y obtener JWT token (publico, sin JWT requerido) |

### Actuator
| Metodo | Path | Descripcion |
|--------|------|-------------|
| `GET` | `/actuator/health` | Health check |
| `GET` | `/actuator/prometheus` | Metricas Prometheus |
| `GET` | `/actuator/metrics` | Metricas Micrometer |

## Desarrollo Local

### Prerequisitos
- Java 21
- Maven 3.9+
- Docker + Docker Compose

### 1. Configurar variables de entorno
```bash
cp .env.example .env
# Editar .env con credenciales de PlacetoPay sandbox
```

### 2. Levantar infraestructura
```bash
docker-compose up -d postgres redis rabbitmq
```

### 3. Compilar y ejecutar
```bash
mvn clean compile
mvn spring-boot:run
```

La aplicacion inicia en `http://localhost:8080`.

### 4. Swagger UI
```
http://localhost:8080/swagger-ui.html
```

## Testing

```bash
# Tests unitarios + integracion (MockMvc + WireMock + Testcontainers)
mvn test

# Tests contra API real de PlacetoPay sandbox (requiere credenciales en .env)
$env:PLACETOPAY_LOGIN="..."; $env:PLACETOPAY_SECRET_KEY="..."; $env:PLACETOPAY_BASE_URL="https://checkout-test.placetopay.ec"
mvn test -Dtest=PlacetoPayClientIntegrationTest -Dsurefire.useFile=false

# Verificacion con JaCoCo (cobertura >= 80%)
mvn verify
```

## Despliegue con Docker

### Produccion con docker-compose.prod.yml

```bash
# 1. Crear .env con credenciales de produccion (ver .env.example)
cp .env.example .env
# Editar TODAS las variables — passwords son obligatorios (sin defaults debiles)

# 2. Construir y levantar
docker-compose -f docker-compose.prod.yml up -d --build

# 3. Verificar
curl http://localhost:8080/actuator/health
```

El archivo `docker-compose.prod.yml` incluye:
- **PostgreSQL 16** con healthcheck y volumen persistente
- **Redis 7** con maxmemory 256mb + eviction LRU + password obligatoria
- **RabbitMQ 3** con healthcheck, user/password obligatorios y volumen persistente
- **App** con perfil `prod`, healthcheck, depends_on service_healthy, red bridge `payments-net`
- **Passwords obligatorios** (`POSTGRES_PASSWORD:?`, `RABBITMQ_PASSWORD:?`, `REDIS_PASSWORD:?`) — sin defaults debiles

### Perfil de produccion (`application-prod.yml`)

El perfil `prod` activa las siguientes diferencias:
- **TLS/SSL configurable** — activar con `SERVER_SSL_ENABLED=true` + keystore, o detras de reverse proxy (nginx/ALB)
- **Flyway** `baseline-on-migrate: false` (DB limpia en prod)
- **Logging** level WARN, `com.placetopay` a INFO
- **Swagger UI** deshabilitado (seguridad)
- **Actuator** restringido — solo `health` (sin detalles) e `info`
- **PlacetoPay URLs** de produccion (`checkout.placetopay.ec`, `api.placetopay.com`)
- **Secrets obligatorios** — `JWT_SECRET`, `AUTH_USERNAME`, `AUTH_PASSWORD` sin defaults
- **SecurityConfig** protege `test.html`, Swagger, `/actuator/prometheus` y `/actuator/metrics` (requieren JWT)

### TLS/HTTPS en produccion

**Opcion A: Reverse proxy (recomendado)**
```bash
# nginx termina TLS, la app escucha HTTP en 8080
SERVER_SSL_ENABLED=false
# Configurar nginx con TLS 1.2/1.3 y proxy_pass a http://app:8080
```

**Opcion B: TLS directo en la app**
```bash
# Generar keystore PKCS12
keytool -genkeypair -alias payments -keyalg RSA -keysize 2048 \
  -validity 365 -storetype PKCS12 -keystore keystore.p12

# Configurar env vars
SERVER_SSL_ENABLED=true
SSL_KEYSTORE_PATH=classpath:keystore.p12
SSL_KEYSTORE_PASSWORD=your-keystore-password
SERVER_PORT=8443
```

### Dockerfile multi-stage
- **Stage 1:** Maven build con dependency caching + layered jar extraction
- **Stage 2:** JRE 21 runtime con usuario non-root (`appuser`), curl para healthcheck
- **JAVA_OPTS:** `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError`
- **Entrypoint:** `exec java` (PID 1 = Java, graceful shutdown)

## Variables de Entorno

Ver `.env.example` para la lista completa. Variables clave:

| Variable | Default | Descripcion |
|----------|---------|-------------|
| `PLACETOPAY_LOGIN` | — | Login de PlacetoPay (obligatorio) |
| `PLACETOPAY_SECRET_KEY` | — | Secret key de PlacetoPay (obligatorio) |
| `PLACETOPAY_BASE_URL` | `https://checkout-test.placetopay.ec` | URL base Checkout API |
| `PLACETOPAY_AUTOPAY_BASE_URL` | `https://api-test.placetopay.com` | URL base AutoPay API |
| `PLACETOPAY_TIME_EXPIRATION` | `15` | Expiracion de sesion (minutos) |
| `JWT_SECRET` | `change-me-in-production` | Secret JWT (cambiar en produccion) |
| `AUTH_USERNAME` | — | Usuario para login (POST /api/v1/auth/login) |
| `AUTH_PASSWORD` | — | Password para login (cambiar en produccion) |
| `POSTGRES_URL` | `jdbc:postgresql://localhost:5432/placetopay` | URL JDBC PostgreSQL |
| `POSTGRES_USER` | `placetopay` | Usuario PostgreSQL |
| `POSTGRES_PASSWORD` | `placetopay` | Password PostgreSQL (obligatorio en prod) |
| `REDIS_HOST` | `localhost` | Host Redis |
| `RABBITMQ_HOST` | `localhost` | Host RabbitMQ |
| `RABBITMQ_USER` | `guest` | Usuario RabbitMQ |
| `RABBITMQ_PASSWORD` | `guest` | Password RabbitMQ (obligatorio en prod) |
| `RATE_LIMIT_MAX_REQUESTS` | `10` | Max requests por ventana (webhook) |
| `RATE_LIMIT_WINDOW_SECONDS` | `60` | Ventana de rate limiting (segundos) |

## Eventos de Dominio (RabbitMQ)

Exchange topic `payments.events` con 5 queues:
- `payment.events` — eventos de pago
- `subscription.events` — eventos de suscripcion
- `autopay.events` — eventos de AutoPay
- `transaction.events` — eventos de transacciones
- `all.events` — catch-all (recibe todos)

Eventos publicados: `PaymentApproved`, `PaymentRejected`, `SubscriptionCreated`, `AutopayRegistered`, `TransactionReversed`, `RefundProcessed`.

## Observabilidad

- **Metricas Prometheus:** `/actuator/prometheus` (6 custom meters: sessions created, collect, autopay, transactions, webhooks)
- **Audit log:** Tabla `api_audit_log` registra requests/responses con redaction de secrets
- **Logging estructurado:** ECS JSON con traceId/spanId automatico
- **Rate limiting:** Redis fixed-window en webhook endpoint (429 Problem Details)

## Base de Datos

9 migraciones Flyway versionadas:

| Migracion | Tabla |
|-----------|-------|
| V1 | `payment_session` |
| V2 | `payment_transaction` |
| V3 | `webhook_log` |
| V4 | `recurring_dispersion` (alter session) |
| V5 | `transaction_action` |
| V6 | `payment_subscription` |
| V7 | `token_collect` |
| V8 | `payment_autopay` |
| V9 | `api_audit_log` |

## Seguridad

- Autenticacion JWT en todos los endpoints excepto webhook, auth/login y actuator health
- Endpoint `POST /api/v1/auth/login` emite JWT tokens (credenciales via env vars)
- Webhook valida signature PlacetoPay (SHA-256 o SHA-1 legacy, sin JWT)
- Secrets via variables de entorno — nunca en codigo
- Rate limiting en webhook (Redis fixed-window, 429 Problem Details)
- Audit log redacta `tranKey` y tokens sensibles antes de persistir
- TLS 1.2+ requerido para comunicacion con PlacetoPay
- Perfil `prod`: Swagger UI, test.html y actuator metrics protegidos con JWT
- Perfil `prod`: `JWT_SECRET`, `AUTH_USERNAME`, `AUTH_PASSWORD` obligatorios (sin defaults)
- Health indicator custom para PlacetoPay (`/actuator/health` incluye `placetopay`)

## CI/CD

Pipeline de GitHub Actions (`.github/workflows/ci-cd.yml`):
1. **Verify** — `mvn clean verify` con JaCoCo coverage check (>= 80%)
2. **Docker** — Build y push a GitHub Container Registry (rama `main` solo)
3. **Security** — Trivy vulnerability scan (CRITICAL/HIGH) + SARIF upload
