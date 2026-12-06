#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

fail() { echo "ERRO: $*" >&2; exit 1; }
[[ -f .env ]] || fail "Arquivo .env ausente. Copie .env.example e preencha os valores."
chmod 600 .env
command -v docker >/dev/null 2>&1 || fail "Docker não encontrado."
docker compose version >/dev/null 2>&1 || fail "Plugin Docker Compose não encontrado."

# Compose lê .env diretamente. Não o carregamos com `source`, pois isso executaria
# conteúdo do arquivo como código shell.
env_value() {
  local key="$1" line value count
  count="$(grep -c -E "^${key}=" .env || true)"
  [[ "$count" == 1 ]] || return 1
  line="$(grep -m1 -E "^${key}=" .env || true)"
  [[ -n "$line" ]] || return 1
  value="${line#*=}"
  value="${value%$'\r'}"
  case "$value" in
    \"*\") value="${value:1:${#value}-2}" ;;
    \'*\') value="${value:1:${#value}-2}" ;;
  esac
  printf '%s' "$value"
}

required_vars=(DB_USERNAME DB_PASSWORD MYSQL_ROOT_PASSWORD JWT_SECRET CRYPTO_ENCRYPTION_KEY REDIS_PASSWORD RABBITMQ_USERNAME RABBITMQ_PASSWORD RABBITMQ_VIRTUAL_HOST EMAIL_RABBITMQ_EXCHANGE EMAIL_RABBITMQ_ROUTING_KEY EMAIL_SENDER_ADDRESS AWS_S3_BUCKET AWS_REGION BACKEND_BIND_ADDRESS)
for name in "${required_vars[@]}"; do
  value="$(env_value "$name")" || fail "Variável obrigatória ausente, duplicada ou inválida no .env: $name"
  [[ -n "$value" ]] || fail "Variável obrigatória vazia: $name"
done
jwt_secret="$(env_value JWT_SECRET)"
crypto_key="$(env_value CRYPTO_ENCRYPTION_KEY)"
[[ ${#jwt_secret} -ge 32 ]] || fail "JWT_SECRET deve ter ao menos 32 caracteres."
[[ ${#crypto_key} -ge 32 ]] || fail "CRYPTO_ENCRYPTION_KEY deve ter ao menos 32 caracteres."

compose_files=(-f docker-compose.yml)
if [[ -f docker-compose.aws.yml ]]; then
  compose_files+=(-f docker-compose.aws.yml)
  echo "Usando configuração AWS adicional: docker-compose.aws.yml"
fi
compose() { docker compose "${compose_files[@]}" "$@"; }

on_error() {
  status=$?
  echo "Deploy falhou (código $status). Estado e logs recentes:" >&2
  compose ps >&2 || true
  compose logs --tail=100 >&2 || true
  exit "$status"
}
trap on_error ERR

compose config --quiet
compose pull --ignore-buildable
compose up -d --build --wait --wait-timeout 300
compose ps

echo "Aguardando saúde da API..."
for attempt in $(seq 1 60); do
  backend_id="$(compose ps -q backend)"
  [[ -n "$backend_id" ]] || fail "O serviço backend não criou um container."
  state="$(docker inspect --format='{{if .State.Health}}{{.State.Health.Status}}{{else}}missing{{end}}' "$backend_id" 2>/dev/null || true)"
  [[ "$state" == healthy ]] && { echo "API saudável em http://localhost:8080/actuator/health"; exit 0; }
  [[ "$state" == unhealthy ]] && fail "Healthcheck da API reportou unhealthy."
  sleep 5
done
fail "API não ficou saudável no tempo limite."
