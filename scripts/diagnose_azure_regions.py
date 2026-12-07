"""Read-only regional survey: capabilities and ARM validation, never deployment."""
from concurrent.futures import ThreadPoolExecutor
import json
import os
from pathlib import Path
import subprocess

OUTPUT = Path('target/azure-ha-diagnostics')


def command(*args):
    return subprocess.run(['az', *args, '--only-show-errors', '-o', 'json'],
                          capture_output=True, text=True, timeout=90)


def supports_mysql_ha(data):
    return any('ZoneRedundant' in zone.get('supportedHAMode', [])
               and any(edition.get('name') == 'GeneralPurpose'
                       and any(version.get('name') == '8.0.21'
                               and any(sku.get('name') == 'Standard_D2ads_v5'
                                       for sku in version.get('supportedSkus', []))
                               for version in edition.get('supportedServerVersions', []))
                       for edition in zone.get('supportedFlexibleServerEditions', []))
               for zone in data.get('value', []))


def survey(region):
    result = {'region': region, 'mysqlHA': False, 'regionAllowed': False}
    try:
        path = OUTPUT / f'capabilities-{region}.json'
        if not path.exists() or not path.stat().st_size:
            response = command('rest', '--method', 'get', '--url',
                f'https://management.azure.com/subscriptions/{os.environ["SUBSCRIPTION_ID"]}'
                f'/providers/Microsoft.DBforMySQL/locations/{region}/capabilities?api-version=2023-12-30')
            if response.returncode:
                result['error'] = response.stderr[-2000:]
                return result
            path.write_text(response.stdout, encoding='utf-8')
        result['mysqlHA'] = supports_mysql_ha(json.loads(path.read_text(encoding='utf-8')))
        if result['mysqlHA']:
            response = command('deployment', 'group', 'validate', '-g', 'rg-cloudshop-ha',
                '-n', f'regioncheck-{region}', '--template-file', 'target/regioncheck.json',
                '--parameters', f'location={region}')
            result['regionAllowed'] = response.returncode == 0
            if response.returncode:
                result['error'] = response.stderr[-2000:]
        print(json.dumps({k: v for k, v in result.items() if k != 'error'}), flush=True)
    except (OSError, ValueError, subprocess.TimeoutExpired) as error:
        result['error'] = str(error)
    return result


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    response = command('account', 'list-locations')
    response.check_returncode()
    locations = json.loads(response.stdout)
    regions = [item['name'] for item in locations
               if item.get('metadata', {}).get('regionType', 'Physical') == 'Physical']
    with ThreadPoolExecutor(max_workers=4) as pool:
        results = list(pool.map(survey, regions))
    (OUTPUT / 'regional-survey.json').write_text(json.dumps(results, indent=2), encoding='utf-8')
    print('Regiones con capacidad HA y validacion regional aprobada:',
          [result['region'] for result in results if result['mysqlHA'] and result['regionAllowed']], flush=True)


if __name__ == '__main__':
    main()
