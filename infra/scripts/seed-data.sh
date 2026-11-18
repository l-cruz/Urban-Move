#!/bin/bash
# Siembra de datos iniciales para demostraciones y pruebas de UrbanMove.
#
# Registra 10 usuarios demo y adquiere 48 vehículos (bicicletas y patinetes)
# distribuidos entre ZONE-1 y ZONE-6 (ZONE-4 con exceso, ZONE-1 con déficit potencial).
#
# Uso: bash infra/scripts/seed-data.sh [--force]
set -euo pipefail
export MSYS_NO_PATHCONV=1

FORCE=0
if [ "${1:-}" = "--force" ]; then
  FORCE=1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEMO_USERS_FILE="$SCRIPT_DIR/.demo-users"

echo "== 1. Comprobando salud de los servicios =="
SERVICES=(
  "identity:8081"
  "user-profiles:8082"
  "zone-catalog:8083"
  "inventory:8084"
  "availability:8085"
  "telemetry:8086"
  "reservations:8087"
  "rides:8088"
  "maintenance:8089"
  "history:8090"
  "relocation:8091"
)

for s in "${SERVICES[@]}"; do
  name="${s%%:*}"
  port="${s##*:}"
  if ! curl -sf "http://localhost:$port/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
    echo "❌ El servicio $name (puerto $port) no responde o no está UP."
    exit 1
  fi
done
echo "  ✅ Todos los servicios están UP."

echo "== 2. Verificando inventario existente =="
EXISTING_COUNT=$(curl -sf http://localhost:8084/api/v1/inventory/vehicles | grep -o '"id":' | wc -l || true)
if [ "$EXISTING_COUNT" -gt 0 ] && [ "$FORCE" -eq 0 ]; then
  echo "  ⚠️ Ya existen vehículos en inventario ($EXISTING_COUNT encontrados). Saliendo sin duplicar (usa --force para forzar)."
  exit 0
fi

echo "== 3. Registrando usuarios demo =="
: > "$DEMO_USERS_FILE"
for i in $(seq -w 1 10); do
  email="usuario${i}@urbanmove.local"
  pass="demo1234"
  name="Usuario ${i}"
  phone="6000000${i}"

  # Intentar registrar
  resp=$(curl -s -X POST http://localhost:8081/api/v1/auth/register \
    -H "Content-Type: application/json" \
    -d "{\"email\":\"$email\",\"password\":\"$pass\",\"fullName\":\"$name\",\"phone\":\"$phone\"}")
  uid=$(echo "$resp" | grep -o '"userId":"[^"]*"' | cut -d'"' -f4 || true)

  # Si ya existe (409), recuperar userId vía login
  if [ -z "$uid" ]; then
    login_resp=$(curl -s -X POST http://localhost:8081/api/v1/auth/login \
      -H "Content-Type: application/json" \
      -d "{\"email\":\"$email\",\"password\":\"$pass\"}")
    uid=$(echo "$login_resp" | grep -o '"userId":"[^"]*"' | cut -d'"' -f4 || true)
  fi

  if [ -n "$uid" ]; then
    echo "$uid" >> "$DEMO_USERS_FILE"
  else
    echo "  ❌ Error obteniendo userId para $email"
    exit 1
  fi
done
echo "  ✅ 10 usuarios registrados y guardados en $DEMO_USERS_FILE."

echo "== 4. Comprando flota de vehículos (~50 vehículos) =="
buy() {
  local type="$1" model="$2" zone="$3" qty="$4"
  curl -s -X POST http://localhost:8084/api/v1/inventory/vehicles \
    -H "Content-Type: application/json" \
    -d "{\"vehicleType\":\"$type\",\"model\":\"$model\",\"zoneId\":\"$zone\",\"quantity\":$qty}" >/dev/null
}

# ZONE-1: 2 vehículos (propensa a déficit)
buy BIKE "CityBike-v1" "ZONE-1" 1
buy SCOOTER "UrbanScooter-v1" "ZONE-1" 1

# ZONE-2: 8 vehículos
buy BIKE "CityBike-v1" "ZONE-2" 4
buy SCOOTER "UrbanScooter-v1" "ZONE-2" 4

# ZONE-3: 8 vehículos
buy BIKE "CityBike-v1" "ZONE-3" 4
buy SCOOTER "UrbanScooter-v1" "ZONE-3" 4

# ZONE-4: 14 vehículos (> 6 disponibles, zona con exceso)
buy BIKE "CityBike-v1" "ZONE-4" 7
buy SCOOTER "UrbanScooter-v1" "ZONE-4" 7

# ZONE-5: 8 vehículos
buy BIKE "CityBike-v1" "ZONE-5" 4
buy SCOOTER "UrbanScooter-v1" "ZONE-5" 4

# ZONE-6: 8 vehículos
buy BIKE "CityBike-v1" "ZONE-6" 4
buy SCOOTER "UrbanScooter-v1" "ZONE-6" 4

echo "  Flota comprada (48 vehículos repartidos entre ZONE-1 y ZONE-6)."
echo "  Esperando a que availability procese los eventos de compra..."
sleep 8

echo "== 5. Resumen de disponibilidad por zona =="
curl -s http://localhost:8085/api/v1/availability/summary
echo ""
echo "✅ Siembra completada con éxito."
