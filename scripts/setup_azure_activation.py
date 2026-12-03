"""Connect a private repository and scoped OIDC identity; schedule, without starting paid compute."""
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys

from deploy_azure_ha import ROOT, SENSITIVE, az, az_path, save
from scheduled_activation import allowed
from datetime import datetime, timezone


def command(*args, data=None, allow_failure=False):
    result = subprocess.run(list(map(str, args)), cwd=ROOT, input=data, capture_output=True,
                            text=True, encoding='utf-8', errors='replace')
    if result.returncode and not allow_failure:
        error = result.stderr or result.stdout
        for secret in SENSITIVE:
            error = error.replace(secret, '[REDACTADO]')
        raise RuntimeError(error[-6000:])
    return result


def audit_staged():
    # Compare candidate files against actual local passwords without printing them.
    private_values = set()
    for path in (ROOT / '.azure').rglob('*.json'):
        try:
            data = json.loads(path.read_text(encoding='utf-8-sig'))
            private_values.update(value for key, value in data.items() if re.search('password|secret|token', key, re.I)
                                  and isinstance(value, str) and len(value) >= 8)
        except (ValueError, AttributeError):
            continue
    local_env = ROOT / '.env'
    if local_env.exists():
        for line in local_env.read_text(encoding='utf-8-sig').splitlines():
            key, separator, value = line.partition('=')
            if separator and re.search('password|secret|token', key, re.I) and len(value.strip()) >= 8:
                private_values.add(value.strip().strip('"\''))
    paths = command('git', 'diff', '--cached', '--name-only', '-z').stdout.split('\0')
    for name in filter(None, paths):
        if name.startswith(('.azure/', 'target/', 'frontend/node_modules/')) or name == '.env':
            raise RuntimeError('Archivo privado entre los archivos de Git: ' + name)
        content = command('git', 'show', ':' + name).stdout
        if any(secret in content for secret in private_values):
            raise RuntimeError('Se detectó una contraseña local en ' + name + '. No se publica.')
        if re.search(r'gh[pousr]_[A-Za-z0-9]{30,}', content):
            raise RuntimeError('Se detectó una credencial GitHub en ' + name + '. No se publica.')


def main():
    config = json.loads((ROOT / 'infra/azure/ha/activation.json').read_text(encoding='utf-8'))
    if not allowed(config, 'validate', datetime.now(timezone.utc)):
        raise RuntimeError('La programación ya venció.')
    cli = az_path()
    gh = shutil.which('gh')
    if not gh:
        raise RuntimeError('Falta GitHub CLI.')
    repo = config['repository']
    if command(gh, 'api', 'user', '--jq', '.login').stdout.strip() != repo.split('/')[0]:
        raise RuntimeError('La cuenta GitHub no coincide con el repositorio autorizado.')
    access_file = ROOT / '.azure/cloudshop-ha/access.json'
    if not access_file.exists():
        raise RuntimeError('Prepara primero el plan local y sus credenciales.')
    if not (ROOT / '.git').exists():
        command('git', 'init', '-b', 'main')
    if command('git', 'branch', '--show-current').stdout.strip() != 'main':
        raise RuntimeError('La programación debe publicarse en main.')
    command('git', 'add', '--all')
    audit_staged()
    staged = command('git', 'diff', '--cached', '--name-only').stdout.strip()
    if staged:
        command('git', 'commit', '-m', 'Programar demo Azure del 7 de diciembre y validacion segura [skip ci]')

    existing = command(gh, 'repo', 'view', repo, '--json', 'isPrivate', allow_failure=True)
    if existing.returncode:
        command(gh, 'repo', 'create', repo, '--private', '--description', 'CloudShop: proyecto académico Azure, IaC y HA temporal')
    elif not json.loads(existing.stdout)['isPrivate']:
        raise RuntimeError('El repositorio debe ser privado; no se cambia su visibilidad automáticamente.')
    oidc = json.loads(command(gh, 'api', f'repos/{repo}/actions/oidc/customization/sub').stdout)
    subject_prefix = oidc.get('sub_claim_prefix', 'repo:' + repo)
    remotes = command('git', 'remote').stdout.splitlines()
    expected_remote = 'https://github.com/' + repo + '.git'
    if 'origin' not in remotes:
        command('git', 'remote', 'add', 'origin', expected_remote)
    elif command('git', 'remote', 'get-url', 'origin').stdout.strip() != expected_remote:
        raise RuntimeError('El remoto origin no coincide. No se modifica.')

    # Both resource groups are empty / identity-only, with no paid app, database or registry.
    for group, purpose in ((config['resourceGroup'], 'academic-ha-demo'),
                           (config['schedulerResourceGroup'], 'scheduled-academic-demo')):
        if az(cli, 'group', 'exists', '--name', group):
            metadata = az(cli, 'group', 'show', '--name', group)
            if metadata.get('tags', {}).get('purpose') != purpose:
                raise RuntimeError('El grupo no pertenece a este proyecto: ' + group)
        az(cli, 'group', 'create', '--name', group, '--location', config['location'],
           '--tags', 'project=cloudshop', 'purpose=' + purpose)
    identity_deployment = az(cli, 'deployment', 'group', 'create', '--name', 'activation-identity',
                             '--resource-group', config['schedulerResourceGroup'], '--template-file',
                             ROOT / 'infra/azure/ha/scheduler.bicep', '--parameters', 'githubRepository=' + repo,
                             'githubSubjectPrefix=' + subject_prefix)
    identity = {key: value['value'] for key, value in identity_deployment['properties']['outputs'].items()}
    scope = f'/subscriptions/{identity["subscriptionId"]}/resourceGroups/{config["resourceGroup"]}'
    assignments = az(cli, 'role', 'assignment', 'list', '--scope', scope)
    if not any(item.get('principalId') == identity['principalId'] and
               item.get('roleDefinitionId', '').endswith('/8e3af657-a8ff-443c-a75c-2fe8c4bcb635') for item in assignments):
        az(cli, 'role', 'assignment', 'create', '--assignee-object-id', identity['principalId'],
           '--assignee-principal-type', 'ServicePrincipal', '--role', 'Owner', '--scope', scope)
    for name, value in {
        'AZURE_BOOTSTRAP_CLIENT_ID': identity['clientId'], 'AZURE_BOOTSTRAP_PRINCIPAL_ID': identity['principalId'],
        'AZURE_TENANT_ID': identity['tenantId'], 'AZURE_SUBSCRIPTION_ID': identity['subscriptionId'],
        'AZURE_OIDC_SUBJECT_PREFIX': subject_prefix,
    }.items():
        command(gh, 'variable', 'set', name, '--repo', repo, '--body', value)
    access = access_file.read_text(encoding='utf-8')
    SENSITIVE.extend(json.loads(access).values())
    command(gh, 'secret', 'set', 'AZURE_HA_ACCESS', '--repo', repo, data=access)
    command('git', '-c', 'credential.helper=', '-c', 'credential.helper=!gh auth git-credential', 'push', '-u', 'origin', 'main')
    command(gh, 'workflow', 'run', 'azure-activation.yml', '--repo', repo, '--ref', 'main', '-f', 'mode=validate')
    result = {**config, 'state': 'scheduled-preflight-requested', 'paidServicesStarted': False,
              'workflowUrl': 'https://github.com/' + repo + '/actions/workflows/azure-activation.yml',
              'bootstrapScope': scope, 'bootstrapRole': 'Owner', 'computerRequired': False}
    result['oidcSubjectPrefix'] = subject_prefix
    save(ROOT / '.azure/cloudshop-ha/schedule.json', result)
    print(json.dumps(result, indent=2))


if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, OSError, ValueError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
