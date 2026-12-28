# Roadmap

| # | Fase | Estado |
|---|---|---|
| 1 | Servidor: negocios, recursos, horarios, servicios, disponibilidad, reservas, seña simulada | Hecho |
| 2 | App Android: reserva del cliente y panel del negocio | Hecho (v0.113.0) |
| 2b | Web de reserva para quien no tiene la app, y panel web | Hecho (desde v0.6.0) |
| 3 | Seña real con Mercado Pago (credenciales del negocio) | Sin empezar |
| 4 | Avisos y recordatorios reales (email, WhatsApp) | Simulados |

## 1. Servidor

- [x] Alta de negocio con su dueño, login con cookie o Bearer, límite de intentos.
- [x] Recursos con horario semanal (varios tramos por día) y bloqueos.
- [x] Servicios con duración, precio y seña fija o porcentaje, y qué recursos los dan.
- [x] Disponibilidad por día, con anticipación mínima y días máximos.
- [x] Reserva pública: confirmada si no hay seña; pendiente con link de pago si hay.
- [x] Proveedor de pago simulado con su página de aprobar o rechazar.
- [x] Link privado del cliente: ver, cancelar, mover, reintentar el pago.
- [x] Agenda del panel: listar, reservar a mano, cambiar estado, mover.
- [x] Personal del negocio (invitar staff) con rol de dueño o equipo.
- [x] Límite de reservas por teléfono contra abuso (v0.27.0).
- [ ] Datos de demo.

## 3. Mercado Pago

- [ ] Checkout Pro con el access token del negocio, `external_reference` = referencia del pago.
- [ ] Webhook con verificación de firma, y consulta del pago a la API antes de aplicarlo.
- [ ] Vencimiento del link de pago igual al vencimiento de la reserva.

## Funciones de las apps de turnos (todo simulado)

Investigado el 2026-12-26 en Fresha, Booksy, AgendaPro y Easy!Appointments.

- [x] Tanda 1 (v0.2.0): perfil del negocio (descripción, dirección, teléfono, WhatsApp,
  Instagram), reglas de reserva desde la app, aceptar cada turno a mano, tiempo extra después de
  cada turno, feriados y cierres del negocio, bloqueos por recurso.
- [x] Tanda 2 (v0.3.0): ficha de clientes (historial, notas, etiquetas, bloqueados, de confianza sin seña)
  y preguntas propias por servicio.
- [x] Tanda 3 (v0.4.0): avisos simulados (confirmación, recordatorio, cambios), confirmación del cliente
  desde su link, lista de espera.
- [x] Tanda 4 (v0.5.0): reseñas, reportes, calendario para el teléfono (.ics) y cuentas del equipo.
- [ ] Después: clases grupales con cupo, paquetes y bonos, gift cards, varias sucursales.

## Segunda ronda (26/12, todo simulado)

Comparado con Fresha, Booksy y AgendaPro.

- [x] Tanda 5 (v0.7.0): web con agregar al calendario, mapa, afiche con QR, instalable y turnero
  para poner en otra web; turnos fijos semanales desde el panel.
- [x] Tanda 6 (v0.8.0): cupones de descuento, bonos de sesiones y gift cards, en la web, la app y el panel.
- [x] Tanda 7 (v0.9.0): clases grupales con cupo por horario y reservas para varias personas, en la web, la app y el panel.
- [x] Tanda 8 (v0.10.0): tarjeta de fidelidad, clientes inactivos, campañas simuladas solo a quien acepta promociones, exportar e importar CSV.

Tercera ronda:

- [x] Tanda 9 (v0.11.0): cada cuenta del equipo con su agenda y comisión por profesional en el reporte.
- [x] Tanda 10 (v0.12.0): extras por servicio (suman precio y tiempo) y precios por horario.
- [x] Tanda 11 (v0.13.0): comprobante del turno (web para imprimir o guardar en PDF, y para compartir desde la app) y pago total online simulado.
- [x] Tanda 12 (v0.14.0): web en español, inglés y portugués; tema claro u oscuro elegible en la web y la app; mejoras de accesibilidad (salto al contenido, foco visible, títulos para lectores de pantalla).

Cuarta ronda:

- [x] Tanda 13 (v0.15.0): cobro en el local con medio de pago y propina, y caja del día por medio y por profesional.
- [x] Tanda 14 (v0.16.0): pagar el resto online después de la seña (simulado), donde el negocio acepta pagos totales.
- [x] Tanda 15 (v0.17.0): la app en inglés y portugués, con selector de idioma en la pantalla de inicio.
- [x] Tanda 16 (v0.18.0): el negocio responde las reseñas y la respuesta se ve en su página, en la web y en la app.

## Quinta ronda

- [x] Tanda 17 (v0.19.0): faltas automáticas: después de las faltas que elija el negocio, el cliente paga seña (la del servicio o la mitad del precio) o no puede reservar online.
- [x] Tanda 18 (v0.20.0): invitación a volver: cada servicio elige cuántos días después del turno le llega un mensaje simulado a quien acepta promociones; se cancela si reserva antes.
- [x] Tanda 19 (v0.21.0): horarios especiales por fecha: un día puede tener su propio horario por recurso, que reemplaza al de la semana.
- [x] Tanda 20 (v0.22.0): productos para vender en el local, con stock opcional; las ventas entran en la caja del día por medio de pago.

## Sexta ronda

- [x] Tanda 21 (v0.23.0): gastos del negocio por categoría y resultado del día, de la semana y del mes (ingresos menos gastos; las propinas aparte).
- [x] Tanda 22 (v0.24.0): cumpleaños de clientes (sin el año), lista de la semana y saludo simulado a quien acepta promociones, con mensaje propio.
- [x] Tanda 23 (v0.25.0): notas internas en cada turno, que ve el equipo en la agenda y nunca el cliente.
- [x] Tanda 24 (v0.26.0): la caja de un día o un mes a CSV, con cobros, propinas, pagos online, ventas y gastos.

## Séptima ronda

- [x] Tanda 25 (v0.27.0): límite de turnos próximos por cliente online, contra abuso; el negocio siempre puede agregar más desde el panel.
- [x] Tanda 26 (v0.28.0): buscador de turnos por nombre, teléfono o email del cliente en la agenda, próximos primero y después los pasados.
- [x] Tanda 27 (v0.29.0): horarios más pedidos por día de la semana y hora en los reportes, sin contar cancelados ni vencidos.
- [x] Tanda 28 (v0.30.0): registro de actividad del equipo para el dueño: quién cargó, movió, cambió de estado o cobró cada turno, y quién editó notas.

## Octava ronda

- [x] Tanda 29 (v0.31.0): servicios solo para la primera visita; online los reserva quien no tiene un turno anterior que no se haya cancelado o vencido.
- [x] Tanda 30 (v0.32.0): aviso simulado al cliente 10 minutos antes de que venza la seña; se cancela si la paga, y no sale si la reserva dura menos de 20 minutos.
- [x] Tanda 31 (v0.33.0): repetir un turno desde el panel en 1 a 4 semanas, con el mismo servicio, profesional, cliente y hora.
- [x] Tanda 32 (v0.34.0): resumen del día arriba de la agenda: turnos, previsto a cobrar, confirmados, pendientes, atendidos y ausentes, según el profesional elegido.

## Novena ronda
- [x] Tanda 33 (v0.35.0): color por servicio, que se ve como una franja en cada turno de la agenda.
- [x] Tanda 34 (v0.36.0): alerta del cliente para el equipo (por ejemplo, una alergia), destacada en cada turno suyo; el cliente nunca la ve.
- [x] Tanda 35 (v0.37.0): escribirle al cliente por WhatsApp desde el turno, con un mensaje ya armado con el servicio, el día y la hora.
- [x] Tanda 36 (v0.38.0): política del negocio para reservar (cancelaciones, demoras), que el cliente acepta en la web y la app; el turno guarda cuándo la aceptó.
- [x] Tanda 37 (v0.39.0): duplicar un servicio con sus profesionales, preguntas y extras; la copia queda apagada hasta activarla.
- [x] Tanda 38 (v0.40.0): vista semanal de la agenda, de lunes a domingo, con los turnos de cada día; tocar un día abre ese día.
- [x] Tanda 39 (v0.41.0): copiar el horario de un profesional a otro desde el diálogo de horarios, antes de guardar.
- [x] Tanda 40 (v0.42.0): precio propio por profesional para cada servicio; se cobra cuando el cliente lo elige o cuando el turno se carga con él.
- [x] Tanda 41 (v0.43.0): arriba de la agenda, los turnos por revisar: esperan aprobación, tienen una seña para devolver o terminaron sin marcar asistencia.
- [x] Tanda 42 (v0.44.0): compartir la agenda del día como texto, con horario, servicio, cliente y profesional de cada turno.
- [x] Tanda 43 (v0.45.0): motivo de cancelación, del cliente en la web o la app y del negocio desde el panel; queda guardado en el turno.
- [x] Tanda 44 (v0.46.0): categorías de servicios; la web y la app agrupan los servicios por categoría.
- [x] Tanda 45 (v0.47.0): servicios solo desde el panel; no aparecen en la página de reservas y los carga el equipo.
- [x] Tanda 46 (v0.48.0): límite de turnos online por día para cada servicio; el panel puede cargar más.
- [x] Tanda 47 (v0.49.0): días de la semana en que cada servicio se reserva online; el panel lo carga cualquier día.
- [x] Tanda 48 (v0.50.0): aviso del negocio arriba de la página de reservas, en la web y la app.
- [x] Tanda 49 (v0.51.0): indicaciones para el cliente por servicio; se ven al reservar, en el turno y van en el recordatorio simulado.
- [x] Tanda 50 (v0.52.0): mejores clientes en los reportes, por lo que sumaron sus turnos atendidos en el período.
- [x] Tanda 51 (v0.53.0): anticipación mínima propia por servicio; vacía usa la del negocio.
- [x] Tanda 52 (v0.54.0): los reportes se comparan con el período anterior del mismo largo: ingresos y turnos, con su variación.
- [x] Tanda 53 (v0.55.0): días para reservar propios por servicio; vacío usa los del negocio.
- [x] Tanda 54 (v0.56.0): presentación de cada profesional, que se ve en la página de reservas al elegirlo.
- [x] Tanda 55 (v0.57.0): horario de atención en la página de reservas, armado con los horarios de quienes dan sus servicios.
- [x] Tanda 56 (v0.58.0): cómo llegar: el turno del cliente, en la web y la app, abre el mapa con la dirección del negocio; la app también lo ofrece en su página.
- [x] Tanda 57 (v0.59.0): precio desde: un servicio puede mostrar su precio como "desde" cuando el final depende del trabajo.
- [x] Tanda 58 (v0.60.0): cancelación propia por servicio: hasta cuántas horas antes el cliente cancela o cambia ese servicio; vacío usa lo del negocio.
- [x] Tanda 59 (v0.61.0): mensaje propio después del turno: el negocio escribe sus palabras en lugar del agradecimiento de siempre, antes del pedido de reseña (simulado).
- [x] Tanda 60 (v0.62.0): meta de ingresos del mes: el dueño la pone y los reportes muestran cuánto lleva el mes, con una barra.
- [x] Tanda 61 (v0.63.0): ingresos por categoría en los reportes, sumando los servicios de cada una.
- [x] Tanda 62 (v0.64.0): clientes que volvieron en los reportes: de los atendidos en el período, cuántos ya habían venido antes.
- [x] Tanda 63 (v0.65.0): nuevo diseño de la web: colores, tipografía, tarjetas e íconos; página del negocio con portada, acciones y horario abierto o cerrado; buscador y filtro por categoría; reserva por pasos con barra fija, días en fila y horarios por mañana, tarde y noche; primer horario libre; recordar mis datos; validación en el momento; mis turnos con próximos y pasados; capturas automáticas de la web en cada cambio.
- [x] Tanda 64 (v0.66.0): más velocidad: la web viaja comprimida, el navegador guarda el script y los estilos por versión, los datos del negocio y los horarios quedan a mano unos segundos, el día siguiente se trae antes y el primer horario libre lo busca el servidor de una vez.
- [x] Tanda 65 (v0.67.0): la web se instala como app en el teléfono y abre sin conexión, con los últimos turnos y negocios vistos; avisa cuando se corta y vuelve la conexión.
- [x] Tanda 66 (v0.68.0): nuevo diseño de la app: tema verde de la marca, formas redondeadas y títulos más marcados; página del negocio con portada, acciones, horario abierto o cerrado, buscador y filtro por categoría; reserva con días en fila, horarios por mañana, tarde y noche y barra fija abajo; turno como ticket con cuánto falta; mis turnos con próximos y pasados; panel con menú por grupos, agenda con estados de color; recordar los datos del cliente; capturas automáticas de las pantallas.
- [x] Tanda 67 (v0.69.0): días con lugar en el calendario de la web y la app: los completos se ven apagados, los casi llenos con un punto, y si hoy no hay lugar abre en el primer día que tiene; aviso cuando el teléfono está en otra zona horaria; reservar de nuevo un turno terminado; el link del negocio muestra su nombre y descripción al compartirlo.
- [x] Tanda 68 (v0.70.0): color de marca propio: el negocio elige su color y su página en la web y en la app lo usa en la portada, los botones y los días y horarios elegidos (en el tema claro, cuando el texto blanco se lee bien).
- [x] Tanda 69 (v0.71.0): protección contra reservas falsas: un campo escondido que solo llenan los robots, y un límite de reservas y anotaciones en la lista de espera por dirección cada 10 minutos (30 por defecto, configurable).
- [x] Tanda 70 (v0.72.0): cada servicio muestra su primer turno libre en la página del negocio, en la web y en la app; en la agenda de hoy del panel, el turno en curso dice Ahora y el siguiente dice Sigue.
- [x] Tanda 71 (v0.73.0): la web en computadora usa el ancho: servicios en dos columnas y, al reservar, el día y la hora al lado de los datos; en el panel de la app, marcar atendido, ausente o cancelar se puede deshacer por unos segundos y no se avisa al cliente si se deshace; al cambiar un turno desde la app, los días llenos se ven apagados.
- [x] Tanda 72 (v0.74.0): panel del negocio en la web (/panel: entrar, agenda del día con ahora, sigue, llegó y nuevo, y confirmar, atendido, no vino o cancelar); la página del negocio se entiende en Google (datos estructurados, robots.txt, sitemap, link canónico); el cliente avisa "Ya llegué" desde media hora antes; preguntas frecuentes del negocio en la web y la app; negocios recientes en el inicio de la web; el próximo turno en el inicio de la app; la agenda de la app se actualiza sola y con deslizar hacia abajo; clientes, servicios y profesionales rediseñados en la app; los turnos se ven en el horario del negocio; ningún negocio puede tomar una dirección que usa la web.
- [x] Tanda 73 (v0.75.0): el panel web suma la semana con cuántos turnos tiene cada día, buscar turnos por cliente, imprimir el día, cargar un turno por teléfono con los horarios libres a mano, cambiar la hora de un turno y escribirle al cliente por WhatsApp; atender a alguien que llegó sin turno (web y app); una página que explica Turnos a los negocios (/negocios); la página del negocio avisa cuándo va a estar cerrado.
- [x] Tanda 74 (v0.76.0): el teléfono le recuerda al cliente su turno 2 horas antes, con una notificación que abre el turno (sin servidor ni mensajes pagos); el panel web suma Clientes (buscar, etiquetas, historial, llamar y WhatsApp) y Reportes del mes para el dueño (ingresos, atendidos, faltas, ocupación, clientes nuevos, meta, servicios y mejores clientes).
- [x] Tanda 75 (v0.77.0): ronda 12 de diez. Panel web: detalles del turno y nota interna, editar notas, alerta, etiquetas y seña de un cliente, aviso, preguntas frecuentes, días cerrados y precio y estado de cada servicio desde la computadora, atajos de teclado, bajar los turnos del mes en CSV y aviso cuando un cliente llega (también en la app). App: accesos directos desde el ícono a la agenda y a Mis turnos. Web: si el profesional elegido no tiene lugar, ofrece los horarios de los demás, y el cliente comparte día y lugar de su turno.
- [x] Tanda 76 (v0.78.0): ronda 13 de diez. Pausar las reservas online por un tiempo (la página lo avisa y ofrece WhatsApp o llamar; el negocio sigue cargando turnos), desde la web y con un toque en la app. Panel web: caja del día con medios de pago, profesionales y cobros, gastos del día, lista de espera con aviso por WhatsApp, reseñas con respuesta y ocultar, horario semanal por profesional, días y horas libres, sumar profesionales con su presentación y los mensajes simulados. App: widget en la pantalla de inicio con los turnos de hoy y quién sigue.
- [x] Tanda 77 (v0.79.0): ronda 14 de diez. Pausar las reservas online hasta una fecha, y al día siguiente se abren solas (la página dice hasta cuándo, también en la app). Panel web: datos del negocio y color de la página, reglas para reservar (anticipación, días para adelante, cancelación, minutos de seña, recordatorio, límite por persona, aprobación), productos con precio y stock, vender productos desde la caja, cupones, gift cards para compartir, campañas simuladas con a cuántos llegan, horarios especiales por fecha y la actividad del equipo para el dueño.
- [x] Tanda 78 (v0.80.0): ronda 15 de diez, en el panel web. Servicios: página propia para crear y editar servicios completos (duración, pausa después, precio, seña, categoría, color, cupo, quién lo da, indicaciones, online), preguntas al reservar, extras y duplicar o apagar. Promos: bonos de sesiones y precios por horario. Clientes: cumpleaños de los próximos 30 días con saludo por WhatsApp, los que no vienen hace más de 60 días con invitación a volver, importar desde un CSV y bajar todos en CSV.
- [x] Tanda 79 (v0.81.0): ronda 16 de diez. Nota del día para el equipo (web y app, con marca en la semana), aviso a todos los clientes del día como una demora (web y app, simulado), cancelar todo un día avisando y cerrándolo, link de cada profesional con su página y la reserva con él elegido, bloquear un rato desde la agenda, agenda en columnas por profesional, turnos online nuevos desde la última visita, pedir confirmación por WhatsApp a los de mañana y compartir los horarios libres del día con el link para reservar.
- [x] Tanda 80 (v0.82.0): ronda 17 de diez. Arqueo de caja al cerrar el día (web y app), respuestas rápidas para WhatsApp con nombre, día y hora (web y app), pasar los turnos del día de un profesional a otro, clientes repetidos para juntar, de dónde vienen los turnos en reportes (web y app), vista del mes en la agenda y lista de precios para compartir o imprimir.
- [x] Tanda 81 (v0.83.0): features 1 a 10 de 100. Primera vez y número de visita en cada turno (web y app), cumpleaños del cliente en el turno, filtro de la agenda por estado, turnos por día de la semana, ticket promedio (web y app), anticipación de las reservas online (web y app), motivos de cancelación (web y app), productos vendidos y gastos por categoría en reportes.
- [x] Tanda 82 (v0.84.0): features 11 a 20 de 100. El año mes a mes en reportes, aviso de stock bajo con nivel propio por producto y en la agenda, página de cada cliente con su historial, frenar un mensaje programado, sitio web, Facebook y TikTok en la página, medios de pago aceptados, saldo de gift card para el cliente, bonos por vencer con aviso por WhatsApp, ordenar clientes y renombrar o quitar etiquetas.
- [x] Tanda 83 (v0.85.0): features 21 a 30 de 100. Gastos fijos que se copian al mes siguiente, orden de los servicios, El más pedido y Nuevo en la página (web y app), compartir un servicio, lo que suele pedir cada cliente y cada cuánto viene, bajar el resumen del mes y la lista de clientes en CSV, y Solo mis turnos para quien tiene agenda propia.
- [x] Tanda 84 (v0.86.0): features 31 a 40 de 100. Cambiar la contraseña, ver dónde está abierta la cuenta y cerrar las otras sesiones, marcar atendidos de una vez los turnos que ya pasaron (web y app), color por profesional en la agenda, bajar todos los datos del negocio en JSON, filtrar reseñas por estrellas o sin respuesta, estrellas por profesional en reportes, actividad en CSV y una página con todas las reseñas.
- [x] Tanda 85 (v0.87.0): features 41 a 50 de 100. Subir o bajar todos los precios por porcentaje con redondeo, precio anterior tachado como oferta (web y app), segundo recordatorio, texto propio en el recordatorio, texto propio al confirmar, política de privacidad con su página, cortar los turnos del mismo día a una hora, límite de turnos online por profesional y clientes nuevos en el año.
- [x] Tanda 86 (v0.88.0): features 51 a 60 de 100. Servicios por videollamada con su link (web y app), a domicilio con la dirección del cliente (web y app), solo para clientes que ya vinieron, límite de cambios de horario por turno, pedir email obligatorio (web y app), preguntar el cumpleaños al reservar, preguntar cómo nos conocieron con su reporte, CUIT en el comprobante, foto de portada y texto propio al cancelar.
- [x] Tanda 87 (v0.89.0): features 61 a 70 de 100. Aviso de llegada en una tablet en la puerta, frases para la nota interna, lista de lo que falta cobrar, cancelados a último momento y los que más faltaron en reportes, aprobación por servicio (web y app), seña solo la primera vez (web y app), plazo para devolver la seña, texto de bienvenida para clientes nuevos y reservar de nuevo desde el turno.
- [x] Tanda 88 (v0.90.0): features 71 a 80 de 100. Para quién es el turno (web y app), nota obligatoria y con texto propio por servicio (web y app), un turno por día por cliente, cliente frecuente en la agenda, cupones una vez por cliente o solo para la primera visita, cobrar desde la agenda web con lo que falta pagar, propinas sugeridas, motivos de cancelación para elegir y horas reservadas por profesional en la agenda.
- [x] Tanda 89 (v0.91.0): features 81 a 90 de 100. Turnos por semana por cliente en cada servicio, tope de turnos online por día para todo el negocio, pedir la reseña unas horas después, presupuesto de gastos del mes en reportes, clientes como contactos del teléfono, el cliente cambia su nota, aviso de que llega tarde, pantalla de sala, reseñas sin responder en la pestaña y reseñas en CSV. La app muestra los avisos nuevos del servidor.
- [x] Tanda 90 (v0.92.0): features 91 a 100 de 100. Página privada con código para reservar (web y app), obra social o prepaga al reservar (web y app), origen del link (?origen=) en agenda y reportes, servicios con fechas de temporada, profesionales solo desde el panel, foto del profesional, aviso de vacaciones del profesional, clientes que no quieren mensajes, historial de mensajes del cliente y mensaje en la gift card.
- [x] Tanda 91 (v0.93.0): features 1 a 10 de los segundos 100. Descuento de último momento para turnos online cercanos (web y app), DNI obligatorio al reservar (web y app), tope de turnos online por persona en el mes, código corto de cada turno (página, comprobante y buscador del panel, también en la app), reenviar la confirmación desde el panel, otros turnos del cliente en su página, dejar de recibir mensajes desde el turno, foto del servicio, personas por reserva en clases (web y app) y cobros por medio de pago en reportes. Arreglo: el botón Reservar de nuevo salía dos veces.
- [x] Tanda 92 (v0.94.0): features 11 a 20 de los segundos 100. Reseña destacada que sale primera, fotos del lugar en la página, sección Nuestro equipo, cupón que llega en el link (?cupon=), texto propio cuando no hay horarios, cupones con monto mínimo y con días de la semana (web y app), link para dejar la reseña también en Google (web y app), calendario en el teléfono para todo el equipo o cada profesional y la página recuerda el profesional elegido.
- [x] Tanda 93 (v0.95.0): features 21 a 30 de los segundos 100. Días mínimos entre turnos del mismo servicio por cliente (web y app), mensaje de seguimiento unos días después del turno (simulado), franja de inicio por servicio (web y app), costo de productos con ganancia por unidad y en reportes, clientes por obra social en reportes, cancelados por servicio, QR del turno para la puerta, aviso de llegada con el código del turno, buscar clientes por DNI y DNI y obra social en el CSV de clientes.
- [x] Tanda 94 (v0.96.0): features 31 a 40 de los segundos 100. Etiquetas en cada turno con filtro en la agenda, día por día en reportes, no ofrecer elegir profesional (web y app), llegar unos minutos antes (web, app y mensaje), motivo obligatorio al cancelar (web y app), ausentes por profesional y estrellas por servicio en reportes, cliente desde, cancelaciones tardías como faltas con la regla de faltas desde la web, y el CSV del reporte con medios de pago, obra social y días.
- [x] Tanda 95 (v0.97.0): features 41 a 50 de los segundos 100. Pendientes del equipo en la agenda (con quién y para cuándo), descuento por pagar el total online (web y app), tolerancia de llegada en la página (web y app), pedir factura con CUIT al reservar (web y app), reservar el mismo día de la semana desde un turno pasado, buscar turnos por etiqueta, historial del cliente con notas internas y etiquetas, y en reportes las gift cards vendidas y usadas, los bonos vendidos y los cupones usados.
- [x] Tanda 96 (v0.98.0): features 51 a 60 de los segundos 100. Contacto de emergencia al reservar (web y app), cupones a la vista como promo en la página (web y app), servicios recomendados primero (web y app), lugares online en clases grupales, cambiar el precio de un turno con motivo, descuentos dados en reportes, firma en los mensajes, horas sin mensajes que no pasan del turno, escribirle al negocio por WhatsApp con el código del turno y cancelar todos los próximos turnos de un cliente.
- [x] Tanda 97 (v0.99.0): features 61 a 70 de los segundos 100. Invitar amigos con un código y descuento en su primer turno (web y app), invitados en reportes y en la ficha del cliente, marcar atendidos los turnos que ya terminaron (a mano o solos), mínimo de personas para dictar una clase (web y app), IVA incluido en el comprobante, cambiar la duración de un turno, profesional de siempre por cliente, servicios solo para clientes con una etiqueta como socios (web y app), ingresos de primeras visitas y de clientes que vuelven, y copiar los datos del turno.
- [x] Tanda 98 (v0.100.0): features 71 a 80 de los segundos 100. El negocio propone otro horario y el cliente lo acepta o no desde su turno (web y app), saldo a favor del cliente que paga la seña online y vuelve si se cancela (web y app), datos para transferir en el turno (web y app), servicios que piden haber hecho otro antes (web y app), comisión propia por servicio, aclaración del precio como por sesión (web y app), clientes de confianza sin esperar aprobación, horas atendiendo por profesional en reportes, y bajar en CSV los clientes de una etiqueta.
- [x] Tanda 99 (v0.101.0): features 81 a 90 de los segundos 100. Descuento de cumpleaños en el primer turno del mes (web y app), mensaje del negocio apenas se reserva, mostrar u ocultar las reseñas en la página, especialidades de cada profesional (web y app), pedidos sin aprobar que se vencen a las horas que elija el negocio, motivo del bloqueo de un cliente, por dónde prefiere que lo contacten, próximo turno de cada cliente, cancelaciones por cliente y por negocio en reportes, y el CSV del reporte con descuentos, invitados, primeras visitas y cancelaciones.
- [x] Tanda 100 (v0.102.0): features 91 a 100 de los segundos 100. Muchos códigos de un solo uso a la vez con su CSV, etiquetar de una vez a los clientes de una lista, filtro de clientes con turno próximo, faltas por servicio en reportes y en el CSV, ofrecer otro servicio después de reservar (web y app), mostrar u ocultar el equipo en la página, cómo le gusta que lo llamen a cada cliente, e imprimir la ficha del cliente.
- [x] Cierre de los segundos 100 (v0.103.0): al revisar, el reporte del año (tanda 100) ya existía y marcar atendidos por día también (tanda 97 sumó todos los días y el modo automático). Para completar los 100 nuevos: los mensajes saludan al cliente como le gusta que lo llamen, y se bajan en CSV los códigos de un uso que nadie usó.
- [x] Tanda 101 (v0.104.0): features 1 a 10 de los terceros 100. Etiqueta propia por servicio en la página (web y app), recordatorio con horas propias por servicio, notas rápidas para el turno, marcar turnos y filtrar los marcados en la agenda, cupones solo para clientes con una etiqueta (web y app), clientes que ya vinieron sin esperar aprobación, mapa en el recordatorio, y por profesional el ticket promedio y los clientes atendidos.
- [x] Tanda 102 (v0.105.0): features 11 a 20 de los terceros 100. Servicios de una sola vez por cliente (web y app), servicios sin mostrar cuánto duran (web y app), límite de turnos próximos por servicio, cantidad de turnos atendidos en la página, aviso de IVA incluido en la página, clientes por más faltas, buscar clientes por sus notas, buscar turnos por sus notas, clientes con saldo a favor, y filtrar la agenda por servicio.
- [x] Tanda 103 (v0.106.0): features 21 a 30 de los terceros 100. Cupones que empiezan a valer en una fecha (web y app), la fecha en las promos de la página, dirección del cliente que se guarda de los turnos a domicilio, clientes sin email, clientes que cumplen este mes, límite de turnos por semana por profesional, clientes por más cancelaciones, buscar turnos por documento, ticket promedio por servicio, y el aviso de cupón que todavía no vale en la app.
- [x] Tanda 104 (v0.107.0): features 31 a 40 de los terceros 100. Cada cuánto empieza cada servicio, filtros rápidos de la agenda por cobrar, sin confirmar asistencia y primera vez, cancelados por profesional en los reportes, código de producto, buscador de productos, bonos de sesiones en la página (web y app), y en la lista de espera si el cliente prefiere mañana o tarde.
- [x] Tanda 105 (v0.108.0): features 41 a 50 de los terceros 100. Video por servicio (web y app), servicios solo con link (web y app), link de cada servicio desde el panel, teléfono de cada profesional para pasarle el turno por WhatsApp, empresa del cliente, empresa y dirección en el CSV de clientes, el servicio que más usa cada cliente, cuánto gasta en promedio, la semana por día y hora en los reportes, y reseñas con comentario. También el panel busca servicios cuando hay muchos.
- [x] Tanda 106 (v0.109.0): features 51 a 60 de los terceros 100. Tope de descuento en cupones de porcentaje, descuento de bienvenida para clientes nuevos (web y app), seña que no se devuelve por servicio (web y app), qué incluye cada servicio (web y app), fechas en que cada profesional toma turnos, categorías de productos con la caja agrupada, productos por categoría y clientes por etiqueta en los reportes, etiquetas en uso como sugerencias al editar un cliente, y la lista de espera que solo avisa a quien prefiere esa parte del día.
- [x] Tanda 107 (v0.110.0): features 61 a 70 de los terceros 100. Máximo de turnos a la vez en todo el negocio, meta del mes por profesional, ingresos por hora de cada profesional, clientes que vinieron más de una vez, hace cuántos días vino cada cliente, palabras ocultas para encontrar un servicio (web y app), clientes archivados, reseñas ordenadas y filtradas por estrellas en la página, estrellas de cada profesional en la página, y el filtro de la agenda por reservados online.
- [x] Tanda 108 (v0.111.0): features 71 a 80 de los terceros 100. Gift cards solo para algunos servicios (web y app), dirección oculta en la página que le llega a quien reserva, el código del turno y hasta cuándo se puede cancelar en el recordatorio, cumpleaños en la agenda, ingresos por día de la semana, clientes nuevos por servicio, cargar ventas por código de producto, clientes ordenados por próximo cumpleaños, y consultar por WhatsApp desde un servicio.
- [x] Tanda 109 (v0.112.0): features 81 a 90 de los terceros 100. Límite de turnos online por persona en la semana (web y app), etiqueta automática después de cierta cantidad de visitas, nota para el cliente en todos sus turnos (web y app), cupones con usos por cliente, quién cargó cada turno, el filtro de la agenda por los cargados por mí, los mismos días del año anterior en los reportes, ingresos de turnos online y del panel, clientes nuevos por profesional, y el filtro de clientes con alerta.
- [x] Tanda 110 (v0.113.0): features 91 a 100 de los terceros 100. Instagram de cada profesional (web y app), filtro del equipo por especialidad en la página, proveedor de cada producto, quién atendió al cliente la última vez, cuándo le toca volver según el servicio, filtros de la agenda con nota y con seña paga, propinas por profesional, porcentaje de faltas por profesional, y los días entre visitas en promedio.
- [x] Ronda 49 (v0.114.0): modo simple con switch en la app y el panel web, formularios cortos con Más opciones, servicios de ejemplo por rubro, horarios comunes, guía para empezar, servicio y profesional elegidos solos y clientes conocidos al cargar un turno.
- [x] Ronda 50 (v0.115.0): reserva más rápida en la web y la app: datos opcionales plegados, resumen del turno con hora de fin, email mal escrito corregido, aviso de turno el mismo día, otra fecha más allá de los 30 días, ir a tus datos al elegir horario, otros profesionales con lugar en la app, agregar al calendario del teléfono y minutos que quedan para pagar la seña.
- [x] Ronda 51 (v0.116.0): reserva: filtro de mañana, tarde o noche, horarios que empiezan pronto, pedido de apellido, reservar otro turno, lo último reservado en la página del negocio, aviso antes de salir, profesional recordado y compartir el servicio en la app, aviso sin conexión y flechas del teclado en la web.
- [x] Ronda 52 (v0.117.0): reserva: lo antes posible, hasta cuándo se cancela y lo que queda en el local en el resumen, cambiar de servicio sin volver, para otra persona, avisar por WhatsApp y copiar el código; en la app además pasos arriba, días con pocos lugares y reservar de nuevo.
- [x] Ronda 53 (v0.118.0): 100 funciones nuevas en una sola versión, después de investigar Cal.com, Acuity, SimplyBook, Booksy, AgendaPro, Playtomic, Easy!Appointments, WellnessLiving y foros de dueños de negocios: horarios, página del negocio, reserva, el turno del cliente, panel, equipo, reportes, datos y, en la app, negocios guardados, acceso directo, explorar, fila, widget del próximo turno y recordatorio a elección.
- [x] Ronda 54 (v0.119.0): otros 100 funciones nuevos en una sola versión, después de investigar Fresha, Vagaro, Meevo, Mindbody, GlossGenius, Calendly, Square Appointments, LibreBooking y guías de fila para barberías: fila sin turno con prioridad y número, membresías, cargos por cancelar tarde y no venir, insumos y stock, pago por hora y alquiler de sillón, reportes nuevos, links de un solo uso y lo nuevo de la reserva y de la app. Todo simulado.
- [x] Ronda 55 (v0.120.0): la app al nivel de la web: todo lo que estaba solo en el panel web (membresías, cargos, insumos, links de un uso, presupuestos, fichaje, tareas, reportes, fila, clientes en lote, días enteros, precios, equipo, promociones, cuenta y 95 ajustes del negocio) y lo que faltaba de la reserva (gift cards, bonos, clases, lugares liberados, opiniones, llegada, códigos y avisos). Todo simulado.
- [x] Ronda 56 (v0.121.0): tanda de 100 tras investigar Mangomint, Boulevard, Jane, Noona, Zenoti, SavvyCal, Zoho Bookings, Rallly, Squire, Bookeo y Reservio: precio y duración propios por cliente, encuestas de horario, stock con motivos, pedidos a proveedores y CSV, reglas contra faltas y clientes nuevos, turnos en lápiz y sobreturnos, recuperar un cancelado, reportes nuevos, familia, niveles plata y oro, NPS, membresía compartida, segmentos, campañas programadas y plantillas, cupón para que vuelvan, links de cobro, devolución parcial, checklist del local, historial del turno, menciones, presupuesto de gastos y búsqueda en todo. Todo simulado.
- [x] Ronda 57 (v0.122.0): tras investigar Zenoti, MyTime, Appointedd, Square y Capterra: puntos por visita, por reservar online, por cumpleaños y por traer amigos, canje por saldo y vencimiento; premio a quien trae un amigo; sedes con dirección por profesional; página Mi cuenta para clientes con código; claves de API de solo lectura, webhooks simulados y código para poner las reservas en tu web; preguntas de sí o no, opciones y número, con ayuda y solo para nuevos; reportes de puntos, de quién trae amigos, de respuestas y por sede. Tres errores arreglados. Todo simulado.
- [x] Ronda 58 (v0.123.0): tras investigar Timely, OnceHub y Capterra: automatizaciones (cuando reservan, vienen, vienen por primera vez, faltan o cancelan, un mensaje, una etiqueta o puntos, con horas de espera y plantillas) y fichas de consulta que se mandan con la reserva, se completan desde un link, se piden una vez o cada tantos días y quedan en la ficha del cliente. Todo simulado.
- [x] Ronda 59 (v0.124.0): guía para elegir servicio en la página (hasta 5 preguntas que filtran los servicios), fotos de antes y después que sube el equipo y el cliente ve en su turno, y aviso de zona horaria cuando el visitante está en otra. Las pruebas web esperan más en máquinas lentas. Todo simulado.
- [x] Ronda 60 (v0.125.0): armar combos de servicios (suma minutos y precios con descuento, con quien hace todos) y aumentos de precio programados para un día, en la web y la app. Arreglos: el redondeo de "Subir o bajar precios" de la app mandaba un valor que el servidor rechazaba, y una ficha apagada se seguía pidiendo en el turno. Todo simulado.
- [x] Ronda 61 (v0.126.0): Mi cuenta deja elegir cómo prefiere el cliente que lo contacten (y se arregló que guardaba un valor distinto al del resto del sistema), y la app comparte la lista de precios como mensaje. Revisión: todas las direcciones del servidor que usa la app existen. Todo simulado.
- [x] Ronda 62 (v0.127.0): mensajes claros para todos los errores del servidor: 62 se mostraban como "Algo salió mal" en la web y 121 en la app (ahora en español, inglés y portugués), con una prueba que avisa si aparece un error nuevo sin mensaje.
- [x] Ronda 63 (v0.128.0): demora del día: el equipo marca desde la agenda o la app que va atrasado, los clientes de hoy la ven en su turno, en la página del negocio y en la pantalla de sala, y se puede avisar a los que faltan (simulado). Se borra sola a la medianoche.
- [x] Ronda 64 (v0.129.0): feriados trasladables de Argentina con la fecha que da la Ley 27.399 (para confirmar), feriados de Argentina también en la app, y una espera del e2e web más tolerante con la CI lenta.
- [x] Ronda 65 (v0.130.0): la demora del día también aparece en la página del negocio dentro de la app.
- [x] Ronda 66 (v0.131.0): en la agenda de hoy de la app, un chip muestra la demora que ven los clientes y con un toque se cambia.
- [x] Ronda 67 (v0.132.0): la demora del día también aparece en el kiosco del mostrador y en la página de la fila.
- [x] Ronda 68 (v0.133.0): al elegir con quién reservar, cada profesional muestra sus estrellas (con 3 reseñas visibles o más), en la web y en la app; el e2e web espera más a una página que todavía no dibujó nada.
- [x] Ronda 69 (v0.134.0): en la lista de espera de la app, un botón para escribirle por WhatsApp a cada cliente que espera, con un mensaje armado.
- [x] Ronda 70 (v0.135.0): rediseño. Paleta nueva violeta índigo con degradé en web y app (claro y oscuro), ícono nuevo, títulos más grandes, más aire y tarjetas que flotan. Agenda con los turnos primero y las herramientas del día plegadas; página del negocio más calma (contacto de a 4 con "Más", clases de la semana compactas, menos etiquetas); modo simple sin opciones avanzadas. Arreglos: un "false" suelto en la agenda web y la tarjeta "Lo último que reservaste" con el texto pegado.
- [x] Ronda 71 (v0.136.0): diseño según investigación (Material 3, Nielsen Norman Group, Refactoring UI, Carbon, Cal.com, Booksy, Fresha y guías de modo oscuro). Un solo color de acento sin el rosa y con el degradé solo en el botón principal; servicios como lista con la fila entera tocable y duración, seña y primer horario en una línea; la regla de cancelación junto a los servicios; al reservar, un resumen del servicio arriba y cambiar o compartir en "Más opciones"; estados con color, símbolo y palabra (cancelado en gris); modo oscuro con gris azulado y acento más suave. En la app, los servicios antes que los extras y solo el primer horario dice cuánto falta.
- [x] Ronda 72 (v0.137.0): aspecto profesional tras comparar en el navegador con Fresha, Cal.com y Booksy. Tipografía Inter incluida, fondo gris con tarjetas blancas de línea fina y sin sombra, botón principal negro (blanco en oscuro) y violeta solo para lo elegido, sin degradés ni emojis. Página del negocio como ficha (contacto en botones redondos, dirección en recuadro, horario en dos líneas, barra fija abajo con "Reservar" en el celular), servicios en tarjetas con botón "Reservar", días con el número grande. App con los mismos colores y botones de contacto.
- Ronda 73 (v0.138.0): la reserva en pantallas separadas, en la web y en la app: servicio, profesional (cuando hay para elegir), día y hora, y confirmar, con barra fija abajo, Continuar y Atrás.
