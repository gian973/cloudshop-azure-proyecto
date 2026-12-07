"""Prepare / deploy an isolated, expiring Azure academic HA environment."""
import argparse
import base64
from datetime import datetime, timedelta, timezone
import json
import os
import re
from pathlib import Path
import secrets
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
SENSITIVE = []


def az_path(explicit=None):
    candidate = explicit or shutil.which('az') or ROOT / 'target/tools/azure-cli/bin/az.cmd'
    if not Path(candidate).exists():
        raise RuntimeError('Instala Azure CLI o indica --az.')
    return str(candidate)


def az(cli, *args):
    result = subprocess.run([cli, *map(str, args), '--only-show-errors', '--output', 'json'],
                            cwd=ROOT, capture_output=True, text=True, encoding='utf-8', errors='replace')
    if result.returncode:
        message = result.stderr or result.stdout
        for value in SENSITIVE:
            message = message.replace(value, '[REDACTADO]')
        raise RuntimeError(message[-12000:])
    return json.loads(result.stdout) if result.stdout.strip() else None


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def validate_access(access):
    password = access['databaseAdminPassword']
    categories = sum(bool(re.search(pattern, password)) for pattern in (r'[a-z]', r'[A-Z]', r'[0-9]', r'[^A-Za-z0-9]'))
    if not 8 <= len(password) <= 128 or categories < 3:
        raise RuntimeError('La contraseña de administración MySQL no cumple la política de Azure; no se despliega.')
    if not re.fullmatch(r'[A-Za-z0-9]{24,128}', access['databaseAppPassword']):
        raise RuntimeError('La contraseña SQL de aplicación no cumple el contrato del migrador.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--az')
    parser.add_argument('--resource-group', default='rg-cloudshop-ha')
    parser.add_argument('--prefix', default='cloudshop-ha')
    parser.add_argument('--location', default='canadacentral')
    parser.add_argument('--github-repository', default='gian973/cloudshop-azure-proyecto')
    parser.add_argument('--hours', type=int, default=4, choices=range(1, 11))
    parser.add_argument('--expires-at', help='Fecha UTC fija; no permite ampliar la ventana más de 10 horas.')
    parser.add_argument('--budget-usd', type=int, default=20, choices=range(1, 21))
    parser.add_argument('--plan-only', action='store_true')
    args = parser.parse_args()
    if args.resource_group == 'rg-cloudshop-demo' or not args.resource_group.startswith('rg-cloudshop-ha'):
        raise RuntimeError('Usa un grupo independiente con prefijo rg-cloudshop-ha.')
    now = datetime.now(timezone.utc)
    end = (datetime.fromisoformat(args.expires_at.replace('Z', '+00:00')) if args.expires_at
           else now + timedelta(hours=args.hours))
    if end.tzinfo is None or not 0 < (end - now).total_seconds() <= 10 * 3600:
        raise RuntimeError('La fecha de retirada debe estar entre ahora y diez horas después.')
    estimate = round((end - now).total_seconds() / 3600 * .80 + 1, 2)
    if estimate > args.budget_usd:
        raise RuntimeError('La estimación conservadora supera el presupuesto. Reduce --hours.')
    cli = az_path(args.az)
    state_dir = ROOT / '.azure/cloudshop-ha'
    access_path = state_dir / 'access.json'
    group_exists = not args.plan_only and az(cli, 'group', 'exists', '--name', args.resource_group)
    if group_exists:
        group = az(cli, 'group', 'show', '--name', args.resource_group)
        if group.get('tags', {}).get('purpose') != 'academic-ha-demo':
            raise RuntimeError('El grupo existente no pertenece a esta demostración. No se modifica.')
        if not access_path.exists():
            raise RuntimeError('Faltan las credenciales originales. No se cambian los secretos del entorno existente.')
    if access_path.exists():
        access = json.loads(access_path.read_text(encoding='utf-8'))
    else:
        access = {'adminEmail': 'admin@cloudshop.local', 'adminPassword': secrets.token_urlsafe(28) + 'Aa1!',
                  'databaseAdminPassword': secrets.token_urlsafe(36) + 'Aa1!', 'databaseAppPassword': secrets.token_hex(24)}
        save(access_path, access)
    validate_access(access)
    SENSITIVE.extend([access[k] for k in access if k.endswith('Password')])
    expiry = end.astimezone(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
    parameters = {
        'prefix': args.prefix, 'location': args.location,
        'databaseAdminPassword': access['databaseAdminPassword'],
        'databaseAppPassword': access['databaseAppPassword'], 'adminPassword': access['adminPassword'],
        'expiresAt': expiry, 'budgetUsd': args.budget_usd, 'githubRepository': args.github_repository,
        'githubSubjectPrefix': os.environ.get('AZURE_OIDC_SUBJECT_PREFIX', 'repo:' + args.github_repository),
    }
    provisioner = os.environ.get('AZURE_BOOTSTRAP_PRINCIPAL_ID', '')
    if not provisioner and not args.plan_only:
        token = az(cli, 'account', 'get-access-token')['accessToken']
        SENSITIVE.append(token)
        payload = token.split('.')[1]
        provisioner = json.loads(base64.urlsafe_b64decode(payload + '=' * (-len(payload) % 4)))['oid']
    parameters['provisionerObjectId'] = provisioner
    parameter_file = state_dir / 'parameters.json'
    save(parameter_file, {'$schema': 'https://schema.management.azure.com/schemas/2019-04-01/deploymentParameters.json#',
                          'contentVersion': '1.0.0.0', 'parameters': {k: {'value': v} for k, v in parameters.items()}})
    template = ROOT / 'infra/azure/ha/foundation.bicep'
    service = ROOT / 'infra/azure/ha/service.bicep'
    for path in (template, service):
        result = subprocess.run([cli, 'bicep', 'build', '--file', str(path), '--outfile',
                                 str(ROOT / 'target' / (path.stem + '-ha.json'))], cwd=ROOT)
        if result.returncode:
            raise RuntimeError('Bicep no pasó la validación.')
    summary = {'resourceGroup': args.resource_group, 'location': args.location, 'expiresAt': expiry,
               'budgetUsd': args.budget_usd, 'conservativeWindowEstimateUsd': estimate,
               'replicas': 2, 'mysqlHA': 'ZoneRedundant', 'automaticCleanup': True,
               'preservesFreeDemo': True, 'githubRepository': args.github_repository}
    save(state_dir / 'plan.json', summary)
    print(json.dumps(summary, indent=2))
    if args.plan_only:
        return
    if not group_exists:
        az(cli, 'group', 'create', '--name', args.resource_group, '--location', args.location,
           '--tags', 'project=cloudshop', 'purpose=academic-ha-demo', f'expiresAt={expiry}')
    print('Validando la plantilla con Azure...', flush=True)
    az(cli, 'deployment', 'group', 'validate', '--resource-group', args.resource_group,
       '--template-file', template, '--parameters', '@' + str(parameter_file))
    print('Creando infraestructura con retirada automática. MySQL puede tardar varios minutos...', flush=True)
    result = az(cli, 'deployment', 'group', 'create', '--name', 'foundation', '--resource-group', args.resource_group,
                '--template-file', template, '--parameters', '@' + str(parameter_file))
    outputs = {k: v['value'] for k, v in result['properties']['outputs'].items()}
    save(state_dir / 'foundation.json', outputs)
    summary['status'] = 'foundation-ready'
    save(state_dir / 'deployment.json', summary)
    print('Infraestructura lista. Configura las variables OIDC y ejecuta azure-ha.yml para publicar la imagen.')


if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, OSError, ValueError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
