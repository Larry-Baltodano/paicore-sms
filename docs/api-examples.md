# API examples (cURL)

All examples assume the application is running on `http://localhost:8080`.

## Health

```bash
curl -s http://localhost:8080/actuator/health
# → {"status":"UP"}
```

## Send an SMS

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{
    "sourceAddress": "PAiCore",
    "destinationAddress": "50500000000",
    "message": "Welcome to PAiCore"
  }'
```

Expected: `202 Accepted` with `{"messageId":"<uuid>"}`. The SMPP
submission happens asynchronously; query the CDR to see the result.

## Send an invalid SMS

```bash
curl -i -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -d '{"sourceAddress":"","destinationAddress":"+123","message":""}'
```

Expected: `400 Bad Request` with `application/problem+json` and per-field
errors under `errors`.

## Query CDRs

Date range (required), pagination:

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&page=0&size=20" | jq
```

Filter by status (`SUBMITTED` or `FAILED`):

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&status=SUBMITTED" | jq
```

Filter by `messageId`:

```bash
curl -s "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&messageId=<uuid>" | jq
```

## Invalid CDR queries (expect 400)

```bash
# from >= to
curl -i "http://localhost:8080/api/v1/cdrs?from=2026-12-31T00:00:00Z&to=2026-12-01T00:00:00Z"

# size > 100
curl -i "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&size=500"

# status=PENDING (only SUBMITTED/FAILED are accepted)
curl -i "http://localhost:8080/api/v1/cdrs?from=2026-12-01T00:00:00Z&to=2026-12-31T23:59:59Z&status=PENDING"

# missing required parameter
curl -i "http://localhost:8080/api/v1/cdrs?to=2026-12-31T23:59:59Z"
```

## Concurrent test (100 requests)

```bash
./scripts/concurrent-test.sh 100
```

See `docs/acceptance/EVIDENCE.md` for expected output.