#!/bin/bash
# Simulador de actividad y carga para UrbanMove.
#
# Opciones disponibles:
#   --rides N           Número de viajes completos (reservar -> confirmar -> viaje -> fin). (Defecto: 10)
#   --cancellations N   Número de reservas creadas y canceladas. (Defecto: 3)
#   --hotspot ZONA      Genera 12 reservas y cancelaciones en ZONA para forzar estado DEFICIT.
#   --low-battery N     Envía N lecturas de batería baja (10-19%) a vehículos disponibles. (Defecto: 2)
#   --build             Espera 40 s tras la simulación, ejecuta datamart-builder y muestra dm.v_zone_status.
#
# Sin argumentos: ejecuta --rides 10 --cancellations 3 --low-battery 2
#
# Uso: bash infra/scripts/simulate.sh [opciones]
set -uo pipefail
export MSYS_NO_PATHCONV=1

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEMO_USERS_FILE="$SCRIPT_DIR/.demo-users"

if [ ! -f "$DEMO_USERS_FILE" ]; then
  echo "❌ No se encontró $DEMO_USERS_FILE. Ejecuta primero infra/scripts/seed-data.sh."
  exit 1
fi

USERS=()
while IFS= read -r line || [ -n "$line" ]; do
  [ -n "$line" ] && USERS+=("$line")
done < "$DEMO_USERS_FILE"

if [ ${#USERS[@]} -eq 0 ]; then
  echo "❌ El archivo $DEMO_USERS_FILE está vacío. Ejecuta infra/scripts/seed-data.sh."
  exit 1
fi

# Valores por defecto
NUM_RIDES=10
NUM_CANCELS=3
NUM_LOW_BAT=2
HOTSPOT_ZONE=""
BUILD_DATAMARTS=0

while [ $# -gt 0 ]; do
  case "$1" in
    --rides)
      NUM_RIDES="${2:-10}"
      shift 2
      ;;
    --cancellations)
      NUM_CANCELS="${2:-3}"
      shift 2
      ;;
    --hotspot)
      HOTSPOT_ZONE="${2:-}"
      shift 2
      ;;
    --low-battery)
      NUM_LOW_BAT="${2:-2}"
      shift 2
      ;;
    --build)
      BUILD_DATAMARTS=1
      shift 1
      ;;
    *)
      echo "Opción no reconocida: $1"
      exit 1
      ;;
  esac
done

completed_rides=0
completed_cancellations=0
completed_low_bat=0
failed_ops=0

ZONES=("ZONE-1" "ZONE-2" "ZONE-3" "ZONE-4" "ZONE-5" "ZONE-6")

pick_user() {
  local idx=$((RANDOM % ${#USERS[@]}))
  echo "${USERS[$idx]}"
}

pick_available_vehicle() {
  local filter_zone="${1:-}"
  local url="http://localhost:8085/api/v1/availability/vehicles?state=AVAILABLE"
  if [ -n "$filter_zone" ]; then
    url="${url}&zoneId=${filter_zone}"
  fi
  local raw
  raw=$(curl -s "$url" | grep -o '{"vehicleId":"[^"]*","vehicleType":"[^"]*","zoneId":"ZONE-[1-6]"' || true)
  if [ -z "$raw" ]; then
    echo ""
    return
  fi
  local count
  count=$(echo "$raw" | wc -l)
  local line_num=$(( (RANDOM % count) + 1 ))
  local chosen
  chosen=$(echo "$raw" | sed -n "${line_num}p")
  local vid
  vid=$(echo "$chosen" | grep -o '"vehicleId":"[^"]*"' | cut -d'"' -f4)
  local zid
  zid=$(echo "$chosen" | grep -o '"zoneId":"[^"]*"' | cut -d'"' -f4)
  echo "$vid $zid"
}

pick_destination_zone() {
  local current="$1"
  local dest="$current"
  while [ "$dest" = "$current" ]; do
    local idx=$((RANDOM % ${#ZONES[@]}))
    dest="${ZONES[$idx]}"
  done
  echo "$dest"
}

echo "=========================================="
echo "    INICIANDO SIMULADOR URBANMOVE         "
echo "=========================================="
echo "Configuración: viajes=$NUM_RIDES, cancelaciones=$NUM_CANCELS, batería_baja=$NUM_LOW_BAT, hotspot=${HOTSPOT_ZONE:-ninguno}, build=$BUILD_DATAMARTS"
echo ""

# ── 1. VIAJES ────────────────────────────────────────────────────────────────
if [ "$NUM_RIDES" -gt 0 ]; then
  echo "== 1. Ejecutando $NUM_RIDES viajes =="
  for i in $(seq 1 "$NUM_RIDES"); do
    ts=$(date +%s)
    corr="sim-${ts}-${i}"
    echo "  [Viaje $i/$NUM_RIDES] correlationId: $corr"

    user=$(pick_user)
    veh_info=$(pick_available_vehicle)
    if [ -z "$veh_info" ]; then
      echo "    ⚠️ No hay vehículos AVAILABLE en availability."
      failed_ops=$((failed_ops + 1))
      continue
    fi
    vid=$(echo "$veh_info" | cut -d' ' -f1)
    orig_zone=$(echo "$veh_info" | cut -d' ' -f2)
    dest_zone=$(pick_destination_zone "$orig_zone")

    # Reservar
    res_resp=$(curl -s -w "\n%{http_code}" -X POST http://localhost:8087/api/v1/reservations \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" \
      -d "{\"userId\":\"$user\",\"vehicleId\":\"$vid\"}")
    res_code=$(echo "$res_resp" | tail -n1)
    res_body=$(echo "$res_resp" | sed '$d')
    res_id=$(echo "$res_body" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4 || true)

    if [ "$res_code" -ne 201 ] || [ -z "$res_id" ]; then
      echo "    ⚠️ Error al reservar vehículo $vid (HTTP $res_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi
    sleep 1

    # Confirmar
    conf_code=$(curl -s -o /dev/null -w "%{http_code}" -X PATCH "http://localhost:8087/api/v1/reservations/$res_id/confirm" \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" -H "X-User-Id: $user")
    if [ "$conf_code" -ne 200 ]; then
      echo "    ⚠️ Error al confirmar reserva $res_id (HTTP $conf_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi
    sleep 1

    # Iniciar viaje
    ride_resp=$(curl -s -w "\n%{http_code}" -X POST http://localhost:8088/api/v1/rides \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" \
      -d "{\"userId\":\"$user\",\"vehicleId\":\"$vid\"}")
    ride_code=$(echo "$ride_resp" | tail -n1)
    ride_body=$(echo "$ride_resp" | sed '$d')
    ride_id=$(echo "$ride_body" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4 || true)

    if [ "$ride_code" -ne 201 ] || [ -z "$ride_id" ]; then
      echo "    ⚠️ Error al iniciar viaje con vehículo $vid (HTTP $ride_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi

    wait_sec=$(( (RANDOM % 4) + 2 ))
    echo "    Viaje $ride_id en curso (${orig_zone} -> ${dest_zone}). Esperando ${wait_sec}s..."
    sleep "$wait_sec"

    # Finalizar viaje
    fin_code=$(curl -s -o /dev/null -w "%{http_code}" -X POST "http://localhost:8088/api/v1/rides/$ride_id/finish" \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" -H "X-User-Id: $user" \
      -d "{\"destinationZoneId\":\"$dest_zone\"}")
    if [ "$fin_code" -ne 200 ]; then
      echo "    ⚠️ Error al finalizar viaje $ride_id (HTTP $fin_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi

    completed_rides=$((completed_rides + 1))
    echo "    ✅ Viaje completado en $dest_zone"
    sleep 1
  done
fi

# ── 2. CANCELACIONES ─────────────────────────────────────────────────────────
if [ "$NUM_CANCELS" -gt 0 ]; then
  echo "== 2. Ejecutando $NUM_CANCELS cancelaciones =="
  for i in $(seq 1 "$NUM_CANCELS"); do
    ts=$(date +%s)
    corr="sim-cancel-${ts}-${i}"
    user=$(pick_user)
    veh_info=$(pick_available_vehicle)
    if [ -z "$veh_info" ]; then
      echo "    ⚠️ No hay vehículos disponibles para cancelación."
      failed_ops=$((failed_ops + 1))
      continue
    fi
    vid=$(echo "$veh_info" | cut -d' ' -f1)

    res_resp=$(curl -s -w "\n%{http_code}" -X POST http://localhost:8087/api/v1/reservations \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" \
      -d "{\"userId\":\"$user\",\"vehicleId\":\"$vid\"}")
    res_code=$(echo "$res_resp" | tail -n1)
    res_body=$(echo "$res_resp" | sed '$d')
    res_id=$(echo "$res_body" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4 || true)

    if [ "$res_code" -ne 201 ] || [ -z "$res_id" ]; then
      echo "    ⚠️ Error al reservar para cancelación (HTTP $res_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi
    sleep 1

    cancel_code=$(curl -s -o /dev/null -w "%{http_code}" -X PATCH "http://localhost:8087/api/v1/reservations/$res_id/cancel" \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" -H "X-User-Id: $user")
    if [ "$cancel_code" -ne 200 ]; then
      echo "    ⚠️ Error al cancelar reserva $res_id (HTTP $cancel_code)"
      failed_ops=$((failed_ops + 1))
      continue
    fi

    completed_cancellations=$((completed_cancellations + 1))
    echo "    ✅ Reserva $res_id cancelada (usuario $user, vehículo $vid)"
    sleep 2
  done
fi

# ── 3. HOTSPOT ───────────────────────────────────────────────────────────────
if [ -n "$HOTSPOT_ZONE" ]; then
  echo "== 3. Generando demanda concentrada en $HOTSPOT_ZONE (12 reservas y cancelaciones) =="
  hotspot_veh_info=$(pick_available_vehicle "$HOTSPOT_ZONE")
  if [ -z "$hotspot_veh_info" ]; then
    # Buscar cualquier vehículo de la zona
    hotspot_vid=$(curl -s "http://localhost:8085/api/v1/availability/vehicles?zoneId=$HOTSPOT_ZONE" \
      | grep -o '"vehicleId":"[^"]*"' | head -1 | cut -d'"' -f4 || true)
  else
    hotspot_vid=$(echo "$hotspot_veh_info" | cut -d' ' -f1)
  fi

  if [ -z "$hotspot_vid" ]; then
    echo "    ⚠️ No se encontró vehículo en $HOTSPOT_ZONE para simular hotspot."
    failed_ops=$((failed_ops + 1))
  else
    user=$(pick_user)
    for h in $(seq 1 12); do
      ts=$(date +%s)
      corr="sim-hotspot-${HOTSPOT_ZONE}-${ts}-${h}"
      res_id=$(curl -s -X POST http://localhost:8087/api/v1/reservations \
        -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" \
        -d "{\"userId\":\"$user\",\"vehicleId\":\"$hotspot_vid\"}" \
        | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4 || true)
      if [ -n "$res_id" ]; then
        curl -s -o /dev/null -X PATCH "http://localhost:8087/api/v1/reservations/$res_id/cancel" \
          -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" -H "X-User-Id: $user"
        echo "    Demanda $h/12 registrada en $HOTSPOT_ZONE"
      else
        echo "    ⚠️ Intento $h/12 rechazado (vehículo aún no liberado en availability)"
        failed_ops=$((failed_ops + 1))
      fi
      sleep 2
    done
    echo "    ✅ Simulación de demanda finalizada en $HOTSPOT_ZONE"
  fi
fi

# ── 4. LECTURAS DE BATERÍA BAJA ──────────────────────────────────────────────
if [ "$NUM_LOW_BAT" -gt 0 ]; then
  echo "== 4. Enviando $NUM_LOW_BAT lecturas de batería baja (10-19%) =="
  for i in $(seq 1 "$NUM_LOW_BAT"); do
    ts=$(date +%s)
    corr="sim-lowbat-${ts}-${i}"
    veh_info=$(pick_available_vehicle)
    if [ -z "$veh_info" ]; then
      echo "    ⚠️ No hay vehículos disponibles para telemetría de batería baja."
      failed_ops=$((failed_ops + 1))
      continue
    fi
    vid=$(echo "$veh_info" | cut -d' ' -f1)
    bat=$(( (RANDOM % 10) + 10 ))

    code=$(curl -s -o /dev/null -w "%{http_code}" -X POST "http://localhost:8086/api/v1/telemetry/vehicles/$vid/readings" \
      -H "Content-Type: application/json" -H "X-Correlation-Id: $corr" \
      -d "{\"batteryLevel\":$bat}")
    if [ "$code" -eq 200 ] || [ "$code" -eq 201 ]; then
      completed_low_bat=$((completed_low_bat + 1))
      echo "    ✅ Vehículo $vid: batería baja enviada ($bat%)"
    else
      echo "    ⚠️ Error al enviar telemetría a $vid (HTTP $code)"
      failed_ops=$((failed_ops + 1))
    fi
    sleep 1
  done
fi

# ── 5. CONSTRUCCIÓN DE DATA MARTS ────────────────────────────────────────────
if [ "$BUILD_DATAMARTS" -eq 1 ]; then
  echo "== 5. Construcción de data marts =="
  echo "  Esperando 40 s a que los eventos se propaguen al Data Lake en S3..."
  sleep 40
  echo "  Invocando Lambda datamart-builder..."
  docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/dm-sim-out.json >/dev/null
  echo "  Resultado Lambda: $(docker exec urbanmove-localstack cat /tmp/dm-sim-out.json)"
  echo "  Estado de las zonas en dm.v_zone_status:"
  docker exec urbanmove-postgres psql -U urbanmove -d datamarts -c "SELECT zone_id, available, demand_attempts, status FROM dm.v_zone_status ORDER BY zone_id;"
fi

echo ""
echo "=========================================="
echo "         RESUMEN DE LA SIMULACIÓN         "
echo "=========================================="
echo "  Viajes completados:                 $completed_rides"
echo "  Cancelaciones realizadas:           $completed_cancellations"
echo "  Lecturas de batería baja enviadas:  $completed_low_bat"
echo "  Operaciones fallidas:               $failed_ops"
echo "=========================================="
