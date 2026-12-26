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

## Mensajes a clientes (tanda 3)

- No hay proveedor de mensajes conectado (WhatsApp, SMS, email). Los mensajes van a una bandeja
  (`notifications`) y cuentan como enviados, simulados, cuando llega su hora. El negocio los lee en
  el panel. Conectar un proveedor después es mandar lo que vence en vez de solo mostrarlo.
- El link privado del cliente solo va en los mensajes donde el token está a mano (al reservar o
  cuando el cliente mueve su turno), porque el servidor guarda solo el hash del token.
- Un recordatorio por horario de turno: se reemplaza al mover y se cancela al dejar de estar activo.
- Lista de espera por servicio y día: al liberarse un horario se avisa una vez a cada uno.

## Reseñas, reportes, calendario y equipo (tanda 4)

- Una reseña por turno atendido, con el link privado del cliente. En la página pública solo va el
  nombre de pila. El negocio puede ocultar una reseña, nunca editarla.
- Ocupación: minutos reservados de turnos confirmados, atendidos o con ausencia, sobre los minutos
  de horario de trabajo menos francos y cierres.
- El calendario es un feed .ics con un secreto en la dirección; se puede cambiar y el viejo deja de
  andar. Va de 30 días atrás a 180 adelante.
- Equipo: cuentas con rol staff. Trabajan agenda, clientes y mensajes; solo la dueña o el dueño
  cambia negocio, servicios, recursos, equipo y ve reportes.

## Web de reservas

- La sirve el mismo servidor FastAPI (`backend/app/web/`), sin paso de build ni dependencias: una
  página que el script llena desde `/api/public`. Así los links que mandan los mensajes y el pago
  simulado funcionan donde sea que corra el servidor, sin un hosting aparte.
- `PUBLIC_WEB_URL` por defecto es la misma dirección que la API.
- Todo lo que escriben el negocio o el cliente se muestra como texto, nunca como HTML. La página
  manda Content-Security-Policy con script solo propio y no se puede embeber en otro sitio.
- Después de pagar, vuelve solo a direcciones del mismo sitio.
