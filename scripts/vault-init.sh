#!/usr/bin/env bash
set -e
[ -f .vault/init.json ] && { echo "Vault déjà initialisé (.vault/init.json existe)"; exit 1; }
mkdir -p .vault
sleep 3
docker compose exec -T vault vault operator init -key-shares=1 -key-threshold=1 -format=json > .vault/init.json

#initialiser vault