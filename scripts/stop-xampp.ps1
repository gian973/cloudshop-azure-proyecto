param([switch]$PromptPassword)
$ErrorActionPreference = 'Stop'
$mysqlBin = 'C:\xampp\mysql\bin'
$pidFile = 'C:\xampp\mysql\data\mysql.pid'
if (-not (Test-Path -LiteralPath $pidFile)) {
    throw 'No se encontro el PID de MariaDB de XAMPP.'
}
$xamppProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
$xamppProcess = Get-Process -Id $xamppProcessId -ErrorAction Stop
if ($xamppProcess.Path -ine (Join-Path $mysqlBin 'mysqld.exe')) {
    throw 'El proceso no corresponde a MariaDB de XAMPP. No se detuvo.'
}
$xamppListener = netstat -ano -p tcp | Select-String (':3306\s+\S+\s+LISTENING\s+' + $xamppProcessId + '\s*$')
if (-not $xamppListener) {
    throw 'El proceso de XAMPP no escucha en el puerto 3306. No se detuvo ninguna instancia.'
}
$mysqlArguments = @('--protocol=tcp','--host=127.0.0.1','--port=3306','--user=root')
if ($PromptPassword) { $mysqlArguments += '--password' }
$mysqlArguments += 'shutdown'
& (Join-Path $mysqlBin 'mysqladmin.exe') @mysqlArguments
if ($LASTEXITCODE -ne 0) { throw 'No se pudo solicitar el cierre ordenado. No se forzo la detencion.' }
if (-not $xamppProcess.WaitForExit(30000)) {
    throw 'MariaDB sigue cerrando archivos. No lo reinicies ni fuerces su cierre.'
}
Write-Output 'MariaDB de XAMPP se detuvo y termino de cerrar sus archivos.'
