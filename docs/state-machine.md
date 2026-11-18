# Ciclo de vida del recurso: transiciones, eventos y responsables

El servicio **availability** mantiene el estado operativo del recurso y es quien valida cada transición (rechaza las
no permitidas). **inventory** es dueño del estado administrativo (`RETIRED`).

| De | A | Evento que la provoca | Origen del evento | Valida |
|---|---|---|---|---|
| (nuevo) | AVAILABLE | `VehiclePurchased` | inventory | availability |
| AVAILABLE | RESERVED | `VehicleReserved` | reservations | availability |
| RESERVED | AVAILABLE | `ReservationCancelled`, `ReservationExpired` | reservations | availability |
| AVAILABLE, RESERVED | IN_USE | `RideStarted` | rides | availability |
| IN_USE | AVAILABLE | `RideFinished` | rides | availability |
| AVAILABLE, IN_USE | LOW_BATTERY | `VehicleBatteryLow` | telemetry | availability |
| LOW_BATTERY, AVAILABLE | WITHDRAWN | `VehicleWithdrawnForMaintenance` | maintenance | availability |
| WITHDRAWN | CHARGING | `VehicleMaintenanceStatusChanged` (state=CHARGING) | maintenance | maintenance |
| WITHDRAWN | REPAIRING | `VehicleMaintenanceStatusChanged` (state=REPAIRING) | maintenance | maintenance |
| CHARGING, REPAIRING | READY_FOR_SERVICE | `VehicleMaintenanceStatusChanged` (state=READY_FOR_SERVICE) | maintenance | maintenance |
| READY_FOR_SERVICE | AVAILABLE | `VehicleReturnedToService` | maintenance | availability |
| cualquiera salvo IN_USE | RETIRED | `VehicleRetired` | inventory | inventory |

> **Recolocación (zona, no estado):** `RelocationOrderCompleted` no cambia el estado de los vehículos;
> los vehículos movidos permanecen en AVAILABLE y solo se actualiza su `zoneId` en el data mart de flota.

El data mart de flota (`dm.fleet_vehicle_state`) reconstruye este estado a partir de los eventos del Data Lake
(último evento por `timestamp` gana), de modo que el dashboard no depende de consultar availability.
