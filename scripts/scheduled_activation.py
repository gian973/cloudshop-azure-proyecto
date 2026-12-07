"""Date guard and safe preparation for the one-off Azure activation."""
import argparse
from datetime import datetime, timezone
import json
import os
import subprocess
import sys
import urllib.request

from deploy_azure_ha import ROOT, az, az_path


def allowed(config, mode, now):
    start = datetime.fromisoformat(config['startUtc'].replace('Z', '+00:00'))
    latest = datetime.fromisoformat(config['latestStartUtc'].replace('Z', '+00:00'))
    end = datetime.fromisoformat(config['expiresAt'].replace('Z', '+00:00'))
    if not start < latest < end or (end - start).total_seconds() > 10 * 3600:
        raise RuntimeError('Ventana de activación inválida.')
    return now < end if mode == 'validate' else start <= now <= latest


def output(key, value):
    if os.environ.get('GITHUB_OUTPUT'):
        with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as stream:
            stream.write(f'{key}={value}\n')
    print(f'{key}={value}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mode', choices=('validate', 'activate'), default='validate')
    parser.add_argument('--guard-only', action='store_true')
    args = parser.parse_args()
    config = json.loads((ROOT / 'infra/azure/ha/activation.json').read_text(encoding='utf-8'))
    eligible = allowed(config, args.mode, datetime.now(timezone.utc))
    output('eligible', str(eligible).lower())
    if not eligible or args.guard_only:
        return
    cli = az_path()
    group = config['resourceGroup']
    metadata = az(cli, 'group', 'show', '--name', group)
    if group != 'rg-cloudshop-ha' or metadata.get('tags', {}).get('purpose') != 'academic-ha-demo':
        raise RuntimeError('La activación no puede modificar este grupo.')
    if args.mode == 'activate':
        # A backup cron invocation must not repeat a successful activation.
        resources = az(cli, 'resource', 'list', '--resource-group', group, '--resource-type', 'Microsoft.App/containerApps')
        if any(resource['name'] == config['prefix'] + '-shop' for resource in resources):
            app = az(cli, 'rest', '--method', 'get', '--url',
                     'https://management.azure.com' + next(r['id'] for r in resources
                     if r['name'] == config['prefix'] + '-shop') + '?api-version=2024-03-01')
            fqdn = app.get('properties', {}).get('configuration', {}).get('ingress', {}).get('fqdn')
            if fqdn:
                try:
                    with urllib.request.urlopen('https://' + fqdn + '/actuator/health/readiness', timeout=10) as response:
                        if response.status == 200 and json.load(response).get('status') == 'UP':
                            output('alreadyReady', 'true')
                            return
                except (OSError, ValueError):
                    pass
    command = [sys.executable, str(ROOT / 'scripts/deploy_azure_ha.py'), '--resource-group', group,
               '--prefix', config['prefix'], '--location', config['location'],
               '--github-repository', config['repository'], '--hours', '6', '--budget-usd', str(config['budgetUsd'])]
    if args.mode == 'validate':
        subprocess.run([*command, '--plan-only'], cwd=ROOT, check=True)
        # ARM validation does not create the database, registry or containers.
        az(cli, 'deployment', 'group', 'validate', '--resource-group', group,
           '--template-file', ROOT / 'infra/azure/ha/foundation.bicep', '--parameters',
           '@' + str(ROOT / '.azure/cloudshop-ha/parameters.json'))
        print('Validación Azure correcta. No se crearon los servicios de pago.')
    else:
        subprocess.run([*command, '--expires-at', config['expiresAt']], cwd=ROOT, check=True)
        output('alreadyReady', 'false')


if __name__ == '__main__':
    main()
