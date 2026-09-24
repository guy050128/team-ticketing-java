#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

./scripts/setup-local-db.sh
set -a
# shellcheck disable=SC1091
source .env.local
set +a

printf 'Starting the local service desk at http://localhost:%s/service-demo.html\n' "$APP_PORT"
exec ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
