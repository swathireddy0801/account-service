# Account Service

Internal microservice that owns account state. Applies transactions and computes balances from
its own H2 database. It is not called directly by clients — only by the [Event Gateway](
https://github.com/YOUR_ORG/event-gateway), which is a separate service/repo.

It independently checks `eventId` for duplicates, so it stays correct even if the Gateway ever
retries an apply call. It does not share a database or process state with the Gateway; the two
only communicate over HTTP.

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
