#!/usr/bin/env bash
set -euo pipefail
: "${ECS_CLUSTER:?define ECS_CLUSTER}"
: "${ECS_SERVICE:?define ECS_SERVICE}"
: "${ORDER_URL:?define ORDER_URL}"
: "${SESSION_COOKIE:?define SESSION_COOKIE sin el prefijo SESSION=}"

desired=$(aws ecs describe-services --cluster "$ECS_CLUSTER" --services "$ECS_SERVICE" --query 'services[0].desiredCount' --output text)
if (( desired < 2 )); then
  echo "La prueba requiere al menos dos tareas ECS" >&2
  exit 1
fi
task=$(aws ecs list-tasks --cluster "$ECS_CLUSTER" --service-name "$ECS_SERVICE" --desired-status RUNNING --query 'taskArns[0]' --output text)
if [[ -z "$task" || "$task" == None ]]; then
  echo "No hay tarea ECS para detener" >&2
  exit 1
fi

echo "momento_utc,codigo_http,tareas_running,estado_tarea_detenida"
aws ecs stop-task --cluster "$ECS_CLUSTER" --task "$task" --reason "Prueba controlada de alta disponibilidad CloudShop" >/dev/null
start=$(date +%s)
for ((attempt=0; attempt<180; attempt++)); do
  code=$(curl -sS -o /dev/null -w '%{http_code}' --max-time 5 -b "SESSION=$SESSION_COOKIE" "$ORDER_URL" || true)
  running=$(aws ecs describe-services --cluster "$ECS_CLUSTER" --services "$ECS_SERVICE" --query 'services[0].runningCount' --output text)
  task_status=$(aws ecs describe-tasks --cluster "$ECS_CLUSTER" --tasks "$task" --query 'tasks[0].lastStatus' --output text)
  echo "$(date -u +%FT%TZ),$code,$running,$task_status"
  if [[ "$task_status" == STOPPED ]] && (( running >= desired )); then
    echo "recuperacion_segundos=$(($(date +%s)-start))"
    echo "sesion_final_http=$code"
    exit 0
  fi
  sleep 2
done
echo "ECS no recuperó las réplicas en seis minutos" >&2
exit 1
