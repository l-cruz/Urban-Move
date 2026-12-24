# UrbanMove — sistema distribuido de movilidad urbana

Proyecto de grupo de *Tecnologías de Servicios para Ciencia de Datos* (ULPGC). Monorepo con microservicios Java 21 /
Spring Boot 3.3 (arquitectura hexagonal), Lambdas, bus RabbitMQ, Data Lake en S3 (LocalStack) y data marts en
PostgreSQL.

```
Webs (usuarios, mantenimiento, dashboard) ──► microservicios ──► RabbitMQ (urbanmove.events)
                                                                     │
                ┌────────────────────────────────────────────────────┤
                ▼                                                    ▼
   consumidores (availability, history, ...)                  event-forwarder ──► SQS urbanmove-ingest
                                                                                          │
                       S3 (Data Lake): raw/ y trusted/ ◄── Lambda analytic-ingestion ◄────┘
                                │
                                ▼
                    Lambda datamart-builder ──► curated/ y Postgres `datamarts` (dm.*) ──► analytics ──► dashboard
                                │
                                └──► Lambda relocation-proposer ──► relocation (orden de recolocación)

EventBridge (cada 5 min) ──► Lambdas reservation-expiry y datamart-builder
telemetry (batería baja, avería o demasiados usos) ──► Lambda maintenance-detection ──► maintenance
```

## Estructura

| Carpeta | Contenido |
|---|---|
| `apps/` | Tres webs estáticas (HTML, CSS y JavaScript, servidas con nginx): `usuarios`, `mantenimiento` y `dashboard` |
| `services/` | 12 microservicios + `event-forwarder` (cada uno: `pom.xml`, `Dockerfile`, `application.yml`) |
| `libs/commons/` | Código común de los servicios: sobre de eventos, consumo idempotente, correlación y logs en JSON |
| `lambdas/` | `reservation-expiry`, `maintenance-detection`, `analytic-ingestion`, `datamart-builder`, `relocation-proposer` |
| `datamarts/` | DDL (`ddl.sql`) y consultas de ejemplo (`queries.sql`) de los data marts: demand, fleet, rides, maintenance |
| `infra/` | scripts de Postgres y LocalStack, despliegue de Lambdas, Prometheus y Grafana |
| `docs/` | ADRs, catálogo de eventos, propiedad de datos, máquina de estados |

## Requisitos
Docker Desktop (con Compose v2), JDK 21 y Maven 3.9 (para compilar fuera de Docker y para empaquetar las Lambdas),
AWS CLI (solo para `deploy-lambdas.sh`; `deploy-lambdas.ps1` no la necesita). En Windows usa Git Bash o WSL para los
scripts `.sh`; el fichero `.gitattributes` fuerza finales de línea LF en ellos (con CRLF fallarían dentro de los contenedores).

## Puesta en marcha

```bash
# 1. Variables de entorno (valores de desarrollo; el fichero .env no se sube a git)
cp .env.example .env          # en PowerShell: Copy-Item .env.example .env

# 2. Compilar, comprobar estilo y ejecutar los tests
mvn clean install

# 3. Levantar infraestructura y servicios (construye las imágenes)
docker compose up -d --build

# 4. Desplegar las Lambdas en LocalStack y conectar sus disparadores (una línea u otra, según la terminal)
bash infra/scripts/deploy-lambdas.sh                                       # Git Bash / Linux
powershell -ExecutionPolicy Bypass -File infra\scripts\deploy-lambdas.ps1  # Windows (PowerShell)

# 5. Cargar usuarios y vehículos de demostración
bash infra/scripts/seed-data.sh                                            # Git Bash / Linux
& "C:\Program Files\Git\bin\bash.exe" infra/scripts/seed-data.sh           # Windows (PowerShell)
```

> Postgres solo ejecuta sus scripts de inicio la **primera** vez (volumen vacío). Si cambias las bases de datos o el
> DDL de los data marts: `docker compose down -v` (**borra todos los datos locales**) y vuelve a levantar.
>
> Si paras y vuelves a arrancar los contenedores, repite el paso 4 para volver a desplegar las Lambdas.

## Aplicaciones web

| Web | Dirección | Acceso | Para qué sirve |
|---|---|---|---|
| Usuarios | http://localhost:8100 | Crear una cuenta, o `usuario01@urbanmove.local` / `demo1234` tras cargar los datos de demostración | Ver recursos por zona, reservar, viajar y consultar el historial |
| Mantenimiento | http://localhost:8101 | `mantenimiento@urbanmove.local` y la contraseña `STAFF_DEFAULT_PASSWORD` de `.env` | Alertas, órdenes de mantenimiento y de recolocación, flota y compras |
| Dashboard | http://localhost:8102 | Sin inicio de sesión | Flota, demanda, déficit y exceso por zona, órdenes y salud del sistema |

El dashboard se actualiza solo cada 30 segundos. La flota, la demanda y las zonas salen de los data marts, que se
recalculan cada 5 minutos; las órdenes y la salud se consultan en el momento.

## Guía: un caso completo a mano

Recorre casi todo el sistema con un solo patinete: se compra, lo usa un cliente, se queda sin batería, se repara y el
resultado se ve en el dashboard. Necesita los pasos 1 a 4 de *Puesta en marcha*. Usa la misma ventana de PowerShell para
todos los comandos, porque el paso 1 guarda el patinete en `$v`.

Antes de empezar, mira las cifras del dashboard (http://localhost:8102) para poder comparar al final.

**1. Comprar el patinete** (http://localhost:8101, con la cuenta de mantenimiento)

En *Registrar compra de recursos* elige tipo **Patinete**, modelo `Demo-1`, cantidad 1 y una zona, y pulsa
**Registrar compra**. Después, busca su código en PowerShell:

```powershell
$v = (Invoke-RestMethod "http://localhost:8084/api/v1/inventory/vehicles") | Where-Object { $_.model -eq "Demo-1" } | Sort-Object createdAt | Select-Object -Last 1
"Codigo del patinete: " + $v.id.Substring(0, 8)
```

**2. Usarlo como cliente** (http://localhost:8100)

1. Rellena *Crear cuenta* y pulsa **Registrarme**.
2. En *Vehículos disponibles*, filtra por la zona y por **Patinete**, busca la fila con ese código y pulsa **Reservar**.
3. En *Mis reservas activas*, pulsa **Confirmar** y después **Empezar viaje**. Tienes 5 minutos para cada paso; si no, la
   reserva caduca.
4. En *Viaje en curso*, elige la zona de destino y pulsa **Finalizar viaje**. No vale Parque San Telmo, donde no se
   puede aparcar.

Aparece el coste: 1 € de desbloqueo más 0,20 € por minuto empezado (1,20 € si dura menos de un minuto). El viaje y la
reserva quedan en los historiales de la página.

**3. Simular que se queda sin batería**

```powershell
Invoke-RestMethod -Method Post -ContentType "application/json" -Uri "http://localhost:8086/api/v1/telemetry/vehicles/$($v.id)/readings" -Body '{"batteryLevel":12}'
```

El sistema detecta que está por debajo del 20 % y crea solo una orden de recarga.

**4. Repararlo** (http://localhost:8101)

Espera unos segundos y pulsa **Actualizar**. El patinete sale en *Recursos que necesitan atención*. En *Órdenes de
mantenimiento*, busca su orden y pulsa, por este orden:

1. **Retirar de la calle**
2. **Empezar recarga**
3. **Terminar tarea** (las notas son opcionales)
4. **Poner en servicio** (pide la zona donde se deja)

La orden pasa a *Completadas y canceladas* y el patinete vuelve a estar disponible con la batería al 100 %.

**5. Ver el resultado** (http://localhost:8102)

- **Enseguida:** una orden de mantenimiento completada más.
- **En unos 5 minutos**, cuando se recalculan los data marts: un patinete más en la flota, y una reserva y un viaje más
  en la zona donde lo compraste.

Para no esperar, deja pasar un minuto, recalcula los data marts a mano y pulsa **Actualizar** en el dashboard:

```powershell
docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/out.json
```

Todo lo que le ha pasado al patinete queda en el servicio de historial:

```powershell
(Invoke-RestMethod "http://localhost:8090/api/v1/history/vehicles/$($v.id)") | Sort-Object occurredAt | Format-Table eventType, source, occurredAt
```

## Verificar que funciona

| Qué | Dónde |
|---|---|
| Estado de contenedores | `docker compose ps` (los 13 servicios, Postgres, RabbitMQ y LocalStack, `healthy`; Prometheus, Grafana y las webs, `running`) |
| Salud de un servicio | `curl http://localhost:8087/actuator/health` (reservations) |
| Swagger (APIs REST) | http://localhost:8087/swagger-ui.html (reservations); igual en los demás microservicios, cambiando el puerto |
| RabbitMQ (eventos) | http://localhost:15672 (usuario/contraseña de `.env`) |
| Métricas | http://localhost:9090 (Prometheus) · http://localhost:3000 (Grafana, dashboard *UrbanMove - Salud del sistema*) |
| Data Lake | `docker exec urbanmove-localstack awslocal s3 ls s3://urbanmove-datalake/ --recursive` |

Puertos: identity 8081, user-profiles 8082, zone-catalog 8083, inventory 8084, availability 8085, telemetry 8086,
reservations 8087, rides 8088, maintenance 8089, history 8090, relocation 8091, event-forwarder 8092,
analytics 8093, web de usuarios 8100, web de mantenimiento 8101, dashboard 8102.

### Prueba rápida del flujo de reservas
Necesita los datos de demostración (paso 5), porque solo se pueden reservar vehículos que existen y están disponibles.
En Git Bash o Linux:

```bash
USER_ID=11111111-1111-1111-1111-111111111111
VEH=$(curl -s "localhost:8085/api/v1/availability/vehicles?state=AVAILABLE" | grep -o '"vehicleId":"[^"]*"' | head -1 | cut -d'"' -f4)
curl -s -X POST localhost:8087/api/v1/reservations -H 'Content-Type: application/json' \
  -H 'X-Correlation-Id: demo-001' \
  -d "{\"userId\":\"$USER_ID\",\"vehicleId\":\"$VEH\"}"
# repetir la misma petición -> 409 (el recurso ya está reservado)
```
El evento `VehicleReserved` aparece en RabbitMQ, el `event-forwarder` lo copia a SQS y, pocos segundos después,
`analytic-ingestion` lo deja en `raw/` y `trusted/` del bucket.

**Caducidad:** una reserva caduca si no se confirma en 5 minutos, o si se confirma y el viaje no empieza en los
5 minutos siguientes (`RESERVATION_TTL_MINUTES` en `.env`). La Lambda `reservation-expiry` lo comprueba cada 5 minutos,
así que el vehículo puede tardar hasta unos 10 minutos en quedar libre.

### Probar data marts y recolocación
En PowerShell o Linux (Git Bash cambia las rutas que empiezan por `/`):

```powershell
docker exec urbanmove-localstack awslocal lambda invoke --function-name datamart-builder /tmp/out.json
docker exec urbanmove-postgres psql -U urbanmove -d datamarts -f /datamarts/demand/queries.sql
```

## Datos de demo y pruebas

Con el sistema levantado, las Lambdas desplegadas y los datos cargados (pasos 1 a 5 de *Puesta en marcha*), se puede simular
uso para la defensa:

```bash
bash infra/scripts/simulate.sh                    # 10 viajes, 3 cancelaciones y 2 baterías bajas
bash infra/scripts/simulate.sh --build            # lo mismo y además actualiza los data marts
bash infra/scripts/simulate.sh --hotspot ZONE-1   # añade mucha demanda en una zona
```

Si ya hay vehículos, `seed-data.sh` no hace nada; con `--force` añade otros 48.

### Scripts de prueba automatizada
- `infra/scripts/test-datamart-fix.sh`: prueba de punta a punta del data mart de flota, detección de déficit en ZONE-1 y orden de recolocación automática.
  Ejecútalo con las bases de datos recién creadas y **antes** de `seed-data.sh`, para que los recuentos sean los esperados.
- `infra/scripts/test-maintenance-flow.sh`: prueba del flujo de mantenimiento 11.2 (alerta de batería baja, orden automática, retirada, recarga, retorno a servicio y verificación en data marts e histórico). Necesita los datos de `seed-data.sh`.

> **En Windows (PowerShell):** los scripts `.sh` pueden lanzarse directamente con Git Bash:
> ```powershell
> & "C:\Program Files\Git\bin\bash.exe" infra/scripts/<script>.sh
> ```

## Tests y estilo
- `mvn test` — tests unitarios de los microservicios, las Lambdas y la librería común.
- Estilo: `checkstyle.xml` (se ejecuta en la fase `validate`; solo rompe el build con reglas de severidad `error`).
- CI: `.github/workflows/ci.yml` (compilación, estilo, tests, imágenes Docker, validación del compose, scripts y DDL).

## Logs y trazabilidad
Los 13 servicios escriben una línea JSON por log, con `service`, `level`, `message` y, dentro de un flujo, `correlationId`.
El identificador llega en la cabecera `X-Correlation-Id` (o se genera) y viaja con los eventos, así que sirve para seguir
una operación de un servicio a otro:

```powershell
docker compose logs --no-log-prefix reservations availability history | Select-String "demo-001"   # PowerShell
docker compose logs --no-log-prefix reservations availability history | grep demo-001              # Git Bash / Linux
```

Los eventos de ese flujo también se consultan en http://localhost:8090/api/v1/history/correlations/demo-001.

## Tolerancia a fallos implementada
Cola durable + DLQ por consumidor · reintentos con espera creciente antes de la DLQ · DLQ en SQS ·
consumidores idempotentes por `eventId` · finalizar un viaje aunque el catálogo de zonas no responda ·
ingesta idempotente (clave S3 por `eventId`) · índice único parcial contra doble reserva · bloqueo optimista ·
healthchecks y `restart: unless-stopped` · Lambdas y data marts recalculables por ventana (idempotentes).

## Documentación
[ADR-001](docs/adr/ADR-001-arquitectura-hexagonal.md) ·
[ADR-002](docs/adr/ADR-002-rabbitmq-para-eventos.md) ·
[Eventos](docs/events/README.md) · [Propiedad de datos](docs/data-ownership.md) ·
[Estados del recurso](docs/state-machine.md)

## Seguridad
No se versionan secretos: `.env` está en `.gitignore`, `.env.example` solo trae valores de desarrollo. Los endpoints
`/internal/**` exigen `X-Internal-Token`.
