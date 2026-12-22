# Start the Vite dev server.
# Usage: powershell -File scripts\dev-frontend.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $root 'frontend')
try {
    if (-not (Test-Path 'node_modules')) {
        npm install --no-audit --no-fund
    }
    npm run dev
} finally {
    Pop-Location
}
