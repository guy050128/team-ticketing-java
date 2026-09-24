#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
MYSQLADMIN_BIN="${MYSQLADMIN_BIN:-$(command -v mysqladmin || true)}"
if [[ -z "$MYSQLADMIN_BIN" && -x /usr/local/mysql/bin/mysqladmin ]]; then
  MYSQLADMIN_BIN=/usr/local/mysql/bin/mysqladmin
fi
if [[ -z "$MYSQLADMIN_BIN" || ! -x "$MYSQLADMIN_BIN" ]]; then
  printf 'mysqladmin was not found; the local MySQL process was not stopped.\n' >&2
  exit 1
fi

SOCKET_PATH="/tmp/ticketing-service-${UID}.sock"
if "$MYSQLADMIN_BIN" --no-defaults --protocol=socket --socket="$SOCKET_PATH" --user=root ping >/dev/null 2>&1; then
  "$MYSQLADMIN_BIN" --no-defaults --protocol=socket --socket="$SOCKET_PATH" --user=root shutdown
  printf 'Stopped the project-local MySQL instance. Its data remains in .local-data/mysql.\n'
else
  printf 'The project-local MySQL instance is not running.\n'
fi
