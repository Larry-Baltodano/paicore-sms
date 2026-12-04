#!/usr/bin/env bash
# Sends N concurrent POST /api/v1/messages requests.
# Usage: ./concurrent-test.sh [N] [URL]
# Default: N=100, URL=http://localhost:8080

set -euo pipefail

N="${1:-100}"
URL="${2:-http://localhost:8080}"
ENDPOINT="${URL}/api/v1/messages"

echo "Sending ${N} concurrent requests to ${ENDPOINT}"

start=$(date +%s)
pids=()
tmpdir=$(mktemp -d)

for i in $(seq 1 "$N"); do
  (
    curl -s -o "${tmpdir}/${i}.json" -w "%{http_code}\n" \
      -X POST "${ENDPOINT}" \
      -H "Content-Type: application/json" \
      -d "{\"sourceAddress\":\"PAiCore\",\"destinationAddress\":\"5050000000${i}\",\"message\":\"concurrent test ${i}\"}" \
      > "${tmpdir}/${i}.status"
  ) &
  pids+=($!)
done

for pid in "${pids[@]}"; do
  wait "$pid" || true
done

end=$(date +%s)
elapsed=$((end - start))

echo "Completed in ${elapsed}s"
echo "HTTP status distribution:"
cat "${tmpdir}"/*.status | sort | uniq -c

echo "Message IDs (first 5):"
for i in $(seq 1 5); do
  cat "${tmpdir}/${i}.json" 2>/dev/null || echo "(missing)"
  echo
done

echo "All responses saved in ${tmpdir}"