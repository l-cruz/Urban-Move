# Propiedad de datos

Regla: **cada tabla tiene un único servicio dueño** (una base de datos por servicio en el mismo Postgres, sin
claves foráneas entre bases). Los demás servicios solo conocen esos datos a través de la API del dueño o de eventos.

| Servicio | Base de datos | Entidades / tablas principales | Nota |
|---|---|---|---|
| identity | `identity` | credenciales, roles, sesiones/tokens | No guarda datos de perfil |
| user-profiles | `profiles` | perfiles, preferencias, baja lógica | No emite tokens |
| zone-catalog | `zones` | zonas, restricciones de aparcamiento, áreas | Sin eventos de entrada |
| inventory | `inventory` | vehículos (activos), adquisiciones | *Adquisiciones fusionado aquí* (justificar en el PDF) |
| availability | `availability` | estado operativo y disponibilidad por recurso | Valida las transiciones de estado |
| telemetry | `telemetry` | lecturas de batería, ubicación, usos desde revisión | |
| reservations | `reservations` | `reservations` | Índice único parcial por recurso activo |
| rides | `rides` | `rides` | |
| maintenance | `maintenance` | órdenes de mantenimiento, incidencias | *Incidencias dentro de maintenance* (justificar) |
| history | `history` | histórico de reservas, viajes, incidencias, órdenes | Servicio independiente, alimentado por eventos |
| relocation | `relocation` | órdenes de recolocación | Las crea la Lambda `relocation-proposer` |
| datamart-builder (Lambda) | `datamarts` (esquema `dm`) | `dm.demand_zone_hour`, `dm.fleet_vehicle_state`, `dm.rides_od_hour`, `dm.maintenance_episode` y vistas | Solo esta Lambda escribe; analítica y dashboard solo leen |
| analytic-ingestion (Lambda) | Data Lake S3 `urbanmove-datalake` | `raw/`, `trusted/`, `curated/`, `quarantine/` | El Data Lake **no** es base transaccional |
| event-forwarder | — | sin estado | Puente RabbitMQ → SQS |

## Particionado del Data Lake
```
raw/year=YYYY/month=MM/day=DD/source=<servicio>/<eventId>.json
trusted/event_type=<Tipo>/year=YYYY/month=MM/day=DD/hour=HH/<eventId>.json
curated/domain=<demand|rides>/year=YYYY/month=MM/day=DD/hour=HH/summary.json
quarantine/<id>.json
```
