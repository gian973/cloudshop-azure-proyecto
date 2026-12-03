"""Deploy an existing ECS service, migrating with the same image before switching traffic.

Requires Python 3 and AWS CLI v2. Does not read or print secret values.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time


def aws(*args):
    result = subprocess.run(
        ["aws", *args, "--output", "json", "--no-cli-pager"],
        text=True, capture_output=True, timeout=90,
    )
    if result.returncode:
        raise RuntimeError(f"AWS {' '.join(args[:2])}: {result.stderr.strip()}")
    return json.loads(result.stdout) if result.stdout.strip() else {}


def register_image(definition, container, image):
    source = aws("ecs", "describe-task-definition", "--task-definition", definition)["taskDefinition"]
    # Only fields accepted by RegisterTaskDefinition; omit response metadata.
    fields = ("family", "taskRoleArn", "executionRoleArn", "networkMode", "containerDefinitions",
              "volumes", "placementConstraints", "requiresCompatibilities", "cpu", "memory",
              "runtimePlatform", "ephemeralStorage", "pidMode", "ipcMode", "proxyConfiguration")
    payload = {key: source[key] for key in fields if source.get(key) is not None}
    targets = [item for item in payload["containerDefinitions"] if item["name"] == container]
    if len(targets) != 1:
        raise RuntimeError(f"La tarea {definition} no contiene exactamente un contenedor {container}")
    targets[0]["image"] = image
    with tempfile.TemporaryDirectory() as directory:
        path = Path(directory) / "task.json"
        path.write_text(json.dumps(payload), encoding="utf-8")
        return aws("ecs", "register-task-definition", "--cli-input-json", f"file://{path.resolve().as_posix()}")[
            "taskDefinition"]["taskDefinitionArn"]


def service_state(cluster, service):
    response = aws("ecs", "describe-services", "--cluster", cluster, "--services", service)
    if response.get("failures") or len(response.get("services", [])) != 1:
        raise RuntimeError(f"Servicio ECS no disponible: {response.get('failures', [])}")
    return response["services"][0]


def migrate(cluster, definition, network, timeout):
    response = aws("ecs", "run-task", "--cluster", cluster, "--launch-type", "FARGATE",
                   "--task-definition", definition, "--network-configuration", json.dumps(network))
    if response.get("failures") or len(response.get("tasks", [])) != 1:
        raise RuntimeError(f"No se pudo iniciar la migracion: {response.get('failures', [])}")
    task = response["tasks"][0]["taskArn"]
    print(f"Migracion: {task}", flush=True)
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        result = aws("ecs", "describe-tasks", "--cluster", cluster, "--tasks", task)
        if result.get("failures"):
            raise RuntimeError(f"No se pudo consultar la migracion {task}")
        tasks = result.get("tasks", [])
        if tasks and tasks[0].get("lastStatus") == "STOPPED":
            stopped = tasks[0]
            containers = stopped.get("containers", [])
            main = [item for item in containers if item["name"] == "migration"]
            if (stopped.get("stopCode") != "EssentialContainerExited" or len(main) != 1
                    or main[0].get("exitCode") != 0):
                raise RuntimeError(f"Migracion fallida: {stopped.get('stoppedReason')}; "
                                   f"contenedores={containers}")
            return task
        time.sleep(10)
    aws("ecs", "stop-task", "--cluster", cluster, "--task", task,
        "--reason", "Migration exceeded deployment timeout")
    raise RuntimeError("Tiempo agotado en migracion; no se actualizo el servicio")


def wait_service(cluster, service, revision, timeout):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        state = service_state(cluster, service)
        deployments = state.get("deployments", [])
        requested = next((item for item in deployments if item["taskDefinition"] == revision), None)
        if requested and requested.get("rolloutState") == "FAILED":
            raise RuntimeError(f"ECS rechazo la revision: {requested.get('rolloutStateReason')}")
        if state["taskDefinition"] != revision:
            raise RuntimeError("ECS revirtio la revision solicitada")
        if (len(deployments) == 1 and requested and requested.get("rolloutState") == "COMPLETED"
                and state["desiredCount"] > 0 and state["runningCount"] == state["desiredCount"]
                and state.get("pendingCount", 0) == 0):
            return
        time.sleep(10)
    raise RuntimeError("Tiempo agotado esperando un servicio saludable")


def deploy(args):
    previous = service_state(args.cluster, args.service)
    if previous["desiredCount"] == 0 and not args.migrate_only:
        raise RuntimeError("Servicio detenido: completa el primer despliegue con Terraform start_service=true")
    migration = register_image(args.migration_task, "migration", args.image)
    task = migrate(args.cluster, migration, previous["networkConfiguration"], args.timeout)
    report = {"previous_revision": previous["taskDefinition"], "image": args.image,
              "migration_revision": migration, "migration_task": task, "status": "migrated"}
    if args.migrate_only:
        return report
    revision = register_image(previous["taskDefinition"], "app", args.image)
    report["requested_revision"] = revision
    try:
        aws("ecs", "update-service", "--cluster", args.cluster, "--service", args.service,
            "--task-definition", revision)
        wait_service(args.cluster, args.service, revision, args.timeout)
    except Exception:
        print(f"Restaurando revision anterior: {previous['taskDefinition']}", file=sys.stderr)
        aws("ecs", "update-service", "--cluster", args.cluster, "--service", args.service,
            "--task-definition", previous["taskDefinition"])
        wait_service(args.cluster, args.service, previous["taskDefinition"], args.timeout)
        raise
    report["status"] = "deployed"
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cluster", required=True)
    parser.add_argument("--service", required=True)
    parser.add_argument("--migration-task", required=True, help="Familia o ARN de la tarea de migracion")
    parser.add_argument("--image", required=True, help="URI de ECR con etiqueta inmutable o digest")
    parser.add_argument("--timeout", type=int, default=1800)
    parser.add_argument("--migrate-only", action="store_true")
    parser.add_argument("--report", default="deployment-report.json")
    args = parser.parse_args()
    if args.timeout <= 0:
        parser.error("timeout debe ser positivo")
    os.environ["AWS_PAGER"] = ""
    try:
        report = deploy(args)
    except (RuntimeError, OSError, subprocess.SubprocessError, KeyError) as error:
        Path(args.report).write_text(json.dumps({"status": "failed", "error": str(error)}, indent=2), encoding="utf-8")
        print(f"Despliegue fallido: {error}", file=sys.stderr)
        return 1
    Path(args.report).write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
