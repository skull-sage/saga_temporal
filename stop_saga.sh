#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

echo "=== Stopping host microservices ==="
if [[ -d "$ROOT_DIR/.pids" ]]; then
  for pid_file in "$ROOT_DIR/.pids/"*.pid; do
    [[ -e "$pid_file" ]] || continue
    pid="$(cat "$pid_file")"
    svc="$(basename "$pid_file" .pid)"
    if kill -0 "$pid" 2>/dev/null; then
      echo "-> Stopping $svc (PID $pid)..."
      kill "$pid" 2>/dev/null || true
    fi
    rm -f "$pid_file"
  done
fi

for port in 8080 8081 8082 8083 8084; do
  pids="$(lsof -ti :"$port" 2>/dev/null || true)"
  if [[ -n "$pids" ]]; then
    echo "-> Freeing port $port (PID $pids)..."
    kill $pids 2>/dev/null || true
  fi
done

echo "=== Stopping infrastructure containers (PostgreSQL, Temporal, RabbitMQ) ==="
docker compose down -v --remove-orphans
echo "=== Stopped ==="
