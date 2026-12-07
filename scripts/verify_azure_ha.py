"""Read-only evidence of Azure zone redundancy, live replicas and health."""
import argparse
from datetime import datetime, timezone
import json
import time
import urllib.request

from deploy_azure_ha import ROOT, az, az_path, save


def verify(cli, group, prefix):
    data = az(cli, 'deployment', 'group', 'show', '--resource-group', group, '--name', 'foundation')
    values = {k: v['value'] for k, v in data['properties']['outputs'].items()}
    prefix = values.get('resourcePrefix', prefix)
    base = f'https://management.azure.com/subscriptions/{values["subscriptionId"]}/resourceGroups/{group}'

    def get(path, version='2024-03-01'):
        return az(cli, 'rest', '--method', 'get', '--url', f'{base}/providers/{path}?api-version={version}')

    env = az(cli, 'rest', '--method', 'get', '--url',
             'https://management.azure.com' + values['environmentId'] + '?api-version=2024-03-01')
    app = get(f'Microsoft.App/containerApps/{prefix}-shop')
    mysql = get(f'Microsoft.DBforMySQL/flexibleServers/{values["databaseName"]}', '2023-12-30')
    revision = app['properties']['latestReadyRevisionName']
    # Traffic can become ready before the second replica finishes starting.
    for attempt in range(37):
        replicas = get(f'Microsoft.App/containerApps/{prefix}-shop/revisions/{revision}/replicas')['value']
        ready = [replica for replica in replicas if replica['properties'].get('runningState') == 'Running'
                 and replica['properties'].get('containers')
                 and all(container.get('ready') for container in replica['properties']['containers'])]
        if len(ready) >= 2 or attempt == 36:
            break
        time.sleep(5)
    url = 'https://' + app['properties']['configuration']['ingress']['fqdn']
    with urllib.request.urlopen(url + '/actuator/health/readiness', timeout=20) as response:
        health = json.load(response)['status']
    report = {
        'checkedAt': datetime.now(timezone.utc).isoformat(), 'url': url,
        'zoneRedundantEnvironment': env['properties'].get('zoneRedundant'),
        'mysqlHighAvailability': mysql['properties'].get('highAvailability') or {},
        'minimumReplicas': app['properties']['template']['scale']['minReplicas'],
        'readyReplicas': len(ready), 'revision': revision, 'readiness': health,
        'expiresAt': values['expires'], 'faultInjectionPerformed': False,
    }
    save(ROOT / 'target/azure-ha-runtime-evidence.json', report)
    print(json.dumps(report, indent=2))
    if not report['zoneRedundantEnvironment'] or report['mysqlHighAvailability'].get('mode') != 'ZoneRedundant':
        raise RuntimeError('La infraestructura no confirma redundancia entre zonas.')
    if report['mysqlHighAvailability'].get('state') != 'Healthy':
        raise RuntimeError('MySQL todavía no confirma un standby saludable.')
    if len(ready) < 2 or health != 'UP':
        raise RuntimeError('Todavía no hay dos réplicas listas o la aplicación no está saludable.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--az')
    parser.add_argument('--resource-group', default='rg-cloudshop-ha')
    parser.add_argument('--prefix', default='cloudshop-ha')
    args = parser.parse_args()
    verify(az_path(args.az), args.resource_group, args.prefix)
