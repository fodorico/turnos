# Turnos — reglas del proyecto

## Propósito

- Plataforma general de turnos y reservas con seña, para venderla o darla como servicio a
  negocios de cualquier rubro (salud, belleza, canchas, salas). Lo propio de cada rubro se
  customiza después, sin meterlo en el núcleo.
- Multi-empresa desde el inicio: cada negocio ve solo lo suyo (`business_id` en todo).

## Reglas

- **API primero.** Una sola API para la web de reserva, el panel y cualquier app nativa
  (cookie para el navegador, Bearer para nativas), como ParcelFlow.
- **Pagos detrás de una interfaz** (`app/payments.py`). La plata va del cliente a la cuenta del
  negocio en el proveedor; la app nunca la toca. `mock` es el proveedor por defecto; las
  credenciales reales de Mercado Pago son del dueño del negocio y van en `.env`.
- Montos en enteros (unidades menores) + código ISO 4217, nunca floats.
- Fechas en UTC en la base; horarios de atención en la hora local del negocio (IANA).
- Dos reservas activas nunca se pisan en un recurso: lo garantiza la base con una exclusion
  constraint, no solo el código.

## Flujo

- Cambios en PRs. El dueño deja que Claude mergee sus propios PRs cuando la CI pasa
  (2026-12-26). Al llegar a main una `versionName` nueva de `android/app/build.gradle.kts`, la CI
  publica la release `v<versionName>` con el APK.
- El repo es público para que Actions no gaste minutos: nunca commitear claves ni `.env`.
- La VM de trabajo no tiene SDK de Android: la app se compila y testea en la CI.

## Estado

- `docs/roadmap.md`: fases y estado.
- `docs/decisions.md`: decisiones y por qué.
- `docs/open-questions.md`: preguntas abiertas.
