#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUNTIME_DIR="$ROOT/.dev"
mkdir -p "$RUNTIME_DIR"

cd "$ROOT"

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "未找到 .env，已根据 .env.example 创建本地演示配置。"
fi

bash "$ROOT/scripts/doctor.sh" --startup

docker compose up -d mysql

echo "等待 MySQL 就绪..."
for _ in $(seq 1 30); do
  health="$(docker inspect --format '{{.State.Health.Status}}' \
    ai-smart-cockpit-mysql 2>/dev/null || true)"
  if [[ "$health" == "healthy" ]]; then
    break
  fi
  sleep 1
done

health="$(docker inspect --format '{{.State.Health.Status}}' \
  ai-smart-cockpit-mysql 2>/dev/null || true)"
if [[ "$health" != "healthy" ]]; then
  echo "MySQL 未在预期时间内就绪" >&2
  exit 1
fi

if [[ -f "$RUNTIME_DIR/backend.pid" ]] \
  && kill -0 "$(cat "$RUNTIME_DIR/backend.pid")" 2>/dev/null; then
  echo "后端已在运行"
else
  (
    set -a
    # shellcheck disable=SC1091
    source .env
    set +a
    nohup ./mvnw spring-boot:run \
      >"$RUNTIME_DIR/backend.log" 2>&1 &
    echo $! >"$RUNTIME_DIR/backend.pid"
  )
fi

if [[ ! -d frontend/node_modules ]]; then
  npm ci --prefix frontend
fi

if [[ -f "$RUNTIME_DIR/frontend.pid" ]] \
  && kill -0 "$(cat "$RUNTIME_DIR/frontend.pid")" 2>/dev/null; then
  echo "前端已在运行"
else
  nohup npm --prefix frontend run dev -- --host 127.0.0.1 \
    >"$RUNTIME_DIR/frontend.log" 2>&1 &
  echo $! >"$RUNTIME_DIR/frontend.pid"
fi

echo "等待后端健康检查..."
for _ in $(seq 1 60); do
  if curl --fail --silent http://127.0.0.1:8080/api/v1/health >/dev/null; then
    echo "座舱端: http://127.0.0.1:5173/cockpit"
    echo "手机端: http://127.0.0.1:5173/mobile"
    exit 0
  fi
  sleep 1
done

echo "后端启动超时，请查看 $RUNTIME_DIR/backend.log" >&2
exit 1
