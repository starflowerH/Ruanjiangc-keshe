#!/usr/bin/env bash
set -euo pipefail

cd /home/xiaoyuyu/work/zhaosheng/backend

set -a
. ./.env
set +a

# 校验上传目录：必须定义且可写，否则拒绝启动（避免上传路径漂移导致再次静默失效）
if [ -z "${UPLOAD_DIR:-}" ]; then
  echo "UPLOAD_DIR_NOT_SET"
  exit 1
fi
mkdir -p "$UPLOAD_DIR"
if [ ! -w "$UPLOAD_DIR" ]; then
  echo "UPLOAD_DIR_NOT_WRITABLE: $UPLOAD_DIR"
  exit 1
fi
echo "UPLOAD_DIR_OK: $UPLOAD_DIR"

pkill -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' || true

for _ in {1..10}; do
  pgrep -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' >/dev/null || break
  sleep 1
done

if pgrep -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' >/dev/null; then
  echo "GRACEFUL_STOP_TIMEOUT_FORCING_KILL"
  pkill -9 -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' || true
  for _ in {1..5}; do
    pgrep -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' >/dev/null || break
    sleep 1
  done
fi

if pgrep -f '[m]iniprogram-1.0.0-SNAPSHOT.jar' >/dev/null; then
  echo "BACKEND_STOP_FAILED"
  exit 1
fi

JAVA_BIN="/usr/lib/jvm/java-17-openjdk-amd64/bin/java"
if [ ! -x "$JAVA_BIN" ]; then
  JAVA_BIN="java"
fi

nohup "$JAVA_BIN" -Xmx512m -jar target/miniprogram-1.0.0-SNAPSHOT.jar > /tmp/miniprogram-xzq1.log 2>&1 < /dev/null &
backend_pid=$!

# 不能只看端口是否被监听：可能有别的进程占着 8090，会误报成功。
# 必须同时确认：① 新进程仍存活 ② 健康检查真正通过
for _ in {1..30}; do
  if ! kill -0 "$backend_pid" 2>/dev/null; then
    echo "BACKEND_PROCESS_EXITED"
    tail -60 /tmp/miniprogram-xzq1.log
    exit 1
  fi
  if curl -fsS -m 3 http://127.0.0.1:8090/api/health >/dev/null 2>&1; then
    echo "BACKEND_RESTART_OK"
    exit 0
  fi
  if ss -ltn 2>/dev/null | grep -q ':8090' && curl -fsS -m 3 -o /dev/null http://127.0.0.1:8090/ 2>/dev/null; then
    echo "BACKEND_RESTART_OK (端口监听 + 进程存活 + HTTP 可达)"
    exit 0
  fi
  sleep 1
done

echo "BACKEND_HEALTH_TIMEOUT"
tail -60 /tmp/miniprogram-xzq1.log
exit 1
