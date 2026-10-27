$ErrorActionPreference = "Stop"

if (Test-Path .vault\init.json) {
    Write-Host "Vault déjà initialisé (.vault\init.json existe)"
    exit 1
}

New-Item -ItemType Directory -Force -Path .vault | Out-Null
Start-Sleep -Seconds 3

$json = docker compose exec -T vault vault operator init -key-shares=1 -key-threshold=1 -format=json
if ($LASTEXITCODE -ne 0) { throw "Échec de l'initialisation de Vault" }

# Écriture en UTF-8 sans BOM (sinon ConvertFrom-Json / jq peuvent poser problème)
[System.IO.File]::WriteAllText(
    (Join-Path (Get-Location) ".vault\init.json"),
    ($json -join "`n"),
    (New-Object System.Text.UTF8Encoding($false))
)

Write-Host "Vault initialisé. Clés enregistrées dans .vault\init.json"