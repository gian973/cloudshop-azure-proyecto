"""Deployment safety tests: no Azure calls and no credentials required."""
from datetime import datetime, timedelta, timezone
import json
import sys
from pathlib import Path
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import deploy_azure_ha
import rollout_azure_ha
import scheduled_activation


def foundation(expired=False):
    expiry = datetime.now(timezone.utc) + timedelta(hours=-1 if expired else 1)
    values = dict(expires=expiry.isoformat(), environmentId='env', identityId='identity',
                  vaultUri='https://example.vault.azure.net/', registryServer='example.azurecr.io',
                  databaseHost='example.mysql.database.azure.com', subscriptionId='subscription',
                  deploymentLocation='westus2', resourcePrefix='cloudshop-ha-w2')
    return {'properties': {'outputs': {k: {'value': v} for k, v in values.items()}}}


class AzureDeploymentSafetyTests(unittest.TestCase):
    def test_mysql_admin_password_requires_three_character_categories(self):
        access = {'databaseAdminPassword': 'abcdef0123456789' * 3, 'databaseAppPassword': 'a1' * 24}
        with self.assertRaisesRegex(RuntimeError, 'política de Azure'):
            deploy_azure_ha.validate_access(access)
        access['databaseAdminPassword'] = 'Valid-OnlyForTests-123!'
        deploy_azure_ha.validate_access(access)

    config = json.loads((deploy_azure_ha.ROOT / 'infra/azure/ha/activation.json').read_text(encoding='utf-8'))

    def test_scheduled_activation_does_not_start_early(self):
        now = datetime(2026, 12, 7, 15, 59, tzinfo=timezone.utc)
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate', now))
        self.assertTrue(scheduled_activation.allowed(self.config, 'validate', now))

    def test_scheduled_activation_opens_at_1100_peru(self):
        self.assertTrue(scheduled_activation.allowed(self.config, 'activate',
                        datetime(2026, 12, 7, 16, 0, tzinfo=timezone.utc)))

    def test_delayed_activation_cannot_start_near_the_presentation(self):
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate',
                         datetime(2026, 12, 7, 21, 1, tzinfo=timezone.utc)))

    def test_annual_cron_cannot_activate_next_year(self):
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate',
                         datetime(2027, 12, 7, 16, 0, tzinfo=timezone.utc)))

    def test_invalid_long_window_is_rejected(self):
        config = {**self.config, 'expiresAt': '2026-12-08T02:00:01Z'}
        with self.assertRaisesRegex(RuntimeError, 'inválida'):
            scheduled_activation.allowed(config, 'activate', datetime.now(timezone.utc))

    def test_configured_cost_matches_window_and_budget(self):
        start = datetime.fromisoformat(self.config['startUtc'])
        end = datetime.fromisoformat(self.config['expiresAt'])
        estimate = round((end - start).total_seconds() / 3600 * .80 + 1, 2)
        self.assertEqual(estimate, self.config['conservativeWindowEstimateUsd'])
        self.assertLessEqual(estimate, self.config['budgetUsd'])

    def test_deployment_rejects_more_than_ten_hours_before_azure_calls(self):
        expiry = (datetime.now(timezone.utc) + timedelta(hours=11)).isoformat()
        with patch.object(sys, 'argv', ['deploy', '--expires-at', expiry]), patch.object(deploy_azure_ha, 'az') as azure:
            with self.assertRaisesRegex(RuntimeError, 'diez horas'):
                deploy_azure_ha.main()
            azure.assert_not_called()

    def test_free_demo_cannot_be_targeted(self):
        with patch.object(sys, 'argv', ['deploy', '--resource-group', 'rg-cloudshop-demo']), patch.object(deploy_azure_ha, 'az') as azure:
            with self.assertRaisesRegex(RuntimeError, 'grupo independiente'):
                deploy_azure_ha.main()
            azure.assert_not_called()

    def test_budget_blocks_activation_before_azure_calls(self):
        with patch.object(sys, 'argv', ['deploy', '--hours', '8', '--budget-usd', '1']), patch.object(deploy_azure_ha, 'az') as azure:
            with self.assertRaisesRegex(RuntimeError, 'presupuesto'):
                deploy_azure_ha.main()
            azure.assert_not_called()

    def test_expired_environment_cannot_be_reactivated_by_ci(self):
        with patch.object(rollout_azure_ha, 'az', return_value=foundation(expired=True)) as azure:
            with self.assertRaisesRegex(RuntimeError, 'venció'):
                rollout_azure_ha.rollout('az', 'rg-cloudshop-ha', 'cloudshop-ha', 'abc123')
            self.assertEqual(azure.call_count, 1)

    def test_failed_migration_prevents_service_deployment(self):
        replies = [foundation(), {'location': 'canadacentral', 'tags': {'purpose': 'academic-ha-demo'}},
                   {}, {'name': 'migration-1'}, {'properties': {'status': 'Failed'}}]
        with patch.object(rollout_azure_ha, 'az', side_effect=replies) as azure:
            with self.assertRaisesRegex(RuntimeError, 'No se modifica la aplicación'):
                rollout_azure_ha.rollout('az', 'rg-cloudshop-ha', 'cloudshop-ha', 'abc123')
            self.assertFalse(any('rollout-service' in call.args for call in azure.call_args_list))
            migration_args = azure.call_args_list[2].args
            self.assertIn('location=westus2', migration_args)
            self.assertIn('prefix=cloudshop-ha-w2', migration_args)
            self.assertIn('/cloudshop-ha-w2-migrate/start?', azure.call_args_list[3].args[-1])


if __name__ == '__main__':
    unittest.main()
