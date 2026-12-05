#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUNTIME_DIR="$ROOT/.dev"
FAILED=0
WARNED=0

pass() {
  printf 'PASS  %s\n' "$1"
}

warn() {
  printf 'WARN  %s\n' "$1"
  WARNED=$((WARNED + 1))
}

fail() {
  printf 'FAIL  %s\n' "$1"
  FAILED=$((FAILED + 1))
}

require_command() {
  if command -v "$1" >/dev/null 2>&1; then
    pass "$2"
  else
    fail "缺少 $2"
  fi
}

require_command docker "Docker"
require_command java "Java 21"
require_command node "Node.js 22+"
require_command npm "npm"
require_command curl "curl"

if command -v docker >/dev/null 2>&1; then
  if docker compose version >/dev/null 2>&1; then
    pass "Docker Compose"
  else
    fail "Docker Compose 插件不可用"
  fi
fi

if command -v java >/dev/null 2>&1; then
  java_version="$(java -version 2>&1 | head -n 1)"
  if [[ "$java_version" =~ \"([0-9]+) ]]; then
    major="${BASH_REMATCH[1]}"
    if (( major >= 21 )); then
      pass "Java 版本 $major"
    else
      fail "需要 Java 21，当前为 $major"
    fi
  else
    warn "无法解析 Java 版本：$java_version"
  fi
fi

if command -v node >/dev/null 2>&1; then
  node_major="$(node --version | sed 's/^v//' | cut -d. -f1)"
  if (( node_major >= 22 )); then
    pass "Node.js 版本 $node_major"
  else
    fail "需要 Node.js 22+，当前为 $node_major"
  fi
fi

check_port() {
  local port="$1"
  local name="$2"
  local pid_file="$3"
  if ! command -v lsof >/dev/null 2>&1; then
    warn "缺少 lsof，跳过 $name 端口 $port 检查"
    return
  fi
  if ! lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    pass "$name 端口 $port 可用"
    return
  fi
  if [[ -n "$pid_file" && -f "$pid_file" ]] \
    && kill -0 "$(cat "$pid_file")" 2>/dev/null; then
    pass "$name 已由当前项目运行"
    return
  fi
  fail "$name 端口 $port 已被其他进程占用"
}

check_port 8080 "后端" "$RUNTIME_DIR/backend.pid"
check_port 5173 "前端" "$RUNTIME_DIR/frontend.pid"

if command -v docker >/dev/null 2>&1 \
  && docker inspect ai-smart-cockpit-mysql >/dev/null 2>&1; then
  status="$(docker inspect --format '{{.State.Status}}' ai-smart-cockpit-mysql)"
  if [[ "$status" == "running" ]]; then
    pass "MySQL 容器已运行"
  else
    pass "MySQL 容器存在，将由 make up 启动"
  fi
else
  pass "MySQL 容器尚未创建"
  if command -v lsof >/dev/null 2>&1 \
    && lsof -nP -iTCP:3307 -sTCP:LISTEN >/dev/null 2>&1; then
    fail "MySQL 端口 3307 已被其他进程占用"
  else
    pass "MySQL 端口 3307 可用"
  fi
fi

echo
echo "检查完成：FAIL=$FAILED WARN=$WARNED"

if (( FAILED > 0 )); then
  exit 1
fi

if (( WARNED > 0 )); then
  echo "存在警告，但可以继续尝试启动。"
fi
