#!/bin/bash
# Prueba del flujo completo de mantenimiento 11.2 de UrbanMove.
#
# Flujo verificado:
#   1. Lectura de batería baja (12%) enviada a telemetría.
#   2. Creación automática de orden de mantenimiento.
#   3. Asignación y retirada (comprobación de WITHDRAWN en availability).
#   4. Inicio de recarga (comprobación de CHARGING en availability).
#   5. Finalización y retorno a servicio (comprobación de AVAILABLE en availability).
#   6. Verificación de eventos registrados en history.
#   7. Verificación del data mart de flota y mantenimiento tras datamart-builder.
#
# Uso: bash infra/scripts/test-maintenance-flow.sh
set -uo pipefail
export MSYS_NO_PATHCONV=1

CORR="test-maint-$(date +%s)"
JSON=(-H 'Content-Type: application/json' -H "X-Correlation-Id: $CORR")

ok=0
fail=0
check() { # descripción, condición (0 = ok)
  if [ "$2" -eq 0 ]; then
    echo "  ✅ $1"
    ok=$((ok + 1))
  else
    echo "  ❌ $1"
    fail=$((fail + 1))
  fi
}
sql() { docker exec urbanmove-postgres psql -U urbanmove -d datamarts -tA -c "$1" | tr -d '\r'; }

echo "== correlationId de esta prueba: $CORR"

echo "== 1. Seleccionar vehículo AVAILABLE y enviar batería baja (12%) =="
RAW_VEH=$(curl -s "http://localhost:8085/api/v1/availability/vehicles?state=AVAILABLE" \
  | grep -o '{"vehicleId":"[^"]*","vehicleType":"[^"]*","zoneId":"ZONE-[1-6]"' | head -1 || true)

if [ -z "$RAW_VEH" ]; then
  echo "❌ No hay vehículos en estado AVAILABLE. Ejecuta antes infra/scripts/seed-data.sh."
  exit 1
fi

VEHICLE_ID=$(echo "$RAW_VEH" | grep -o '"vehicleId":"[^"]*"' | cut -d'"' -f4)
ZONE_ID=$(echo "$RAW_VEH" | grep -o '"zoneId":"[^"]*"' | cut -d'"' -f4)
echo "  Vehículo seleccionado: $VEHICLE_ID (zona: $ZONE_ID)"

CODE=$(curl -s -o /dev/null -w "%{http_code}" "${JSON[@]}" -X POST "http://localhost:8086/api/v1/telemetry/vehicles/$VEHICLE_ID/readings" \
  -d '{"batteryLevel":12}')
check "Lectura de batería baja (12%) registrada en telemetría (HTTP $CODE)" "$([ "$CODE" = 200 ] || [ "$CODE" = 201 ]; echo $?)"

echo "== 2. Comprobar creación automática de orden en maintenance =="
echo "  Esperando a que la detección de mantenimiento genere la orden..."
ORDER_ID=""
for attempt in $(seq 1 6); do
  sleep 2
  ORDERS_RESP=$(curl -s "http://localhost:8089/api/v1/maintenance/orders?vehicleId=$VEHICLE_ID")
  ORDER_ID=$(echo "$ORDERS_RESP" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4 || true)
  if [ -n "$ORDER_ID" ]; then
    break
  fi
done
check "Orden de mantenimiento automática creada ($ORDER_ID)" "$([ -n "$ORDER_ID" ]; echo $?)"

if [ -z "$ORDER_ID" ]; then
  echo "  No se creó orden para el vehículo $VEHICLE_ID. Revisa logs de telemetry y maintenance."
  echo "== Resultado: $ok OK, $fail fallos"
  exit 1
fi

echo "== 3. Asignar, retirar y comprobar disponibilidad =="
curl -s -o /dev/null "${JSON[@]}" -X POST "http://localhost:8089/api/v1/maintenance/orders/$ORDER_ID/assign" \
  -d '{"assignee":"mantenimiento@urbanmove.local"}'
curl -s -o /dev/null "${JSON[@]}" -X POST "http://localhost:8089/api/v1/maintenance/orders/$ORDER_ID/withdraw"
echo "  Esperando a que availability procese la retirada..."
sleep 3
STATE_WITHDRAWN=$(curl -s "http://localhost:8085/api/v1/availability/vehicles/$VEHICLE_ID" \
  | grep -o '"state":"[^"]*"' | cut -d'"' -f4 || true)
check "Vehículo retirado de servicio (availability: $STATE_WITHDRAWN)" "$([ "$STATE_WITHDRAWN" = "WITHDRAWN" ]; echo $?)"

echo "== 4. Iniciar recarga y comprobar estado CHARGING en availability =="
curl -s -o /dev/null "${JSON[@]}" -X POST "http://localhost:8089/api/v1/maintenance/orders/$ORDER_ID/start"
echo "  Esperando a que availability procese el inicio de recarga..."
sleep 3
STATE_CHARGING=$(curl -s "http://localhost:8085/api/v1/availability/vehicles/$VEHICLE_ID" \
  | grep -o '"state":"[^"]*"' | cut -d'"' -f4 || true)
check "Vehículo en estado de recarga (availability: $STATE_CHARGING)" "$([ "$STATE_CHARGING" = "CHARGING" ]; echo $?)"

echo "== 5. Completar orden y retornar a servicio =="
curl -s -o /dev/null "${JSON[@]}" -X POST "http://localhost:8089/api/v1/maintenance/orders/$ORDER_ID/complete" \
  -d '{"notes":"Recarga completada"}'
sleep 2
curl -s -o /dev/null "${JSON[@]}" -X POST "http://localhost:8089/api/v1/maintenance/orders/$ORDER_ID/return-to-service" \
  -d "{\"zoneId\":\"$ZONE_ID\"}"
echo "  Esperando a que availability procese la reincorporación a servicio..."
sleep 3
STATE_RETURNED=$(curl -s "http://localhost:8085/api/v1/availability/vehicles/$VEHICLE_ID" \
  | grep -o '"state":"[^"]*"' | cut -d'"' -f4 || true)
check "Vehículo reincorporado a servicio (availability: $STATE_RETURNED)" "$([ "$STATE_RETURNED" = "AVAILABLE" ]; echo $?)"

echo "== 6. Comprobar eventos en history =="
HIST_RESP=$(curl -s "http://localhost:8090/api/v1/history/vehicles/$VEHICLE_ID")
HIST_EVENTS=$(echo "$HIST_RESP" | grep -o '"eventType":"[^"]*"' | wc -l || true)
check "Histórico registra eventos del vehículo ($HIST_EVENTS eventos encontrados)" "$([ "$HIST_EVENTS" -gt 0 ]; echo $?)"

echo "== 7. Comprobar Data Lake y data marts de flota y mantenimiento =="
echo "  Esperando 45 s a que los eventos se propaguen al Data Lake en S3..."
sleep 45
echo "  Invocando Lambda datamart-builder..."
docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/dm-maint-out.json >/dev/null
echo "  Resultado Lambda: $(docker exec urbanmove-localstack cat /tmp/dm-maint-out.json)"

DM_FLEET_STATE=$(sql "SELECT state FROM dm.fleet_vehicle_state WHERE vehicle_id='$VEHICLE_ID'")
DM_MAINT_COUNT=$(sql "SELECT COUNT(*) FROM dm.maintenance_episode WHERE vehicle_id='$VEHICLE_ID' AND returned_at IS NOT NULL")

if [ "$DM_MAINT_COUNT" -eq 0 ]; then
  echo "  (Esperando 10 s adicionales para asegurar ingesta en LocalStack...)"
  sleep 10
  docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/dm-maint-out.json >/dev/null
  DM_FLEET_STATE=$(sql "SELECT state FROM dm.fleet_vehicle_state WHERE vehicle_id='$VEHICLE_ID'")
  DM_MAINT_COUNT=$(sql "SELECT COUNT(*) FROM dm.maintenance_episode WHERE vehicle_id='$VEHICLE_ID' AND returned_at IS NOT NULL")
fi

check "Data mart de flota refleja estado AVAILABLE ($DM_FLEET_STATE)" "$([ "$DM_FLEET_STATE" = "AVAILABLE" ]; echo $?)"
check "Data mart de mantenimiento registra episodio completado ($DM_MAINT_COUNT episodios cerrados)" "$([ "$DM_MAINT_COUNT" -ge 1 ]; echo $?)"

echo ""
echo "== Resultado: $ok OK, $fail fallos"
echo "Trazabilidad: curl -s http://localhost:8090/api/v1/history/correlations/$CORR"
[ "$fail" -eq 0 ]
