@echo off
setlocal enabledelayedexpansion

set ROOT_DIR=%~dp0
cd /d "%ROOT_DIR%"

if not exist "%ROOT_DIR%logs" mkdir "%ROOT_DIR%logs"

echo === Starting infrastructure containers (PostgreSQL, Temporal, RabbitMQ) ===
docker compose up -d --wait
if errorlevel 1 exit /b 1

echo === Building microservices (Gradle bootJar) ===
for %%s in (inventory payment shipment compliance order-orchestrator) do (
    echo -^> Building %%s...
    pushd "%ROOT_DIR%%%s"
    call gradle bootJar --no-daemon
    if errorlevel 1 (
        popd
        exit /b 1
    )
    popd
)

echo === Starting microservices on host ===
for %%s in (inventory payment shipment compliance order-orchestrator) do (
    echo -^> Starting %%s...
    start "saga-%%s" /B java -jar "%ROOT_DIR%%%s\build\libs\%%s-1.0.0.jar" > "%ROOT_DIR%logs\%%s.log" 2>&1
)

echo === Waiting for services to be ready ===
for /l %%i in (1,1,40) do (
    curl -fsS http://localhost:8080/orders/state >nul 2>&1
    if not errorlevel 1 (
        echo All services are up and ready!
        echo   Order Orchestrator:  http://localhost:8080
        echo   Inventory Service:   http://localhost:8081
        echo   Payment Service:     http://localhost:8082
        echo   Shipment Service:    http://localhost:8083
        echo   Compliance Service:  http://localhost:8084
        echo   Temporal UI:         http://localhost:8233
        echo   RabbitMQ UI:         http://localhost:15672 ^(guest/guest^)
        exit /b 0
    )
    timeout /t 2 /nobreak >nul
)

echo Timed out waiting for order-orchestrator. Check logs in %ROOT_DIR%logs\
exit /b 1
