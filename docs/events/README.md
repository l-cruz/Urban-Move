# Catálogo de eventos de UrbanMove

Bus: RabbitMQ, exchange `urbanmove.events` (topic). Clave de enrutado: `<source>.<eventType>`.
Todos los eventos usan el sobre de [`envelope.schema.json`](envelope.schema.json):
`eventId`, `eventType`, `schemaVersion`, `source`, `correlationId`, `timestamp`, `payload`.
La capa **trusted** del Data Lake solo acepta eventos que cumplen el sobre; los demás van a `quarantine/`.

**Correlación:** una petición HTTP puede traer `X-Correlation-Id`; si no, el servicio genera uno (o usa el id de la
entidad cuando el origen es una Lambda). Todos los eventos y logs del flujo comparten ese valor.

**Estado:** *Implementado* = existe código que lo publica. *Pendiente* = definido en el contrato, falta el productor.

| Evento | Productor | Consumidores | Campos mínimos del `payload` | Estado |
|---|---|---|---|---|
| `UserRegistered` | identity | user-profiles, history | `userId`, `email`, `role` | Pendiente |
| `VehiclePurchased` | inventory | availability, telemetry, history | `vehicleId`, `vehicleType`, `zoneId` | Pendiente |
| `VehicleReserved` | reservations | availability, history | `reservationId`, `userId`, `vehicleId`, `zoneId`, `status` | **Implementado** |
| `ReservationCancelled` | reservations | availability, history | igual que `VehicleReserved` | **Implementado** |
| `ReservationExpired` | reservations | availability, history | igual que `VehicleReserved` | **Implementado** |
| `RideStarted` | rides | availability, telemetry, history | `rideId`, `userId`, `vehicleId`, `vehicleType`, `originZoneId` | Pendiente |
| `RideFinished` | rides | availability, history | `rideId`, `userId`, `vehicleId`, `vehicleType`, `originZoneId`, `destinationZoneId`, `durationSeconds` | Pendiente |
| `VehicleBatteryLow` | telemetry | maintenance (vía Lambda `maintenance-detection`), availability, history | `vehicleId`, `zoneId`, `batteryLevel` | Pendiente |
| `VehicleWithdrawnForMaintenance` | maintenance | availability, inventory, history | `vehicleId`, `zoneId`, `reason`, `orderId` | Pendiente |
| `VehicleReturnedToService` | maintenance | availability, inventory, history | `vehicleId`, `zoneId`, `orderId` | Pendiente |
| `VehicleMaintenanceStatusChanged` | maintenance | availability, history, **datamart-builder** (vía Data Lake) | `orderId`, `vehicleId`, `vehicleType`, `zoneId`, `orderType`, `reason`, `state` | Pendiente |
| `VehicleRetired` | inventory | history, **datamart-builder** (vía Data Lake) | `vehicleId`, `vehicleType`, `zoneId`, `reason` | Pendiente |
| `DemandHotspotDetected` | datamart-builder | relocation, history | `zoneId`, `availableCount`, `demandAttempts` | Pendiente |
| `RelocationOrderCreated` | relocation | maintenance, history | `orderId`, `sourceZoneId`, `targetZoneId` | Pendiente |
| `RelocationOrderCompleted` | relocation | history, **datamart-builder** (vía Data Lake) | `orderId`, `sourceZoneId`, `targetZoneId`, `vehiclesMoved`, `vehicleIds`, `completedAt`, `delaySeconds`, `assignedTo` | Pendiente |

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
- **Entrega al menos una vez** → los consumidores deben ser idempotentes por `eventId`.
- Cada consumidor tiene cola durable + DLQ (`<cola>.dlq`); `event-forwarder` reintenta 4 veces con espera creciente
  antes de mandar a la DLQ.
- Hacia el Data Lake: SQS `urbanmove-ingest` con DLQ tras 3 recepciones fallidas; la clave S3 incluye `eventId`, así
  que reprocesar sobrescribe en vez de duplicar.
