# ADR-002: RabbitMQ como bus de eventos de dominio (y SQS solo hacia el Data Lake)

- **Estado:** aceptada

## Problema
Los servicios deben comunicarse de forma asíncrona (reservas → disponibilidad → historial, etc.) sin acoplarse ni
perder eventos si un consumidor cae. Además, los eventos deben llegar al Data Lake para analítica sin que la
analítica bloquee las operaciones de reserva, inicio o fin de viaje.

## Alternativas
1. **Apache Kafka.** Log persistente y reproducible, muy escalable. Pero añade ZooKeeper/KRaft, más memoria y más
   configuración; es excesivo para un entorno local de estudiantes.
2. **AWS EventBridge / SNS+SQS en todo el sistema.** Gestionado y coherente con las Lambdas, pero la versión local
   (LocalStack) es menos fiel y haría el despliegue por Docker Compose depender de emulación de AWS.
3. **RabbitMQ (exchange tipo topic).** Ligero, con consola de gestión que sirve de evidencia de eventos
   enviados/consumidos, colas durables y dead-letter exchange.

## Decisión
- Bus de dominio: **RabbitMQ**, exchange `urbanmove.events` (topic, durable). Clave de enrutado
  `<productor>.<EventType>`, por ejemplo `reservations.VehicleReserved`. Mensajes JSON con el sobre común de
  `docs/events/README.md`.
- Cada consumidor declara su propia cola durable con DLQ; así un consumidor caído acumula mensajes en vez de
  perderlos (tolerancia a fallos) y los demás no se enteran.
- Hacia el Data Lake: el servicio `event-forwarder` consume **todos** los eventos (`#`) y los reenvía a la cola SQS
  `urbanmove-ingest`, que dispara la Lambda `analytic-ingestion`. SQS aporta reintentos y DLQ nativos para la parte
  serverless, y la analítica queda desacoplada del camino operacional.

## Consecuencias
- (+) Un solo bus ligero y observable en local; fallos de un consumidor no se propagan.
- (+) Consumidores idempotentes (por `eventId`) hacen seguro el reenvío y los duplicados.
- (−) RabbitMQ no conserva el histórico para reprocesar como Kafka; el histórico completo vive en el Data Lake
  (capa raw), desde donde se pueden reconstruir los data marts.
- (−) Publicar tras guardar en la base de datos no es atómico (puede perderse un evento si el proceso cae justo en
  medio). Mejora prevista: patrón *outbox* (tabla de eventos pendientes + publicador) para los eventos críticos.
- (−) `event-forwarder` es un componente extra que hay que operar y monitorizar (métrica
  `urbanmove_events_forwarded_total`).
