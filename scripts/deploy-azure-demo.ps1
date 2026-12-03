param(
    [string]$SubscriptionId,
    [string]$ResourceGroup = 'rg-cloudshop-demo',
    [string]$Location = 'eastus2',
    [ValidatePattern('^[a-z0-9][a-z0-9-]{1,48}[a-z0-9]$')][string]$AppName,
    [string]$AdminEmail = 'admin@cloudshop.local',
    [string]$AzureCliPath,
    [switch]$PlanOnly,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$projectPath = Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $projectPath
$targetPath = Join-Path $projectPath 'target'
New-Item -ItemType Directory -Path $targetPath -Force | Out-Null
$privatePath=Join-Path $projectPath '.azure/cloudshop'
New-Item -ItemType Directory -Path $privatePath -Force | Out-Null
$statePath = Join-Path $privatePath 'azure-demo-deployment.json'
if (-not $AppName) {
    if (Test-Path -LiteralPath $statePath) {
        $savedState = Get-Content -LiteralPath $statePath -Raw | ConvertFrom-Json
        $AppName = $savedState.appName
        if (-not $PSBoundParameters.ContainsKey('ResourceGroup')) { $ResourceGroup = $savedState.resourceGroup }
        if (-not $PSBoundParameters.ContainsKey('Location')) { $Location = $savedState.location }
        if (-not $SubscriptionId) { $SubscriptionId = $savedState.subscriptionId }
    } else { $AppName = 'cloudshop-demo-' + [guid]::NewGuid().ToString('N').Substring(0,10) }
}
if ($AppName -notmatch '^[a-z0-9][a-z0-9-]{1,48}[a-z0-9]$') { throw 'Nombre de aplicacion no valido.' }
$templatePath = Join-Path $projectPath 'infra/azure/demo-template.json'
$template = Get-Content -LiteralPath $templatePath -Raw | ConvertFrom-Json
$plans = @($template.resources | Where-Object { $_.type -eq 'Microsoft.Web/serverfarms' })
if ($plans.Count -ne 1 -or $plans[0].sku.name -ne 'F1' -or $plans[0].sku.tier -ne 'Free' -or $template.resources.Count -ne 2) {
    throw 'La plantilla debe crear exclusivamente un plan F1 y una web app. No se desplegara otro nivel.'
}
$plan = [ordered]@{
    appName=$AppName; resourceGroup=$ResourceGroup; location=$Location; subscriptionId=$SubscriptionId
    planName="$AppName-plan"; sku='F1'; tier='Free'; database='H2 persistente en /home/cloudshop-data'
    java='21'; instanceCount=1; payment='simulado'; copiesLocalDatabase=$false
}
if ($PlanOnly) {
    $plan | ConvertTo-Json | Set-Content -LiteralPath $statePath -Encoding UTF8
    $plan | ConvertTo-Json
    return
}
if (-not $AzureCliPath) {
    $command = Get-Command az -ErrorAction SilentlyContinue
    if ($command) { $AzureCliPath=$command.Source }
    else { $AzureCliPath=Join-Path $targetPath 'tools/azure-cli/bin/az.cmd' }
}
if (-not (Test-Path -LiteralPath $AzureCliPath)) { throw 'Instala Azure CLI o especifica -AzureCliPath.' }
if (-not $env:AZURE_CONFIG_DIR) { $env:AZURE_CONFIG_DIR=Join-Path $targetPath 'azure-config' }
function Invoke-AzureJson([string[]]$Arguments) {
    $result = & $AzureCliPath @Arguments --only-show-errors --output json
    if ($LASTEXITCODE -ne 0) { throw ('Azure no completo la operacion: ' + ($Arguments[0..([Math]::Min(2,$Arguments.Length-1))] -join ' ')) }
    if ($result) { return ($result -join "`n" | ConvertFrom-Json) }
}
$account = Invoke-AzureJson -Arguments @('account','show')
if (-not $SubscriptionId) { $SubscriptionId=$account.id }
if ($account.id -ne $SubscriptionId) { Invoke-AzureJson -Arguments @('account','set','--subscription',$SubscriptionId) | Out-Null }
$account = Invoke-AzureJson -Arguments @('account','show')
if ($account.state -ne 'Enabled') { throw 'La suscripcion de Azure no esta activa.' }
$plan.subscriptionId=$SubscriptionId
$plan | ConvertTo-Json | Set-Content -LiteralPath $statePath -Encoding UTF8
Write-Output "Destino: $AppName / $ResourceGroup / $Location. Nivel F1 (Free), sin base MySQL de pago."
if (-not $SkipBuild) {
    Push-Location (Join-Path $projectPath 'frontend')
    try { & npm.cmd run build; if ($LASTEXITCODE -ne 0) { throw 'No se pudo compilar el frontend.' } }
    finally { Pop-Location }
    & (Join-Path $projectPath 'mvnw.cmd') -q verify
    if ($LASTEXITCODE -ne 0) { throw 'Las pruebas o el empaquetado de Maven fallaron.' }
}
$jarPath=Join-Path $targetPath 'Ecommerce_Shop-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jarPath)) { throw 'No existe el JAR compilado.' }
$accessPath=Join-Path $privatePath ("azure-demo-access-$AppName.json")
$groupExists=Invoke-AzureJson -Arguments @('group','exists','--name',$ResourceGroup)
$existing=$null
if ($groupExists) { $existing=Invoke-AzureJson -Arguments @('webapp','list','--resource-group',$ResourceGroup,'--query',"[?name=='$AppName'] | [0].name") }
if ($existing -and -not (Test-Path -LiteralPath $accessPath)) {
    throw 'La app ya existe pero falta su archivo local de acceso. No se reemplazaran sus credenciales.'
}
function New-DeploymentSecret {
    $bytes=New-Object byte[] 24
    $random=[Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return ('Cs!' + [Convert]::ToBase64String($bytes))
}
if (Test-Path -LiteralPath $accessPath) { $access=Get-Content -LiteralPath $accessPath -Raw | ConvertFrom-Json }
else {
    $access=[ordered]@{adminEmail=$AdminEmail;adminPassword=(New-DeploymentSecret);databasePassword=(New-DeploymentSecret)}
    $access | ConvertTo-Json | Set-Content -LiteralPath $accessPath -Encoding UTF8
}
$parametersPath=Join-Path $privatePath ("azure-demo-parameters-$AppName.json")
$parameters=[ordered]@{
    '$schema'='https://schema.management.azure.com/schemas/2019-04-01/deploymentParameters.json#'
    contentVersion='1.0.0.0'
    parameters=@{
        appName=@{value=$AppName};location=@{value=$Location};adminEmail=@{value=$access.adminEmail}
        adminPassword=@{value=$access.adminPassword};databasePassword=@{value=$access.databasePassword}
    }
}
$parameters | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $parametersPath -Encoding UTF8
if (-not $groupExists) { Invoke-AzureJson -Arguments @('group','create','--name',$ResourceGroup,'--location',$Location,'--tags','project=cloudshop','purpose=demonstration') | Out-Null }
$existingPlan=Invoke-AzureJson -Arguments @('appservice','plan','list','--resource-group',$ResourceGroup,'--query',"[?name=='$AppName-plan'] | [0].sku.name")
if ($existingPlan -and $existingPlan -ne 'F1') { throw 'El plan existente no es F1. No se modificara ni se desplegara en un plan de pago.' }
Write-Output 'Validando y creando exclusivamente los recursos F1...'
Invoke-AzureJson -Arguments @('deployment','group','validate','--resource-group',$ResourceGroup,'--template-file',$templatePath,'--parameters',"@$parametersPath") | Out-Null
$deployment=Invoke-AzureJson -Arguments @('deployment','group','create','--name','cloudshop-demo','--resource-group',$ResourceGroup,'--template-file',$templatePath,'--parameters',"@$parametersPath",'--query','properties.outputs')
$actualSku=Invoke-AzureJson -Arguments @('appservice','plan','show','--resource-group',$ResourceGroup,'--name',"$AppName-plan",'--query','sku.name')
if ($actualSku -ne 'F1') { throw 'El plan creado no coincide con F1; no se publicara el codigo.' }
Write-Output 'Publicando el JAR; el archivo .env y los respaldos locales no se suben.'
Invoke-AzureJson -Arguments @('webapp','deploy','--resource-group',$ResourceGroup,'--name',$AppName,'--src-path',$jarPath,'--type','jar','--clean','true','--restart','true','--timeout','600000') | Out-Null
$url=$deployment.url.value
if (-not $url) { $hostName=Invoke-AzureJson -Arguments @('webapp','show','--resource-group',$ResourceGroup,'--name',$AppName,'--query','defaultHostName'); $url="https://$hostName" }
$ready=$false
for ($attempt=0;$attempt -lt 40;$attempt++) {
    try { $health=Invoke-RestMethod -Uri "$url/actuator/health" -TimeoutSec 15; if ($health.status -eq 'UP') { $ready=$true;break } } catch { }
    if ($attempt % 6 -eq 0) { Write-Output 'Esperando el arranque de Spring en Azure...' }
    Start-Sleep -Seconds 5
}
if (-not $ready) { throw "Azure recibio el despliegue, pero la app aun no esta saludable. Revisa los registros de $AppName." }
$plan.url=$url
$plan.status='healthy'
$plan.accessFile=$accessPath
$plan | ConvertTo-Json | Set-Content -LiteralPath $statePath -Encoding UTF8
Write-Output "Tienda: $url/shop/"
Write-Output "Administracion: $url/admin"
Write-Output "Acceso administrador guardado localmente en: $accessPath"
