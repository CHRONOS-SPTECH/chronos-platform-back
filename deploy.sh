#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

fail() { echo "ERRO: $*" >&2; exit 1; }
[[ -f .env ]] || fail "Arquivo .env ausente. Copie .env.example e preencha os valores."
chmod 600 .env
command -v docker >/dev/null 2>&1 || fail "Docker não encontrado."
docker compose version >/dev/null 2>&1 || fail "Plugin Docker Compose não encontrado."

set -a
# shellcheck disable=SC1091
source .env
set +a
for name in DB_USERNAME DB_PASSWORD MYSQL_ROOT_PASSWORD JWT_SECRET CRYPTO_ENCRYPTION_KEY RABBITMQ_USERNAME RABBITMQ_PASSWORD AWS_S3_BUCKET AWS_REGION; do
  [[ -n "${!name:-}" ]] || fail "Variável obrigatória vazia: $name"
done
[[ ${#JWT_SECRET} -ge 32 ]] || fail "JWT_SECRET deve ter ao menos 32 caracteres."
[[ ${#CRYPTO_ENCRYPTION_KEY} -ge 32 ]] || fail "CRYPTO_ENCRYPTION_KEY deve ter ao menos 32 caracteres."

on_error() {
  status=$?
  echo "Deploy falhou (código $status). Estado e logs recentes:" >&2
  docker compose ps >&2 || true
  docker compose logs --tail=100 >&2 || true
  exit "$status"
}
trap on_error ERR

docker compose config --quiet
docker compose up -d --build
docker compose ps

echo "Aguardando saúde da API..."
for attempt in $(seq 1 60); do
  state="$(docker inspect --format='{{.State.Health.Status}}' "$(docker compose ps -q backend)" 2>/dev/null || true)"
  [[ "$state" == healthy ]] && { echo "API saudável em http://localhost:8080/actuator/health"; exit 0; }
  [[ "$state" == unhealthy ]] && fail "Healthcheck da API reportou unhealthy."
  sleep 5
done
fail "API não ficou saudável no tempo limite."
