@echo off
setlocal

set ROOT_DIR=%~dp0
cd /d "%ROOT_DIR%"

echo === Stopping host microservices on ports 8080-8084 ===
for %%p in (8080 8081 8082 8083 8084) do (
    for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":%%p " ^| findstr "LISTENING"') do (
        echo -^> Stopping process %%a on port %%p...
        taskkill /PID %%a /F >nul 2>&1
    )
)

echo === Stopping infrastructure containers (PostgreSQL, Temporal, RabbitMQ) ===
docker compose down -v --remove-orphans
echo === Stopped ===
