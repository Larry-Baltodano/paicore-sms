# PAiCore SMS Gateway

**HTTP-to-SMPP Messaging Gateway**

A Java-based messaging gateway developed as part of the technical assessment for **PAiCore Technology**.

The application receives SMS submission requests over HTTP, validates and persists them, processes submissions asynchronously using Java Virtual Threads, sends messages through SMPP v3.4, and records the outcome of each submission in PostgreSQL using Call Detail Records (CDRs).

> **Project status: Work in Progress**

| Phase | Description | Status |
|---|---|---|
| 1 | Project skeleton and initial configuration | ✅ Completed |
| 2 | Docker Compose, PostgreSQL 17, SMPP simulator and Flyway | ✅ Completed |
| 3 | REST API, validation, RFC 9457 errors and CDR persistence | ✅ Completed |
| 4 | SMPP integration using jSMPP | ⏳ Pending |
| 5 | Asynchronous submission with Virtual Threads | ⏳ Pending |
| 6 | CDR final states (`SUBMITTED` / `FAILED`) | ⏳ Pending |
| 7 | Acceptance and concurrency tests | ⏳ Pending |
| 8 | Traffic capture, documentation and Postman collection | ⏳ Pending |

---

## Table of Contents

- [Technology Stack](#technology-stack)
- [Requirements](#requirements)
- [Java Toolchain Configuration](#java-toolchain-configuration)
- [Project Structure](#project-structure)
- [Configuration](#configuration)
- [Running the Application](#running-the-application)
- [API Reference](#api-reference)
    - [Submit SMS](#1-submit-sms)
    - [Query CDRs](#2-query-cdrs)
    - [Error Handling](#error-handling)
- [Database](#database)
- [Build and Testing](#build-and-testing)
- [Architecture and Technical Decisions](#architecture-and-technical-decisions)
- [Known Limitations](#known-limitations)
- [License](#license)

---

## Technology Stack

| Technology | Version / Details |
|---|---|
| Java | 25 (Temurin JDK 25.0.3) |
| Spring Boot | 3.5.16 |
| Spring MVC | REST API |
| Spring Data JPA | Persistence |
| Maven | 3.10.2 via Maven Wrapper |
| PostgreSQL | 17 |
| jSMPP | 3.0.0 |
| SMPP | Version 3.4 |
| Flyway | 11 (managed by Spring Boot BOM) |
| JUnit | JUnit 5 |
| Spring Boot Actuator | Application health monitoring |
| Logback | Application logging |
| Docker | Docker Compose v2 |

---

## Requirements

Before running the application, ensure the following tools are available:

- Java 25 JDK.
- Docker Engine.
- Docker Compose v2.
- Git.

Maven does not need to be installed globally. The project includes the Maven Wrapper (`./mvnw`).

### Java Toolchain Configuration

Verify your installed Java version:

```bash
java -version
javac -version
```

Both commands must report Java 25.

**Fedora users:** The `java-25-openjdk` package may provide only the JRE, without the Java compiler (`javac`). Install a full JDK 25 distribution if necessary, for example:

```bash
sudo dnf install java-25-temurin-jdk
```

Verify the installation:

```bash
java -version
javac -version
```

The Maven Wrapper uses the Java installation referenced by `JAVA_HOME`.

If necessary, configure it explicitly:

```bash
export JAVA_HOME=/path/to/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
```

Check the Maven runtime:

```bash
./mvnw -version
```

The output should report Java 25.

---

## Project Structure

```text
paicore-sms/
├── .mvn/
│   └── wrapper/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/paicore/sms/
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/
│   │           └── migration/
│   └── test/
│       ├── java/
│       └── resources/
│           └── application.yml
├── .env.example
├── .gitattributes
├── .gitignore
├── compose.yaml
├── Dockerfile
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

*The structure above represents the intended project organization. Some files and modules are added as development progresses.*

---

## Configuration

Application configuration is managed through:

```text
src/main/resources/application.yml
```

Environment variables can override the default values.

Use `.env.example` as a template for your local configuration.

### Environment Variables

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/paicore` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `paicore` | Database username |
| `DB_PASSWORD` | `paicore` | Database password |
| `SERVER_PORT` | `8080` | HTTP server port |
| `SMPP_HOST` | `localhost` | SMPP server hostname |
| `SMPP_PORT` | `2775` | SMPP server port |
| `SMPP_SYSTEM_ID` | `paicore` | SMPP system ID |
| `SMPP_PASSWORD` | `password` | SMPP password |
| `SMPP_CONNECTION_TIMEOUT_MS` | `10000` | SMPP bind timeout |
| `SMPP_SUBMIT_TIMEOUT_MS` | `10000` | SMPP submission timeout |
| `SUBMISSION_CONCURRENCY_LIMIT` | `20` | Maximum simultaneous submissions |
| `SUBMISSION_SHUTDOWN_TIMEOUT_SECONDS` | `30` | Graceful shutdown timeout |

**Security note:** Never commit your actual `.env` file or real credentials. Only `.env.example` should be versioned.

---

## Running the Application

### 1. Configure environment variables

Create your local environment file:

```bash
cp .env.example .env
```

Edit `.env` if you need to change any default values.

### 2. Start infrastructure services

Start PostgreSQL and the SMPP simulator:

```bash
docker compose up -d
```

Check container status:

```bash
docker compose ps
```

Wait until PostgreSQL reports a healthy status before starting the application.

### 3. Start the Spring Boot application

Using Maven Wrapper:

```bash
./mvnw spring-boot:run
```

Alternatively, run `PaicoreSmsApplication` directly from your IDE.

### 4. Verify application health

Open:

```text
http://localhost:8080/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

### 5. Access the SMPP simulator dashboard

```text
http://localhost:8088
```

The dashboard allows you to inspect the simulator while testing SMPP communication.

---

## API Reference

Base URL:

```text
http://localhost:8080
```

### 1. Submit SMS

**Endpoint:** `POST /api/v1/messages`

Receives and validates an SMS submission request, persists its initial CDR with `PENDING` status, and returns `202 Accepted` with the generated message ID.

The SMPP submission is designed to happen asynchronously. The CDR will subsequently be updated to `SUBMITTED` or `FAILED` once SMPP processing is implemented.

#### Request Body

```json
{
  "sourceAddress": "PAiCore",
  "destinationAddress": "50500000000",
  "message": "Welcome to PAiCore"
}
```

#### Validation Rules

| Field | Validation |
|---|---|
| `sourceAddress` | Required; 1–11 alphanumeric characters or up to 15 numeric digits |
| `destinationAddress` | Required; 8–15 digits, without the `+` sign |
| `message` | Required; 1–160 printable ASCII characters |

#### Example Request

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{
    "sourceAddress": "PAiCore",
    "destinationAddress": "50500000000",
    "message": "Welcome"
  }'
```

#### Successful Response

HTTP Status: `202 Accepted`

```json
{
  "messageId": "9fe01fc3-2c6a-414e-9121-e2d19e4ac401"
}
```

Invalid requests return `400 Bad Request` with an `application/problem+json` response containing field-level validation errors.

---

### 2. Query CDRs

**Endpoint:** `GET /api/v1/cdrs`

Retrieves Call Detail Records using a date range, optional filters, and pagination.

#### Query Parameters

| Parameter | Required | Description |
|---|---|---|
| `from` | Yes | Start of the date range, inclusive, ISO-8601 UTC |
| `to` | Yes | End of the date range, exclusive, ISO-8601 UTC |
| `messageId` | No | Filter by message UUID |
| `status` | No | Filter by `SUBMITTED` or `FAILED` |
| `page` | No | Zero-based page number (default: `0`) |
| `size` | No | Page size (default: `20`, maximum: `100`) |

#### Example Request

```bash
curl "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&page=0&size=20"
```

Invalid parameters return `400 Bad Request` using the `application/problem+json` format.

#### Example Response

The API uses a DTO-based paginated response (`PagedModel`) to provide a stable JSON structure.

```json
{
  "content": [
    {
      "cdrId": "66239eb2-7a17-4cf5-b59b-0694c7c6fa47",
      "messageId": "9fe01fc3-2c6a-414e-9121-e2d19e4ac401",
      "smppMessageId": null,
      "sourceAddress": "PAiCore",
      "destinationAddress": "50500000000",
      "status": "PENDING",
      "commandStatus": null,
      "errorMessage": null,
      "startedAt": "2026-12-04T04:15:29.786980Z",
      "completedAt": null,
      "processingTimeMs": null
    }
  ],
  "page": {
    "size": 10,
    "number": 0,
    "totalElements": 1,
    "totalPages": 1
  }
}
```

---

## Error Handling

All API errors follow **RFC 9457 — Problem Details for HTTP APIs**.

Content type:

```text
application/problem+json
```

Validation responses include an additional `errors` map containing field-specific messages.

### Example: Validation Error

```json
{
  "type": "https://errors.paicore.example/validation-failed",
  "title": "Validation failed",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/v1/messages",
  "errors": {
    "sourceAddress": "sourceAddress must be 1-11 alphanumeric characters or up to 15 digits",
    "destinationAddress": "destinationAddress must be 8-15 digits, no '+' sign",
    "message": "message is required"
  }
}
```

---

## Database

PostgreSQL is used to persist SMS submission records.

Database schema changes are managed through **Flyway**.

Migration files are located in:

```text
src/main/resources/db/migration/
```

### Current Migration

`V1__create_cdr_table.sql`

Creates the `cdr` table with:

- CDR and message identifiers.
- Source and destination addresses.
- Message content.
- Submission status.
- SMPP command status.
- Error information.
- Processing timestamps.
- Database indexes.
- A status `CHECK` constraint.

Supported database statuses:

- `PENDING`
- `SUBMITTED`
- `FAILED`

Hibernate schema management is configured with:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
```

Flyway owns the schema, while Hibernate validates the entity mappings against it.

### Inspect the Database

Inspect the CDR table:

```bash
docker exec -it paicore-postgres \
  psql -U paicore -d paicore -c "\d cdr"
```

Inspect Flyway migration history:

```bash
docker exec -it paicore-postgres \
  psql -U paicore -d paicore -c \
  "SELECT version, description, success FROM flyway_schema_history;"
```

---

## Build and Testing

Build the application and execute the test suite:

```bash
./mvnw clean verify
```

### Current Tests

- `MessageControllerTest` (`@WebMvcTest`):
    - Valid POST requests.
    - Invalid POST requests.
    - HTTP response validation.

### Planned Tests

The following acceptance and integration tests are planned:

- Successful SMPP submission.
- SMPP simulator unavailable.
- CDR final status verification.
- 100 concurrent message submissions.
- No missing or duplicate CDR records.
- CDR date-range filters.
- CDR status and message ID filters.
- Pagination.
- Integration tests using Testcontainers or an equivalent environment.

---

## Architecture and Technical Decisions

### Modular Monolith

The application follows a modular monolith architecture. API handling, business logic, SMPP communication, and persistence remain within a single Spring Boot application.

This keeps deployment simple while maintaining separation of responsibilities.

### Java Virtual Threads

Java Virtual Threads will be used for asynchronous message processing.

This allows the application to handle concurrent submission tasks without requiring a large number of platform threads.

A configurable concurrency limit protects the shared SMPP session and other application resources.

### SMPP Session Management

The gateway is designed to reuse a single SMPP session instead of establishing a new connection for every SMS.

The implementation will account for the thread-safety characteristics of jSMPP and coordinate access to shared session resources where necessary.

### CDR Lifecycle

`PENDING` is an internal technical state indicating that a submission has been accepted and persisted but has not yet reached a final processing result.

The intended lifecycle is:

```text
PENDING
   |
   +----> SUBMITTED
   |
   +----> FAILED
```

This initial record ensures that accepted requests remain traceable even if the application terminates before receiving the SMPP response.

The API currently exposes `PENDING` in CDR responses. However, the `status` query filter accepts only `SUBMITTED` and `FAILED`, as required by the assessment.

### Additional Decisions

- **No Lombok:** Java records are used for DTOs, with explicit constructors and accessors for entities. This avoids unnecessary dependencies.
- **Maven Wrapper:** `./mvnw` is used to provide a consistent Maven version and build environment.
- **CDR message content:** `message_text` is stored for traceability and correlation with the traffic capture. It is not explicitly required by the assessment.
- **Stable pagination:** `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` is used to serialize `Page<T>` as a `PagedModel`, avoiding reliance on the internal serialization format of `PageImpl`.
- **No authentication:** Authentication is outside the scope of the assessment.
- **No delivery receipts (DLRs):** Delivery receipt processing is outside the scope of the assessment.

---

## Known Limitations

The current implementation is under active development.

The following functionality remains pending:

- SMPP session initialization and message submission.
- Asynchronous processing using Virtual Threads.
- Final CDR status updates (`SUBMITTED` / `FAILED`).
- Automatic SMPP reconnection, if implemented.
- Full acceptance and concurrency test coverage.
- Traffic capture (`.pcap` / `.pcapng`).
- Postman collection and final delivery documentation.

The initial Spring Boot `contextLoads` smoke test was removed when JPA dependencies were introduced because it required a complete persistence configuration or an integration database. Integration testing with Testcontainers is planned for Phase 7.

---

## Virtual Threads and concurrency

- **Where Virtual Threads are used:** the `POST /api/v1/messages` endpoint
  returns `202 Accepted` immediately after persisting a `PENDING` CDR. The
  SMPP submission is executed by a task running on a virtual thread
  (`Executors.newVirtualThreadPerTaskExecutor()` in `AsyncConfig`).
- **Why:** the SMPP submission is a blocking I/O operation (socket). Virtual
  threads allow hundreds of concurrent submissions without the memory cost
  of platform threads (~1MB stack each). The VT is unmounted from the carrier
  thread while blocked, so the JVM can serve many submissions with few
  carrier threads.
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

---

## License

Internal technical assessment for PAiCore Technology.

Not intended for redistribution.
