# Funciones

La lista completa de lo que hace Turnos. El resumen está en el [README](../README.md). La seña,
los pagos online y los mensajes (WhatsApp, email) están simulados por ahora.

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
- **Modo simple:** switch en la app y el panel web, formularios cortos, servicios de ejemplo por rubro, horarios comunes en un toque, guía para empezar y clientes conocidos al cargar un turno (v0.114.0).
- **Reserva más rápida:** datos opcionales plegados, resumen con hora de fin, email mal escrito corregido, aviso de turno el mismo día, otra fecha más allá de 30 días, otros profesionales con lugar, calendario del teléfono y minutos para pagar la seña (v0.115.0).
- **Reserva, segunda tanda:** mañana, tarde o noche, en cuánto empieza un horario cercano, apellido sugerido, otro turno en el mismo negocio, lo último reservado, aviso antes de salir, profesional recordado, compartir el servicio, aviso sin conexión y flechas del teclado (v0.116.0).
- **Reserva, tercera tanda:** lo antes posible, hasta cuándo se cancela, lo que queda en el local, cambiar de servicio, para otra persona, avisar por WhatsApp, copiar el código y, en la app, pasos, días con pocos lugares y reservar de nuevo (v0.117.0).
- **Horarios, tanda de 100:** pausa antes de cada turno, horarios pegados, solo el primer horario del día, horas de turnos por día de cada profesional, parecer ocupado, equipo parejo, horarios fijos, feriados de Argentina, descuento por grupo y repetir cada semana (v0.118.0).
- **Página del negocio, tanda de 100:** comodidades, idiomas y fotos de trabajos del equipo, novedades, precio a consultar, atajos, descuento por anticipación, zonas a domicilio con recargo, precios a elegir, opciones del servicio, consentimiento, foto de referencia, varios a la misma hora, productos para retirar, gift cards y bonos que se compran en la página, pedir turno sin horario, kiosco, fila sin turno, presupuestos con link y /explorar (v0.118.0).
- **El turno del cliente, tanda de 100:** cambiarlo antes de cancelar, propina online, comprobante de transferencia, número de visita, sesiones que quedan del bono, dividir entre amigos, buscar gente para sumarse, avisar si se libera un horario antes, pedir que borren mis datos, volver a la web del negocio, saldo a favor si cancela y texto grande o alto contraste (v0.118.0).
- **Panel, tanda de 100:** avisos al profesional y al negocio, agenda de mañana al equipo, pedir que confirmen, link de pago por WhatsApp, aniversarios, huecos, tiempo de espera, minutos que quedan, empezar y terminar, llamar al que espera, ruta del día, elegir varios, cobro con dos medios, notas anteriores, fotos del turno, color por pago, Ctrl+K, cierre de sesión sin uso, fichaje, días libres pedidos y aprobados, mensajes al equipo, aviso de dispositivo nuevo, importar servicios desde CSV, pasar un cobro a otro profesional y gift cards por vencer (v0.118.0).
- **Reportes y datos, tanda de 100:** anticipación, hora en que reservan, próximos 30 días, cancelaciones por día, visitas a la página y cuántos reservan, servicios sin reservas, por zona, ventas online, lista de espera, los que vuelven en 60 días, los que vinieron una vez, turnos cambiados, duración real, lo que destacan las reseñas, cada profesional por servicio con liquidación para imprimir, campos propios de la ficha, día y hora habitual, pedidos de borrado y borrar clientes inactivos (v0.118.0).
- **App, tanda de 100:** negocios guardados, acceso directo en la pantalla de inicio, explorar negocios, fila sin turno, widget con el próximo turno, recordatorio a elección y, en el panel, empezar, terminar y llamar, pedir que confirmen y la agenda de mañana al equipo (v0.118.0).
- **Fila sin turno, segunda tanda de 100:** atención preferente que pasa primero, número del día, espera estimada, aviso cuando falta una persona, tolerancia al llamarlo, llamar al siguiente con S, cerrar la fila por hoy, tope de personas, hora límite, días solo por orden de llegada, la fila en la pantalla de la sala, quién está libre ahora, subir y bajar a alguien, anotar a mano y reporte de 30 días (todo simulado).
- **Membresías y cargos, segunda tanda de 100:** planes mensuales con descuento y turnos incluidos, venta en la página y en el local, pausar, renovar con aviso, servicios solo para miembros, prioridad en la lista de espera, cargos por cancelar tarde y por no venir que quedan como deuda, parte para el profesional, cobrarlos o perdonarlos, y links de un solo uso (pagos simulados).
- **Agenda y ficha, segunda tanda de 100:** tablero por estado, vista de 3 días, buscar lugar, cerrar el resto del día y avisar, avisar a los clientes de un profesional, marcas de miembro, deuda, en camino, necesidad de accesibilidad y tolerancia pasada, próximo turno sugerido, nota con plantilla, fórmulas, fotos y archivos en la ficha y seguimiento agendado.
- **Insumos, equipo y reportes, segunda tanda de 100:** insumos por servicio que se descuentan del stock, aviso de stock bajo, lista de compras con pedido por WhatsApp, margen por servicio, gastos fijos que se copian solos, pago por hora y alquiler de sillón, propina compartida, clientes en riesgo con la plata en juego, horas libres, faltas y facturación por hora, servicios con poca demanda, punto de equilibrio, proyección del mes y resúmenes diario y semanal (simulados).
- **Página y app, segunda tanda de 100:** horarios más pedidos, lo antes posible con cada profesional, ver la semana, qué traer, aviso de cargos, link con los datos cargados, "Estoy en camino", elegir por dónde le escriben, bajar mis datos; en la app, fila con prioridad y número, planes, en camino, mis datos, cargos y, en el panel, la fila del día y las marcas de cada turno.
- **La app al nivel del panel web:** membresías y planes, cargos por cancelar tarde o no venir, links de un solo uso, insumos por servicio con margen y lista de compras, presupuestos, fichaje, tareas del equipo, diez reportes nuevos, la fila con todas sus herramientas, buscar lugar, cerrar el resto del día, avisar a los clientes de un profesional, fórmulas y archivos en la ficha, clientes en lote (etiquetas, repetidos, importar, exportar, borrar inactivos), saldo a favor, arreglos del turno (precio, duración, proponer horario, marcar, etiquetas, reenviar), cancelar o pasar un día entero, subir precios de una vez, ordenar e importar servicios, aprobar ausencias, aniversarios, códigos de un uso, bonos por vencer, cuenta y exportaciones, y 95 ajustes del negocio (todo simulado).
- **La reserva en la app, igual que en la web:** comprar gift cards y bonos, consultar el saldo, clases con lugar, lo antes posible con cada profesional, lugares liberados, opiniones con filtros, avisar que llegaste, abrir un link o un presupuesto por código, nota para el negocio, avisar que llegás tarde, sin recordatorios, cómo preferís que te avisen, foto de referencia y tus otros turnos (pagos simulados).
- **Tanda 121, clientes y reglas:** precio y duración propios por cliente, familia a cargo, niveles plata y oro por gasto del año, pregunta de 0 a 10 (NPS), membresía compartida, no dejar reservar a quien debe, seña extra por faltas con tope, liberar turnos sin confirmar, tope y anticipación para clientes nuevos, perdonar la primera cancelación tarde, limpieza entre turnos por profesional y mensaje de ausencia (v0.121.0).
- **Tanda 121, agenda y caja:** turnos en lápiz que vencen, sobreturnos con tope diario, volver a reservar un cancelado, historial del turno, menciones con @ en la nota, devolución parcial de la seña, links de cobro para lo que no es un turno, checklist de apertura y cierre, tareas que se repiten, copiar horarios a otro profesional y presupuesto mensual por categoría de gasto (simulado) (v0.121.0).
- **Tanda 121, stock, encuestas y reportes:** ajustes de stock con motivo y conteo, movimientos por producto, pedidos a proveedores que suman al stock al recibirlos, CSV de productos, movimientos y gift cards, encuestas de horario con link, reporte de stock y pérdidas, saldo de gift cards, clientes nuevos que vuelven, plata por día de la semana, ticket nuevo contra recurrente, ranking del equipo, motivos de cancelación, resultado de campañas, NPS, segmentos guardados, campañas programadas y plantillas, cupón automático para que vuelvan, gift card con entrega programada, bono de regalo, lista de espera con profesional y horario, otra persona a continuación y búsqueda en todo; la app suma encuestas, stock, links de cobro, checklist y búsqueda (v0.121.0).
- **Tanda 122, puntos y amigos:** puntos por cada $1.000, extra por reservar online, por cumpleaños y por traer un amigo, canje por saldo a favor desde el panel o desde el turno del cliente, mínimo para canjear y vencimiento por días sin sumar, premio en saldo a quien trae un amigo y gasto mínimo para el descuento del amigo; la ficha del cliente muestra sus puntos y su historial (v0.122.0).
- **Tanda 122, sedes, Mi cuenta e integraciones:** sedes con dirección, teléfono y cómo llegar, cada profesional en su sede, la sede en el turno, el recordatorio y la página del negocio; página Mi cuenta donde el cliente entra con un código, ve sus turnos, puntos y saldo y cambia su email; claves de API de solo lectura para turnos, servicios y clientes; webhooks con firma (simulados, se guarda lo que se mandaría); código para poner las reservas o un botón en tu web (v0.122.0).
- **Tanda 122, preguntas y reportes:** preguntas de sí o no, de opciones y de número, con ayuda debajo y solo para clientes nuevos; reportes de puntos, de quién trae amigos, de qué responden y por sede. Arreglos: los turnos liberados por reglas ahora cancelan sus recordatorios y avisan a la lista de espera, los votos de encuestas y los links de cobro tienen tope contra abuso y se ve la limpieza entre turnos de cada profesional (v0.122.0).
- **Tanda 123, automatizaciones y fichas:** automatizaciones con disparador (reserva, vino, primera visita, no vino, canceló), servicio, horas de espera, mensaje con {nombre}, {servicio}, {negocio} y {reservar}, etiqueta y puntos, con plantillas (cuidados al otro día, bienvenida, recuperar a quien faltó) y contador de usos; fichas de consulta con preguntas de texto, sí o no, opciones y número, para algunos servicios, que se mandan solas al reservar, se completan desde un link con nombre para confirmar, se piden una vez o cada tantos días, se ven en la ficha del cliente y se pueden mandar a mano; el turno del cliente avisa qué fichas faltan (mensajes simulados) (v0.123.0).
- **Tanda 124, guía y fotos:** guía "¿No sabés qué elegir?" con hasta 5 preguntas cuyas respuestas filtran los servicios (se arma en el negocio, en la web y la app), fotos de antes y después del turno que sube el equipo desde el panel web y el cliente ve en su turno, y aviso en la página cuando el visitante está en otra zona horaria, con la hora del negocio (v0.124.0).
- **Tanda 125, combos y aumentos:** armar un combo de 2 a 5 servicios uno detrás del otro, con los minutos y precios sumados, descuento, precio anterior tachado y solo con quien da todos; aumentos de precio programados para un día que se aplican solos, con su lista para quitarlos antes; arreglos en el redondeo de precios de la app y en las fichas apagadas (v0.125.0).
- **Tanda 126, contacto y precios:** en Mi cuenta el cliente elige cómo prefiere que lo contacten (WhatsApp, llamada, email o SMS), arreglado el valor que se guardaba distinto al del resto, y la app comparte la lista de precios agrupada por categoría como mensaje (v0.126.0).
- **Tanda 127, mensajes de error:** cada error que puede devolver el servidor tiene su mensaje claro en la web y en la app, en los tres idiomas (antes 62 en la web y 121 en la app decían "Algo salió mal"), con una prueba automática que lo cuida (v0.127.0).
- **Tanda 128, demora del día:** desde la agenda web o el menú del negocio en la app se marca cuántos minutos de demora hay hoy; los clientes de hoy la ven en su turno (con la hora estimada en la web), en la página del negocio y en la pantalla de sala, y con un tilde se les avisa a los que faltan (simulado). Se borra sola al día siguiente (v0.128.0).
- **Tanda 129, feriados:** en Feriados de Argentina se suman los cuatro trasladables (Güemes, San Martín, Diversidad Cultural, Soberanía) movidos al lunes que indica la Ley 27.399; vienen sin tildar para confirmarlos, porque el Gobierno puede cambiarlos. La app tiene Feriados de Argentina en el menú del negocio, para cerrar esos días (v0.129.0).
- **Tanda 130:** quien reserva desde la app ve en la página del negocio la demora del día, igual que en la web (v0.130.0).
- **Tanda 131:** la agenda de hoy en la app muestra la demora del día (o "A horario") y al tocarla se abre Demora de hoy para cambiarla o avisar a los que faltan (v0.131.0).
- **Tanda 132:** el kiosco del mostrador y la página para anotarse en la fila muestran la demora del día, como la página del negocio (v0.132.0).
- **Tanda 133, estrellas del equipo al reservar:** en "¿Con quién?" cada profesional muestra su promedio de estrellas cuando tiene al menos 3 reseñas visibles, en la web y en la app, como hace Booksy (v0.133.0).
- **Tanda 134:** la lista de espera de la app tiene "Escribirle por WhatsApp" en cada cliente, con un saludo que nombra el servicio y el día, como en Booksy (v0.134.0).
- **Tanda 135, rediseño:** paleta violeta índigo con degradé en botones y días elegidos, fondo claro frío y modo oscuro nuevo, títulos más grandes y tarjetas más redondas, en web y app. La agenda (web y app) muestra los turnos apenas abajo del día y deja imprimir, avisar, bloquear, la nota del día y lo demás en "Herramientas del día"; cada turno guarda sus acciones extra en "Más acciones". La página del negocio muestra 4 botones de contacto (el resto en "Más"), las clases de la semana por día con horarios en chips y saca "sin seña" y "Nuevo" cuando no aportan. Modo simple: sin reglas, demora, feriados ni el grupo de clientes en la app; en la web, solo los datos básicos del negocio y los servicios sin combos, precios en lote, CSV ni botones extra (v0.135.0).
- **Tanda 136, diseño investigado:** un solo violeta con escala fija de tonos y sin segundo color; degradé solo en el botón principal y chips elegidos en color liso. Servicios como lista (fila entera para reservar, flecha chica, duración, seña y primer horario en una línea). La regla de cancelación aparece junto a los servicios. Al reservar, arriba queda el resumen (servicio, duración, precio y seña); cambiar, compartir y consultar por WhatsApp pasan a "Más opciones". Estados de los turnos con color, símbolo y palabra: confirmado verde con ✓, falta la seña ámbar, cancelado y vencido grises con ✕, no vino rojo con !. Modo oscuro con fondo gris azulado y superficies más claras al subir. En la app: servicios antes de guardar el negocio, la fila y las novedades; resumen arriba al reservar; solo el primer horario dice "en 1 h" (v0.136.0).
- **Tanda 137, aspecto profesional:** letra Inter en la web, fondo gris claro con tarjetas blancas de línea fina, botón principal negro y violeta solo en lo elegido, sin degradés ni emojis. La página del negocio se lee como una ficha: contacto en botones redondos, dirección en recuadro gris, horario con "Abierto ahora · cierra a las…" debajo, servicios en tarjetas con botón "Reservar" y, en el celular, una barra fija abajo con la cantidad de servicios y "Reservar". Los días al reservar muestran el nombre, el número grande y el mes. En la app: botón principal negro, violeta para días, horarios y chips elegidos, botones de contacto redondos y avatares lisos (v0.137.0).
- **Tanda 138, reserva paso a paso:** la reserva va en pantallas propias, como Fresha: servicio, profesional (se saltea si hay uno solo), día y hora, y tus datos con confirmar. La barra de abajo muestra el horario y el total y lleva Continuar hasta la última, donde está Reservar. Atrás vuelve a la anterior, también con el botón del teléfono. Un día sin lugar deja seguir para anotarse en la lista de espera.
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
