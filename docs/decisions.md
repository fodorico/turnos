# Decisiones

| Fecha | Decisión | Por qué |
|---|---|---|
| 2026-12-26 | Nombre provisorio: Turnos (`turnos`) | Elegido por Claude; se puede cambiar |
| 2026-12-26 | Plataforma general, no de un rubro: "recursos" (profesional, cancha, sala) y "servicios" genéricos | Pedido del dueño: generales y customizables después |
| 2026-12-26 | Stack de ParcelFlow: FastAPI + SQLAlchemy 2 async + PostgreSQL | Mismo stack que ya usa el dueño; se reusan login, sesiones y límite de intentos |
| 2026-12-26 | Servidor primero; web o Android para el panel queda abierto | El servidor sirve para cualquiera de los dos |
| 2026-12-26 | La seña se cobra con el proveedor del negocio (Mercado Pago Checkout Pro) y la app solo lee el resultado | No tocar fondos de terceros |
| 2026-12-26 | Una reserva con seña queda "pendiente" y guarda el horario `deposit_hold_minutes` (30 por defecto); si no se paga, vence y libera el horario | Evita turnos tomados sin pagar |
| 2026-12-26 | Si el pago llega después de vencer y el horario ya lo tomó otro, la reserva queda vencida con `refund_due` | Nunca dos reservas en el mismo horario; el negocio devuelve la seña |
| 2026-12-26 | El cliente cancela o mueve con un link privado hasta `cancel_until_hours` antes (24 por defecto); cancelar a tiempo marca la seña para devolver | Política simple y configurable por negocio |
| 2026-12-26 | Desde el panel se puede reservar fuera del horario de atención, sin seña | El negocio decide; solo se impide pisar otra reserva |
| 2026-12-26 | Un cliente por teléfono dentro de cada negocio | Es el dato que siempre deja quien reserva |
| 2026-12-26 | `argon2-cffi-bindings` fijado en 26.1.0, como ParcelFlow | 26.2.0 no importa en Python 3.15 beta |
| 2026-12-26 | Android primero, en `android/` del mismo repo | Elección del dueño; la app usa la misma API |
| 2026-12-26 | La app trae una demo en el teléfono con las reglas del servidor | Se puede probar sin servidor hospedado |
| 2026-12-26 | Un POST con `X-HTTP-Method-Override: PATCH` cuenta como PATCH | El cliente HTTP de Android no manda PATCH |
| 2026-12-26 | Repo público | Actions gratis en repos públicos; el dueño lo cambió |
