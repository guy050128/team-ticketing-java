#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ ! -f .env.local ]]; then
  cp .env.local.example .env.local
  chmod 600 .env.local
  printf 'Created .env.local from the local example.\n'
fi

set -a
# shellcheck disable=SC1091
source .env.local
set +a

if [[ "${DB_URL:-}" != jdbc:mysql://127.0.0.1:3307/ticketing_local* ]]; then
  printf 'Refusing to use a non-local database. DB_URL must target 127.0.0.1:3307/ticketing_local.\n' >&2
  exit 1
fi
if [[ "${DB_USERNAME:-}" != ticketing_local ]]; then
  printf 'Refusing to use a database user other than ticketing_local.\n' >&2
  exit 1
fi
if [[ ! "${DB_PASSWORD:-}" =~ ^[A-Za-z0-9_-]{16,72}$ ]]; then
  printf 'DB_PASSWORD must contain 16-72 letters, numbers, underscores, or hyphens.\n' >&2
  exit 1
fi

MYSQLD_BIN="${MYSQLD_BIN:-$(command -v mysqld || true)}"
if [[ -z "$MYSQLD_BIN" && -x /usr/local/mysql/bin/mysqld ]]; then
  MYSQLD_BIN=/usr/local/mysql/bin/mysqld
fi
if [[ -z "$MYSQLD_BIN" || ! -x "$MYSQLD_BIN" ]]; then
  printf 'MySQL 8 server binary (mysqld) was not found. Install MySQL 8, then run this script again.\n' >&2
  exit 1
fi

MYSQL_BIN="$(dirname -- "$MYSQLD_BIN")/mysql"
MYSQLADMIN_BIN="$(dirname -- "$MYSQLD_BIN")/mysqladmin"
if [[ ! -x "$MYSQL_BIN" || ! -x "$MYSQLADMIN_BIN" ]]; then
  printf 'mysql and mysqladmin must be installed beside mysqld.\n' >&2
  exit 1
fi

MYSQL_BASE_DIR="$(cd -- "$(dirname -- "$MYSQLD_BIN")/.." && pwd)"
DATA_DIR="$ROOT_DIR/.local-data/mysql"
SOCKET_PATH="/tmp/ticketing-service-${UID}.sock"
PID_PATH="$ROOT_DIR/.local-data/mysql.pid"
LOG_PATH="$ROOT_DIR/.local-data/mysql.log"
mkdir -p "$ROOT_DIR/.local-data"

if [[ ! -d "$DATA_DIR/mysql" ]]; then
  mkdir -p "$DATA_DIR"
  printf 'Initializing project-local MySQL data under .local-data/mysql.\n'
  "$MYSQLD_BIN" --no-defaults --initialize-insecure \
    --basedir="$MYSQL_BASE_DIR" \
    --datadir="$DATA_DIR" \
    --log-error="$ROOT_DIR/.local-data/mysql-init.log"
fi

if ! "$MYSQLADMIN_BIN" --no-defaults --protocol=socket --socket="$SOCKET_PATH" --user=root ping >/dev/null 2>&1; then
  printf 'Starting the project-local MySQL instance on 127.0.0.1:3307.\n'
  "$MYSQLD_BIN" --no-defaults --daemonize \
    --basedir="$MYSQL_BASE_DIR" \
    --datadir="$DATA_DIR" \
    --socket="$SOCKET_PATH" \
    --pid-file="$PID_PATH" \
    --log-error="$LOG_PATH" \
    --bind-address=127.0.0.1 \
    --port=3307 \
    --mysqlx=OFF
fi

ready=0
for attempt in $(seq 1 30); do
  if "$MYSQLADMIN_BIN" --no-defaults --protocol=socket --socket="$SOCKET_PATH" --user=root ping >/dev/null 2>&1; then
    ready=1
    break
  fi
  sleep 1
done
if [[ "$ready" != 1 ]]; then
  printf 'Project-local MySQL did not become ready. See .local-data/mysql.log.\n' >&2
  exit 1
fi

sed "s/ticketing_local_dev_2026/$DB_PASSWORD/g" scripts/local-db.sql \
  | "$MYSQL_BIN" --no-defaults --protocol=socket --socket="$SOCKET_PATH" --user=root
printf 'Local MySQL is ready. Schema: ticketing_local; data directory: .local-data/mysql.\n'
