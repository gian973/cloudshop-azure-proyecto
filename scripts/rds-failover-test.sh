#!/usr/bin/env bash
set -euo pipefail
for key in RDS_ID BASE_URL SESSION_COOKIE ADDRESS_ID CHECKOUT_TOKEN CSRF_TOKEN EXISTING_ORDER_ID; do
  if [[ -z "${!key:-}" ]]; then echo "Falta $key" >&2; exit 1; fi
done

multi_az=$(aws rds describe-db-instances --db-instance-identifier "$RDS_ID" --query 'DBInstances[0].MultiAZ' --output text)
if [[ "$multi_az" != True ]]; then
  echo "La instancia RDS debe ser Multi-AZ" >&2
  exit 1
fi

headers=$(mktemp)
trap 'rm -f "$headers"' EXIT
aws rds reboot-db-instance --db-instance-identifier "$RDS_ID" --force-failover >/dev/null
start=$(date +%s)
echo "momento_utc,codigo_checkout,codigo_pedido_confirmado"
for ((attempt=0; attempt<180; attempt++)); do
  code=$(curl -sS -D "$headers" -o /dev/null -w '%{http_code}' --max-time 5 \
    -b "SESSION=$SESSION_COOKIE" --data-urlencode "addressId=$ADDRESS_ID" \
    --data-urlencode "checkoutToken=$CHECKOUT_TOKEN" --data-urlencode "_csrf=$CSRF_TOKEN" \
    "$BASE_URL/checkout" || true)
  old_code=$(curl -sS -o /dev/null -w '%{http_code}' --max-time 5 \
    -b "SESSION=$SESSION_COOKIE" "$BASE_URL/orders/$EXISTING_ORDER_ID" || true)
  echo "$(date -u +%FT%TZ),$code,$old_code"
  location=$(awk 'tolower($1)=="location:" {gsub("\r", "", $2); print $2}' "$headers" | tail -1)
  if [[ "$code" == 302 && "$location" == /orders/* && "$old_code" == 200 ]]; then
    new_order_url="$BASE_URL$location"
    payment_code=$(curl -sS -o /dev/null -w '%{http_code}' --max-time 5 \
      -b "SESSION=$SESSION_COOKIE" --data-urlencode "_csrf=$CSRF_TOKEN" \
      "$new_order_url/demo-payment" || true)
    if [[ "$payment_code" == 302 ]]; then
      new_order=$(curl -sS -b "SESSION=$SESSION_COOKIE" "$new_order_url")
      if [[ "$new_order" == *PAID* ]]; then
        echo "compra_recuperada_segundos=$(($(date +%s)-start))"
        echo "pedido_anterior_http=$old_code pago_nuevo_http=$payment_code sesion_final_http=$old_code"
        exit 0
      fi
    fi
  fi
  sleep 2
done
echo "La compra no se recuperó dentro de seis minutos" >&2
exit 1
