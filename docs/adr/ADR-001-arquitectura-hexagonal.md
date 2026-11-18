# ADR-001: Arquitectura hexagonal (puertos y adaptadores) en los microservicios

- **Estado:** aceptada
- **Contexto del código:** `services/reservations` (implementación de referencia)

## Problema
Cada microservicio necesita lógica de negocio con reglas de estado (por ejemplo, una reserva solo puede confirmarse
desde `PENDING`), y a la vez depende de infraestructura que cambia o falla: base de datos, RabbitMQ, llamadas HTTP.
Hay que decidir cómo organizar el código interno para poder probar las reglas sin levantar infraestructura y poder
sustituir adaptadores sin tocar el negocio.

## Alternativas
1. **MVC en capas clásico** (controller → service → repository con entidades JPA compartidas). Simple y rápido de
   escribir, pero la lógica acaba atada a JPA y a Spring, y probarla exige contexto de Spring o base de datos.
2. **Arquitectura hexagonal** (dominio puro + puertos de entrada/salida + adaptadores). Más ficheros y algo de
   mapeo entre entidad de dominio y entidad JPA.
3. **Un solo estilo "transaction script"** sin dominio explícito. Descartado: las reglas de estado quedarían
   repartidas en los servicios de aplicación.

## Decisión
Hexagonal en los servicios con lógica de estado (reservas, viajes, mantenimiento, recolocación):

```
domain/model            agregados y value objects, sin Spring ni JPA
domain/port/in          casos de uso (lo que el servicio ofrece)
domain/port/out         persistencia y publicación de eventos (lo que el servicio necesita)
application/usecase     implementación de los casos de uso
infrastructure/adapter  in/rest, out/persistence (JPA), out/messaging (RabbitMQ)
```

Los servicios que son casi CRUD (catálogo de zonas, perfiles) pueden mantener la misma estructura de carpetas
pero con menos puertos, para que la defensa pueda recorrer todos los servicios con el mismo mapa mental.

## Consecuencias
- (+) Las reglas de negocio se prueban con JUnit y Mockito puros (`ReservationTest`, `ReservationServiceTest`) sin
  Spring ni base de datos.
- (+) Cambiar RabbitMQ por otro bus, o JPA por otro almacén, solo afecta a un adaptador.
- (−) Más código de mapeo (`ReservationEntity` ↔ `Reservation`) y más clases por servicio.
- (−) Hay que vigilar que los adaptadores no filtren excepciones o tipos de infraestructura al dominio; por eso la
  violación del índice único se traduce a `VehicleAlreadyReservedException` dentro del adaptador JPA.
