#!/usr/bin/env bash
set -e
KEY=$(jq -r '.unseal_keys_b64[0]' .vault/init.json)
docker compose exec -T vault vault operator unseal "$KEY"


#ouvrir vault pour la première fois à chaque redemarrage de conteneur