"""Deployment safety tests: no Azure calls and no credentials required."""
from datetime import datetime, timedelta, timezone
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
                  databaseHost='example.mysql.database.azure.com', subscriptionId='subscription')
    return {'properties': {'outputs': {k: {'value': v} for k, v in values.items()}}}


class AzureDeploymentSafetyTests(unittest.TestCase):
    def test_mysql_admin_password_requires_three_character_categories(self):
        access = {'databaseAdminPassword': 'abcdef0123456789' * 3, 'databaseAppPassword': 'a1' * 24}
        with self.assertRaisesRegex(RuntimeError, 'política de Azure'):
            deploy_azure_ha.validate_access(access)
        access['databaseAdminPassword'] = 'Valid-OnlyForTests-123!'
        deploy_azure_ha.validate_access(access)

    config = {'startUtc': '2026-12-07T19:30:00Z', 'latestStartUtc': '2026-12-07T21:00:00Z',
              'expiresAt': '2026-12-08T01:30:00Z'}

    def test_scheduled_activation_does_not_start_early(self):
        now = datetime(2026, 12, 7, 19, 29, tzinfo=timezone.utc)
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate', now))
        self.assertTrue(scheduled_activation.allowed(self.config, 'validate', now))

    def test_scheduled_activation_opens_at_1430_peru(self):
        self.assertTrue(scheduled_activation.allowed(self.config, 'activate',
                        datetime(2026, 12, 7, 19, 30, tzinfo=timezone.utc)))

    def test_delayed_activation_cannot_start_near_the_presentation(self):
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate',
                         datetime(2026, 12, 7, 21, 1, tzinfo=timezone.utc)))

    def test_annual_cron_cannot_activate_next_year(self):
        self.assertFalse(scheduled_activation.allowed(self.config, 'activate',
                         datetime(2027, 12, 7, 19, 30, tzinfo=timezone.utc)))

    def test_invalid_long_window_is_rejected(self):
        config = {**self.config, 'expiresAt': '2026-12-09T01:30:00Z'}
        with self.assertRaisesRegex(RuntimeError, 'inválida'):
            scheduled_activation.allowed(config, 'activate', datetime.now(timezone.utc))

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


if __name__ == '__main__':
    unittest.main()
