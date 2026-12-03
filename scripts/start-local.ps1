param(
    [int]$Port = 8080,
    [string]$AdminEmail = "admin@cloudshop.local",
    [string]$AdminPassword = $env:ADMIN_PASSWORD,
    [switch]$SkipBuild
)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
if (-not $AdminPassword) {
    $accessFile = Join-Path (Get-Location) "target/local-access.json"
    if (Test-Path -LiteralPath $accessFile) {
        $access = Get-Content -LiteralPath $accessFile -Raw | ConvertFrom-Json
        $AdminEmail = $access.email
        $AdminPassword = $access.password
    } else {
        $AdminPassword = "Cs!" + [guid]::NewGuid().ToString("N")
    }
}
if (-not $SkipBuild) {
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw "No se pudo compilar la aplicación" }
}
$env:ADMIN_EMAIL = $AdminEmail
$env:ADMIN_PASSWORD = $AdminPassword
New-Item -ItemType Directory -Force -Path target | Out-Null
@{ email = $AdminEmail; password = $AdminPassword; url = "http://localhost:$Port" } |
    ConvertTo-Json | Set-Content -LiteralPath target/local-access.json -Encoding UTF8
Write-Host "Tienda: http://localhost:$Port/catalog"
Write-Host "Administración: http://localhost:$Port/admin"
Write-Host "Correo: $AdminEmail"
Write-Host "Contraseña local: $AdminPassword"
Write-Host "Credenciales guardadas en target/local-access.json. Registra el cliente en /register."
& java -jar target/Ecommerce_Shop-0.0.1-SNAPSHOT.jar --spring.profiles.active=local "--server.port=$Port"
exit $LASTEXITCODE
