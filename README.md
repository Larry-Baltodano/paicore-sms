# PAiCore SMS Gateway

Technical assessment solution for PAiCore Technology.

An HTTP-to-SMPP messaging gateway that receives SMS submission requests
over HTTP, processes them asynchronously with Java Virtual Threads, sends
them over SMPP v3.4, and persists one CDR per submission in PostgreSQL.

## Features

- **`POST /api/v1/messages`**: validates the request, persists a CDR in
  `PENDING`, returns `202 Accepted` with a `messageId`, and submits the SMS
  asynchronously.
- **`GET /api/v1/cdrs`**: queries CDRs by date range, `messageId`, and
  `status`, with pagination.
- **Async submission** on Java Virtual Threads, with a configurable
  concurrency limit.
- **SMPP v3.4** (jSMPP 3.0.0): single shared session, `bind_transceiver`,
  `submit_sm` / `submit_sm_resp`, `unbind` on shutdown.
- **Automatic SMPP reconnection** with a configurable interval (single
  thread, no simultaneous attempts).
- **PostgreSQL 17** with **Flyway** migrations.
- **RFC 9457** errors (`application/problem+json`).
- **OpenAPI 3 / Swagger UI** at `/swagger-ui.html`.
- **Spring Boot Actuator** health endpoint.
- **Docker Compose** with PostgreSQL, the SMPP simulator, and the app.

## Stack

- **Java 25** (Temurin JDK 25.0.3)
- **Spring Boot 3.5.16** (Spring MVC, Spring Data JPA)
- **Maven** via wrapper (`./mvnw`, Maven 3.10.2 from Apache)
- **PostgreSQL 17**
- **jSMPP 3.0.0** (SMPP v3.4)
- **Flyway** (managed by Spring Boot BOM)
- **springdoc-openapi 2.8.x** (OpenAPI 3 / Swagger UI)
- **JUnit 5**, **Mockito**, **MockMvc**
- **Spring Boot Actuator**, **Logback**
- **Docker** & **Docker Compose**

## Requirements

- Java 25 (`java -version` and `javac -version` must both report `25.x`)
- Docker and Docker Compose v2
- Maven Wrapper (included; no local Maven install needed)

### Verify the Java toolchain

`./mvnw` uses the JDK pointed to by `JAVA_HOME`. If `./mvnw -version` shows
an older runtime (e.g. 21), set `JAVA_HOME` to a JDK 25 before building:

```bash
export JAVA_HOME=/path/to/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
```

On Fedora, `java-25-openjdk` is a JRE without `javac`; use a full JDK 25
(e.g. `java-25-temurin-jdk`).

## Quick start (Docker Compose)

The whole stack (app + PostgreSQL + SMPP simulator) runs with one command:

```bash
cp .env.example .env       # edit if needed (defaults work for local dev)
docker compose up -d --build
docker compose ps          # wait for paicore-sms to be (healthy)
```

Then:

```bash
# Health
curl -s http://localhost:8080/actuator/health
# → {"status":"UP"}

# Send an SMS
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"PAiCore","destinationAddress":"50500000000","message":"Hello"}'

# Query CDRs
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z" | jq
```

- App health: <http://localhost:8080/actuator/health>
- OpenAPI / Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- SMPP simulator dashboard: <http://localhost:8088>

Stop the stack:

```bash
docker compose down          # keep the PostgreSQL volume
docker compose down -v       # also delete the database volume
```

## Development (run the app from the IDE)

With PostgreSQL and the simulator running in Docker:

```bash
docker compose up -d postgres smpp-simulator
./mvnw spring-boot:run
# or run PaicoreSmsApplication from IntelliJ
```

The app uses `localhost:5432` and `localhost:2775` (from `application.yml`
defaults). The `.env` file is **not** read by IntelliJ; the defaults are
sufficient for local development.

## Configuration

Configuration is via `src/main/resources/application.yml` with
environment-variable overrides. See `.env.example` for a template.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/paicore` | JDBC URL |
| `DB_USERNAME` | `paicore` | DB user |
| `DB_PASSWORD` | `paicore` | DB password |
| `SERVER_PORT` | `8080` | HTTP port |
| `SMPP_HOST` | `localhost` | SMPP server host |
| `SMPP_PORT` | `2775` | SMPP server port |
| `SMPP_SYSTEM_ID` | `paicore` | SMPP system_id |
| `SMPP_PASSWORD` | `password` | SMPP password |
| `SMPP_CONNECTION_TIMEOUT_MS` | `10000` | SMPP bind timeout |
| `SMPP_SUBMIT_TIMEOUT_MS` | `10000` | SMPP submit timeout |
| `SMPP_RECONNECT_INTERVAL_MS` | `10000` | SMPP reconnection attempt interval |
| `SUBMISSION_CONCURRENCY_LIMIT` | `20` | Max simultaneous submissions |
| `SUBMISSION_SHUTDOWN_TIMEOUT_SECONDS` | `30` | Graceful shutdown timeout |

**Never commit the real `.env`.** Only `.env.example` is versioned.

## API

### `POST /api/v1/messages`

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"PAiCore","destinationAddress":"50500000000","message":"Welcome"}'
```

`202 Accepted`:

```json
{ "messageId": "9fe01fc3-2c6a-414e-9121-e2d19e4ac401" }
```

Invalid request: `400 Bad Request` with `application/problem+json` and
per-field errors.

### `GET /api/v1/cdrs`

```bash
curl "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&page=0&size=20"
```

| Parameter | Required | Description |
|---|---|---|
| `from` | yes | Start of range, inclusive, ISO-8601 UTC |
| `to` | yes | End of range, exclusive, ISO-8601 UTC |
| `messageId` | no | Filter by message UUID |
| `status` | no | `SUBMITTED` or `FAILED` |
| `page` | no | Zero-based page (default 0) |
| `size` | no | Page size (default 20, max 100) |

Invalid parameters return `400` with `application/problem+json`.

Full examples: see [`docs/api-examples.md`](docs/api-examples.md) or import
[`docs/postman/paicore-sms.postman_collection.json`](docs/postman/paicore-sms.postman_collection.json).

### OpenAPI / Swagger UI

The API is documented with OpenAPI 3 and served by springdoc:

- **Swagger UI**: <http://localhost:8080/swagger-ui.html>
- **OpenAPI JSON**: <http://localhost:8080/v3/api-docs>

The documentation includes endpoint summaries, request/response schemas,
validation rules, and the RFC 9457 error format. In production, disable
the endpoints with:

```yaml
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

## Errors

All errors follow [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)
(`application/problem+json`) with an additional `errors` map for per-field
validation details.

## Virtual Threads and concurrency

- **Where Virtual Threads are used:** the `POST /api/v1/messages` endpoint
  returns `202 Accepted` immediately after persisting a `PENDING` CDR. The
  SMPP submission is executed by a task running on a virtual thread
  (`Executors.newVirtualThreadPerTaskExecutor()` in `AsyncConfig`).
- **Why:** the SMPP submission is a blocking I/O operation (socket). Virtual
  threads allow hundreds of concurrent submissions without the memory cost
  of platform threads. The VT is unmounted from the carrier thread while
  blocked, so the JVM can serve many submissions with few carrier threads.
- **Concurrency limit:** `submission.concurrency-limit` (default 20) is
  enforced by a `Semaphore`. It limits how many submissions are being
  processed simultaneously, protecting system capacity.
- **Shared resource protection:** a single `SMPPSession` is shared by all
  submissions (required by the assessment). It is protected by a fair
  `ReentrantLock` in `SmppClient`, because SMPP is a stateful protocol over
  a single TCP connection and jSMPP does not guarantee thread-safe
  concurrent submits. Only one task uses the session at a time; the rest
  wait on the lock (as virtual threads, so no carrier thread is blocked).
- **Two distinct mechanisms:** the `Semaphore` limits how many submissions
  are active (capacity), the `ReentrantLock` serializes access to the single
  SMPP session (protocol correctness). They are independent on purpose.
- **Orderly shutdown:** `AsyncConfig.shutdownExecutor()` stops accepting new
  tasks, waits up to `submission.shutdown-timeout-seconds` (default 30) for
  in-flight tasks, then forces shutdown. `SmppSessionManager.shutdown()`
  (via `@PreDestroy`) sends `unbind` and closes the session. Every accepted
  request ends with a CDR: if a task is interrupted during shutdown, its CDR
  is marked `FAILED` with `"Interrupted during processing (app shutting down)"`.

## SMPP reconnection

The application automatically reconnects to the SMSC if the session is lost:

- A single-thread `ScheduledExecutorService` polls every
  `smpp.reconnect-interval-ms` (default 10 000 ms).
- If the session is not bound, it attempts `connectAndBind`.
- An `AtomicBoolean` guard (`reconnecting`) ensures **no simultaneous
  reconnect attempts** (the scheduler is single-threaded; the flag is
  defensive for future extensions).
- The application starts even if the SMSC is down. Submissions during
  downtime end with a `FAILED` CDR (`"SMPP session is not bound"`), and
  recover automatically when the SMSC comes back.
- On shutdown, a `shutdownRequested` flag stops the scheduler before
  `unbind`, so no reconnect attempts run during shutdown.

## Database

- Migrations are managed by **Flyway** under
  `src/main/resources/db/migration/`.
- `V1__create_cdr_table.sql` creates the `cdr` table with indexes and a
  `status` CHECK constraint (`PENDING`, `SUBMITTED`, `FAILED`).
- JPA `ddl-auto` is set to `validate`; the schema is owned by Flyway.

Inspect the schema:

```bash
docker exec -it paicore-postgres psql -U paicore -d paicore -c "\d cdr"
docker exec -it paicore-postgres psql -U paicore -d paicore -c \
  "SELECT version, description, success FROM flyway_schema_history;"
```

## Build and test

```bash
./mvnw clean verify
```

This runs the full unit/integration test suite (12 tests):

| Test class | Tests | Covers |
|---|---|---|
| `MessageControllerTest` | 2 | Valid/invalid POST (web layer) |
| `CdrControllerTest` | 6 | CDR query, invalid params (web layer) |
| `CdrRepositoryTest` | 2 | JPQL filters, pagination, ordering (H2) |
| `MessageSubmissionServiceTest` | 2 | Async submission success/failure (mocked SMPP) |

Acceptance evidence (scenarios, commands, outputs): see
[`docs/acceptance/EVIDENCE.md`](docs/acceptance/EVIDENCE.md).

Concurrent test script:

```bash
./scripts/concurrent-test.sh 100
```

## SMPP traffic capture

The SMPP exchange (`bind_transceiver`, `submit_sm`, `submit_sm_resp`,
`deliver_sm`) is captured in
[`docs/traffic-capture/smpp-capture.pcapng`](docs/traffic-capture/smpp-capture.pcapng)
(open with Wireshark). See
[`docs/traffic-capture/README.md`](docs/traffic-capture/README.md) for what
the capture shows and how the `submit_sm` relates to its CDR.

## Project structure

```
src/main/java/com/paicore/sms/
├── config/         # AsyncConfig (VTs, Semaphore), SmppProperties, OpenApiConfig
├── controller/     # MessageController, CdrController
├── dto/            # SendMessageRequest/Response, CdrResponse
├── entity/         # CdrEntity, CdrStatus
├── exception/      # GlobalExceptionHandler (RFC 9457)
├── repository/     # CdrRepository
├── service/        # MessageSubmissionService, CdrQueryService
└── smpp/           # SmppClient, SmppSessionManager, SmppResult
```

## Technical decisions

- **Monolith modular**: two endpoints, one shared SMPP session, one team.
  Microservices would add operational cost without benefit.
- **Public repository** per PAiCore confirmation (email), although the
  technical document initially mentioned private.
- **No Lombok**: `record` for DTOs and explicit getters/setters for
  entities. Avoids Java 25 compatibility risk.
- **Maven Wrapper** (`./mvnw`) instead of system `mvn`: guarantees Maven
  3.10.2 from Apache and respects `JAVA_HOME` strictly.
- **CDR `PENDING` is an internal technical state**: it guarantees that every
  accepted request has a traceable CDR even if the process dies before the
  SMPP response. The API exposes it in responses but the `status` filter
  only accepts `SUBMITTED` or `FAILED`, per the assessment.
- **`message_text` is stored in the CDR** for traceability and correlation
  with the `.pcapng` capture. It is not required by the assessment but does
  not violate the contract.
- **`@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`**: stable
  JSON contract for `Page<T>`, avoiding the Spring warning about `PageImpl`.
- **OpenAPI 3 via springdoc**: the API is documented with `springdoc-openapi`
  and served at `/swagger-ui.html`. In production, disable it via
  `springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false`.
- **Single-thread reconnect scheduler**: ensures no simultaneous reconnect
  attempts. The `AtomicBoolean` guard is defensive for future extensions.
- **No authentication**: out of scope per the assessment.
- **No delivery receipts (DLRs)**: out of scope. The app accepts `deliver_sm`
  (responds `EsmeRok`) and discards it.

## Difficulties encountered and known limitations

- **Java toolchain on Fedora**: `java-25-openjdk` is a JRE without `javac`.
  Maven (`mvn`) runs on it, but the compiler plugin falls back to the
  JDK 21 `javac` in `PATH`, causing `release version 25 not supported`.
  Fix: set `JAVA_HOME` to a full JDK 25 (e.g. `java-25-temurin-jdk`) and use
  `./mvnw`. Documented in the README.
- **jSMPP thread-safety**: jSMPP does not guarantee thread-safe concurrent
  `submit_sm` on a single session. The app serializes submits with a fair
  `ReentrantLock`. This is a documented limitation of the library, not of
  the app.
- **No delivery receipt processing**: DLRs (`deliver_sm`) are accepted and
  discarded. `SUBMITTED` means "the SMSC accepted the message", not
  "delivered to the phone".
- **Test coverage**: the 5 acceptance scenarios are covered by 12 automated
  tests (scenarios 1, 2, 5) plus documented manual evidence for scenarios
  3 and 4 (simulator stopped, 100 concurrent), which require external
  infrastructure. Integration tests with Testcontainers are a planned
  bonus, not implemented.
- **No Prometheus metrics**: not implemented (optional bonus). The Actuator
  health endpoint is exposed.
- **No Flutter client**: the optional Flutter client (bonus) is delivered
  in a separate repository. The assessment's mandatory scope is complete
  without it.

## License

Internal technical assessment — not for redistribution.