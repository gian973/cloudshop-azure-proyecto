"""Migrate once, roll out a commit-tagged image and verify Azure readiness."""
import argparse
from datetime import datetime, timezone
import json
import time
import urllib.request

from deploy_azure_ha import ROOT, az, az_path, save


def rollout(cli, group, prefix, image_tag):
    deployment = az(cli, 'deployment', 'group', 'show', '--resource-group', group, '--name', 'foundation')
    values = {k: v['value'] for k, v in deployment['properties']['outputs'].items()}
    prefix = values.get('resourcePrefix', prefix)
    expiry = datetime.fromisoformat(values['expires'].replace('Z', '+00:00'))
    if expiry <= datetime.now(timezone.utc):
        raise RuntimeError('La ventana de demostración venció. No se reactiva automáticamente.')
    metadata = az(cli, 'group', 'show', '--name', group)
    if metadata.get('tags', {}).get('purpose') != 'academic-ha-demo':
        raise RuntimeError('Grupo no autorizado para este despliegue.')
    parameters = {
        'prefix': prefix, 'location': values.get('deploymentLocation', metadata['location']), 'expiresAt': values['expires'],
        'environmentId': values['environmentId'], 'identityId': values['identityId'],
        'vaultUri': values['vaultUri'], 'registryServer': values['registryServer'],
        'databaseHost': values['databaseHost'], 'imageTag': image_tag,
    }

    def phase(name):
        return az(cli, 'deployment', 'group', 'create', '--name', 'rollout-' + name,
                  '--resource-group', group, '--template-file', ROOT / 'infra/azure/ha/service.bicep',
                  '--parameters', *[f'{k}={v}' for k, v in {**parameters, 'phase': name}.items()])

    print('Preparando la migración con credenciales separadas...', flush=True)
    phase('migration')
    base = (f'https://management.azure.com/subscriptions/{values["subscriptionId"]}'
            f'/resourceGroups/{group}/providers/Microsoft.App/jobs/{prefix}-migrate')
    execution = az(cli, 'rest', '--method', 'post', '--url', base + '/start?api-version=2024-03-01')
    execution_name = execution['name']
    for _ in range(100):
        status = az(cli, 'rest', '--method', 'get', '--url',
                    base + f'/executions/{execution_name}?api-version=2024-03-01')
        state = status.get('properties', {}).get('status')
        if state == 'Succeeded':
            break
        if state in ('Failed', 'Stopped', 'Degraded'):
            raise RuntimeError(f'Migración {execution_name}: {state}. No se modifica la aplicación.')
        time.sleep(10)
    else:
        raise RuntimeError('La migración no terminó dentro del tiempo previsto.')
    print('Migración correcta. Publicando dos réplicas...', flush=True)
    result = phase('service')
    url = result['properties']['outputs']['url']['value']
    for _ in range(60):
        try:
            with urllib.request.urlopen(url + '/actuator/health/readiness', timeout=10) as response:
                if response.status == 200 and json.load(response).get('status') == 'UP':
                    report = {'url': url, 'imageTag': image_tag, 'migration': execution_name,
                              'health': 'UP', 'expiresAt': values['expires'], 'resourceGroup': group}
                    save(ROOT / 'target/azure-ha-deployment-report.json', report)
                    print(json.dumps(report, indent=2))
                    return
        except (OSError, ValueError):
            pass
        time.sleep(5)
    raise RuntimeError('La nueva revisión no pasó readiness. Revisa el tráfico y los logs de Container Apps.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--az')
    parser.add_argument('--resource-group', default='rg-cloudshop-ha')
    parser.add_argument('--prefix', default='cloudshop-ha')
    parser.add_argument('--image-tag', required=True)
    args = parser.parse_args()
    rollout(az_path(args.az), args.resource_group, args.prefix, args.image_tag)
