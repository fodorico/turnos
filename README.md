# Turnos

Turnos y reservas con seña para cualquier rubro: consultorios, peluquerías, canchas, salas de
ensayo. Cada negocio tiene su página de reservas, su agenda y sus reglas, y cobra la seña con su
propia cuenta de Mercado Pago.

[![Descargar APK](https://img.shields.io/github/v/release/fodorico/turnos?label=Descargar%20APK&logo=android&color=3DDC84)](https://github.com/fodorico/turnos/releases/latest)

Sin servidor, la app abre una peluquería de demo en el teléfono, con las mismas reglas que el
servidor. Todas las versiones están en [Releases](https://github.com/fodorico/turnos/releases).

> **Estado:** la seña, los pagos online y los mensajes (WhatsApp, email) están simulados.
> Mercado Pago real y un servidor publicado vienen después.

| App: negocio | App: reservar | App: agenda |
|---|---|---|
| <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/app/02-negocio-light.png" width="240"> | <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/app/03-reservar-light.png" width="240"> | <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/app/10-agenda-light.png" width="240"> |
| **Web: negocio** | **Web: reservar** | **Web: panel** |
| <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/web/02-negocio-phone-light.png" width="240"> | <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/web/03-reservar-phone-light.png" width="240"> | <img src="https://raw.githubusercontent.com/fodorico/turnos/shots/main/web/08-panel-desktop-light.png" width="240"> |

## Qué hace

- **Reservas:** el cliente elige servicio, profesional, día y horario libre, desde la app o la
  web, sin crear cuenta. Recibe un link privado para ver, mover o cancelar su turno.
- **Seña y pagos:** ninguna, monto fijo o porcentaje, con el horario guardado mientras paga.
  También pago total, cupones, gift cards, bonos de sesiones y saldo a favor.
- **Agenda:** día y semana, reservas a mano, filtros rápidos, cobro en el local con propina,
  caja diaria, gastos y lista de espera.
- **Clientes:** ficha con historial, notas, etiquetas, cumpleaños, faltas y saldo, con
  importación y exportación en CSV.
- **Equipo:** cada profesional con su horario, sus servicios, su precio, su comisión y su
  página de reservas.
- **Reglas del negocio:** anticipación, límites por día, semana o cliente, aprobación manual,
  faltas que piden seña, clases grupales con cupo y servicios solo con link.
- **Reportes:** ingresos, turnos, faltas, clientes nuevos y que vuelven, por profesional,
  servicio, categoría y horario, comparados con el período anterior.
- **Web y app:** español, inglés y portugués, tema claro u oscuro, web instalable, panel del
  negocio en `/panel` y widget del día en Android.
- Dos reservas activas nunca se pisan en un recurso: lo impide la base de datos.

La lista completa está en [`docs/funciones.md`](docs/funciones.md).

## Stack

- Servidor (`backend/`): FastAPI, SQLAlchemy 2 async y PostgreSQL. También sirve la web de
  reservas y el panel, en HTML y JavaScript sin dependencias (`backend/app/web/`).
- App (`android/`): Kotlin y Jetpack Compose. Una sola app para el cliente que reserva y el
  negocio que administra.

## Cómo correrlo

```bash
cp .env.example .env        # opcional
docker compose up --build   # web en http://localhost:8000, API en http://localhost:8000/docs
```

El negocio se abre desde la app, con **Abrir negocio** y la dirección del servidor, o con
`POST /api/auth/signup` en `/docs`. Su página queda en `http://localhost:8000/{slug}` y el
panel en `http://localhost:8000/panel`.

Para desarrollo:

```bash
docker compose up db
cd backend && uv sync && uv run alembic upgrade head && uv run uvicorn app.main:app --reload
```

## Chequeos

```bash
cd backend && uv run ruff check . && uv run ruff format --check . && uv run mypy && uv run pytest
```

Los tests levantan PostgreSQL con Testcontainers, así que necesitan Docker. Para usar una base
propia, vacía y solo para tests: `TEST_DATABASE_URL=postgresql+asyncpg://... uv run pytest`.

La app se compila y se prueba en la CI de GitHub Actions, que publica el APK en cada versión
nueva.

## Más

- [`docs/roadmap.md`](docs/roadmap.md): lo que sigue.
- [`docs/decisions.md`](docs/decisions.md): decisiones de diseño.
- [`docs/open-questions.md`](docs/open-questions.md): preguntas abiertas.
