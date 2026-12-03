param(
    [Parameter(Mandatory = $true)][string]$StateBucket,
    [Parameter(Mandatory = $true)][ValidatePattern('^[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}$')][string]$ImageTag,
    [string]$Region = 'us-east-1',
    [string]$TfVars = 'terraform.tfvars'
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$projectRoot = Split-Path $PSScriptRoot -Parent
Set-Location $projectRoot

function Invoke-Checked {
    param([string]$Command, [string[]]$Arguments)
    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Fallo en $Command ($LASTEXITCODE)" }
}
foreach ($tool in @('aws', 'terraform', 'docker', 'python')) {
    Get-Command $tool -ErrorAction Stop | Out-Null
}
if (!(Test-Path (Join-Path 'infra/terraform' $TfVars))) { throw "Falta infra/terraform/$TfVars" }
Invoke-Checked 'docker' @('info', '--format', '{{.ServerVersion}}')
Invoke-Checked 'aws' @('sts', 'get-caller-identity', '--region', $Region)
Invoke-Checked '.\mvnw.cmd' @('-B', 'verify')
Invoke-Checked 'python' @('-m', 'unittest', 'discover', '-s', 'scripts/tests', '-v')
Invoke-Checked 'terraform' @('-chdir=infra/terraform', 'init', "-backend-config=bucket=$StateBucket",
    '-backend-config=key=cloudshop/demo.tfstate', "-backend-config=region=$Region", '-backend-config=use_lockfile=true')
Invoke-Checked 'terraform' @('-chdir=infra/terraform', 'validate')
$existing = & terraform -chdir=infra/terraform output -json
if ($LASTEXITCODE -ne 0) { throw 'No se pudo consultar el estado Terraform' }
$outputs = ($existing -join "`n") | ConvertFrom-Json
if ($null -ne $outputs.PSObject.Properties['ecs_cluster_name']) {
    $state = & aws ecs describe-services --region $Region --cluster $outputs.ecs_cluster_name.value --services $outputs.ecs_service_name.value --output json
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo consultar ECS' }
    $service = ($state -join "`n") | ConvertFrom-Json
    if (@($service.services | Where-Object { $_.desiredCount -gt 0 }).Count -gt 0) {
        throw 'El servicio ya esta activo. Actualiza con scripts/deploy_ecs.py o GitHub Actions.'
    }
}
# Terraform muestra el plan y solicita su confirmacion habitual en cada apply.
Invoke-Checked 'terraform' @('-chdir=infra/terraform', 'apply', '-target=aws_ecr_repository.app', "-var-file=$TfVars")
$repository = & terraform -chdir=infra/terraform output -raw ecr_repository_url
if ($LASTEXITCODE -ne 0) { throw 'No se pudo obtener ECR' }
$registry = $repository.Split('/')[0]
$image = "${repository}:$ImageTag"
$loginPassword = & aws ecr get-login-password --region $Region
if ($LASTEXITCODE -ne 0) { throw 'No se pudo autenticar ECR' }
$loginPassword | & docker login --username AWS --password-stdin $registry
$loginPassword = $null
if ($LASTEXITCODE -ne 0) { throw 'Fallo docker login' }
Invoke-Checked 'docker' @('build', '--platform', 'linux/amd64', '-t', $image, '.')
Invoke-Checked 'docker' @('push', $image)
Invoke-Checked 'terraform' @('-chdir=infra/terraform', 'apply', "-var-file=$TfVars", "-var=image_uri=$image", '-var=start_service=false')
$result = & terraform -chdir=infra/terraform output -json
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron obtener las salidas Terraform' }
$outputs = ($result -join "`n") | ConvertFrom-Json
$env:AWS_DEFAULT_REGION = $Region
Invoke-Checked 'python' @('scripts/deploy_ecs.py', '--cluster', $outputs.ecs_cluster_name.value,
    '--service', $outputs.ecs_service_name.value, '--migration-task', $outputs.ecs_migration_task_definition.value,
    '--image', $image, '--migrate-only')
Invoke-Checked 'terraform' @('-chdir=infra/terraform', 'apply', "-var-file=$TfVars", "-var=image_uri=$image", '-var=start_service=true')
Write-Host "Despliegue finalizado: $($outputs.site_url.value)/catalog"
Write-Host "Guarda image_uri=$image y start_service=true en tu archivo tfvars para futuros planes."
