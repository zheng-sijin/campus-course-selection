# Start the Spring Boot backend with dev profile.
# Usage: powershell -File scripts\dev-backend.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $root 'backend')
try {
    mvn -B -ntp spring-boot:run "-Dspring-boot.run.profiles=dev"
} finally {
    Pop-Location
}
