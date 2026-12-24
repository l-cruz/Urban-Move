# UrbanMove — sistema distribuido de movilidad urbana

Proyecto de grupo de *Tecnologías de Servicios para Ciencia de Datos* (ULPGC). Monorepo con microservicios Java 21 /
Spring Boot 3.3 (arquitectura hexagonal), Lambdas, bus RabbitMQ, Data Lake en S3 (LocalStack) y data marts en
PostgreSQL.

```
Apps cliente ──► microservicios ──► RabbitMQ (urbanmove.events) ──► consumidores (availability, history, ...)
                      │                         │
                      │                  event-forwarder ──► SQS urbanmove-ingest ──► Lambda analytic-ingestion
                      │                                                                      │
                      │                                              S3: raw/ → trusted/  ◄──┘
                      │                                                         │
                      └◄── Lambdas (expiry, maintenance, relocation) ◄── Lambda datamart-builder ──► Postgres `datamarts` (dm.*)
```

## Estructura

| Carpeta | Contenido |
|---|---|
| `services/` | 11 microservicios + `event-forwarder` (cada uno: `pom.xml`, `Dockerfile`, `application.yml`) |
| `lambdas/` | `reservation-expiry`, `maintenance-detection`, `analytic-ingestion`, `datamart-builder`, `relocation-proposer` |
| `datamarts/` | DDL (`ddl.sql`) y consultas de ejemplo (`queries.sql`) de los data marts: demand, fleet, rides, maintenance |
| `infra/` | scripts de Postgres y LocalStack, despliegue de Lambdas, Prometheus y Grafana |
| `docs/` | ADRs, catálogo de eventos, propiedad de datos, máquina de estados |

## Requisitos
Docker Desktop (con Compose v2), JDK 21 y Maven 3.9 (para compilar fuera de Docker y para empaquetar las Lambdas),
AWS CLI (para `deploy-lambdas.sh`). En Windows usa Git Bash o WSL para los scripts `.sh`; el fichero
`.gitattributes` fuerza finales de línea LF en ellos (con CRLF fallarían dentro de los contenedores).

## Puesta en marcha

```bash
# 1. Variables de entorno (valores de desarrollo; el fichero .env no se sube a git)
cp .env.example .env

# 2. Compilar, comprobar estilo y ejecutar los tests
mvn clean install

# 3. Levantar infraestructura y servicios (construye las imágenes)
docker compose up -d --build

# 4. Desplegar las Lambdas en LocalStack y conectar sus disparadores
bash infra/scripts/deploy-lambdas.sh
```

> Postgres y LocalStack solo ejecutan sus scripts de inicio la **primera** vez (volumen vacío). Si cambias las bases
> de datos o el DDL de los data marts: `docker compose down -v` y vuelve a levantar.

## Verificar que funciona

| Qué | Dónde |
|---|---|
| Estado de contenedores | `docker compose ps` (todos `healthy`) |
| Salud de un servicio | `curl http://localhost:8087/actuator/health` (reservations) |
| Swagger de reservas | http://localhost:8087/swagger-ui.html |
| Logs en JSON | `docker compose logs --no-log-prefix reservations` |
| RabbitMQ (eventos) | http://localhost:15672 (usuario/contraseña de `.env`) |
| Métricas | http://localhost:9090 (Prometheus) · http://localhost:3000 (Grafana, dashboard *UrbanMove - Salud del sistema*) |
| Data Lake | `aws --endpoint-url http://localhost:4566 s3 ls s3://urbanmove-datalake/ --recursive` |

Puertos: identity 8081, user-profiles 8082, zone-catalog 8083, inventory 8084, availability 8085, telemetry 8086,
reservations 8087, rides 8088, maintenance 8089, history 8090, relocation 8091, event-forwarder 8092.

### Prueba rápida del flujo de reservas

```bash
USER=$(uuidgen); VEH=$(uuidgen)
curl -s -X POST localhost:8087/api/v1/reservations -H 'Content-Type: application/json' \
  -H 'X-Correlation-Id: demo-001' \
  -d "{\"userId\":\"$USER\",\"vehicleId\":\"$VEH\",\"zoneId\":\"ZONE-1\"}"
# repetir la misma petición con otro usuario -> 409 (el recurso ya está reservado)
```
El evento `VehicleReserved` aparece en RabbitMQ, el `event-forwarder` lo copia a SQS y, pocos segundos después,
`analytic-ingestion` lo deja en `raw/` y `trusted/` del bucket.

### Logs estructurados y correlación
Todos los microservicios escriben una línea JSON por log, con los campos `@timestamp`, `level`, `service`,
`correlationId`, `logger_name`, `thread_name`, `message` y, si hay excepción, `stack_trace`. La configuración es única:
`libs/commons/src/main/resources/logback-spring.xml`. Para seguir un flujo completo entre servicios:

```bash
docker compose logs --no-log-prefix | grep demo-001            # Git Bash / Linux
docker compose logs --no-log-prefix | Select-String demo-001   # PowerShell
```

Fuera de Docker se puede volver al formato de texto con el perfil de Spring `logs-texto`.

### Probar data marts y recolocación
```bash
aws --endpoint-url http://localhost:4566 lambda invoke --function-name datamart-builder /dev/stdout
docker exec -it urbanmove-postgres psql -U urbanmove -d datamarts -f /datamarts/demand/queries.sql
```

## Datos de demo y pruebas

Para preparar el sistema con datos para la defensa y ejecutar simulaciones o pruebas de extremo a extremo, sigue este orden:

1. **Levantar contenedores:**
   ```bash
   docker compose up -d --build
   ```
2. **Desplegar Lambdas en LocalStack:**
   ```bash
   bash infra/scripts/deploy-lambdas.sh       # En Git Bash / Linux
   powershell -ExecutionPolicy Bypass -File infra\scripts\deploy-lambdas.ps1  # En PowerShell
   ```
3. **Siembra de datos iniciales (usuarios y flota):**
   ```bash
   bash infra/scripts/seed-data.sh
   ```
4. **Simulación de uso y carga:**
   ```bash
   bash infra/scripts/simulate.sh            # Simulación estándar: 10 viajes, 3 cancelaciones, 2 baterías bajas
   bash infra/scripts/simulate.sh --build    # Ejecuta la simulación y actualiza data marts
   ```

### Scripts de prueba automatizada
- `infra/scripts/test-datamart-fix.sh`: prueba de punta a punta del data mart de flota, detección de déficit en ZONE-1 y orden de recolocación automática.
- `infra/scripts/test-maintenance-flow.sh`: prueba del flujo de mantenimiento 11.2 (alerta de batería baja, orden automática, retirada, recarga, retorno a servicio y verificación en data marts e histórico).

> **En Windows (PowerShell):** los scripts `.sh` pueden lanzarse directamente con Git Bash:
> ```powershell
> & "C:\Program Files\Git\bin\bash.exe" infra/scripts/<script>.sh
> ```

## Tests y estilo
- `mvn test` — tests unitarios (dominio y casos de uso de reservas, reglas de las Lambdas, agregador de data marts).
- Estilo: `checkstyle.xml` (se ejecuta en la fase `validate`; solo rompe el build con reglas de severidad `error`).
- CI: `.github/workflows/ci.yml` (compilación, estilo, tests, imágenes Docker, validación del compose, scripts y DDL).

## Tolerancia a fallos implementada
Cola durable + DLQ por consumidor · reintentos con espera creciente en `event-forwarder` · DLQ en SQS ·
ingesta idempotente (clave S3 por `eventId`) · índice único parcial contra doble reserva · bloqueo optimista ·
healthchecks y `restart: unless-stopped` · Lambdas y data marts recalculables por ventana (idempotentes).

## Documentación
[ADR-001](docs/adr/ADR-001-arquitectura-hexagonal.md) ·
[ADR-002](docs/adr/ADR-002-rabbitmq-para-eventos.md) ·
[Eventos](docs/events/README.md) · [Propiedad de datos](docs/data-ownership.md) ·
[Estados del recurso](docs/state-machine.md)

## Estado y pendiente
Ver [docs/estado-y-pendiente.md](docs/estado-y-pendiente.md): hoy solo `reservations` tiene lógica
completa; el resto de microservicios son esqueletos y faltan el servicio de analítica operacional y las tres
interfaces (usuarios, mantenimiento, dashboard).

## Seguridad
No se versionan secretos: `.env` está en `.gitignore`, `.env.example` solo trae valores de desarrollo. Los endpoints
`/internal/**` exigen `X-Internal-Token`.
