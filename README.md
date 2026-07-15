# Account Service

Internal microservice that owns account state. Applies transactions and computes balances from
its own H2 database. It is not called directly by clients — only by the [Event Gateway](
https://github.com/swathireddy0801/event-gateway), which is a separate service/repo.

It independently checks `eventId` for duplicates, so it stays correct even if the Gateway ever
retries an apply call. It does not share a database or process state with the Gateway; the two
only communicate over HTTP.

## Security

The Account Service is an OAuth2 resource server for internal service-to-service calls only -
it's never called by end users. Every request except `/health` requires a valid JWT bearer token
signed with `JWT_INTERNAL_SECRET` (HS256), with an `internal:accounts` scope and an audience of
`account-service`. In practice only the Event Gateway (which mints these tokens for its own
outbound calls) should ever hold this secret.

**Set a real secret in every environment but local dev** - `application.yml` only has a dev-only
default:

```bash
export JWT_INTERNAL_SECRET="<at least 32 random bytes, matching event-gateway>"
```

**Getting a test token locally** (for calling this service directly, bypassing the Gateway):

```bash
curl -X POST http://localhost:8081/account-service/accounts/acct-1/transactions \
  -H "Authorization: Bearer $(python3 scripts/generate-test-token.py)" \
  -H "Content-Type: application/json" \
  -d '{"eventId":"evt-1","type":"CREDIT","amount":100,"currency":"USD","eventTimestamp":"2026-05-15T14:02:11Z"}'
```
```bash
curl -X GET  http://localhost:8081/account-service/accounts/acct-1/balance \
  -H "Authorization: Bearer $(python3 scripts/generate-test-token.py)"
```

## Observability

- **Structured logging**: JSON logs on stdout (see `logback-spring.xml`).
- **Health checks**: `GET /health` reports `status` (UP/DOWN based on DB connectivity) plus a
  `checks` breakdown.
- **Metrics**: Micrometer counters/timers (`account_service.transactions.applied/duplicate`) plus
  full Spring Boot Actuator metrics at `/actuator/metrics` and `/actuator/prometheus`.
- **Distributed tracing**: reads the `X-Trace-Id` header (set by the Gateway) into SLF4J MDC so
  logs can be correlated across services.

## Prerequisites

- Java 17+
- Maven 3.9+
- Docker & Docker Compose (optional)

## Running with Docker Compose

```bash
docker compose up --build
```

Exposes the service at http://localhost:8081.

## Running locally without Docker

```bash
mvn spring-boot:run
```

## Running the tests

```bash
mvn test
```
