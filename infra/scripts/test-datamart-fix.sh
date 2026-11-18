#!/bin/bash
# Prueba de punta a punta del arreglo de datamart-builder y del tiempo de espera de relocation.
#
# Comprueba que:
#   1. El data mart de flota muestra CHARGING y RETIRED.
#   2. Con demanda alta y pocos vehículos, una zona sale en DEFICIT y se crea UNA orden de recolocación.
#   3. Al completar la orden, los vehículos aparecen en la zona destino y NO se crea otra orden.
#
# Requisitos: docker compose up -d --build (todo healthy) y Lambdas desplegadas (infra/scripts/deploy-lambdas.sh).
# Uso (Git Bash o WSL, desde la raíz del repo):  bash infra/scripts/test-datamart-fix.sh
# Conviene ejecutarlo con las bases de datos recién creadas (docker compose down -v && up) para que los
# recuentos de las zonas sean los esperados.
set -uo pipefail
export MSYS_NO_PATHCONV=1   # Git Bash: no convertir rutas como /tmp/out.json a rutas de Windows

INVENTORY=http://localhost:8084/api/v1/inventory/vehicles
RESERVATIONS=http://localhost:8087/api/v1/reservations
MAINTENANCE=http://localhost:8089/api/v1/maintenance
RELOCATION=http://localhost:8091/api/v1/relocation/orders
USER_ID=11111111-1111-1111-1111-111111111111
CORR="test-datamart-$(date +%s)"
JSON=(-H 'Content-Type: application/json' -H "X-Correlation-Id: $CORR")

ok=0; fail=0
check() { # descripción, condición (0 = ok)
  if [ "$2" -eq 0 ]; then echo "  ✅ $1"; ok=$((ok + 1)); else echo "  ❌ $1"; fail=$((fail + 1)); fi
}
ids() { grep -o '"id":"[^"]*"' | cut -d'"' -f4; }
sql() { docker exec urbanmove-postgres psql -U urbanmove -d datamarts -tA -c "$1"; }
build_datamarts() {
  echo "  Invocando datamart-builder..."
  docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/dm-out.json >/dev/null
  echo "  Resultado: $(docker exec urbanmove-localstack cat /tmp/dm-out.json)"
}

echo "== correlationId de esta prueba: $CORR"

echo "== 1. Alta de vehículos"
SURPLUS_IDS=$(curl -s "${JSON[@]}" -X POST "$INVENTORY" \
  -d '{"vehicleType":"BIKE","model":"Test-Bike","zoneId":"ZONE-4","quantity":8}' | ids)
SCOOTER=$(curl -s "${JSON[@]}" -X POST "$INVENTORY" \
  -d '{"vehicleType":"SCOOTER","model":"Test-Scooter","zoneId":"ZONE-1","quantity":2}' | ids | head -1)
MAINT_IDS=$(curl -s "${JSON[@]}" -X POST "$INVENTORY" \
  -d '{"vehicleType":"BIKE","model":"Test-Bike","zoneId":"ZONE-2","quantity":2}' | ids)
CHARGING_VEH=$(echo "$MAINT_IDS" | sed -n 1p)
RETIRED_VEH=$(echo "$MAINT_IDS" | sed -n 2p)
check "8 bicis en ZONE-4 (zona con exceso)" "$([ "$(echo "$SURPLUS_IDS" | grep -c .)" -eq 8 ]; echo $?)"
check "2 patinetes en ZONE-1 y 2 bicis en ZONE-2" "$([ -n "$SCOOTER" ] && [ -n "$RETIRED_VEH" ]; echo $?)"
echo "  Esperando a que availability procese las altas..."; sleep 8

echo "== 2. Demanda en ZONE-1: 12 reservas y cancelaciones"
reserved=0
for i in $(seq 1 12); do
  RID=$(curl -s "${JSON[@]}" -X POST "$RESERVATIONS" \
    -d "{\"userId\":\"$USER_ID\",\"vehicleId\":\"$SCOOTER\"}" | ids | head -1)
  if [ -n "$RID" ]; then
    reserved=$((reserved + 1))
    curl -s -o /dev/null "${JSON[@]}" -H "X-User-Id: $USER_ID" -X PATCH "$RESERVATIONS/$RID/cancel"
  else
    echo "  (reserva $i rechazada: availability aún no había liberado el vehículo)"
  fi
  sleep 2   # availability libera el vehículo de forma asíncrona tras la cancelación
done
check "al menos 11 reservas creadas (hay $reserved)" "$([ "$reserved" -ge 11 ]; echo $?)"

echo "== 3. Mantenimiento (CHARGING) y baja (RETIRED) en ZONE-2"
ORDER=$(curl -s "${JSON[@]}" -X POST "$MAINTENANCE/orders" \
  -d "{\"vehicleId\":\"$CHARGING_VEH\",\"type\":\"RECHARGE\",\"reason\":\"TEST\"}" | ids | head -1)
curl -s -o /dev/null "${JSON[@]}" -X POST "$MAINTENANCE/orders/$ORDER/withdraw"
sleep 3
STATE=$(curl -s "${JSON[@]}" -X POST "$MAINTENANCE/orders/$ORDER/start" | grep -o '"status":"[^"]*"')
check "orden de recarga iniciada ($STATE)" "$([ "$STATE" = '"status":"IN_PROGRESS"' ]; echo $?)"
RET=$(curl -s -o /dev/null -w '%{http_code}' "${JSON[@]}" -X POST "$INVENTORY/$RETIRED_VEH/retire" \
  -d '{"reason":"TEST"}')
check "vehículo dado de baja (HTTP $RET)" "$([ "$RET" = 200 ]; echo $?)"

echo "== 4. Data Lake y data marts (antes de recolocar)"
echo "  Esperando 40 s a que los eventos lleguen a trusted/ (event-forwarder → SQS → analytic-ingestion)..."
sleep 40
build_datamarts
echo "  Estado de las zonas:"; sql "SELECT zone_id, available, demand_attempts, status FROM dm.v_zone_status ORDER BY zone_id" | sed 's/^/    /'
check "ZONE-1 en DEFICIT" "$([ "$(sql "SELECT status FROM dm.v_zone_status WHERE zone_id='ZONE-1'")" = DEFICIT ]; echo $?)"
check "ZONE-4 en SURPLUS" "$([ "$(sql "SELECT status FROM dm.v_zone_status WHERE zone_id='ZONE-4'")" = SURPLUS ]; echo $?)"
check "vehículo en CHARGING en el data mart" \
  "$([ "$(sql "SELECT state FROM dm.fleet_vehicle_state WHERE vehicle_id='$CHARGING_VEH'")" = CHARGING ]; echo $?)"
check "vehículo en RETIRED en el data mart" \
  "$([ "$(sql "SELECT state FROM dm.fleet_vehicle_state WHERE vehicle_id='$RETIRED_VEH'")" = RETIRED ]; echo $?)"

echo "== 5. Orden de recolocación automática"
echo "  Esperando 20 s a la Lambda relocation-proposer..."; sleep 20
ORDERS_JSON=$(curl -s "$RELOCATION")
REL=$(echo "$ORDERS_JSON" | grep -o '{[^{}]*"targetZoneId":"ZONE-1"[^{}]*}' | grep '"status":"CREATED"' | ids | head -1)
check "orden automática ZONE-4 → ZONE-1 creada" "$([ -n "$REL" ]; echo $?)"
if [ -z "$REL" ]; then
  echo "  No hay orden: revisa los logs con  docker logs urbanmove-localstack | grep -i relocation"
  echo "== Resultado: $ok OK, $fail fallos"; exit 1
fi

echo "== 6. Completar la orden moviendo 3 bicis de ZONE-4 a ZONE-1"
MOVED=$(echo "$SURPLUS_IDS" | head -3)
MOVED_JSON=$(echo "$MOVED" | sed 's/.*/"&"/' | paste -sd, -)
curl -s -o /dev/null "${JSON[@]}" -X POST "$RELOCATION/$REL/assign" -d '{"assignee":"mantenimiento@urbanmove.local"}'
curl -s -o /dev/null "${JSON[@]}" -X POST "$RELOCATION/$REL/start"
DONE=$(curl -s "${JSON[@]}" -X POST "$RELOCATION/$REL/complete" -d "{\"vehicleIds\":[$MOVED_JSON]}" \
  | grep -o '"status":"[^"]*"')
check "orden completada ($DONE)" "$([ "$DONE" = '"status":"COMPLETED"' ]; echo $?)"

echo "== 7. Data marts después de recolocar"
echo "  Esperando 40 s a la ingesta..."; sleep 40
build_datamarts
echo "  Estado de las zonas:"; sql "SELECT zone_id, available, demand_attempts, status FROM dm.v_zone_status ORDER BY zone_id" | sed 's/^/    /'
FIRST_MOVED=$(echo "$MOVED" | head -1)
check "las bicis movidas están en ZONE-1 en el data mart (arreglo del bug)" \
  "$([ "$(sql "SELECT zone_id FROM dm.fleet_vehicle_state WHERE vehicle_id='$FIRST_MOVED'")" = ZONE-1 ]; echo $?)"
check "ZONE-1 ya no está en DEFICIT" \
  "$([ "$(sql "SELECT status FROM dm.v_zone_status WHERE zone_id='ZONE-1'")" != DEFICIT ]; echo $?)"

echo "  Esperando 20 s por si se propusiera otra orden..."; sleep 20
COUNT=$(curl -s "$RELOCATION" | grep -o '{[^{}]*"targetZoneId":"ZONE-1"[^{}]*}' | grep -c '"origin":"SYSTEM"')
check "solo hay 1 orden automática hacia ZONE-1 (hay $COUNT)" "$([ "$COUNT" -eq 1 ]; echo $?)"

echo
echo "== Resultado: $ok OK, $fail fallos"
echo "Trazabilidad: curl -s http://localhost:8090/api/v1/history/correlations/$CORR"
[ "$fail" -eq 0 ]
