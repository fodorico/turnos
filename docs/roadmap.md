# Roadmap

| # | Fase | Estado |
|---|---|---|
| 1 | Servidor: negocios, recursos, horarios, servicios, disponibilidad, reservas, seña simulada | En curso |
| 2 | App Android: reserva del cliente y panel del negocio | En curso (v0.1.0) |
| 2b | Web de reserva para quien no tiene la app | Sin empezar |
| 3 | Seña real con Mercado Pago (credenciales del negocio) | Sin empezar |
| 4 | Avisos y recordatorios (email, WhatsApp) | Sin empezar |

## 1. Servidor

- [x] Alta de negocio con su dueño, login con cookie o Bearer, límite de intentos.
- [x] Recursos con horario semanal (varios tramos por día) y bloqueos.
- [x] Servicios con duración, precio y seña fija o porcentaje, y qué recursos los dan.
- [x] Disponibilidad por día, con anticipación mínima y días máximos.
- [x] Reserva pública: confirmada si no hay seña; pendiente con link de pago si hay.
- [x] Proveedor de pago simulado con su página de aprobar o rechazar.
- [x] Link privado del cliente: ver, cancelar, mover, reintentar el pago.
- [x] Agenda del panel: listar, reservar a mano, cambiar estado, mover.
- [ ] Personal del negocio (invitar staff) y permisos por rol.
- [ ] Límite de reservas por IP o teléfono contra abuso.
- [ ] Datos de demo.

## 3. Mercado Pago

- [ ] Checkout Pro con el access token del negocio, `external_reference` = referencia del pago.
- [ ] Webhook con verificación de firma, y consulta del pago a la API antes de aplicarlo.
- [ ] Vencimiento del link de pago igual al vencimiento de la reserva.
