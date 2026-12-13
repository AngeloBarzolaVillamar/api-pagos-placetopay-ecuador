# API de pagos con PlacetoPay en Java y Spring Boot (Ecuador)

API REST para integrar la pasarela de pagos PlacetoPay (Checkout y AutoPay) en aplicaciones de Ecuador. Permite crear y consultar sesiones de pago, recibir webhooks, gestionar cobros con token y registrar el estado de las transacciones. Está construida con Java 21, Spring Boot 4 y PostgreSQL.

**English:** REST payment API for PlacetoPay Checkout and AutoPay in Ecuador, built with Java and Spring Boot.

Este es un proyecto de integración independiente. Para comunicarse con PlacetoPay se necesitan credenciales propias del proveedor; este repositorio no incluye credenciales reales.

[Funcionalidades](#funcionalidades) · [Inicio rápido](#inicio-rápido) · [Ejemplo de uso](#ejemplo-de-uso) · [Endpoints](#endpoints-rest) · [Configuración](#configuración) · [Pruebas](#pruebas) · [Producción](#despliegue-en-producción)

## Funcionalidades

- **Checkout:** sesiones de pago simple, recurrente, con dispersión, suscripción o preautorización (`checkin`).
- **Seguimiento:** consulta por referencia, actualización de estados pendientes y cancelación de sesiones pendientes.
- **AutoPay:** creación, consulta, listado y cancelación de autorizaciones de cobro recurrente.
- **Tokenización:** cobro con token de suscripción e invalidación de tokens.
- **Webhooks:** recepción de notificaciones de PlacetoPay con verificación de firma.
- **Persistencia y operación:** PostgreSQL con Flyway, Redis para idempotencia y límites de solicitudes, RabbitMQ para eventos, métricas con Micrometer y Prometheus.
- **Seguridad:** autenticación JWT para los endpoints protegidos y manejo de errores con Problem Details.

El flujo principal es: tu aplicación solicita una sesión → el servicio consulta PlacetoPay → devuelve `processUrl` → el comprador completa el checkout → el servicio recibe la notificación y actualiza el estado.

## Tecnologías y arquitectura

| Componente | Uso |
| --- | --- |
| Java 21 y Spring Boot 4.0.7 | API REST y lógica de aplicación |
| PostgreSQL 16 y Flyway | Datos y migraciones |
| Redis 7 | Idempotencia y rate limiting |
| RabbitMQ 3 | Publicación de eventos |
| Resilience4j | Reintentos y circuit breaker para llamadas al proveedor |
| SpringDoc OpenAPI | Documentación interactiva en desarrollo |
| Testcontainers y WireMock | Pruebas de integración |

El código se organiza en `domain` (modelos y puertos), `application` (casos de uso), `infrastructure` (adaptadores de persistencia, Redis, RabbitMQ y PlacetoPay) y `api` (controladores y DTO).

## Inicio rápido

### Requisitos

- Java 21
- Maven 3.9 o superior
- Docker con Docker Compose
- Credenciales de **sandbox** de PlacetoPay para probar operaciones contra el proveedor

### 1. Configurar el entorno

~~~bash
cp .env.example .env
~~~

Edita `.env` y reemplaza todos los valores de ejemplo que representen usuarios, contraseñas o claves. Para usar Checkout o AutoPay en sandbox, configura `PLACETOPAY_LOGIN` y `PLACETOPAY_SECRET_KEY` con tus credenciales. El archivo `.env` está excluido de Git.

### 2. Iniciar PostgreSQL, Redis y RabbitMQ

~~~bash
docker compose up -d postgres redis rabbitmq
~~~

### 3. Cargar variables e iniciar la API

Spring Boot no carga `.env` automáticamente cuando se ejecuta con Maven. En **PowerShell**:

~~~powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
    [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
  }
}
mvn spring-boot:run
~~~

En **Bash**:

~~~bash
while IFS= read -r line || [ -n "$line" ]; do
  case "$line" in ''|'#'*) continue ;; esac
  export "$line"
done < .env
mvn spring-boot:run
~~~

La API estará en `http://localhost:8080`. Comprueba `http://localhost:8080/actuator/health` y, en desarrollo, abre `http://localhost:8080/swagger-ui.html`.

## Ejemplo de uso

Los valores entre `< >` son marcadores; usa tus variables locales. La creación de una sesión requiere credenciales válidas de PlacetoPay.

### 1. Obtener un JWT

~~~bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"<AUTH_USERNAME>","password":"<AUTH_PASSWORD>"}'
~~~

La respuesta incluye `token`, `tokenType` y `expiresIn`. El inicio de sesión usa `AUTH_USERNAME` y `AUTH_PASSWORD` configurados en el servidor.

### 2. Crear una sesión de pago

~~~bash
curl -X POST http://localhost:8080/api/v1/payments/sessions \
  -H "Authorization: Bearer <JWT>" \
  -H "Content-Type: application/json" \
  -d '{
    "reference": "pedido-ejemplo-001",
    "currency": "USD",
    "amount": 10.50,
    "description": "Pedido de ejemplo",
    "returnUrl": "https://example.com/pagos/retorno",
    "cancelUrl": "https://example.com/pagos/cancelado",
    "ipAddress": "127.0.0.1",
    "userAgent": "ejemplo-readme",
    "locale": "es_EC"
  }'
~~~

La respuesta `201 Created` incluye `requestId`, `reference`, `status` y `processUrl`. Redirige al comprador a `processUrl` y consulta el resultado por referencia o procesa el webhook.

### 3. Consultar el estado

~~~bash
curl -H "Authorization: Bearer <JWT>" \
  http://localhost:8080/api/v1/payments/sessions/pedido-ejemplo-001
~~~

Si la sesión aún está pendiente, el servicio consulta su estado en PlacetoPay antes de responder.

## Endpoints REST

| Método | Ruta | Función |
| --- | --- | --- |
| `POST` | `/api/v1/auth/login` | Obtener un JWT |
| `POST` | `/api/v1/payments/sessions` | Crear sesión de Checkout |
| `GET` | `/api/v1/payments/sessions/{reference}` | Consultar sesión |
| `POST` | `/api/v1/payments/sessions/{reference}/cancel` | Cancelar sesión pendiente |
| `POST` | `/api/v1/payments/transactions/{internalReference}/{action}` | Ejecutar acción sobre transacción |
| `POST` | `/api/v1/payments/collect` | Cobrar con token |
| `POST` | `/api/v1/payments/tokens/{token}/invalidate` | Invalidar token |
| `POST` | `/api/v1/payments/autopays/sessions` | Crear sesión AutoPay |
| `GET` | `/api/v1/payments/autopays/{reference}` | Consultar AutoPay |
| `GET` | `/api/v1/payments/autopays` | Listar AutoPays |
| `POST` | `/api/v1/payments/autopays/{reference}/cancel` | Cancelar AutoPay |
| `POST` | `/api/v1/payments/webhooks/placetopay` | Recibir notificación del proveedor |
| `GET` | `/actuator/health` | Estado de la aplicación |

Los endpoints de pagos requieren `Authorization: Bearer <JWT>`. El login, el webhook y `/actuator/health` no requieren JWT. Consulta Swagger UI en el perfil de desarrollo para los esquemas completos de solicitud y respuesta.

Las acciones disponibles para una transacción son `reverse`, `checkout`, `reauthorization`, `confirm` y `cancel`. Las migraciones Flyway `V1` a `V9` crean las tablas de sesiones, transacciones, webhooks, suscripciones, AutoPay y auditoría.

## Configuración

El catálogo de variables está en [`.env.example`](.env.example). Las más importantes son:

| Variable | Propósito |
| --- | --- |
| `PLACETOPAY_LOGIN`, `PLACETOPAY_SECRET_KEY` | Autenticación con PlacetoPay |
| `PLACETOPAY_BASE_URL`, `PLACETOPAY_AUTOPAY_BASE_URL` | URLs de Checkout y AutoPay; el ejemplo apunta a sandbox |
| `JWT_SECRET` | Firma de los JWT emitidos por este servicio |
| `AUTH_USERNAME`, `AUTH_PASSWORD` | Credenciales del endpoint de login |
| `POSTGRES_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Conexión a PostgreSQL |
| `REDIS_HOST`, `REDIS_PASSWORD` | Redis e idempotencia |
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | Broker de eventos |
| `RATE_LIMIT_MAX_REQUESTS`, `RATE_LIMIT_WINDOW_SECONDS` | Límite de solicitudes al webhook |

No subas `.env`, certificados ni almacenes de claves al repositorio. Los valores conocidos de desarrollo incluidos en el ejemplo o en `docker-compose.yml` no deben utilizarse en un servidor público.

## Pruebas

~~~bash
mvn test
mvn verify
~~~

`mvn verify` incluye la comprobación de cobertura JaCoCo configurada en [`pom.xml`](pom.xml). Las pruebas con Testcontainers necesitan Docker. La prueba contra la API real de sandbox solo se habilita cuando el proceso tiene `PLACETOPAY_LOGIN` y `PLACETOPAY_SECRET_KEY` con valores no vacíos; ejecútala únicamente con credenciales de prueba válidas. En `.env.example` ambas variables están vacías.

## Despliegue en producción

El archivo [`docker-compose.prod.yml`](docker-compose.prod.yml) levanta PostgreSQL, Redis, RabbitMQ y la aplicación con el perfil `prod`. Requiere configurar las contraseñas de infraestructura, `JWT_SECRET`, `AUTH_USERNAME`, `AUTH_PASSWORD` y las credenciales del proveedor en un `.env` privado.

~~~bash
docker compose -f docker-compose.prod.yml up -d --build
curl http://localhost:8080/actuator/health
~~~

Este Compose publica la API en el puerto configurado y no incluye un proxy TLS. Antes de exponerla a Internet, configura HTTPS y controla el acceso a la infraestructura. El perfil `prod` deshabilita Swagger UI y limita Actuator a `health` e `info`.

## Seguridad y observabilidad

- JWT protege las operaciones de pagos. El webhook valida la firma enviada por PlacetoPay.
- Redis aplica límites de solicitudes al webhook y ayuda a evitar sesiones duplicadas.
- El interceptor de auditoría registra solicitudes y respuestas hacia el proveedor. En las solicitudes redacta `tranKey` y tokens de suscripción; revisa la retención y el tratamiento de los datos de pago antes de operar con datos reales.
- Los eventos de dominio se publican en RabbitMQ; las métricas de aplicación se exponen mediante Actuator en el perfil de desarrollo.
- `docker-compose.yml` y los valores por defecto de desarrollo usan credenciales conocidas. No los uses para un despliegue público.

El flujo de GitHub Actions ejecuta `mvn clean verify` en `master` y en pull requests. La publicación de la imagen en GitHub Container Registry y su análisis con Trivy se ejecutan manualmente mediante `workflow_dispatch` desde `master`.

## Estructura del proyecto

~~~text
src/
├── main/java/com/placetopay/payments/
│   ├── api/
│   ├── application/
│   ├── domain/
│   └── infrastructure/
├── main/resources/db/migration/   # Migraciones Flyway
└── test/                          # Pruebas unitarias y de integración
~~~

## Licencia y contribuciones

Este proyecto se publica bajo la [licencia MIT](LICENSE). Puedes proponer mejoras y correcciones mediante issues y pull requests.
