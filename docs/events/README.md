# Catálogo de eventos de UrbanMove

Bus: RabbitMQ, exchange `urbanmove.events` (topic). Clave de enrutado: `<source>.<eventType>`.
Todos los eventos usan el sobre de [`envelope.schema.json`](envelope.schema.json):
`eventId`, `eventType`, `schemaVersion`, `source`, `correlationId`, `timestamp`, `payload`.
La capa **trusted** del Data Lake solo acepta eventos que cumplen el sobre; los demás van a `quarantine/`.

**Correlación:** una petición HTTP puede traer `X-Correlation-Id`; si no, el servicio genera uno (o usa el id de la
entidad cuando el origen es una Lambda). Todos los eventos y logs del flujo comparten ese valor.

Todos los eventos de la tabla están implementados. Además de los consumidores indicados, `event-forwarder` recibe todos
y los envía al Data Lake. De ahí los lee la Lambda `datamart-builder`, que no está conectada a RabbitMQ.

| Evento | Productor | Consumidores | Campos del `payload` |
|---|---|---|---|
| `UserRegistered` | identity | user-profiles, history | `userId`, `email`, `role`, `fullName`, `phone` |
| `VehiclePurchased` | inventory | availability, telemetry, history, datamart-builder | `vehicleId`, `vehicleType`, `zoneId`, `model`, `purchaseDate`, `purchasePrice`, `supplier` |
| `VehicleRetired` | inventory | availability, history, datamart-builder | `vehicleId`, `vehicleType`, `zoneId`, `reason` |
| `VehicleReserved` | reservations | availability, history, datamart-builder | `reservationId`, `userId`, `vehicleId`, `vehicleType`, `zoneId`, `status` |
| `ReservationConfirmed` | reservations | history | igual que `VehicleReserved` |
| `ReservationCancelled` | reservations | availability, history, datamart-builder | igual que `VehicleReserved` |
| `ReservationExpired` | reservations | availability, history, datamart-builder | igual que `VehicleReserved` |
| `RideStarted` | rides | availability, reservations, history, datamart-builder | `rideId`, `userId`, `vehicleId`, `vehicleType`, `originZoneId`, `reservationId` |
| `RideFinished` | rides | availability, telemetry, history, datamart-builder | los de `RideStarted` y `destinationZoneId`, `durationSeconds`, `cost`, `destinationValidated` |
| `VehicleBatteryLow` | telemetry | availability, maintenance, history, datamart-builder | `vehicleId`, `vehicleType`, `zoneId`, `batteryLevel`, `usesSinceReview`, `hasFault` |
| `VehicleFaultDetected` | telemetry | maintenance, history | igual que `VehicleBatteryLow` |
| `IncidentReported` | maintenance | history | `incidentId`, `vehicleId`, `type`, `description`, `reportedBy`, `reporterRole`, `orderId` |
| `MaintenanceOrderCreated` | maintenance | history | `orderId`, `vehicleId`, `vehicleType`, `zoneId`, `orderType`, `reason`, `source`, `assignedTo` |
| `VehicleWithdrawnForMaintenance` | maintenance | availability, history, datamart-builder | `orderId`, `vehicleId`, `vehicleType`, `zoneId`, `orderType`, `reason` |
| `VehicleMaintenanceStatusChanged` | maintenance | availability, history, datamart-builder | los de `VehicleWithdrawnForMaintenance` y `state` |
| `VehicleReturnedToService` | maintenance | availability, telemetry, history, datamart-builder | los de `VehicleWithdrawnForMaintenance` y `notes` |
| `DemandHotspotDetected` | relocation | history | `zoneId`, `surplusZoneId`, `reason` |
| `RelocationOrderCreated` | relocation | history | `orderId`, `sourceZoneId`, `targetZoneId`, `vehiclesToMove`, `reason`, `origin` |
| `RelocationOrderStatusChanged` | relocation | history | `orderId`, `sourceZoneId`, `targetZoneId`, `status`, `assignedTo` |
| `RelocationOrderCompleted` | relocation | availability, history, datamart-builder | `orderId`, `sourceZoneId`, `targetZoneId`, `vehiclesMoved`, `vehicleIds`, `completedAt`, `delaySeconds`, `assignedTo` |

Dos casos en los que interviene una Lambda:
- **Batería baja o avería:** `telemetry` publica el evento y además invoca la Lambda `maintenance-detection`. Las dos vías
  piden la orden a `maintenance`, que no la duplica si el recurso ya tiene una abierta.
- **Zona con déficit:** la detecta `datamart-builder`, que invoca la Lambda `relocation-proposer`. Esta llama a
  `relocation`, que es quien publica `DemandHotspotDetected`.

Los data marts leen de estos eventos los campos `zoneId`/`originZoneId`/`destinationZoneId`, `vehicleType`,
`vehicleId` y `durationSeconds`; si un productor no los incluye, el mart usa `UNKNOWN` (ver `datamart-builder`).

## Ejemplo

```json
{
  "eventId": "7b1f2c1e-5d0c-4a3e-9c2a-0a5c1f6d9e10",
  "eventType": "VehicleReserved",
  "schemaVersion": "1.0",
  "source": "reservations",
  "correlationId": "c0ffee00-1111-2222-3333-444455556666",
  "timestamp": "2026-09-10T14:35:00Z",
  "payload": {
    "reservationId": "…", "userId": "…", "vehicleId": "…", "zoneId": "ZONE-1", "status": "PENDING"
  }
}
```

## Garantías y manejo de fallos
- **Entrega al menos una vez** → los consumidores son idempotentes por `eventId`.
- Cada consumidor tiene cola durable + DLQ (`<cola>.dlq`) y hace 4 intentos con espera creciente antes de mandar el
  evento a la DLQ.
- Hacia el Data Lake: SQS `urbanmove-ingest` con DLQ tras 3 recepciones fallidas; la clave S3 incluye `eventId`, así
  que reprocesar sobrescribe en vez de duplicar.
