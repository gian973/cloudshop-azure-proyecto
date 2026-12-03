import argparse
import copy
import json
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import deploy_ecs as deploy


class DeploymentTests(unittest.TestCase):
    def setUp(self):
        self.args = argparse.Namespace(cluster="cluster", service="shop", image="ecr:commit",
                                       migration_task="shop-migrate", timeout=30, migrate_only=False)
        self.service = {"taskDefinition": "old:1", "desiredCount": 1,
                        "networkConfiguration": {"awsvpcConfiguration": {
                            "subnets": ["private"], "securityGroups": ["app"], "assignPublicIp": "DISABLED"}}}

    @patch.object(deploy, "aws")
    def test_registration_preserves_security_and_changes_only_target_image(self, aws):
        source = {"family": "shop", "revision": 5, "status": "ACTIVE", "executionRoleArn": "execution",
                  "containerDefinitions": [{"name": "app", "image": "old", "secrets": [{"name": "DB_PASSWORD", "valueFrom": "secret"}]},
                                           {"name": "sidecar", "image": "unchanged"}],
                  "runtimePlatform": {"cpuArchitecture": "X86_64"}}
        def respond(*args):
            if args[1] == "describe-task-definition":
                return {"taskDefinition": copy.deepcopy(source)}
            payload = json.loads(Path(args[-1].removeprefix("file://")).read_text(encoding="utf-8"))
            self.assertNotIn("revision", payload)
            self.assertNotIn("status", payload)
            self.assertEqual("new", payload["containerDefinitions"][0]["image"])
            self.assertEqual(source["containerDefinitions"][0]["secrets"], payload["containerDefinitions"][0]["secrets"])
            self.assertEqual("unchanged", payload["containerDefinitions"][1]["image"])
            return {"taskDefinition": {"taskDefinitionArn": "new:6"}}
        aws.side_effect = respond
        self.assertEqual("new:6", deploy.register_image("shop", "app", "new"))

    @patch.object(deploy, "aws")
    def test_run_task_failure_is_fatal(self, aws):
        aws.return_value = {"tasks": [], "failures": [{"reason": "RESOURCE:MEMORY"}]}
        with self.assertRaisesRegex(RuntimeError, "iniciar"):
            deploy.migrate("cluster", "migration", {}, 30)

    @patch.object(deploy, "aws")
    def test_migration_nonzero_or_missing_exit_code_is_fatal(self, aws):
        for code in [1, None]:
            aws.side_effect = [{"tasks": [{"taskArn": "task"}]}, {"tasks": [{
                "lastStatus": "STOPPED", "stopCode": "EssentialContainerExited",
                "containers": [{"name": "migration", "exitCode": code}]}]}]
            with self.assertRaisesRegex(RuntimeError, "fallida"):
                deploy.migrate("cluster", "migration", {}, 30)

    @patch.object(deploy, "aws")
    def test_successful_migration(self, aws):
        aws.side_effect = [{"tasks": [{"taskArn": "task"}]}, {"tasks": [{
            "lastStatus": "STOPPED", "stopCode": "EssentialContainerExited",
            "containers": [{"name": "migration", "exitCode": 0}]}]}]
        self.assertEqual("task", deploy.migrate("cluster", "migration", {}, 30))

    @patch.object(deploy, "service_state")
    def test_stable_previous_revision_is_not_success(self, state):
        state.return_value = {**self.service, "runningCount": 1, "deployments": [{
            "taskDefinition": "old:1", "rolloutState": "COMPLETED"}]}
        with self.assertRaisesRegex(RuntimeError, "revirtio"):
            deploy.wait_service("cluster", "shop", "new:2", 30)

    @patch.object(deploy, "aws")
    @patch.object(deploy, "migrate", side_effect=RuntimeError("migration failed"))
    @patch.object(deploy, "register_image", return_value="migration:2")
    @patch.object(deploy, "service_state")
    def test_migration_failure_never_updates_service(self, state, register, migrate, aws):
        state.return_value = self.service
        with self.assertRaisesRegex(RuntimeError, "migration failed"):
            deploy.deploy(self.args)
        aws.assert_not_called()
        register.assert_called_once_with("shop-migrate", "migration", "ecr:commit")

    @patch.object(deploy, "aws")
    @patch.object(deploy, "wait_service", side_effect=[RuntimeError("unhealthy"), None])
    @patch.object(deploy, "migrate", return_value="task")
    @patch.object(deploy, "register_image", side_effect=["migration:2", "app:2"])
    @patch.object(deploy, "service_state")
    def test_failed_rollout_restores_previous_revision(self, state, register, migrate, wait, aws):
        state.return_value = self.service
        with self.assertRaisesRegex(RuntimeError, "unhealthy"):
            deploy.deploy(self.args)
        self.assertEqual("app:2", aws.call_args_list[0].args[-1])
        self.assertEqual("old:1", aws.call_args_list[1].args[-1])
        wait.assert_called_with("cluster", "shop", "old:1", 30)

    @patch.object(deploy, "aws")
    @patch.object(deploy, "migrate", return_value="task")
    @patch.object(deploy, "register_image", return_value="migration:2")
    @patch.object(deploy, "service_state")
    def test_initial_migration_does_not_start_service(self, state, register, migrate, aws):
        state.return_value = {**self.service, "desiredCount": 0}
        self.args.migrate_only = True
        self.assertEqual("migrated", deploy.deploy(self.args)["status"])
        aws.assert_not_called()

    @patch.object(deploy, "aws")
    @patch.object(deploy, "time")
    def test_timed_out_migration_is_stopped(self, clock, aws):
        clock.monotonic.side_effect = [0, 31]
        aws.return_value = {"tasks": [{"taskArn": "task"}]}
        with self.assertRaisesRegex(RuntimeError, "Tiempo agotado"):
            deploy.migrate("cluster", "migration", {}, 30)
        self.assertEqual("stop-task", aws.call_args.args[1])

    @patch.object(deploy, "aws")
    @patch.object(deploy, "wait_service")
    @patch.object(deploy, "migrate", return_value="task")
    @patch.object(deploy, "register_image", side_effect=["migration:2", "app:2"])
    @patch.object(deploy, "service_state")
    def test_successful_deployment_keeps_autoscaled_count(self, state, register, migrate, wait, aws):
        state.return_value = {**self.service, "desiredCount": 4}
        self.assertEqual("deployed", deploy.deploy(self.args)["status"])
        self.assertNotIn("--desired-count", aws.call_args.args)
        wait.assert_called_once_with("cluster", "shop", "app:2", 30)


if __name__ == "__main__":
    unittest.main()
