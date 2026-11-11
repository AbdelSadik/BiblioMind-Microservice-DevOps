
$ErrorActionPreference = "Stop"

# ==========================================
# 0. Chargement du .env
# ==========================================

Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $k, $v = $_ -split '=', 2
    Set-Item -Path "Env:$($k.Trim())" -Value $v.Trim()
}

# Vérification des variables obligatoires
foreach ($name in "POSTGRES_USER", "POSTGRES_PASSWORD", "RABBITMQ_USER", "RABBITMQ_PASSWORD", "REDIS_PASSWORD") {
    $value = [Environment]::GetEnvironmentVariable($name)
    if ([string]::IsNullOrWhiteSpace($value)) {
        throw "La variable $name est absente ou vide dans .env."
    }
}

$root = (Get-Content .vault\init.json -Raw | ConvertFrom-Json).root_token

function v {
    docker compose exec -T -e "VAULT_TOKEN=$root" vault vault @args
}

try { v secrets enable -path=secret kv-v2 } catch {
    Write-Host "secret/ existe déjà"
}

# ==========================================
# 1. PostgreSQL
# ==========================================

$postgresApps = "category-service", "book-service", "loan-service", "review-service", "notification-service"

foreach ($app in $postgresApps) {
    $pairs = @(
        "spring.datasource.username=$env:POSTGRES_USER",
        "spring.datasource.password=$env:POSTGRES_PASSWORD"
    )
    v kv patch "secret/$app" @pairs
}

# ==========================================
# 2. RabbitMQ
# ==========================================

$rabbitApps = "loan-service", "notification-service"

foreach ($app in $rabbitApps) {
    $pairs = @(
        "spring.rabbitmq.username=$env:RABBITMQ_USER",
        "spring.rabbitmq.password=$env:RABBITMQ_PASSWORD"
    )
    v kv patch "secret/$app" @pairs
}

# ==========================================
# 3. Redis
# ==========================================

$redisApps = "loan-service", "review-service"

foreach ($app in $redisApps) {
    $pairs = @(
        "spring.data.redis.password=$env:REDIS_PASSWORD"
    )
    v kv patch "secret/$app" @pairs
}

# ==========================================
# 4. Policy Config Server
# ==========================================

$policy = @'
path "secret/data/*" {
  capabilities = ["read"]
}
'@

$policy | docker compose exec -T -e "VAULT_TOKEN=$root" vault vault policy write config-server -

# ==========================================
# 5. Génération du token Config Server
# ==========================================

$token = (v token create -policy=config-server -period=720h -format=json | ConvertFrom-Json).auth.client_token

Set-Content -Path .vault\config-server.token -Value $token -NoNewline -Encoding ascii

Write-Host "Token en lecture seule enregistré dans .vault\config-server.token"
