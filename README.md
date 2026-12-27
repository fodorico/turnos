# Turnos

Turnos y reservas con seña para cualquier rubro: consultorios, peluquerías, canchas, salas de
ensayo. Cada negocio tiene su página de reserva, su agenda y sus reglas, y cobra la seña con su
propia cuenta de Mercado Pago.

**App Android:** [todas las versiones](https://github.com/fodorico/turnos/releases). Sin servidor
abre una peluquería de demo en el teléfono, con las mismas reglas que el servidor.

**Web de reservas:** el mismo servidor la sirve, así los clientes reservan desde el navegador sin
la app. `http://localhost:8000/{slug}` es la página del negocio; los links que reciben los clientes
(`/turno/…`, `/pagar/…`) abren ahí. Es HTML y JavaScript sin dependencias, en `backend/app/web/`.

## Qué hace (servidor)

- **Negocios:** cualquiera abre su negocio gratis y queda como dueño. Cada uno ve solo lo suyo y
  tiene su página pública `/{slug}`.
- **Recursos:** lo que ocupa un turno, con el nombre que use el rubro (profesional, cancha,
  sala). Cada uno tiene su horario semanal, con varios tramos por día, y bloqueos (feriados,
  vacaciones).
- **Servicios:** duración, precio y seña (ninguna, monto fijo o porcentaje), y qué recursos los
  dan.
- **Reserva del cliente:** elige servicio, día y horario libre, deja nombre y teléfono. Sin seña
  queda confirmada; con seña guarda el horario 30 minutos (configurable) mientras paga, y si no
  paga se libera. Recibe un link privado para ver, cancelar o mover su turno hasta el límite que
  ponga el negocio (24 horas antes por defecto).
- **Seña:** la paga en el checkout del proveedor y el proveedor avisa a la API. Por ahora el
  proveedor es simulado; Mercado Pago viene después, con las credenciales de cada negocio.
- **Clases grupales:** un servicio con cupo (por ejemplo yoga para 12) deja que varias personas
  reserven el mismo horario hasta llenarlo, y una reserva puede ser para varias personas. El
  precio y la seña fija son por persona, y cada horario muestra los lugares libres.
- **Profesionales:** cada cuenta del equipo puede tener su agenda (su recurso), y el reporte
  muestra lo que ganó cada profesional y su comisión.
- **Extras y precios por horario:** cada servicio puede tener extras que suman precio y
  tiempo (por ejemplo, un lavado), y el negocio puede cobrar un porcentaje menos o más según el
  día y la hora. Cada horario libre muestra su precio.
- **Comprobante y pago total:** cada turno tiene su comprobante con el detalle del precio, lo
  pagado online y lo que falta pagar en el local. Si el negocio lo permite, el cliente puede
  pagar el turno completo online en vez de la seña (simulado, como la seña).
- **Idiomas y accesibilidad:** la web de reservas está en español, inglés y portugués (toma el
  idioma del navegador y se cambia arriba), tiene tema claro u oscuro, y se puede usar con
  teclado y lector de pantalla. La app también permite elegir el tema.
- **Colores por servicio:** cada servicio con su color en la agenda.
- **Alertas de cliente:** una nota destacada en cada turno del cliente, como una alergia.
- **WhatsApp desde el turno:** abre el chat del cliente con el mensaje armado.
- **Política para reservar:** el cliente la acepta antes de reservar online.
- **Duplicar servicios:** copia con extras y preguntas, apagada hasta activarla.
- **Vista semanal:** la agenda de lunes a domingo, y un toque abre el día.
- **Copiar horarios:** el horario de un profesional se copia a otro con un toque.
- **Precio por profesional:** cada profesional puede cobrar su propio precio por un servicio.
- **Por revisar:** arriba de la agenda, lo que espera aprobación, una devolución o marcar asistencia.
- **Compartir el día:** la agenda del día como texto para mandarle al equipo.
- **Motivo de cancelación:** quien cancela puede decir por qué, y queda en el turno.
- **Categorías de servicios:** la página de reservas agrupa los servicios, por ejemplo Cortes y Color.
- **Servicios solo desde el panel:** no aparecen en la página de reservas; los carga el equipo.
- **Límite por día:** cada servicio puede tomar un máximo de turnos online por día.
- **Días por servicio:** cada servicio puede reservarse online solo algunos días de la semana.
- **Aviso del negocio:** un mensaje arriba de la página de reservas, como vacaciones o una dirección nueva.
- **Indicaciones por servicio:** lo que el cliente tiene que saber antes de venir, al reservar y en el recordatorio.
- **Mejores clientes:** los reportes muestran quiénes más vinieron y gastaron en el período.
- **Anticipación por servicio:** un servicio puede pedir reservarse con más tiempo que el resto.
- **Comparar con antes:** los reportes muestran el período anterior y cuánto cambiaron ingresos y turnos.
- **Días por servicio para reservar:** cada servicio puede tener su propio máximo de días hacia adelante para reservar online; vacío usa el del negocio.
- **Presentación del profesional:** unas palabras sobre cada profesional, que el cliente ve en la web y la app al elegirlo.
- **Horario de atención:** la página de reservas, en la web y la app, muestra de lunes a domingo cuándo atiende el negocio, con los horarios de quienes dan sus servicios.
- **Cómo llegar:** el turno del cliente muestra la dirección y abre el mapa, en la web y la app; la página del negocio en la app también tiene el botón.
- **Precio desde:** un servicio puede mostrar su precio como "desde", en la web y la app, cuando el final depende del trabajo.
- **Cancelación por servicio:** cada servicio puede tener su propio límite de horas para que el cliente cancele o cambie; la página del servicio lo dice.
- **Mensaje después del turno:** el negocio puede escribir su propio mensaje para cuando el turno queda atendido, en lugar del agradecimiento de siempre; sigue el pedido de reseña, simulado.
- **Meta del mes:** el dueño pone cuánto quiere cobrar en el mes por turnos atendidos, y los reportes muestran cuánto lleva y qué porcentaje.
- **Reporte por categoría:** los reportes suman turnos e ingresos de los servicios de cada categoría.
- **Clientes que volvieron:** los reportes cuentan cuántos de los clientes atendidos en el período ya habían venido antes, con el porcentaje.
- **Nuevo diseño de la web:** portada del negocio, buscador de servicios, reserva por pasos con barra fija abajo, primer horario libre, horarios por parte del día, recordar mis datos y mis turnos con próximos y pasados.
- **Web más rápida:** compresión, caché por versión, horarios traídos de antemano y primer horario libre en una sola consulta.
- **Web instalable y sin conexión:** se instala como app y muestra los últimos turnos vistos aunque no haya señal.
- **Nuevo diseño de la app:** tema de la marca, portada del negocio, reserva con barra fija, ticket del turno, mis turnos por próximos y pasados, panel con menú por grupos y datos del cliente recordados.
- **Días con lugar:** el calendario marca los días completos y los casi llenos, y abre en el primer día con lugar; reservar de nuevo y vista previa del link al compartirlo.
- **Color de marca:** cada negocio elige su color y su página en la web y la app lo usa.
- **Contra robots:** campo trampa en la reserva web y límite de reservas por dirección cada 10 minutos.
- **Primer turno libre:** cada servicio lo muestra en su tarjeta, y la agenda marca el turno de ahora y el que sigue.
- **Deshacer:** atendido, ausente o cancelado se puede deshacer unos segundos en el panel.
- **Panel web:** el negocio maneja la agenda del día desde la computadora en /panel.
- **Página para negocios:** /negocios explica qué hace Turnos.
- **Recordatorio en el teléfono:** la app avisa 2 horas antes de cada turno guardado.
- **Más panel web:** notas, clientes, aviso, preguntas, cierres y precios se editan desde la computadora.
- **Pausar reservas online:** la página lo avisa y el negocio sigue cargando turnos.
- **Panel web completo:** caja, gastos, lista de espera, reseñas, equipo, horarios y mensajes.
- **Widget del día:** en la pantalla de inicio, cuántos turnos hay hoy y quién sigue.
- **Pausa con fecha:** las reservas online se abren solas al día siguiente.
- **Negocio, productos y promos en la web:** datos, reglas, productos, ventas, cupones, gift cards, campañas, horarios especiales y actividad.
- **Servicios en la web:** crear y editar servicios, preguntas, extras, bonos y precios por horario.
- **Clientes en la web:** cumpleaños, los que no vienen, importar y bajar en CSV.
- **Herramientas del día:** nota para el equipo, aviso a todos, bloquear un rato, cancelar el día y horarios libres para compartir.
- **Link de cada profesional:** su página muestra lo que da y la reserva arranca con él.
- **Arqueo de caja:** cuánto debería haber en efectivo y cuánto sobra o falta al contar.
- **Respuestas rápidas:** mensajes de WhatsApp listos en cada turno, con el nombre, el día y la hora.
- **Visitas en la agenda:** cada turno dice si es la primera vez del cliente o qué visita es.
- **Ficha del cliente:** cada cliente tiene su página con próximos turnos, historial y números.
- **Gastos fijos:** el alquiler y los gastos de todos los meses se copian solos al mes siguiente con un toque.
- **Mi cuenta:** cambiar la contraseña y cerrar la sesión en otros dispositivos.
- **Precios y oferta:** subir todos los precios de una por porcentaje y mostrar el precio anterior tachado.
- **Videollamada y a domicilio:** el link llega con la reserva; a domicilio pide la dirección y la agenda la muestra con el mapa.
- **Aviso en la puerta:** /{slug}/llegue en una tablet; el cliente escribe su teléfono y la agenda marca que llegó.
- **Cobrar desde la web:** la agenda muestra lo que falta pagar de cada turno y lo cobra con medio de pago y propina sugerida.
- **Pantalla de sala:** /panel/pantalla en una tele con los próximos turnos del día y solo el nombre de pila.
- **Página privada y obra social:** un código para reservar (se puede pasar en el link con ?codigo=) y la obra social del cliente al reservar.
- **Último momento y código del turno:** descuento para turnos online que empiezan pronto, DNI al reservar, tope mensual por persona y un código corto en cada turno para buscarlo en el panel.
- **Fotos, equipo y reseñas en Google:** la página muestra fotos del lugar y el equipo, destaca una reseña y ofrece dejarla en Google; cupones con mínimo, días y link propio.
- **Ritmo y seguimiento:** días mínimos entre turnos del mismo servicio, mensaje de seguimiento después del turno, franja de inicio por servicio y QR del turno para avisar que llegaste.
- **Etiquetas y reglas de faltas:** etiquetas propias en cada turno con filtro, día por día en reportes, motivo obligatorio al cancelar y cancelaciones tardías que cuentan como faltas.
- **Pendientes y factura:** lista de pendientes del equipo en la agenda, descuento por pagar todo online, tolerancia de llegada y pedido de factura con CUIT al reservar.
- **Promos y contacto de emergencia:** cupones a la vista en la página, servicios recomendados, contacto de emergencia, lugares online en clases grupales, cambiar el precio de un turno, firma y horas sin mensajes, WhatsApp con el código y cancelar los próximos turnos de un cliente (v0.98.0).
- **Invitar amigos y socios:** código para invitar con descuento, servicios solo para socios, mínimo para dictar una clase, profesional de siempre, IVA en el comprobante, cambiar la duración de un turno y marcar atendidos los que ya pasaron (v0.99.0).
- **Proponer horario y saldo a favor:** el negocio propone otro horario y el cliente responde, saldo a favor que paga la seña, datos para transferir, servicios que piden uno anterior, comisión por servicio, aclaración del precio y CSV por etiqueta (v0.100.0).
- **Cumpleaños y especialidades:** descuento de cumpleaños, mensaje después de reservar, reseñas visibles u ocultas, especialidades por profesional, pedidos que se vencen, motivo de bloqueo, contacto preferido y próximo turno del cliente (v0.101.0).
- **Códigos de un uso y servicio sugerido:** muchos códigos de un solo uso con su CSV, etiquetar una lista de clientes, clientes con turno próximo, faltas por servicio, ofrecer otro servicio después de reservar, ocultar el equipo, cómo le gusta que lo llamen e imprimir su ficha (v0.102.0).
- **Saludo con el nombre preferido:** los mensajes saludan como le gusta al cliente y se bajan los códigos de un uso sin usar (v0.103.0).
- **Marcar turnos y notas rápidas:** etiqueta propia por servicio, recordatorio por servicio, notas rápidas, turnos marcados con filtro, cupones por etiqueta, clientes que vuelven sin aprobación, mapa en el recordatorio y ticket por profesional (v0.104.0).
- **Una sola vez por cliente:** servicios de una vez, sin duración visible, límite por servicio, turnos atendidos e IVA en la página, clientes por faltas y con saldo, búsqueda por notas y agenda por servicio (v0.105.0).
- **Cupones con fecha de inicio:** cupones desde una fecha, dirección del cliente, clientes sin email o que cumplen este mes, límite semanal por profesional, orden por cancelaciones, búsqueda por documento y ticket por servicio (v0.106.0).
- **Filtros rápidos de la agenda:** paso propio por servicio, por cobrar, sin confirmar y primera vez, cancelados por profesional, código y buscador de productos, bonos en la página y mañana o tarde en la lista de espera (v0.107.0).
- **Video y servicios solo con link:** video por servicio, servicios que se reservan solo con su link, WhatsApp al profesional, empresa del cliente, servicio favorito y gasto promedio, la semana por día y hora y reseñas con comentario (v0.108.0).
- **Descuento de bienvenida y qué incluye:** tope en cupones, bienvenida para clientes nuevos, seña que no se devuelve, qué incluye cada servicio, fechas por profesional, categorías de productos, reportes por categoría y etiqueta, sugerencias de etiquetas y lista de espera por parte del día (v0.109.0).
- **Turnos a la vez y metas por profesional:** máximo de turnos a la vez, meta e ingresos por hora por profesional, clientes que repiten, hace cuántos días vino, palabras ocultas de búsqueda, clientes archivados, reseñas ordenadas y estrellas por profesional (v0.110.0).
- **Gift cards por servicio y dirección oculta:** gift cards para algunos servicios, dirección solo para quien reserva, código y plazo de cancelación en el recordatorio, cumpleaños en la agenda, ingresos por día, clientes nuevos por servicio, ventas por código, orden por cumpleaños y consulta por WhatsApp (v0.111.0).
- **Etiqueta automática y nota para el cliente:** límite semanal por persona, etiqueta automática por visitas, nota para el cliente, usos por cliente en cupones, quién cargó cada turno, comparación con el año anterior, ingresos online y del panel y clientes nuevos por profesional (v0.112.0).
- **Instagram del equipo y cuándo vuelve cada cliente:** Instagram por profesional, filtro por especialidad, proveedor de productos, último profesional y fecha de regreso del cliente, filtros con nota y seña paga, propinas y faltas por profesional y días entre visitas (v0.113.0).
- **Resumen del día:** arriba de la agenda, con lo previsto a cobrar.
- **Repetir un turno:** desde el turno, en 1 a 4 semanas a la misma hora.
- **Aviso de seña por vencer:** mensaje simulado al cliente antes de que se libere el horario.
- **Primera visita:** servicios que solo pueden reservar clientes nuevos.
- **Actividad del equipo:** el dueño ve quién cargó, movió, cobró o cambió cada turno.
- **Horarios más pedidos:** en los reportes, por día de la semana y hora.
- **Buscar turnos:** por nombre, teléfono o email del cliente, desde la agenda.
- **Límite por cliente:** cuántos turnos próximos puede reservar online cada persona.
- **Caja a CSV:** el día o el mes, con cobros, propinas, pagos online, ventas y gastos, para la planilla o el contador.
- **Notas internas:** cada turno puede tener una nota del equipo que el cliente nunca ve.
- **Cumpleaños:** el negocio anota el cumpleaños de cada cliente, ve los de la semana y puede
  mandar un saludo simulado a quien acepta promociones.
- **Gastos y resultados:** el negocio carga sus gastos por categoría y ve cuánto le queda en el
  día, la semana o el mes.
- **Productos en el local:** el negocio carga productos con stock opcional, los vende con su
  medio de pago y entran en la caja del día.
- **Horarios especiales:** un día puntual puede tener su propio horario, por ejemplo abrir un
  domingo o cerrar antes un viernes.
- **Invitación a volver:** cada servicio elige a los cuántos días se invita al cliente a
  reservar de nuevo (simulado, solo a quien acepta promociones).
- **Faltas automáticas:** después de las faltas que elija el negocio, el cliente paga seña para
  reservar online o directamente no puede reservar online.
- **Respuestas a reseñas:** el negocio contesta cada reseña y la respuesta se ve debajo, en su
  página web y en la app.
- **Tres idiomas en la app:** español, inglés y portugués. Sigue el idioma del teléfono o se
  elige en la pantalla de inicio.
- **Pagar el resto online:** si el negocio acepta pagos totales, después de la seña el cliente
  puede pagar lo que falta desde el link de su turno (simulado).
- **Cobro en el local y caja:** el equipo registra lo que se cobra en el local (efectivo,
  transferencia, tarjeta u otro, con propina), el comprobante lo descuenta, y la caja del día
  suma por medio de pago, por profesional y lo que entró online.
- **Fidelidad y campañas:** tarjeta de fidelidad (cada N visitas, un premio que el negocio
  entrega), lista de clientes que dejaron de venir, y campañas simuladas que solo llegan a quien
  marcó que acepta promociones. Clientes y turnos se exportan en CSV, y los clientes se importan
  desde un CSV (por ejemplo, de una planilla).
- **Ventas:** cupones de descuento (porcentaje o monto, con vencimiento y usos máximos), bonos
  de sesiones que el negocio vende y el cliente usa al reservar sin pagar seña, y gift cards con
  saldo que paga la seña. Si el turno se cancela o la seña vence, vuelven la sesión, el saldo y
  el uso del cupón.
- **Agenda:** el negocio ve sus turnos, reserva a mano (por teléfono o en el mostrador),
  confirma una seña que le llegó por transferencia, marca ausentes y atendidos, y ve qué señas
  tiene que devolver.
- Dos reservas activas nunca se pisan en un recurso, aunque dos clientes reserven a la vez: lo
  impide la base de datos.

## Stack

- Servidor (`backend/`): FastAPI + SQLAlchemy 2 (async) + PostgreSQL. La API documenta todo en
  `/docs` (OpenAPI).
- App (`android/`): Kotlin + Jetpack Compose, el mismo armado que Reparto. Una sola app para el
  cliente que reserva y el negocio que administra.

## Cómo correrlo

```bash
cp .env.example .env   # opcional
docker compose up --build   # web en http://localhost:8000, API en http://localhost:8000/docs
```

Para desarrollo:

```bash
docker compose up db
cd backend && uv sync && uv run alembic upgrade head && uv run uvicorn app.main:app --reload
```

## Chequeos

```bash
cd backend && uv run ruff check . && uv run ruff format --check . && uv run mypy && uv run pytest
```

Los tests levantan PostgreSQL con Testcontainers (necesita Docker). Para usar una base propia,
vacía y solo para tests: `TEST_DATABASE_URL=postgresql+asyncpg://... uv run pytest`.

Ver [`docs/roadmap.md`](docs/roadmap.md) para lo que sigue.
