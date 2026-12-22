# Start MySQL + Redis for local development.
# Usage: powershell -File scripts\start-infra.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    docker compose up -d mysql redis
    docker compose ps
} finally {
    Pop-Location
}
