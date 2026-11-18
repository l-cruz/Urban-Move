# Estado real del proyecto y trabajo pendiente

Última revisión del repositorio frente a `proyecto.pdf`. Marcado: ✅ hecho · ⚠️ parcial · ❌ falta.

## Hecho
- ✅ Monorepo, POM padre, compose, `.env.example`, Dockerfiles (corregidos: contexto = raíz del repo).
- ✅ `reservations`: dominio, casos de uso, REST, persistencia JPA, eventos JSON a RabbitMQ, migraciones V1/V2,
  correlación, métricas, endpoint interno de expiración y tests unitarios.
- ✅ 5 Lambdas con `pom.xml`, tests y despliegue reproducible (`infra/scripts/deploy-lambdas.sh`).
- ✅ Data Lake (raw / trusted / curated / quarantine), 4 data marts con DDL, consultas y regla de déficit.
- ✅ `event-forwarder` (RabbitMQ → SQS → Lambda de ingesta).
- ✅ Checkstyle, CI, 2 ADRs, catálogo de eventos, propiedad de datos, máquina de estados.

## Pendiente (obligatorio para aprobar)
- ❌ **Servicio de analítica operacional** (mínimo obligatorio): API que consulte `dm.*` y alimente el dashboard.
- ❌ **Tres interfaces**: app de usuarios, app de mantenimiento y dashboard operativo.
- ⚠️ **Lógica de los microservicios**: solo `reservations` está implementado. `rides` solo tiene dominio y migración
  (sin casos de uso, REST ni Dockerfile propio hasta ahora); identity, user-profiles, zone-catalog, inventory,
  availability, telemetry, maintenance, history y relocation son esqueletos (solo `Application` + `application.yml`).
  Sin ellos no se pueden demostrar los flujos 11.1 a 11.5.
- ❌ Endpoints `/internal/maintenance-orders` y `/internal/relocation-orders` que llaman las Lambdas.
- ❌ Consumidores de eventos (availability, history…) con cola durable + DLQ + idempotencia.
- ❌ Dos escenarios de fallo probados y documentados; informe PDF; diagramas C4/secuencia; capturas de evidencia.
- ❌ Autenticación y roles (identity) — valorable, y necesario si se quiere separar usuario/mantenimiento.

## Sin verificar en este entorno
El código se revisó y se validó su sintaxis (XML, YAML, JSON, bash, Java), pero **no se pudo compilar ni levantar**
(sin Maven ni Docker disponibles aquí). Antes de dar nada por bueno: `mvn clean install` y `docker compose up -d --build`.
