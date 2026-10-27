$ErrorActionPreference = "Stop"

$key = (Get-Content .vault\init.json -Raw | ConvertFrom-Json).unseal_keys_b64[0]

docker compose exec -T vault vault operator unseal $key
if ($LASTEXITCODE -ne 0) { throw "Échec du descellement" }