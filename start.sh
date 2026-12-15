#!/usr/bin/env bash
# Chạy toàn bộ hệ thống trên máy cá nhân: MySQL (Docker) → backend (kèm dữ liệu mẫu) → frontend.
# Dùng:   ./start.sh            (cổng mặc định: backend 8080, giao diện 5173)
#         BACKEND_PORT=8088 FRONTEND_PORT=5177 ./start.sh   (khi cổng mặc định đang bận)
# Mật khẩu tài khoản quản trị / tài khoản mẫu đặt trong file .env.local (chép từ .env.local.example).
# Dừng: Ctrl+C (tắt backend và giao diện; MySQL vẫn chạy, tắt bằng: docker compose down).
set -euo pipefail
cd "$(dirname "$0")"

BACKEND_PORT="${BACKEND_PORT:-8080}"
FRONTEND_PORT="${FRONTEND_PORT:-5173}"
DB_NAME="${DB_NAME:-hr_local}"
[ -f .env.local ] && set -a && . ./.env.local && set +a

say() { printf '\n== %s\n' "$*"; }
fail() { printf '\n[LỖI] %s\n' "$*" >&2; exit 1; }

for cmd in docker java node npm curl; do
  command -v "$cmd" >/dev/null || fail "Chưa cài $cmd (cần Docker, Java 17, Node)."
done
[ -n "${ADMIN_PASSWORD:-}" ] && [ -n "${SAMPLE_PASSWORD:-}" ] || fail "Chưa có ADMIN_PASSWORD / SAMPLE_PASSWORD: chép .env.local.example thành .env.local rồi điền mật khẩu tự chọn (8–72 ký tự)."

port_busy() { lsof -nP -iTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; }
port_busy "$BACKEND_PORT" && fail "Cổng $BACKEND_PORT đang bận. Chạy lại với cổng khác, ví dụ: BACKEND_PORT=8088 FRONTEND_PORT=5177 ./start.sh"
port_busy "$FRONTEND_PORT" && fail "Cổng $FRONTEND_PORT đang bận. Chạy lại với cổng khác, ví dụ: BACKEND_PORT=8088 FRONTEND_PORT=5177 ./start.sh"

say "1/3 Bật MySQL (Docker, cổng 3307)"
docker compose up -d mysql
for i in $(seq 1 60); do
  docker compose exec -T mysql mysqladmin ping -uroot -pmvp-root --silent >/dev/null 2>&1 && break
  [ "$i" = 60 ] && fail "MySQL chưa sẵn sàng sau 2 phút. Xem: docker compose logs mysql"
  sleep 2
done
docker compose exec -T mysql mysql -uroot -pmvp-root -e "CREATE DATABASE IF NOT EXISTS \`$DB_NAME\` CHARACTER SET utf8mb4;" 2>/dev/null

mkdir -p logs
PIDS=()
cleanup() { say "Dừng backend và giao diện"; for p in "${PIDS[@]:-}"; do kill "$p" 2>/dev/null || true; done; }
trap cleanup EXIT INT TERM

say "2/3 Chạy backend ở cổng $BACKEND_PORT (lần đầu tải thư viện và thêm dữ liệu mẫu, mất vài phút; log: logs/backend.log)"
(
  cd backend
  PORT="$BACKEND_PORT" \
  DB_URL="jdbc:mysql://localhost:3307/$DB_NAME?allowPublicKeyRetrieval=true&useSSL=false" DB_USER=root DB_PASSWORD=mvp-root \
  ADMIN_EMAIL="${ADMIN_EMAIL:-admin@example.com}" SEED_SAMPLE_DATA=true \
  FRONTEND_URL="http://localhost:$FRONTEND_PORT" \
  exec ./mvnw -q spring-boot:run
) > logs/backend.log 2>&1 &
PIDS+=($!)
for i in $(seq 1 180); do
  curl -fs "http://localhost:$BACKEND_PORT/api/version" >/dev/null 2>&1 && break
  kill -0 "${PIDS[0]}" 2>/dev/null || fail "Backend dừng khi khởi động. Xem logs/backend.log"
  [ "$i" = 180 ] && fail "Backend chưa chạy sau 6 phút. Xem logs/backend.log"
  sleep 2
done
# Chờ thêm phần thêm dữ liệu mẫu (chạy ngay sau khi backend nhận request)
for i in $(seq 1 60); do grep -q "Đã thêm 13 tài sản mẫu\|Bỏ qua gói tài sản mẫu\|Đã có kỳ lương" logs/backend.log && break; sleep 2; done

say "3/3 Chạy giao diện ở cổng $FRONTEND_PORT (log: logs/frontend.log)"
(
  cd frontend
  [ -d node_modules ] || npm install --no-audit --no-fund
  VITE_API_URL="http://localhost:$BACKEND_PORT" exec npx vite --port "$FRONTEND_PORT" --strictPort
) > logs/frontend.log 2>&1 &
PIDS+=($!)
for i in $(seq 1 90); do
  curl -fs "http://localhost:$FRONTEND_PORT" >/dev/null 2>&1 && break
  [ "$i" = 90 ] && fail "Giao diện chưa chạy. Xem logs/frontend.log"
  sleep 2
done

cat <<INFO

Hệ thống đã chạy — phiên bản $(curl -fs "http://localhost:$BACKEND_PORT/api/version")
  Giao diện:  http://localhost:$FRONTEND_PORT
  API:        http://localhost:$BACKEND_PORT/swagger-ui.html
  Cơ sở dữ liệu: $DB_NAME (MySQL cổng 3307)

Tài khoản (mật khẩu trong .env.local):
  Quản trị viên:        ${ADMIN_EMAIL:-admin@example.com}          (ADMIN_PASSWORD)
  Phòng nhân sự:        maianh.tran@saomai.vn       (SAMPLE_PASSWORD)
  Trưởng phòng:         thao.nguyen@saomai.vn       (SAMPLE_PASSWORD)
  Nhân viên:            duc.le@saomai.vn            (SAMPLE_PASSWORD)

Nhấn Ctrl+C để dừng.
INFO
wait
