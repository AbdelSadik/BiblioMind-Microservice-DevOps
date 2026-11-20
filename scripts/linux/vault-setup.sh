#!/usr/bin/env bash
set -e
set -a; . ./.env; set +a
ROOT=$(jq -r '.root_token' .vault/init.json)
v() { docker compose exec -T -e VAULT_TOKEN="$ROOT" vault vault "$@"; }

v secrets enable -path=secret kv-v2 || true

# ==========================================
# 1. Configuration PostgreSQL
# ==========================================

for app in category-service book-service loan-service review-service notification-service; do
  v kv patch secret/$app \
    spring.datasource.username="$POSTGRES_USER" \
    spring.datasource.password="$POSTGRES_PASSWORD"
done


# ==========================================
# 2. Configuration RabbitMQ
# ==========================================

for app in loan-service notification-service; do
  v kv patch secret/$app \
    spring.rabbitmq.username="$RABBITMQ_USER" \
    spring.rabbitmq.password="$RABBITMQ_PASSWORD"
done


# ==========================================
# 3. Configuration Redis
# ==========================================

for app in loan-service review-service ; do
  v kv patch secret/$app \
    spring.data.redis.password="$REDIS_PASSWORD"
done

for app in api-gateway ; do
  v kv put secret/$app \
    spring.data.redis.password="$REDIS_PASSWORD"
done

v policy write config-server - <<'EOF'
path "secret/data/*" {
  capabilities = ["read"]
}
EOF

v token create -policy=config-server -period=720h -format=json \
  | jq -r '.auth.client_token' > .vault/config-server.token
echo "Token en lecture seule enregistré dans .vault/config-server.token"



