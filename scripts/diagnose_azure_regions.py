"""Fresh subscription survey. VNet validation alone does not prove HA eligibility."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import subprocess

from deploy_azure_ha import ROOT, SENSITIVE, az_path, save

OUTPUT = ROOT / 'target/azure-ha-diagnostics'
CLI = 'az'
GROUP = 'rg-cloudshop-ha'
SUBSCRIPTION = ''
PARAMETERS = None


def command(*args):
    return subprocess.run([CLI, *map(str, args), '--subscription', SUBSCRIPTION,
                           '--only-show-errors', '-o', 'json'], cwd=ROOT,
                          capture_output=True, text=True, encoding='utf-8', errors='replace', timeout=180)


def error_text(response):
    message = response.stderr or response.stdout
    for secret in SENSITIVE:
        message = message.replace(secret, '[REDACTADO]')
    return message[-6000:]


def query(*args):
    response = command(*args)
    if response.returncode:
        raise RuntimeError(error_text(response))
    return json.loads(response.stdout)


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
    result = {'region': region, 'mysqlHA': None, 'networkValidationPassed': None,
              'foundationValidationPassed': None, 'errors': {}}
    try:
        # Refresh on every run: capabilities belong to a subscription and time.
        path = OUTPUT / f'capabilities-{region}.json'
        data = query('rest', '--method', 'get', '--url',
            f'https://management.azure.com/subscriptions/{SUBSCRIPTION}'
            f'/providers/Microsoft.DBforMySQL/locations/{region}/capabilities?api-version=2023-12-30')
        save(path, data)
        result['mysqlHA'] = supports_mysql_ha(data)
    except (OSError, ValueError, RuntimeError, subprocess.TimeoutExpired) as error:
        result['errors']['capabilities'] = str(error)
    try:
        response = command('deployment', 'group', 'validate', '-g', GROUP,
            '-n', f'regioncheck-{region}', '--template-file', OUTPUT / 'regioncheck.json',
            '--parameters', f'location={region}')
        result['networkValidationPassed'] = response.returncode == 0
        if response.returncode:
            result['errors']['networkValidation'] = error_text(response)
    except (OSError, ValueError, subprocess.TimeoutExpired) as error:
        result['errors']['networkValidation'] = str(error)
    if PARAMETERS and result['mysqlHA'] and result['networkValidationPassed']:
        try:
            response = command('deployment', 'group', 'validate', '-g', GROUP,
                '-n', f'hacheck-{region}', '--template-file', ROOT / 'infra/azure/ha/foundation.bicep',
                '--parameters', '@' + str(PARAMETERS), f'location={region}',
                'prefix=ha-check-' + hashlib.sha256(region.encode()).hexdigest()[:6])
            result['foundationValidationPassed'] = response.returncode == 0
            if response.returncode:
                result['errors']['foundationValidation'] = error_text(response)
        except (OSError, ValueError, subprocess.TimeoutExpired) as error:
            result['errors']['foundationValidation'] = str(error)
    save(OUTPUT / f'region-{region}.json', result)
    print(json.dumps({k: v for k, v in result.items() if k != 'errors'}), flush=True)
    return result


def main():
    global CLI, GROUP, SUBSCRIPTION, OUTPUT, PARAMETERS
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--az')
    parser.add_argument('--subscription', default=os.environ.get('SUBSCRIPTION_ID'))
    parser.add_argument('--resource-group', default=GROUP)
    parser.add_argument('--regions', nargs='+')
    parser.add_argument('--output', type=Path, default=OUTPUT)
    parser.add_argument('--parameters', type=Path, help='Private foundation parameters; never upload this file.')
    args = parser.parse_args()
    OUTPUT, GROUP = args.output.resolve(), args.resource_group
    OUTPUT.mkdir(parents=True, exist_ok=True)
    report = {'checkedAt': datetime.now(timezone.utc).isoformat(), 'status': 'blocked',
              'validatedFoundationRegions': [], 'runtimeValidated': False}
    try:
        CLI = az_path(args.az)
        account = subprocess.run([CLI, 'account', 'show', '-o', 'json', '--only-show-errors'],
                                 capture_output=True, text=True, timeout=30)
        if account.returncode:
            raise RuntimeError('Azure no autenticado. Ejecuta az login y az account set --subscription ID.')
        SUBSCRIPTION = args.subscription or json.loads(account.stdout)['id']
        report['subscriptionId'] = SUBSCRIPTION
        query('group', 'show', '--name', GROUP)
        if args.parameters:
            PARAMETERS = args.parameters.resolve()
            parameters = json.loads(PARAMETERS.read_text(encoding='utf-8-sig'))['parameters']
            for name, value in parameters.items():
                if any(word in name.lower() for word in ('password', 'secret', 'token')):
                    if isinstance(value.get('value'), str):
                        SENSITIVE.append(value['value'])
        template = {'$schema': 'https://schema.management.azure.com/schemas/2019-04-01/deploymentTemplate.json#',
                    'contentVersion': '1.0.0.0', 'parameters': {'location': {'type': 'string'}},
                    'resources': [{'type': 'Microsoft.Network/virtualNetworks', 'apiVersion': '2023-11-01',
                                   'name': 'cloudshop-ha-regioncheck', 'location': "[parameters('location')]",
                                   'properties': {'addressSpace': {'addressPrefixes': ['10.90.0.0/16']}}}]}
        save(OUTPUT / 'regioncheck.json', template)
        try:
            save(OUTPUT / 'region-policies.json', query('policy', 'assignment', 'list', '--scope',
                 f'/subscriptions/{SUBSCRIPTION}', '--disable-scope-strict-match'))
        except RuntimeError as error:
            report['policyReadError'] = str(error)
        locations = query('account', 'list-locations')
        regions = [item['name'] for item in locations
                   if item.get('metadata', {}).get('regionType', 'Physical') == 'Physical'
                   and (not args.regions or item['name'] in args.regions)]
        if not regions or (args.regions and set(args.regions) - set(regions)):
            raise RuntimeError('Hay regiones solicitadas que no aparecen en la suscripción.')
        with ThreadPoolExecutor(max_workers=4) as pool:
            results = list(pool.map(survey, regions))
        save(OUTPUT / 'regional-survey.json', results)
        report['validatedFoundationRegions'] = [r['region'] for r in results if r['foundationValidationPassed']]
        report['status'] = 'foundation-validated' if report['validatedFoundationRegions'] else 'no-confirmed-region'
        report['note'] = 'VNet and SKU are preliminary checks. Full template validation does not prove runtime, capacity or VM availability.'
    except (OSError, ValueError, KeyError, RuntimeError, subprocess.TimeoutExpired) as error:
        report['error'] = str(error)
    save(OUTPUT / 'summary.json', report)
    print(json.dumps(report, indent=2, ensure_ascii=False))
    return 0 if report['validatedFoundationRegions'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
