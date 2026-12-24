#!/usr/bin/env bash
# Runs every time the Codespace is opened: starts backend and frontend.
set -euo pipefail
cd "$(dirname "$0")/.."

export CORS_ALLOWED_ORIGINS="https://${CODESPACE_NAME:-local}-5173.${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN:-app.github.dev},http://localhost:5173"

if ! curl -sf http://127.0.0.1:8080/api/health >/dev/null; then
  (cd backend && setsid nohup java -jar target/nl2sql-backend-1.0.0.jar > /tmp/backend.log 2>&1 &)
fi
if ! curl -sf http://localhost:5173 >/dev/null; then
  (cd frontend && setsid nohup npm run dev > /tmp/frontend.log 2>&1 &)
fi
for _ in $(seq 60); do curl -sf http://127.0.0.1:8080/api/health >/dev/null && break; sleep 2; done

echo
echo "SQL PILOT is running. Open the PORTS tab and click port 5173."
grep -E '^APP_(USERNAME|PASSWORD)=' backend/.env
echo "(logs: /tmp/backend.log  /tmp/frontend.log)"
