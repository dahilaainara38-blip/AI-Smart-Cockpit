# AI Smart Cockpit

AI 智能座舱语音助手与远程车辆交互系统。

## Prerequisites

- Java 21
- Docker Desktop
- Node.js 22 or newer
- IntelliJ IDEA for the backend and VS Code for the frontend

Use a Maven 3.9.x runtime in IntelliJ IDEA. Maven 3.10.x is not supported by older IDEA versions.

## Local configuration

The repository keeps an empty local `.env` and commits only `.env.example`.
The `.env` file is ignored by Git because it will contain model and speech API credentials.

```bash
cp .env.example .env
```

## Start MySQL

```bash
docker compose up -d mysql
docker compose ps
```

## Run the backend

```bash
./mvnw spring-boot:run
```

Check the service:

```bash
curl http://localhost:8080/api/v1/health
```

Expected response:

```json
{
  "success": true,
  "code": "OK",
  "message": "service is healthy",
  "data": {
    "application": "AI-Smart-Cockpit",
    "status": "UP"
  },
  "occurredAt": "..."
}
```
