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

## Known Gaps & Design Decisions

Flagging these proactively rather than leaving them for the reviewer to find — happy to
discuss any of them in more depth. (Some overlap with the Event Gateway's README since a few
of these are shared architectural trade-offs.)

1. **`docker-compose.yml` only starts this service, not both.** The spec asks for one compose
   file that brings up the whole system. This repo and the Gateway repo each ship their own
   compose file, on the assumption they're separate submissions rather than one monorepo. If
   they were combined into one repo I'd replace both with a single root `docker-compose.yml`
   that puts both services on one Docker network and lets them address each other by service
   name instead of `host.docker.internal`.

2. **Idempotency check has a TOCTOU race under concurrent duplicate calls.**
   `findByEventId(...)` followed by `save(...)` isn't atomic, so two near-simultaneous calls
   with the same `eventId` can both pass the check before either commits. The unique
   constraint on `eventId` (`uk_event_id`) means the account balance can never actually be
   double-applied — that data-correctness guarantee holds regardless. What's missing is that
   the losing request currently surfaces as a generic `500` instead of being caught and
   turned into the same "here's the existing transaction" response the normal duplicate path
   returns. This matters more here than it would in a lower-stakes service, since the whole
   point of this exercise is duplicate delivery — it's the one gap I'd prioritize fixing
   first if given more time.

3. **JWT auth wasn't requested by the spec.** This service validates a bearer token on every
   request except `/health`, minted only by the Gateway (see Security section above). I added
   it because this service holds account balances and calling it with zero auth felt wrong to
   ship, but it does mean `JWT_INTERNAL_SECRET` has to be set (and kept in sync with the
   Gateway's copy) before either service will start cleanly. It's isolated to
   `SecurityConfig`/`JwtDecoderConfig` and can be removed without affecting the
   idempotency/balance logic if that's preferred.

4. **No cross-check that a resubmitted `eventId` has the same payload as the original.** A
   duplicate `eventId` with a different `amount` or `type` is accepted silently and the
   original transaction is returned unchanged. That satisfies the spec's idempotency
   requirement (no double-apply, no balance drift), but a stricter API might reject a
   mismatched resubmission with `409 Conflict` rather than staying silent about it.
