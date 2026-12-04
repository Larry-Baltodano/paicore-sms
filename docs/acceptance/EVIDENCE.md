# Acceptance test evidence

Evidence for the five acceptance scenarios required by the PAiCore
technical assessment. All tests use fictitious data and the local Docker
environment (PostgreSQL 17 + rust-smpp-sim). No credentials are real.

## Environment

- Java 25.0.3 (Temurin JDK), Spring Boot 3.5.16
- PostgreSQL 17.12 (docker `paicore-postgres`)
- rust-smpp-sim (docker `smpp-simulator`), `system_id=paicore`
- Application on `http://localhost:8080`
- Timestamps in UTC

## Automated test suite

```bash
./mvnw clean verify
```

Result:

```text
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

| Test class | Tests | Covers |
|---|---|---|
| `MessageControllerTest` | 2 | Scenarios 1, 2 (web layer) |
| `CdrControllerTest` | 6 | Scenario 5 (web layer, invalid params) |
| `CdrRepositoryTest` | 2 | Scenario 5 (JPQL filters, pagination, ordering) |
| `MessageSubmissionServiceTest` | 2 | Scenarios 1, 3 (service + SMPP mocked) |

---

## Scenario 1 — Valid request

**Expected:** `202 Accepted` with `messageId`; after async processing, a CDR
in `SUBMITTED` with `smppMessageId`, `commandStatus=0`, and `processingTimeMs`.

### Request

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"PAiCore","destinationAddress":"50500000000","message":"Welcome to PAiCore"}'
```

### Response

```http
HTTP/1.1 202
Content-Type: application/json

{"messageId":"bc9720a2-2209-43a0-b496-02c23a386707"}
```

### CDR after async processing

```bash
docker exec -it paicore-postgres psql -U paicore -d paicore -c \
  "SELECT message_id, status, smpp_message_id, command_status, error_message, processing_time_ms
   FROM cdr ORDER BY started_at DESC LIMIT 1;"
```

```text
              message_id              |  status   | smpp_message_id | command_status | error_message | processing_time_ms
--------------------------------------+-----------+-----------------+----------------+---------------+--------------------
 bc9720a2-2209-43a0-b496-02c23a386707 | SUBMITTED | 00000001        |              0 |               |                 84
(1 row)
```

### Automated tests

- `MessageControllerTest.validRequestReturns202AndMessageId`
- `MessageSubmissionServiceTest.submitPersistsPendingCdrAndMarksSubmittedOnSmppSuccess`

---

## Scenario 2 — Invalid request

**Expected:** `400 Bad Request` with `application/problem+json` and per-field
errors; no SMPP submission and no CDR created.

### Request

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"ThisIsWayTooLongFor11Chars","destinationAddress":"+50500000000","message":""}'
```

### Response

```http
HTTP/1.1 400
Content-Type: application/problem+json

{
  "type": "https://errors.paicore.example/validation-failed",
  "title": "Validation failed",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/v1/messages",
  "errors": {
    "sourceAddress": "sourceAddress must be 1-11 alphanumeric characters or up to 15 digits",
    "message": "message must be 1-160 printable ASCII characters",
    "destinationAddress": "destinationAddress must be 8-15 digits, no '+' sign"
  }
}
```

### No CDR created

```bash
# Before
docker exec -it paicore-postgres psql -U paicore -d paicore -c "SELECT COUNT(*) FROM cdr;"
# count = 1

# (invalid POST)

# After
docker exec -it paicore-postgres psql -U paicore -d paicore -c "SELECT COUNT(*) FROM cdr;"
```

```text
 count
-------
     1
(1 row)
```

The count is unchanged: the invalid request triggered no SMPP submission
and created no CDR.

### Automated test

- `MessageControllerTest.invalidRequestReturns400WithFieldErrors`

---

## Scenario 3 — Simulator stopped

**Expected:** the accepted request ends with a `FAILED` CDR and a
descriptive `errorMessage`.

### Commands

```bash
docker compose stop smpp-simulator

curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"PAiCore","destinationAddress":"50500000000","message":"should fail"}'

sleep 12

docker exec -it paicore-postgres psql -U paicore -d paicore -c \
  "SELECT message_id, status, error_message, processing_time_ms
   FROM cdr ORDER BY started_at DESC LIMIT 1;"

docker compose start smpp-simulator
```

### Response (accepted, 202)

```http
HTTP/1.1 202
Content-Type: application/json

{"messageId":"1a5d135f-00b9-4d1b-b3e7-1fdcd5f01715"}
```

### CDR after async processing

```text
              message_id              | status |       error_message       | processing_time_ms
--------------------------------------+--------+---------------------------+--------------------
 1a5d135f-00b9-4d1b-b3e7-1fdcd5f01715 | FAILED | SMPP session is not bound |                 15
(1 row)
```

The request was accepted (202) and ended with a `FAILED` CDR. `error_message`
reports the connection error; `processing_time_ms=15` confirms it failed fast
(no 10s timeout, because the socket was closed and jSMPP marked the session
as not bound before the submit was attempted).

> **Note:** after restarting the simulator, the application does not reconnect
> automatically (automatic reconnection is an optional bonus). Restart the
> application to re-bind the session.

### Automated test

- `MessageSubmissionServiceTest.submitMarksFailedWhenSmppFails` (mocked SMPP)

---

## Scenario 4 — 100 concurrent requests

**Expected:** 100 CDRs, no duplicates, none missing.

### Commands

```bash
docker exec -it paicore-postgres psql -U paicore -d paicore -c "DELETE FROM cdr;"
./scripts/concurrent-test.sh 100
sleep 5
docker exec -it paicore-postgres psql -U paicore -d paicore -c \
  "SELECT status, COUNT(*) FROM cdr GROUP BY status;"
docker exec -it paicore-postgres psql -U paicore -d paicore -c \
  "SELECT COUNT(*) AS total, COUNT(DISTINCT message_id) AS distinct_messages FROM cdr;"
```

### Script output

```text
Sending 100 concurrent requests to http://localhost:8080/api/v1/messages
Completed in 0s
HTTP status distribution:
    100 202
Message IDs (first 5):
{"messageId":"29257833-c153-4169-b247-1f6151d5f254"}
{"messageId":"bd467110-c9f7-49f7-8ab6-b65fec72db5c"}
{"messageId":"b4de6522-1ee1-4c0a-99fa-37d6fa2c9404"}
{"messageId":"74b35aa7-bef0-4ed9-aced-eb7767535044"}
{"messageId":"eaa8ada2-2250-4f01-a5fc-d8cca33095af"}
All responses saved in /tmp/tmp.43z066Hckw
```

### CDR counts

```text
  status   | count
-----------+-------
 SUBMITTED |   100
(1 row)

 total | distinct_messages
-------+-------------------
   100 |               100
(1 row)
```

100 requests → 100 CDRs, all `SUBMITTED`, `distinct_messages=100` (no
duplicates, none missing).

### Script

`scripts/concurrent-test.sh` (included in the repo) sends N concurrent
`POST /api/v1/messages` using `curl` in parallel and collects the HTTP
statuses and response bodies.

---

## Scenario 5 — CDR query

**Expected:** filters by date range, `messageId`, `status`; pagination; and
`400` for invalid parameters.

### 5.1. Date range + pagination

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&page=0&size=10" | jq
```

```json
{
  "content": [
    {
      "cdrId": "29340851-e3b5-4097-ad7a-b3c865064b63",
      "messageId": "bc9720a2-2209-43a0-b496-02c23a386707",
      "smppMessageId": "00000001",
      "sourceAddress": "PAiCore",
      "destinationAddress": "50500000000",
      "status": "SUBMITTED",
      "commandStatus": 0,
      "errorMessage": null,
      "startedAt": "2026-12-04T23:23:50.173998Z",
      "completedAt": "2026-12-04T23:23:50.257019Z",
      "processingTimeMs": 84
    }
  ],
  "page": { "size": 10, "number": 0, "totalElements": 1, "totalPages": 1 }
}
```

### 5.2. Filter by status=SUBMITTED

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&status=SUBMITTED" | jq
```

Returns `totalElements: 1`, `status: "SUBMITTED"`.

### 5.3. Filter by messageId

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&messageId=bc9720a2-2209-43a0-b496-02c23a386707" | jq
```

Returns `totalElements: 1`, with the matching `messageId`.

### 5.4. Pagination (size=2)

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&page=0&size=2" | jq
```

Returns `page.size: 2`, `totalElements: 1`, `totalPages: 1`.

### 5.5. Invalid: `from >= to` → 400

```bash
curl -i -s "http://localhost:8080/api/v1/cdrs?from=2026-12-31T00:00:00Z&to=2026-12-01T00:00:00Z" | head -1
```

```http
HTTP/1.1 400
```

### 5.6. Invalid: `size > 100` → 400

```bash
curl -i -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&size=500" | head -1
```

```http
HTTP/1.1 400
```

### 5.7. Invalid: `status=PENDING` → 400

```bash
curl -i -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&status=PENDING" | head -1
```

```http
HTTP/1.1 400
```

### 5.8. Invalid: missing `from` → 400

```bash
curl -i -s "http://localhost:8080/api/v1/cdrs?to=2026-12-31T23:59:59Z" | head -1
```

```http
HTTP/1.1 400
```

### 5.9. Invalid: malformed date → 400

```bash
curl -i -s "http://localhost:8080/api/v1/cdrs?from=not-a-date&to=2026-12-31T23:59:59Z" | head -1
```

```http
HTTP/1.1 400
```

### Automated tests

- `CdrControllerTest` (6 tests: valid query, `from>=to`, `status=PENDING`,
  `size>100`, missing `from`, invalid date)
- `CdrRepositoryTest` (2 tests: JPQL dynamic filters, pagination and ordering)