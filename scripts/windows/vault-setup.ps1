$ErrorActionPreference = "Stop"

# Charger le .env
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $k, $v = $_ -split '=', 2
    Set-Item -Path "Env:$($k.Trim())" -Value $v.Trim()
}

# Refuser de continuer si une variable obligatoire manque (évite d'enregistrer des identifiants vides dans Vault)
foreach ($name in "POSTGRES_USER", "POSTGRES_PASSWORD", "RABBITMQ_USER", "RABBITMQ_PASSWORD") {
    $value = [Environment]::GetEnvironmentVariable($name)
    if ([string]::IsNullOrWhiteSpace($value)) {
        throw "La variable $name est absente ou vide dans .env (voir .env.example)."
    }
}

$root = (Get-Content .vault\init.json -Raw | ConvertFrom-Json).root_token

function v {
    docker compose exec -T -e VAULT_TOKEN=$root vault vault @args
}

try { v secrets enable -path=secret kv-v2 } catch { Write-Host "secret/ existe déjà" }

# ==========================================
# 1. PostgreSQL (tous les services) + 2. RabbitMQ (loan-service, notification-service)
# Un seul "kv put" par service : le script peut être relancé sans erreur,
# que le secret existe déjà ou non (identique à vault-setup.sh pour le contenu).
# ==========================================
$postgresApps = "category-service", "book-service", "loan-service", "review-service", "notification-service"
$rabbitApps   = "loan-service", "notification-service"

foreach ($app in $postgresApps) {
    $pairs = @(
        "spring.datasource.username=$env:POSTGRES_USER",
        "spring.datasource.password=$env:POSTGRES_PASSWORD"
    )
    if ($rabbitApps -contains $app) {
        $pairs += "spring.rabbitmq.username=$env:RABBITMQ_USER"
        $pairs += "spring.rabbitmq.password=$env:RABBITMQ_PASSWORD"
    }
    v kv put "secret/$app" @pairs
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