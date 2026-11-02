$ErrorActionPreference = "Stop"

# Charger le .env
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $k, $v = $_ -split '=', 2
    Set-Item -Path "Env:$($k.Trim())" -Value $v.Trim()
}

$root = (Get-Content .vault\init.json -Raw | ConvertFrom-Json).root_token

function v {
    docker compose exec -T -e VAULT_TOKEN=$root vault vault @args
}

try { v secrets enable -path=secret kv-v2 } catch { Write-Host "secret/ existe déjà" }

foreach ($app in "category-service","book-service","loan-service","review-service") {
    v kv put "secret/$app" `
        "spring.datasource.username=$env:POSTGRES_USER" `
        "spring.datasource.password=$env:POSTGRES_PASSWORD"
}

$policy = @'
path "secret/data/*" {
  capabilities = ["read"]
}
'@
$policy | docker compose exec -T -e VAULT_TOKEN=$root vault vault policy write config-server -

$token = (v token create -policy=config-server -period=720h -format=json | ConvertFrom-Json).auth.client_token
Set-Content -Path .vault\config-server.token -Value $token -NoNewline -Encoding ascii
Write-Host "Token en lecture seule enregistré dans .vault\config-server.token"