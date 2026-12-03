param(
    [int]$Port = 8080,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
if (-not (Test-Path -LiteralPath '.env')) {
    throw 'Falta .env con DB_URL, DB_USERNAME y DB_PASSWORD para MariaDB.'
}
foreach ($line in (Get-Content -LiteralPath '.env')) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
    }
}
if (-not $SkipBuild) {
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo compilar la aplicacion.' }
}
& java -jar target/Ecommerce_Shop-0.0.1-SNAPSHOT.jar --spring.profiles.active=default "--server.port=$Port"
exit $LASTEXITCODE
