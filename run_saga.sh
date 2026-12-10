#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

mkdir -p "$ROOT_DIR/.pids" "$ROOT_DIR/logs"

echo "=== Starting infrastructure containers (PostgreSQL, Temporal, RabbitMQ) ==="
docker compose up -d --wait

SERVICES=(inventory payment shipment compliance order-orchestrator)

echo "=== Building microservices (Gradle bootJar) ==="
for svc in "${SERVICES[@]}"; do
  echo "-> Building $svc..."
  (cd "$ROOT_DIR/$svc" && gradle bootJar --no-daemon)
done

echo "=== Starting microservices on host ==="
for svc in "${SERVICES[@]}"; do
  PID_FILE="$ROOT_DIR/.pids/$svc.pid"
  if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
    echo "-> $svc is already running (PID $(cat "$PID_FILE"))"
    continue
  fi
  JAR_FILE="$(ls "$ROOT_DIR/$svc/build/libs/"*.jar | grep -v plain | head -n 1)"
  echo "-> Starting $svc..."
  nohup java -jar "$JAR_FILE" > "$ROOT_DIR/logs/$svc.log" 2>&1 &
  echo $! > "$PID_FILE"
done

echo "=== Waiting for services to be ready ==="
for i in $(seq 1 40); do
  if curl -fsS "http://localhost:8080/orders/state" >/dev/null 2>&1; then
    echo "All services are up and ready!"
    echo "  Order Orchestrator:  http://localhost:8080"
    echo "  Inventory Service:   http://localhost:8081"
    echo "  Payment Service:     http://localhost:8082"
    echo "  Shipment Service:    http://localhost:8083"
    echo "  Compliance Service:  http://localhost:8084"
    echo "  Temporal UI:         http://localhost:8233"
    echo "  RabbitMQ UI:         http://localhost:15672 (guest/guest)"
    exit 0
  fi
  sleep 2
done

echo "Timed out waiting for order-orchestrator. Check logs in $ROOT_DIR/logs/"
exit 1
