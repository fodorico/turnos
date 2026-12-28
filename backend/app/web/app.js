// The customers' booking web: find a business, book, pay the (simulated) deposit and manage the
// booking with its private link. Plain browser JavaScript against /api/public; no account needed.
// Everything a business or customer typed is shown with textContent, never as HTML.

const app = document.getElementById("app");
const toastBox = document.getElementById("toast");
const STORE = "turnos.bookings";
// The customer's details, kept in this browser when they ask for it.
const ME_KEY = "turnos.me";
// A booking that is still ahead.
const ACTIVE = ["confirmed", "pending_deposit", "pending_approval"];
// Inside another site's page (the widget): no header, and the booking opens in a new tab.
const EMBED = location.pathname.startsWith("/embed/");
if (EMBED) document.body.classList.add("embed");
const base = (slug) => (EMBED ? `/embed/${slug}` : `/${slug}`);

// Languages: the texts are written in Spanish, and these tables give them in English and
// Portuguese. A text missing from a table shows in Spanish. Placeholders {0}, {1} take t()'s
// arguments in order.
const LANGS = { es: "Español", en: "English", pt: "Português" };
const LOCALES = { es: "es-AR", en: "en-US", pt: "pt-BR" };
const LANG_KEY = "turnos.lang";
const THEME_KEY = "turnos.theme";

function pickLang() {
  try {
    const saved = localStorage.getItem(LANG_KEY);
    if (LANGS[saved]) return saved;
  } catch { /* private mode */ }
  const asked = (navigator.language || "es").slice(0, 2).toLowerCase();
  return LANGS[asked] ? asked : "es";
}

const LANG = pickLang();
const LOCALE = LOCALES[LANG];
document.documentElement.lang = LANG;

const TRANSLATIONS = {
  en: {
    "El negocio no toma reservas online por las faltas anteriores. Escribile directamente.": "The business doesn't take online bookings because of earlier no-shows. Contact them directly.",
    "Este servicio no se ofrece ese día. Probá otro.": "This service isn't offered that day. Try another.",
    "Se reserva online: {0}.": "Booked online on: {0}.",
    "Antes de venir: {0}": "Before you come: {0}",
    "Ese día ya no quedan lugares para este servicio. Probá otro día.": "That day has no more room for this service. Try another day.",
    "Ya tenés el máximo de turnos que este negocio toma por persona. Esperá a que pase uno o escribile directamente.": "You already have the most bookings this business takes per person. Wait until one has passed or contact them directly.",
    "Este servicio es solo para la primera visita. Elegí otro servicio.": "This service is only for a first visit. Please pick another service.",
    "Solo para la primera visita": "Only for a first visit",
    "Política de {0}": "{0}'s policy",
    " Leí y acepto la política del negocio": " I've read and accept the business's policy",
    "Para reservar tenés que aceptar la política del negocio.": "To book you need to accept the business's policy.",
    "Respuesta de {0}:": "Reply from {0}:",
    "No queda nada para pagar online en este turno.": "Nothing is left to pay online for this booking.",
    "Pagar el resto": "Pay the rest",
    "Pagar el resto online": "Pay the rest online",
    "Falta pagar {0}.": "{0} left to pay.",
    "otro medio": "other method",
    "tarjeta": "card",
    "transferencia": "transfer",
    "efectivo": "cash",
    "Propina: {0}. ¡Gracias!": "Tip: {0}. Thank you!",
    "Pagado en el local": "Paid at the business",
    "Ese horario lo acaban de tomar. Elegí otro.": "Someone just booked that time. Please pick another.",
    "Ese horario ya no está libre. Elegí otro.": "That time is no longer free. Please pick another.",
    "Si querés, contale al negocio por qué cancelás.": "If you want, tell the business why you are cancelling.",
    "Motivo: {0}": "Reason: {0}",
    "Ya pasó el límite para cambiar o cancelar este turno. Escribile al negocio.": "It's too late to change or cancel this booking. Please contact the business.",
    "Este turno ya no está activo.": "This booking is no longer active.",
    "No encontramos ese negocio. Revisá el link.": "We couldn't find that business. Please check the link.",
    "No encontramos ese turno. Revisá el link.": "We couldn't find that booking. Please check the link.",
    "No se pudo abrir el pago. Probá de nuevo en un rato.": "We couldn't open the payment. Please try again in a while.",
    "El negocio no toma reservas online de este número. Escribile directamente.": "The business doesn't take online bookings from this number. Please contact them directly.",
    "Falta responder una pregunta obligatoria.": "A required question is still unanswered.",
    "Este turno no tiene una seña pendiente.": "This booking has no deposit to pay.",
    "Vas a poder dejar tu reseña después del turno.": "You can leave a review after your appointment.",
    "Ya dejaste una reseña para este turno.": "You already reviewed this booking.",
    "No encontramos ese pago.": "We couldn't find that payment.",
    "Ese cupón no existe, venció o no sirve para este servicio.": "That coupon doesn't exist, has expired or isn't valid for this service.",
    "Esa gift card no existe, venció o no tiene saldo.": "That gift card doesn't exist, has expired or has no balance.",
    "No encontramos un bono con sesiones para este servicio a tu teléfono. Revisá el número.": "We found no package with sessions for this service under your phone number. Please check it.",
    "Ese extra ya no está disponible.": "That extra is no longer available.",
    "En una clase grupal los extras no pueden sumar tiempo.": "In a group class, extras can't add time.",
    "Este negocio no acepta el pago total online.": "This business doesn't take full payment online.",
    "Esperando que el negocio lo acepte": "Waiting for the business to accept it",
    "Falta la seña": "Deposit pending",
    "Confirmado": "Confirmed",
    "Cancelado": "Cancelled",
    "Vencido: la seña no llegó a tiempo": "Expired: the deposit didn't arrive in time",
    "Atendido": "Done",
    "No asistió": "No-show",
    "No se pudo conectar. Revisá tu conexión.": "Couldn't connect. Please check your connection.",
    "Revisá los datos: hay alguno que no es válido.": "Please check your details: one of them isn't valid.",
    "Algo salió mal. Probá de nuevo.": "Something went wrong. Please try again.",
    "Link copiado.": "Link copied.",
    "Reintentar": "Try again",
    "Link o nombre del negocio": "Business link or name",
    "O el link de tu turno": "Or your booking's link",
    "Reservá tu turno": "Book your appointment",
    "Pegá el link que te pasó el negocio, o el de un turno que ya reservaste.": "Paste the link the business gave you, or the link of a booking you already made.",
    "Ese link no parece de un negocio.": "That link doesn't look like a business.",
    "Ver negocio": "See business",
    "Ese link no parece de un turno.": "That link doesn't look like a booking.",
    "Ver mi turno": "See my booking",
    "Mis turnos": "My bookings",
    "Los turnos que reserves desde este navegador van a aparecer acá.": "Bookings you make from this browser will show up here.",
    "Llamar": "Call",
    "Ver en el mapa": "See on the map",
    "Cómo llegar": "Directions",
    "desde {0}": "from {0}",
    "Este servicio se cancela o cambia hasta {0} h antes.": "This service can be cancelled or changed up to {0} h before.",
    "Horario de atención": "Opening hours",
    "{0} a {1}": "{0} to {1}",
    "Cerrado": "Closed",
    "Compartir": "Share",
    "Afiche con QR": "QR poster",
    "({0} reseñas)": "({0} reviews)",
    "El negocio confirma cada pedido de turno antes de que quede reservado.": "The business confirms each request before it's booked.",
    "Tarjeta de fidelidad: cada {0} visitas, {1}.": "Loyalty card: every {0} visits, {1}.",
    "Tarjeta de fidelidad: cada {0} visitas tenés un premio.": "Loyalty card: every {0} visits earn a reward.",
    "Servicios": "Services",
    "Este negocio todavía no tiene servicios para reservar.": "This business has no services to book yet.",
    "Clase grupal, hasta {0} personas": "Group class, up to {0} people",
    " por persona": " per person",
    " · seña {0}": " · deposit {0}",
    " · sin seña": " · no deposit",
    "Podés cancelar o cambiar tu turno hasta {0} h antes.": "You can cancel or change your booking up to {0} h before.",
    "Reseñas": "Reviews",
    "¿Con quién?": "With whom?",
    "Cualquiera": "Anyone",
    "Buscando horarios…": "Looking for times…",
    "No hay horarios libres ese día.": "No free times that day.",
    " · 1 lugar": " · 1 spot",
    " · {0} lugares": " · {0} spots",
    "Nombre y apellido": "Full name",
    "Teléfono": "Phone",
    "Email (opcional)": "Email (optional)",
    "Nota para el negocio (opcional)": "Note for the business (optional)",
    "Cupón de descuento": "Discount coupon",
    "Código de gift card": "Gift card code",
    "Personas": "People",
    "1 persona": "1 person",
    "{0} personas": "{0} people",
    "Aplicar": "Apply",
    " para {0} personas": " for {0} people",
    " · pagás ahora {0}": " · you pay {0} now",
    "Precio {0}": "Price {0}",
    "descuento {0}": "discount {0}",
    "seña {0}": "deposit {0}",
    "la gift card paga {0}": "the gift card pays {0}",
    "pagás ahora {0}": "you pay {0} now",
    "no pagás nada ahora": "nothing to pay now",
    "¿Tenés un cupón, gift card o bono?": "Have a coupon, gift card or package?",
    " Usar una sesión de mi bono": " Use a session from my package",
    "Reservar": "Book",
    "Avisame si se libera un horario": "Let me know if a time frees up",
    "Listo, te avisamos si se libera un horario de {0} el {1}.": "Done, we'll let you know if a {0} time frees up on {1}.",
    "Tus datos": "Your details",
    " Quiero recibir novedades y promociones de {0}": " I want news and offers from {0}",
    " Pagar el total ahora": " Pay the full price now",
    "El negocio tiene que aceptar tu pedido. Te avisamos cuando lo haga.": "The business has to accept your request. We'll let you know when it does.",
    "Para confirmar el turno pagás una seña de {0}. Te guardamos el horario mientras pagás.": "To confirm, you pay a deposit of {0}. We hold the time while you pay.",
    "¿Cuántas personas?": "How many people?",
    "¿Querés agregar algo?": "Want to add something?",
    "El precio cambia según el horario.": "The price depends on the time.",
    "¿Cuándo?": "When?",
    " · {0} personas": " · {0} people",
    "Seña {0}": "Deposit {0}",
    " · pagada": " · paid",
    "Con {0}": "With {0}",
    "Descuento {0}": "Discount {0}",
    "Pagado con gift card {0}": "Paid with gift card {0}",
    "Usaste una sesión de tu bono": "You used a session from your package",
    "¡Completaste tu tarjeta de fidelidad!": "You completed your loyalty card!",
    " Tu premio: {0}.": " Your reward: {0}.",
    "Tarjeta de fidelidad: {0} de {1} visitas": "Loyalty card: {0} of {1} visits",
    "El negocio te tiene que devolver la seña.": "The business owes you your deposit back.",
    "Te guardamos el horario hasta las {0}.": "We hold the time until {0}.",
    "Pagar la seña": "Pay the deposit",
    "Intentar el pago de nuevo": "Try paying again",
    "Te avisamos cuando el negocio acepte tu pedido.": "We'll let you know when the business accepts your request.",
    "Confirmaste que venís. ¡Te esperamos!": "You confirmed you're coming. See you there!",
    "Confirmar que voy": "Confirm I'm coming",
    "Ver comprobante": "See receipt",
    "Podés cambiarlo o cancelarlo hasta el {0}.": "You can change or cancel it until {0}.",
    "Cambiar día u hora": "Change day or time",
    " El negocio te devuelve la seña.": " The business gives your deposit back.",
    "¿Cancelar tu turno de {0}?": "Cancel your {0} booking?",
    "Cancelar turno": "Cancel booking",
    "Actualizar": "Refresh",
    "Guardá este link: con él ves, cambiás o cancelás tu turno.": "Keep this link: with it you see, change or cancel your booking.",
    "Ver {0}": "See {0}",
    "Tu reseña: ": "Your review: ",
    ". ¡Gracias!": ". Thank you!",
    "Comentario (opcional)": "Comment (optional)",
    "Enviar reseña": "Send review",
    "¿Cómo te fue?": "How did it go?",
    "¡Listo!": "Done!",
    "Guardá el link de tu turno: con él lo ves, cambiás o cancelás.": "Keep your booking's link: with it you see, change or cancel it.",
    "{0} en {1}": "{0} at {1}",
    "Agregar a mi calendario": "Add to my calendar",
    "← Volver al turno": "← Back to the booking",
    "Comprobante {0}": "Receipt {0}",
    "{0} con {1}": "{0} with {1}",
    "Pagado online": "Paid online",
    "Pagado con gift card": "Paid with gift card",
    "A pagar en el local": "To pay at the business",
    "Pagado con una sesión de tu bono.": "Paid with a session from your package.",
    "El negocio te tiene que devolver lo que pagaste.": "The business owes you back what you paid.",
    "Pago del {0}: {1}": "Payment on {0}: {1}",
    "Emitido el {0}. No es una factura.": "Issued on {0}. This is not an invoice.",
    "Imprimir o guardar en PDF": "Print or save as PDF",
    "Precio por horario": "Price by time",
    "Descuento": "Discount",
    "Cupón {0}": "Coupon {0}",
    "Reservá tu turno escaneando el código": "Book your appointment by scanning the code",
    "Código QR de {0}": "QR code for {0}",
    "Imprimir": "Print",
    "Para tu web, el turnero se puede poner con este código:": "For your website, add the booking widget with this code:",
    "Este servicio ya no se puede reservar online. Escribile al negocio.": "This service can't be booked online anymore. Please contact the business.",
    "Pasar el turno a este horario": "Move the booking to this time",
    "Listo, cambiamos tu turno.": "Done, we moved your booking.",
    "Cambiar turno": "Change booking",
    "{0} · ahora: {1}": "{0} · now: {1}",
    "Volver": "Back",
    "Pago aprobado (simulado).": "Payment approved (simulated).",
    "Pagar el turno": "Pay for the booking",
    "Pago de prueba: no se cobra nada. Cuando el negocio conecte Mercado Pago, acá vas a ver su página de pago.": "Test payment: nothing is charged. When the business connects Mercado Pago, you'll see its payment page here.",
    "Aprobar pago de prueba": "Approve test payment",
    "Rechazar pago de prueba": "Reject test payment",
    "Este pago ya está aprobado.": "This payment is already approved.",
    "Este pago fue rechazado.": "This payment was rejected.",
    "Volver al turno": "Back to the booking",
    "No encontramos esta página": "We couldn't find this page",
    "Ir al inicio": "Go to the start",
    "{0} de 5": "{0} out of 5",
    "Cargando…": "Loading…",
    "Idioma": "Language",
    "Tema": "Theme",
    "Automático": "Automatic",
    "Claro": "Light",
    "Oscuro": "Dark",
    "Saltar al contenido": "Skip to content",
    "Preferencias": "Preferences",
    "o": "or",
    "Tenés 1 turno guardado en este navegador": "You have 1 booking saved in this browser",
    "Tenés {0} turnos guardados en este navegador": "You have {0} bookings saved in this browser",
    "Abierto ahora": "Open now",
    "Cerrado ahora": "Closed now",
    "sin seña": "no deposit",
    "por persona": "per person",
    "Mapa": "Map",
    "Reservá online en minutos": "Book online in minutes",
    "No hay servicios que coincidan.": "No services match.",
    "Buscar un servicio": "Search for a service",
    "Categorías": "Categories",
    "Todos": "All",
    "Hoy": "Today",
    "Mañana": "Tomorrow",
    "Buscando…": "Searching…",
    "No hay horarios libres en los próximos días.": "There are no free times in the coming days.",
    "Primer horario libre": "First free time",
    "Ver el próximo día con lugar": "See the next day with room",
    "Por la mañana": "Morning",
    "Por la tarde": "Afternoon",
    "Por la noche": "Evening",
    "Revisá el teléfono: tiene pocos números.": "Check the phone number: it has too few digits.",
    "Revisá el email.": "Check the email.",
    "Elegí un horario": "Pick a time",
    "Pasos": "Steps",
    "Horario": "Time",
    "Confirmar": "Confirm",
    "Falta tu nombre": "Your name is missing",
    "Falta tu teléfono": "Your phone is missing",
    "Faltan las preguntas del negocio": "The business's questions are missing",
    "Falta aceptar la política": "Accept the policy to go on",
    "lo confirma el negocio": "the business confirms it",
    " Recordar mis datos en este navegador": " Remember my details in this browser",
    "Así la próxima vez no los escribís de nuevo.": "So next time you don't type them again.",
    "Reservar un turno": "Book an appointment",
    "No tenés turnos próximos.": "You have no upcoming bookings.",
    "Todavía no tenés turnos pasados.": "You have no past bookings yet.",
    "Próximos ({0})": "Upcoming ({0})",
    "Pasados ({0})": "Past ({0})",
    "¡Pedido enviado!": "Request sent!",
    "¡Turno reservado!": "Booked!",
    "Tené tus turnos a mano": "Keep your bookings at hand",
    "Instalá Turnos en tu teléfono: abre al toque, también sin conexión.": "Install Turnos on your phone: it opens right away, even offline.",
    "Instalar": "Install",
    "Sin conexión: te mostramos lo último que guardaste.": "Offline: showing what you last saw.",
    "Volvió la conexión.": "Back online.",
    "completo": "full",
    "Los horarios son los de {0}, donde está el negocio.": "Times are in {0}, where the business is.",
    "Reservar de nuevo": "Book again",
    "No pudimos tomar la reserva. Probá de nuevo.": "We couldn't take the booking. Try again.",
    "Hiciste muchos pedidos seguidos. Esperá unos minutos y probá de nuevo.": "Too many requests in a row. Wait a few minutes and try again.",
    "Hoy {0}": "Today {0}",
    "Mañana {0}": "Tomorrow {0}",
    "Avisaste que llegaste. Ya te llaman.": "You said you're here. They'll call you shortly.",
    "Ya llegué": "I'm here",
    "Todavía no: podés avisar que llegaste desde media hora antes de tu turno.": "Not yet: you can say you're here from half an hour before your booking.",
    "Negocios recientes": "Recent businesses",
    "Borrar": "Clear",
    "Preguntas frecuentes": "Frequently asked questions",
    "turnos": "bookings",
    "atendidos": "done",
    "del día": "today",
    "Ahora": "Now",
    "Sigue": "Next",
    "No hay turnos este día.": "No bookings this day.",
    "Hola, {0}": "Hi, {0}",
    "Salir": "Sign out",
    "Día anterior": "Previous day",
    "Día siguiente": "Next day",
    "Elegir día": "Pick a day",
    "Los horarios son los de {0}.": "Times are in {0}.",
    "¿Por qué se cancela? (opcional, lo ve el cliente)": "Why is it cancelled? (optional, the customer sees it)",
    "Listo: {0}": "Done: {0}",
    "Llegó": "Here",
    "Confirmó que viene": "Said they're coming",
    "Seña pagada": "Deposit paid",
    "No vino": "No-show",
    "Cancelar": "Cancel",
    "Email": "Email",
    "Contraseña": "Password",
    "Entrar": "Sign in",
    "Panel del negocio": "Business panel",
    "Entrá con el email y la contraseña de tu cuenta para ver la agenda.": "Sign in with your account's email and password to see the agenda.",
    "¿Todavía no tenés cuenta? Creala desde la app de Turnos.": "No account yet? Create it from the Turnos app.",
    "¿Tenés un negocio? ": "Have a business? ",
    "Entrá al panel": "Open the panel",
    "El email o la contraseña no coinciden.": "The email or the password doesn't match.",
    "Demasiados intentos. Esperá unos minutos y probá de nuevo.": "Too many tries. Wait a few minutes and try again.",
    "Nuevo": "New",
    "La semana": "The week",
    "Buscar turnos por cliente": "Search bookings by customer",
    "Imprimir el día": "Print the day",
    "{0} turnos encontrados": "{0} bookings found",
    "No hay turnos de ese cliente.": "No bookings for that customer.",
    "Primero cargá un servicio desde la app.": "First add a service from the app.",
    "Servicio": "Service",
    "Profesional o recurso": "Professional or resource",
    "Hora": "Time",
    "Nota (opcional)": "Note (optional)",
    "Ese servicio no tiene quién lo dé.": "Nobody gives that service.",
    "Guardar turno": "Save booking",
    "Turno guardado": "Booking saved",
    "Nuevo turno · {0}": "New booking · {0}",
    "Con quién": "With whom",
    "Horarios libres, o elegí cualquier hora:": "Free times, or pick any time:",
    "Nuevo turno": "New booking",
    "¿A qué hora lo pasás? (HH:MM, el mismo día)": "What time do you move it to? (HH:MM, same day)",
    "Escribí la hora como 14:30.": "Write the time like 14:30.",
    "Turno movido a las {0}": "Booking moved to {0}",
    "Cambiar hora": "Change time",
    "Hola {0}, te escribo de {1} por tu turno de {2} del {3} a las {4}.": "Hi {0}, this is {1} about your {2} booking on {3} at {4}.",
    "Ahora, sin turno ({0})": "Now, walk-in ({0})",
    "Turnos para tu negocio": "Turnos for your business",
    "Tus clientes reservan solos, a cualquier hora": "Your customers book on their own, any time",
    "Una página de reservas con tu marca, la seña para que no te falten, y la agenda del día en el celular y en la computadora. Para peluquerías, consultorios, canchas, estudios, talleres y cualquier negocio con turnos.": "A booking page with your brand, a deposit so they show up, and the day's agenda on your phone and your computer. For salons, practices, courts, studios, workshops and any business with appointments.",
    "Entrar al panel": "Open the panel",
    "Ver cómo reserva un cliente": "See how a customer books",
    "Para tus clientes": "For your customers",
    "Reservan en un minuto": "They book in a minute",
    "Eligen servicio, profesional, día y hora. Ven primero el horario libre más cercano y los días llenos.": "They pick the service, the professional, the day and the time, seeing the nearest free time and the full days first.",
    "Seña al reservar": "A deposit when booking",
    "Pagan una seña o el total, y el turno queda guardado mientras pagan.": "They pay a deposit or the whole price, and the time is held while they pay.",
    "Cambian o cancelan solos": "They change or cancel on their own",
    "Con su link, hasta las horas que vos digas. Avisan que van, y que ya llegaron.": "With their link, up to the hours you set. They say they're coming, and that they've arrived.",
    "Recordatorios": "Reminders",
    "Antes del turno, después para dejar una reseña, y en su cumpleaños si aceptan promociones.": "Before the booking, after it to leave a review, and on their birthday if they accept promotions.",
    "Para tu negocio": "For your business",
    "La agenda del día": "The day's agenda",
    "Quién viene ahora, quién sigue y quién llegó. Atendido, no vino o cancelar en un toque, y deshacer.": "Who's on now, who's next and who arrived. Done, no-show or cancel in one tap, and undo.",
    "Clientes": "Customers",
    "Historial, notas, etiquetas, alertas, faltas, fidelidad y los que hace mucho no vienen.": "History, notes, tags, alerts, no-shows, loyalty and those who haven't come in a while.",
    "Tu marca": "Your brand",
    "Tu color, tu link, afiche con QR, widget para tu web, preguntas frecuentes y reseñas con respuesta.": "Your color, your link, a QR poster, a widget for your website, FAQ and reviews you can answer.",
    "Caja y reportes": "Cash and reports",
    "Cobros en el local, gastos, meta del mes, horarios más pedidos y mejores clientes.": "Payments at the counter, expenses, the month's goal, the busiest times and the best customers.",
    "Esta versión es de prueba: los pagos y los mensajes a clientes están simulados.": "This is a trial version: payments and messages to customers are simulated.",
    "Mirá qué hace Turnos": "See what Turnos does",
    "Cerrado el {0}{1}.": "Closed on {0}{1}.",
    "Cerrado del {0} al {1}{2}.": "Closed from {0} to {1}{2}.",
    "Secciones del panel": "Panel sections",
    "Agenda": "Agenda",
    "Reportes": "Reports",
    "1 cliente": "1 customer",
    "{0} clientes": "{0} customers",
    "{0} turnos · {1} vino · {2} faltó · {3} canceló": "{0} bookings · {1} came · {2} no-shows · {3} cancelled",
    "Última visita: {0}": "Last visit: {0}",
    "Bloqueado": "Blocked",
    "Sin seña": "No deposit",
    "Tiene premio": "Has a reward",
    "Etiquetas": "Tags",
    "Buscar por nombre, teléfono o email": "Search by name, phone or email",
    "Los reportes los ve el dueño del negocio.": "Reports are for the business's owner.",
    "igual que antes": "same as before",
    "+{0}% que antes": "+{0}% vs before",
    "{0}% que antes": "{0}% vs before",
    "Mes anterior": "Previous month",
    "Este mes": "This month",
    "Mes siguiente": "Next month",
    "ingresos": "revenue",
    "faltas": "no-shows",
    "ocupación": "occupancy",
    "clientes nuevos": "new customers",
    "Meta del mes": "The month's goal",
    "Turnos": "Bookings",
    "Atendidos": "Done",
    "Ingresos": "Revenue",
    "Mejores clientes": "Best customers",
    "{0} visitas": "{0} visits",
    "Nota interna": "Internal note",
    "Nota guardada": "Note saved",
    "Guardar nota": "Save note",
    "Precio: {0}": "Price: {0}",
    "Seña pagada: {0}": "Deposit paid: {0}",
    "Seña: {0}": "Deposit: {0}",
    "Cobrado en el local: {0}": "Paid at the counter: {0}",
    "Cupón: {0}": "Coupon: {0}",
    "Extra: {0} (+{1})": "Extra: {0} (+{1})",
    "Detalles y nota interna": "Details and internal note",
    "Nota interna (no la ve el cliente)": "Internal note (the customer doesn't see it)",
    "frecuente, vip": "regular, vip",
    "Guardar": "Save",
    "Cliente guardado": "Customer saved",
    "Notas (solo el equipo)": "Notes (team only)",
    "Alerta en sus turnos": "Alert on their bookings",
    "Etiquetas, separadas por comas": "Tags, separated by commas",
    " Reserva sin seña": " Books without a deposit",
    " No puede reservar online": " Can't book online",
    "Editar": "Edit",
    "Estos datos los cambia el dueño del negocio.": "The business's owner changes these.",
    "Aviso en tu página": "Notice on your page",
    "Guardar aviso": "Save notice",
    "Aviso guardado": "Notice saved",
    "Pregunta": "Question",
    "Respuesta": "Answer",
    "Quitar": "Remove",
    "Hasta 15 preguntas.": "Up to 15 questions.",
    "Agregar pregunta": "Add question",
    "Cada pregunta necesita su respuesta.": "Each question needs its answer.",
    "Preguntas guardadas": "Questions saved",
    "Guardar preguntas": "Save questions",
    "Cierre quitado": "Closure removed",
    "No hay cierres cargados.": "No closures yet.",
    "Desde": "From",
    "Hasta": "To",
    "Motivo (opcional)": "Reason (optional)",
    "Motivo": "Reason",
    "Revisá las fechas.": "Check the dates.",
    "Cierre guardado": "Closure saved",
    "Agregar cierre": "Add closure",
    "Se ve arriba de todo, por ejemplo por feriados o una dirección nueva. Vacío no muestra nada.": "It shows at the very top, for holidays or a new address, say. Empty shows nothing.",
    "Lo que los clientes suelen preguntar, con tu respuesta.": "What customers often ask, with your answer.",
    "Días cerrado": "Days closed",
    "Nadie puede reservar esos días, y tu página lo avisa.": "Nobody can book those days, and your page says so.",
    "Negocio": "Business",
    "Bajar los turnos del mes (CSV)": "Download the month's bookings (CSV)",
    "Atajos: ← y → cambian el día, T vuelve a hoy, N carga un turno.": "Shortcuts: ← and → change the day, T goes to today, N adds a booking.",
    "{0} no tiene lugar. Ver 1 horario con otro profesional": "{0} has no room. See 1 time with someone else",
    "{0} no tiene lugar. Ver {1} horarios con otros profesionales": "{0} has no room. See {1} times with others",
    "{0} en {1}, {2}": "{0} at {1}, {2}",
    "Compartir día y lugar": "Share day and place",
    "Cambiá el precio o apagá un servicio sin abrir la app. El resto se edita en la app.": "Change a price or turn a service off without the app. The rest is edited in the app.",
    "Precio de {0}": "Price of {0}",
    "Revisá el precio.": "Check the price.",
    "{0} guardado": "{0} saved",
    "{0} min": "{0} min",
    "Precio": "Price",
    " Se reserva online": " Booked online",
    " Activo": " Active",
    "{0} llegó": "{0} is here",
    " Toma turnos": " Takes bookings",
    "+ {0} de propina": "+ {0} tip",
    "Abiertas: los clientes reservan solos desde tu página.": "Open: customers book on their own from your page.",
    "Agregar": "Add",
    "Agregar gasto": "Add expense",
    "Agregar profesional": "Add professional",
    "Alquiler": "Rent",
    "Avisado": "Notified",
    "Avisar por WhatsApp": "Tell them on WhatsApp",
    "Cada horario tiene que empezar antes de terminar.": "Each range has to start before it ends.",
    "Caja": "Cash",
    "Cargar un gasto": "Add an expense",
    "Categoría": "Category",
    "Clientes que pidieron que les avises si se libera un lugar. Cuando alguien cancela, les llega un aviso (simulado).": "Customers who asked to hear if a spot opens up. When someone cancels, they get a notice (simulated).",
    "Cobros": "Payments",
    "Cobros en el local": "Payments at the business",
    "Datos y presentación": "Details and introduction",
    "Desde el día": "From the day",
    "Desde la hora (opcional)": "From the time (optional)",
    "Detalle": "Detail",
    "Detalle (opcional)": "Detail (optional)",
    "Días y horas libres": "Days and hours off",
    "Enviados": "Sent",
    "Equipo": "Team",
    "Escribir por WhatsApp": "Message on WhatsApp",
    "Espera": "Waitlist",
    "Estado": "Status",
    "Gasto guardado": "Expense saved",
    "Gasto quitado": "Expense removed",
    "Gastos del día": "The day's expenses",
    "Guardado: nadie puede reservar con {0} en ese rato.": "Saved: nobody can book {0} during that time.",
    "Guardar datos": "Save details",
    "Guardar horarios": "Save hours",
    "Guardar respuesta": "Save reply",
    "Hasta el día": "Until the day",
    "Hasta la hora (opcional)": "Until the time (optional)",
    "Hola {0}, se liberó un lugar para {1} el {2}. ¿Lo querés?": "Hi {0}, a spot opened up for {1} on {2}. Do you want it?",
    "Hola, quería pedir un turno para {0}.": "Hi, I'd like to book {0}.",
    "Horario semanal": "Weekly hours",
    "Horarios guardados": "Hours saved",
    "Insumos": "Supplies",
    "Limpieza": "Cleaning",
    "Los horarios los cambia el dueño del negocio.": "The business owner changes the hours.",
    "Los mensajes están simulados: no le llegan a nadie todavía. Acá ves qué se mandaría y cuándo.": "Messages are simulated: nobody gets them yet. Here you see what would go out and when.",
    "Medio": "Method",
    "Medio de pago": "Payment method",
    "Mensajes": "Messages",
    "Monto": "Amount",
    "Mostrar": "Show",
    "Nadie está esperando un lugar.": "Nobody is waiting for a spot.",
    "No hay gastos cargados este día.": "No expenses on this day.",
    "No hay mensajes para mostrar.": "No messages to show.",
    "No hubo cobros en el local este día.": "No payments at the business on this day.",
    "No toma turnos": "Not taking bookings",
    "Nombre": "Name",
    "Nombre del profesional": "Professional's name",
    "Oculta en tu página": "Hidden on your page",
    "Ocultar": "Hide",
    "Otros": "Other",
    "Pausadas: tu página lo avisa y nadie puede reservar online. Vos seguís cargando turnos desde el panel o la app.": "Paused: your page says so and nobody can book online. You can still add bookings from the panel or the app.",
    "Peluquera, consultorio, cancha...": "Hairdresser, office, court...",
    "Poné un nombre.": "Enter a name.",
    "Poné una categoría.": "Enter a category.",
    "Por ahora este negocio no toma reservas online. Escribile o llamá para pedir un turno.": "This business isn't taking online bookings for now. Message or call them to book.",
    "Por ahora {0} no toma reservas online. Escribile o llamá para pedir un turno.": "{0} isn't taking online bookings for now. Message or call them to book.",
    "Por medio de pago": "By payment method",
    "Por profesional": "By professional",
    "Presentación": "Introduction",
    "Programados": "Scheduled",
    "Propinas": "Tips",
    "Quitado": "Removed",
    "Quitado de la lista": "Removed from the list",
    "Reservas online": "Online bookings",
    "Reservas online abiertas": "Online bookings open",
    "Reservas online pausadas": "Online bookings paused",
    "Reseña oculta": "Review hidden",
    "Reseña visible": "Review visible",
    "Respuesta guardada": "Reply saved",
    "Respuesta quitada": "Reply removed",
    "Respuesta:": "Reply:",
    "Revisá el monto.": "Check the amount.",
    "Rol": "Role",
    "Sin días libres cargados.": "No days off added.",
    "Sin hora, toma el día entero.": "Without a time, it takes the whole day.",
    "Sueldos": "Salaries",
    "Sumar a alguien": "Add someone",
    "Todavía no hay reseñas. Después de cada turno atendido, el cliente recibe el pedido (simulado).": "No reviews yet. After each attended booking, the customer gets the request (simulated).",
    "Tomar reservas online": "Take online bookings",
    "Tu respuesta, se ve en tu página": "Your reply, shown on your page",
    "Un profesional, un consultorio o una cancha: lo que se reserva.": "A professional, an office or a court: whatever gets booked.",
    "Unas palabras para tu página (opcional)": "A few words for your page (optional)",
    "Vacaciones, trámite...": "Holidays, an errand...",
    "Ver el día": "See the day",
    "en el local": "at the business",
    "entró en total": "came in",
    "gastos": "expenses",
    "online": "online",
    "promedio": "average",
    "propinas": "tips",
    "reseñas visibles": "visible reviews",
    "resultado": "result",
    "sin respuesta": "without a reply",
    "y": "and",
    "{0} agregado. Asignale servicios desde la app.": "{0} added. Assign services from the app.",
    "{0} de propina": "{0} tip",
    "Efectivo": "Cash",
    "Transferencia": "Transfer",
    "Tarjeta": "Card",
    "Otro medio": "Other method",
    "Online": "Online",
    "Turno reservado": "Booking made",
    "Pedido de turno": "Booking request",
    "Turno confirmado": "Booking confirmed",
    "Pedido de seña": "Deposit request",
    "Recordatorio": "Reminder",
    "Turno cambiado": "Booking moved",
    "Turno cancelado": "Booking cancelled",
    "Pedido rechazado": "Request declined",
    "Lugar libre": "Spot open",
    "Pedido de reseña": "Review request",
    "Fidelidad": "Loyalty",
    "Campaña": "Campaign",
    "Invitación a volver": "Come-back invitation",
    "Cumpleaños": "Birthday",
    "Aviso de seña": "Deposit notice",
    "Programado": "Scheduled",
    "Enviado": "Sent",
    "Reemplazado": "Replaced",
    "No se mandó": "Not sent",
    "Total": "Total",
    "Total {0}": "Total {0}",
    " A la venta": " For sale",
    " Color propio para tu página": " Your own color for your page",
    " Confirmo cada pedido antes de que quede reservado": " I confirm each request before it's booked",
    " Cuento stock": " Track stock",
    "0 no manda recordatorio.": "0 sends no reminder.",
    "0 no pone límite.": "0 sets no limit.",
    "A quiénes": "Who to",
    "Activar": "Turn on",
    "Actividad": "Activity",
    "Activo": "On",
    "Agregar producto": "Add product",
    "Agregar un producto": "Add a product",
    "Al día siguiente se abren solas. Vacío: hasta que las abras vos.": "They open by themselves the next day. Empty: until you open them.",
    "Alguien que ya no está": "Someone no longer on the team",
    "Anticipación mínima (horas)": "Minimum notice (hours)",
    "Anticipación mínima en horas": "Minimum notice in hours",
    "Apagado": "Off",
    "Apagar": "Turn off",
    "Campaña enviada (simulada)": "Campaign sent (simulated)",
    "Campañas": "Campaigns",
    "Cancelar o cambiar hasta (horas antes)": "Cancel or change up to (hours before)",
    "Cantidad": "Quantity",
    "Cargar venta": "Record sale",
    "Color de tu página": "Your page's color",
    "Crear cupón": "Create coupon",
    "Crear gift card": "Create gift card",
    "Cupones": "Coupons",
    "Cupón creado": "Coupon created",
    "Código": "Code",
    "Datos del negocio": "Business details",
    "Datos guardados": "Details saved",
    "Del {0} al {1}": "From {0} to {1}",
    "Descripción": "Description",
    "Descuento (% o $)": "Discount (% or $)",
    "Después el horario se libera.": "After that the time is freed.",
    "Dirección": "Address",
    "Día": "Day",
    "Días para adelante": "Days ahead",
    "El cliente escribe el código al reservar y el descuento sale del precio.": "The customer types the code when booking and the discount comes off the price.",
    "El código lleva de 3 a 30 letras, números o guiones.": "The code has 3 to 30 letters, numbers or hyphens.",
    "Elegí el día.": "Pick the day.",
    "Enviadas": "Sent",
    "Enviar campaña": "Send campaign",
    "Escribí el mensaje.": "Write the message.",
    "Ese día vale este horario en lugar del de siempre.": "That day these hours replace the usual ones.",
    "Esta semana": "This week",
    "Etiqueta": "Tag",
    "Gift card creada": "Gift card created",
    "Gift card de {0}": "Gift card from {0}",
    "Gift cards": "Gift cards",
    "Guardar horario especial": "Save special hours",
    "Guardar reglas": "Save rules",
    "Hasta cuándo se puede reservar.": "How far ahead people can book.",
    "Hola {nombre}, esta semana tenés 10% en todos los servicios.": "Hi {nombre}, this week you get 10% off every service.",
    "Horario especial guardado": "Special hours saved",
    "Horarios especiales por fecha": "Special hours by date",
    "La actividad del equipo la ve el dueño del negocio.": "The business owner sees the team's activity.",
    "Las promociones las maneja el dueño del negocio.": "The business owner handles promotions.",
    "Le llega a 1 cliente.": "It reaches 1 customer.",
    "Le llega a {0} clientes.": "It reaches {0} customers.",
    "Lo que ven tus clientes en tu página.": "What your customers see on your page.",
    "Lo que vendés en el local. Las ventas se cargan en la caja y entran en el resultado del día.": "What you sell at the business. Sales go in the cash page and count in the day's result.",
    "Mensaje": "Message",
    "Mensaje ({nombre} se cambia por el nombre)": "Message ({nombre} becomes the name)",
    "Minutos para pagar la seña": "Minutes to pay the deposit",
    "Monto fijo": "Fixed amount",
    "Nadie hizo cambios en estos días.": "Nobody made changes these days.",
    "Nadie reserva con menos tiempo que esto.": "Nobody books with less time than this.",
    "No hay cupones.": "No coupons.",
    "No hay gift cards.": "No gift cards.",
    "No hay productos a la venta. Cargalos en Productos.": "No products for sale. Add them in Products.",
    "No se vendieron productos este día.": "No products sold this day.",
    "Nombre del negocio": "Business name",
    "Nombre del producto": "Product name",
    "Opcional": "Optional",
    "Para quién": "For whom",
    "Para quién (opcional)": "For whom (optional)",
    "Pausadas hasta el {0}: tu página lo avisa y al día siguiente se abren solas. Vos seguís cargando turnos desde el panel o la app.": "Paused until {0}: your page says so and they open by themselves the next day. You can still add bookings from the panel or the app.",
    "Pausar hasta (opcional)": "Pause until (optional)",
    "Porcentaje": "Percentage",
    "Producto": "Product",
    "Producto agregado": "Product added",
    "Productos": "Products",
    "Productos vendidos": "Products sold",
    "Promos": "Promos",
    "Quedan {0}": "{0} left",
    "Quién": "Who",
    "Quién del equipo cargó, cambió o cobró cada turno desde el panel.": "Who on the team added, changed or took payment for each booking in the panel.",
    "Recordatorio (horas antes)": "Reminder (hours before)",
    "Reglas guardadas": "Rules saved",
    "Reglas para reservar": "Booking rules",
    "Revisá el descuento.": "Check the discount.",
    "Revisá el stock.": "Check the stock.",
    "Revisá la cantidad.": "Check the quantity.",
    "Revisá los números.": "Check the numbers.",
    "Saldo {0} de {1}": "Balance {0} of {1}",
    "Semana anterior": "Previous week",
    "Semana siguiente": "Next week",
    "Shampoo, pelotas, agua...": "Shampoo, balls, water...",
    "Simuladas: no le llegan a nadie todavía. Solo van a clientes que aceptan promociones.": "Simulated: nobody gets them yet. They only go to customers who accept promotions.",
    "Sin horarios especiales.": "No special hours.",
    "Sin límite": "No limit",
    "Sin stock": "Out of stock",
    "Sin venir hace (días)": "Not seen for (days)",
    "Stock": "Stock",
    "Stock de {0}": "Stock of {0}",
    "Te regalo {0} en {1}. Código: {2}. Reservá en {3}": "A gift of {0} at {1}. Code: {2}. Book at {3}",
    "Tipo": "Type",
    "Todavía no cargaste productos.": "You haven't added products yet.",
    "Todos los que aceptan promociones": "Everyone who accepts promotions",
    "Turnos por persona a la vez": "Bookings per person at once",
    "Un código con saldo para regalar. Se usa al reservar y paga la seña o el turno.": "A code with a balance to give away. It's used when booking and pays the deposit or the booking.",
    "Usos": "Uses",
    "Vacío: no cuento stock": "Empty: no stock tracking",
    "Vale hasta": "Valid until",
    "Vale hasta (opcional)": "Valid until (optional)",
    "Vence": "Expires",
    "Vence (opcional)": "Expires (optional)",
    "Vender un producto": "Sell a product",
    "Venta cargada": "Sale recorded",
    "Ver a cuántos llega": "See how many it reaches",
    "Vuelve al horario de siempre": "Back to the usual hours",
    "cerrado": "closed",
    "hasta el {0}": "until {0}",
    "pasó al {0} {1}": "moved to {0} {1}",
    "quedan {0}": "{0} left",
    "turno del {0} {1}": "booking on {0} {1}",
    "vence el {0}": "expires {0}",
    "{0} activo": "{0} on",
    "{0} apagado": "{0} off",
    "{0} de descuento": "{0} off",
    "{0} de {1} usos": "{0} of {1} uses",
    "{0} no toma reservas online hasta el {1}. Escribile o llamá para pedir un turno.": "{0} isn't taking online bookings until {1}. Message or call them to book.",
    "{0} usos": "{0} uses",
    "{0}% de descuento": "{0}% off",
    "Cargó un turno": "Added a booking",
    "Cargó un turno fijo": "Added a weekly booking",
    "Canceló un turno fijo": "Cancelled a weekly booking",
    "Cambió el estado": "Changed the status",
    "Cambió el horario": "Changed the time",
    "Escribió una nota": "Wrote a note",
    "Cobró": "Took payment",
    "Deshizo un cobro": "Undid a payment",
    "por confirmar": "to confirm",
    "esperando la seña": "waiting for the deposit",
    "confirmado": "confirmed",
    "cancelado": "cancelled",
    "vencido": "expired",
    "atendido": "attended",
    "no vino": "no-show",
    " Color en la agenda": " Color on the agenda",
    " Obligatoria": " Required",
    "+{0} min": "+{0} min",
    "Agregar extra": "Add extra",
    "Archivo CSV": "CSV file",
    "Bajar clientes (CSV)": "Download customers (CSV)",
    "Bono creado": "Package created",
    "Bonos de sesiones": "Session packages",
    "Color en la agenda": "Color on the agenda",
    "Con columnas nombre y telefono; email, etiquetas y notas son opcionales. Un teléfono que ya está actualiza a ese cliente.": "With nombre and telefono columns; email, etiquetas and notas are optional. A phone already there updates that customer.",
    "Cortes, color, clases...": "Cuts, color, classes...",
    "Crear bono": "Create package",
    "Crear regla": "Create rule",
    "Crear servicio": "Create service",
    "Cualquier servicio": "Any service",
    "Cumpleaños que vienen": "Upcoming birthdays",
    "Duplicar": "Duplicate",
    "Duración (minutos)": "Length (minutes)",
    "Días para usarlo": "Days to use it",
    "El cliente paga varias sesiones juntas y las usa al reservar. Se venden desde el cliente en la app.": "The customer pays several sessions at once and uses them when booking. They're sold from the customer in the app.",
    "El porcentaje va de -90 a 200, sin el 0.": "The percentage goes from -90 to 200, not 0.",
    "Elegí al menos un día.": "Pick at least one day.",
    "Elegí quién da el servicio.": "Pick who gives the service.",
    "Elegí un archivo o pegá las filas.": "Pick a file or paste the rows.",
    "En {0} días": "In {0} days",
    "Extra": "Extra",
    "Extra agregado": "Extra added",
    "Extras": "Extras",
    "Filas CSV": "CSV rows",
    "Guardar servicio": "Save service",
    "Hace más de 60 días que no vienen": "Haven't come in over 60 days",
    "Hasta 10 preguntas.": "Up to 10 questions.",
    "Hasta {0} personas": "Up to {0} people",
    "Hola {0}, hace mucho que no te vemos en {1}. Reservá tu próximo turno en {2}": "Hi {0}, we haven't seen you at {1} in a while. Book your next visit at {2}",
    "Importar clientes": "Import customers",
    "Importar o bajar clientes": "Import or download customers",
    "Indicaciones para el cliente": "Instructions for the customer",
    "Invitar a volver": "Invite back",
    "La duración va de 5 a 1440 minutos.": "The length goes from 5 to 1440 minutes.",
    "La seña en porcentaje va de 1 a 100.": "A percentage deposit goes from 1 to 100.",
    "Lavado, barba, alquiler de paleta...": "Wash, beard, paddle rental...",
    "Lo que el cliente puede sumar al reservar.": "What the customer can add when booking.",
    "Mañanas más baratas": "Cheaper mornings",
    "Minutos": "Minutes",
    "Minutos que suma": "Minutes it adds",
    "No hay bonos.": "No packages.",
    "No hay reglas de precio.": "No price rules.",
    "Nombre de la regla": "Rule name",
    "Nombre del bono": "Package name",
    "Nombre del extra": "Extra's name",
    "Nombre del servicio": "Service name",
    "Nuevo servicio": "New service",
    "Pack 4 clases": "4-class pack",
    "Para qué servicio": "For which service",
    "Pausa después (minutos)": "Break after (minutes)",
    "Personas a la vez": "People at once",
    "Porcentaje (negativo baja)": "Percentage (negative lowers)",
    "Porcentaje del precio": "Percentage of the price",
    "Precio del bono": "Package price",
    "Precio del extra": "Extra's price",
    "Precios por horario": "Prices by time",
    "Preguntas al reservar": "Questions when booking",
    "Quién lo da": "Who gives it",
    "Regla creada": "Rule created",
    "Revisá la seña.": "Check the deposit.",
    "Saludar": "Send greeting",
    "Servicio creado": "Service created",
    "Servicio duplicado": "Service duplicated",
    "Sesiones": "Sessions",
    "Seña": "Deposit",
    "Sin extras.": "No extras.",
    "Solo desde el panel": "Panel only",
    "Todavía no hay servicios.": "No services yet.",
    "Todos los servicios": "All services",
    "Un porcentaje más o menos según el día y la hora del turno. La página muestra el precio que corresponde.": "A percentage up or down by the booking's day and time. The page shows the right price.",
    "Valor de la seña": "Deposit value",
    "Valor de la seña (% o $)": "Deposit value (% or $)",
    "Vení con el pelo limpio, traé ropa cómoda...": "Come with clean hair, bring comfortable clothes...",
    "cualquier servicio": "any service",
    "todos los servicios": "all services",
    "{0} días": "{0} days",
    "{0} nuevos, {1} actualizados, {2} filas salteadas.": "{0} new, {1} updated, {2} rows skipped.",
    "{0} sesiones": "{0} sessions",
    "¡Feliz cumpleaños, {0}! Te saluda {1}.": "Happy birthday, {0}! From {1}.",
    "¿Tenés alguna alergia?": "Any allergies?",
    " Cerrar el día para que nadie reserve": " Close the day so nobody books",
    "1 turno cancelado": "1 booking cancelled",
    "1 turno online nuevo desde tu última visita": "1 new online booking since your last visit",
    "Almuerzo, trámite...": "Lunch, an errand...",
    "Avisar a todos": "Tell everyone",
    "Aviso a todos los del día": "A notice to everyone that day",
    "Aviso enviado a 1 cliente (simulado)": "Notice sent to 1 customer (simulated)",
    "Aviso enviado a {0} clientes (simulado)": "Notice sent to {0} customers (simulated)",
    "Aviso para los clientes del día": "Notice for the day's customers",
    "Bloquear": "Block",
    "Bloquear un rato": "Block a while",
    "Cancela cada turno activo, avisa a los clientes y marca las señas pagadas para devolver.": "Cancels each active booking, tells the customers and marks paid deposits to give back.",
    "Cancelar el día": "Cancel the day",
    "Cancelar todo el día": "Cancel the whole day",
    "Compartir los horarios libres": "Share the free times",
    "Confirmar los de mañana": "Confirm tomorrow's",
    "Corte de luz, enfermedad...": "Power cut, illness...",
    "En una lista": "In one list",
    "Enviar a todos": "Send to everyone",
    "Guardada": "Saved",
    "Hola {0}, te esperamos mañana a las {1} para {2} en {3}. ¿Confirmás?": "Hi {0}, we're expecting you tomorrow at {1} for {2} at {3}. Can you confirm?",
    "Horarios libres": "Free times",
    "Le llega a cada cliente con turno este día. Simulado.": "Each customer booked this day gets it. Simulated.",
    "Link de {0}": "{0}'s link",
    "Los de mañana sin confirmar": "Tomorrow's not yet confirmed",
    "Motivo (lo ven los clientes)": "Reason (customers see it)",
    "No hay servicios online.": "No online services.",
    "No quedan horarios libres para ese servicio este día.": "No free times left for that service this day.",
    "Nota del día": "Note for the day",
    "Nota del día para el equipo: quién cubre, una entrega...": "Note for the team: who covers, a delivery...",
    "Nota quitada": "Note removed",
    "Pedir confirmación": "Ask to confirm",
    "Profesional": "Professional",
    "Rato bloqueado": "Time blocked",
    "Sin nota": "No note",
    "Sin turnos.": "No bookings.",
    "Tiene nota del día": "Has a note",
    "Todos los de mañana ya confirmaron, o no hay turnos.": "Everyone tomorrow already confirmed, or there are no bookings.",
    "Turnos con {0}": "Bookings with {0}",
    "Turnos con {0}.": "Bookings with {0}.",
    "Vamos 20 minutos atrasados, perdón.": "We're running 20 minutes late, sorry.",
    "Ver todos los profesionales": "See all professionals",
    "{0} me quedan lugares para {1}: {2}. Reservá en {3}": "{0} I still have spots for {1}: {2}. Book at {3}",
    "{0} turnos cancelados": "{0} bookings cancelled",
    "{0} turnos online nuevos desde tu última visita": "{0} new online bookings since your last visit",
    "¿Cancelar todos los turnos del {0}? A cada cliente le llega el aviso (simulado).": "Cancel every booking on {0}? Each customer gets the notice (simulated).",
    "Aviso del día": "Notice for the day",
    " Avisar a los clientes (simulado)": " Tell the customers (simulated)",
    "1 cliente parece repetido": "1 customer looks repeated",
    "1 turno en el mes": "1 booking this month",
    "A": "To",
    "Agregar respuesta": "Add reply",
    "Arqueo de caja": "Cash count",
    "Caja cerrada": "Cash closed",
    "Cambio al abrir": "Change at opening",
    "Cerrar la caja": "Close the cash",
    "Clientes juntados": "Customers joined",
    "Contar de nuevo": "Count again",
    "De": "From",
    "De dónde vienen los turnos": "Where bookings come from",
    "Debería haber": "Should be there",
    "Efectivo contado": "Cash counted",
    "Elegí dos profesionales distintos.": "Pick two different professionals.",
    "Entró en efectivo {0} con propinas y salió {1} en gastos.": "{0} came in as cash with tips and {1} went out in expenses.",
    "Faltan {0}.": "{0} short.",
    "Guardar respuestas": "Save replies",
    "Hasta 10 respuestas.": "Up to 10 replies.",
    "Juntar": "Join",
    "La caja cierra justa.": "The cash adds up exactly.",
    "Lista de precios": "Price list",
    "Mensaje del turno": "Booking message",
    "Mensajes que mandás seguido, listos en el botón de WhatsApp de cada turno. {nombre}, {dia} y {hora} se completan solos.": "Messages you send often, ready in each booking's WhatsApp button. {nombre}, {dia} and {hora} fill in by themselves.",
    "Nota": "Note",
    "Nota del arqueo": "Cash count note",
    "Pasa cada turno del día que el otro pueda tomar: que haga el servicio y esté libre a esa hora.": "Moves each booking of the day the other can take: they do the service and are free then.",
    "Pasar a otro profesional": "Move to another professional",
    "Pasar los turnos": "Move the bookings",
    "Pasar los turnos a otro profesional": "Move the bookings to another professional",
    "Pasé {0} turnos.": "Moved {0} bookings.",
    "Pasé {0} turnos; {1} quedaron porque el otro está ocupado o no hace ese servicio.": "Moved {0} bookings; {1} stayed because the other is busy or doesn't do that service.",
    "Precios": "Prices",
    "Precios de {0}": "{0}'s prices",
    "Reservá en {0}": "Book at {0}",
    "Respuesta rápida {0}": "Quick reply {0}",
    "Respuestas guardadas": "Replies saved",
    "Respuestas rápidas": "Quick replies",
    "Sobran {0}.": "{0} over.",
    "Todavía no hay respuestas rápidas.": "No quick replies yet.",
    "Ver el mes": "See the month",
    "mismo nombre": "same name",
    "mismo teléfono": "same phone",
    "y {0} · {1}": "and {0} · {1}",
    "{0} clientes parecen repetidos": "{0} customers look repeated",
    "{0} online y {1} desde el panel": "{0} online and {1} from the panel",
    "{0} turnos en el mes": "{0} bookings this month",
    "{0}% online": "{0}% online",
    "{0}: {1} turnos": "{0}: {1} bookings",
    "¿Juntar a {0} con {1}? Sus turnos, notas y etiquetas pasan a {1}.": "Join {0} with {1}? Their bookings, notes and tags go to {1}.",
    "1 día": "1 day",
    "Cumple años": "Birthday",
    "Gastos por categoría": "Expenses by category",
    "Motivos de cancelación": "Cancellation reasons",
    "Primera vez": "First time",
    "Sin motivo": "No reason",
    "Turnos por día de la semana": "Bookings by weekday",
    "Visita {0}": "Visit {0}",
    "reservan con anticipación": "booked ahead",
    "ticket promedio": "average ticket",
    "{0} h": "{0} h",
    "{0} unidades": "{0} units",
    "Por confirmar": "To confirm",
    "Confirmados": "Confirmed",
    "No vinieron": "Didn't come",
    "Cancelados": "Cancelled",
    "Aceptamos: {0}": "We accept: {0}",
    "Avisar": "Remind",
    "Avisar cuando queden": "Warn when there are",
    "Año anterior": "Previous year",
    "Año siguiente": "Next year",
    "Bonos por vencer": "Packages about to expire",
    "Consultá cuánto le queda a tu gift card.": "Check what your gift card has left.",
    "Código de la gift card": "Gift card code",
    "El año {0}": "The year {0}",
    "El sitio web tiene que empezar con https://": "The website has to start with https://",
    "Escribí el código.": "Type the code.",
    "Esta gift card ya no se puede usar.": "This gift card can't be used anymore.",
    "Etiqueta cambiada en {0} clientes": "Tag changed on {0} customers",
    "Etiqueta quitada de {0} clientes": "Tag removed from {0} customers",
    "Gift card": "Gift card",
    "Historial": "History",
    "Hola {0}, te quedan {1} sesiones de {2} y vencen el {3}. ¿Reservamos?": "Hi {0}, you have {1} sessions left of {2} and they expire on {3}. Shall we book?",
    "Les quedan sesiones y vencen en las próximas dos semanas.": "They have sessions left and expire in the next two weeks.",
    "Los más nuevos": "Newest",
    "Medios de pago que aceptás": "Payment methods you accept",
    "Mensaje frenado": "Message stopped",
    "Más gastaron": "Spent the most",
    "Más visitas": "Most visits",
    "No encontramos una gift card con ese código.": "We didn't find a gift card with that code.",
    "No mandar": "Don't send",
    "No tiene turnos por venir.": "No upcoming bookings.",
    "Nuevo nombre de la etiqueta": "New tag name",
    "Ordenar": "Sort",
    "Por acabarse: {0}.": "Running out: {0}.",
    "Por nombre": "By name",
    "Próximos turnos": "Upcoming bookings",
    "Quitar a todos": "Remove from all",
    "Renombrar": "Rename",
    "Saldo de gift card": "Gift card balance",
    "Saldo: {0}": "Balance: {0}",
    "Sitio web": "Website",
    "Todavía no tiene historial.": "No history yet.",
    "Usala al reservar.": "Use it when booking.",
    "Vale hasta el {0}. Usala al reservar.": "Valid until {0}. Use it when booking.",
    "Ver productos": "See products",
    "Ver saldo": "Check balance",
    "Verde: lo que entró por turnos atendidos. Gris: gastos.": "Green: what came in from attended bookings. Grey: expenses.",
    "canceló": "cancelled",
    "cumple el {0}": "birthday {0}",
    "faltó": "missed",
    "gastó": "spent",
    "usuario de la página": "page user name",
    "vino": "came",
    "{0} turnos": "{0} bookings",
    "{0} · {1} sesiones · vence el {2}": "{0} · {1} sessions · expires {2}",
    "¿Quitar la etiqueta {0} de todos los clientes?": "Remove the tag {0} from every customer?",
    "Última visita": "Last visit",
    "‹ Todos los clientes": "‹ All customers",
    " Gasto fijo: se repite todos los meses": " Fixed expense: repeats every month",
    "Bajar esta lista (CSV)": "Download this list (CSV)",
    "Bajar este resumen (CSV)": "Download this summary (CSV)",
    "Bajar {0}": "Move {0} down",
    "Clientes nuevos": "New customers",
    "Compartir este servicio": "Share this service",
    "Copiar los gastos fijos del mes pasado": "Copy last month's fixed expenses",
    "Copié {0} gastos fijos del mes pasado": "Copied {0} fixed expenses from last month",
    "Dato": "Item",
    "Desde el panel": "From the panel",
    "El más pedido": "Most booked",
    "Faltas": "No-shows",
    "Faltó": "Missed",
    "Gastó": "Spent",
    "Los gastos fijos del mes pasado ya estaban": "Last month's fixed expenses were already there",
    "Orden guardado": "Order saved",
    "Señas": "Deposits",
    "Solo mis turnos": "Only my bookings",
    "Subir {0}": "Move {0} up",
    "Suele pedir {0}": "Usually books {0}",
    "Ticket promedio": "Average ticket",
    "Valor": "Value",
    "Vino": "Came",
    "con {0}": "with {0}",
    "fijo": "fixed",
    "viene cada {0} días más o menos": "comes about every {0} days",
    "App de Turnos": "Turnos app",
    "Bajar la actividad (CSV)": "Download the activity (CSV)",
    "Bajar todos los datos (JSON)": "Download all the data (JSON)",
    "Cambiar la contraseña": "Change the password",
    "Cerrar las otras sesiones": "Sign out the other sessions",
    "Cerré 1 sesión": "Signed out 1 session",
    "Cerré {0} sesiones": "Signed out {0} sessions",
    "Cliente": "Customer",
    "Contraseña actual": "Current password",
    "Contraseña cambiada. Cerramos tus otras sesiones.": "Password changed. Your other sessions were signed out.",
    "Contraseña nueva": "New password",
    "Cuándo": "When",
    "Desde el {0}": "Since {0}",
    "Dónde está abierta tu cuenta": "Where your account is signed in",
    "Esta sesión": "This session",
    "Filtrar reseñas": "Filter reviews",
    "La contraseña nueva tiene que tener 10 caracteres o más.": "The new password needs 10 characters or more.",
    "Las contraseñas nuevas no coinciden.": "The new passwords don't match.",
    "Marcar atendidos los que ya pasaron": "Mark the finished ones attended",
    "Marqué {0} turnos como atendidos": "Marked {0} bookings attended",
    "Mi cuenta": "My account",
    "No hay reseñas con ese filtro.": "No reviews with that filter.",
    "No quedaban turnos confirmados que ya pasaran": "No confirmed bookings had finished",
    "Otro dispositivo": "Another device",
    "Qué": "What",
    "Repetí la contraseña nueva": "Repeat the new password",
    "Sin respuesta": "Unanswered",
    "Todas": "All",
    "Todavía no hay reseñas.": "No reviews yet.",
    "Un archivo con todo lo que guarda Turnos de tu negocio: servicios, equipo, clientes, turnos, gastos y productos.": "A file with everything Turnos keeps for your business: services, team, customers, bookings, expenses and products.",
    "Ver las {0} reseñas": "See all {0} reviews",
    "Ver más": "See more",
    " También el precio de cada profesional": " Each professional's price too",
    "0 no pone límite. Desde el panel podés dar más.": "0 sets no limit. From the panel you can book more.",
    "A {0}": "To {0}",
    "Cambiar precios": "Change prices",
    "Clientes nuevos en el año: {0}": "New customers this year: {0}",
    "Con tus palabras: para qué usás el nombre y el teléfono de tus clientes. Tu página la muestra en su propia sección. Vacío no muestra nada.": "In your own words: what you use your customers' name and phone for. Your page shows it in its own section. Empty shows nothing.",
    "Cómo usamos tus datos": "How we use your data",
    "Después, online solo se reserva desde mañana. Vacío no corta.": "After that, online bookings start from tomorrow. Empty never closes.",
    "El precio anterior tiene que ser mayor que el precio.": "The previous price has to be higher than the price.",
    "Guardar política": "Save policy",
    "Oferta": "Offer",
    "Política de privacidad": "Privacy policy",
    "Política guardada": "Policy saved",
    "Por ejemplo 2, para el mismo día. 0 no manda otro.": "For example 2, for the same day. 0 sends no other.",
    "Por ejemplo: hay estacionamiento enfrente.": "For example: there's parking across the street.",
    "Por ejemplo: traé ropa cómoda.": "For example: wear comfortable clothes.",
    "Precio anterior (oferta)": "Previous price (offer)",
    "Precios cambiados": "Prices changed",
    "Privacidad": "Privacy",
    "Qué servicios": "Which services",
    "Redondear": "Round",
    "Revisá el porcentaje.": "Check the percent.",
    "Revisá el precio anterior.": "Check the previous price.",
    "Se suma al final de cada recordatorio.": "Added at the end of every reminder.",
    "Se suma al mensaje que confirma el turno.": "Added to the message that confirms the booking.",
    "Se ve tachado al lado del precio, como oferta.": "It shows crossed out next to the price, as an offer.",
    "Segundo recordatorio (horas antes)": "Second reminder (hours before)",
    "Sin redondear": "No rounding",
    "Subir o bajar precios": "Raise or lower prices",
    "Texto al confirmar": "Text on confirmation",
    "Texto en el recordatorio": "Text in the reminder",
    "Todos de una vez, por porcentaje. Con menos de 0 bajan.": "All at once, by a percent. Below 0 they go down.",
    "Turnos online por día": "Online bookings per day",
    "Turnos para hoy hasta las": "Same-day bookings until",
    "Vacío: sin oferta": "Empty: no offer",
    "Ver": "See",
    "{0} clientes nuevos": "{0} new customers",
    "{0} no escribió todavía su política de privacidad.": "{0} hasn't written its privacy policy yet.",
    "{0} servicios. Por ejemplo {1}: de {2} a {3}.": "{0} services. For example {1}: from {2} to {3}.",
    "¿Cambiar los precios {0}%? Los turnos ya reservados no cambian.": "Change the prices {0}%? Bookings already made don't change.",
    " A domicilio: pedir la dirección del cliente al reservar": " At the customer's place: ask for their address when booking",
    " Pedir email al reservar": " Ask for an email when booking",
    " Preguntar cómo nos conocieron (opcional para el cliente)": " Ask how they heard of us (optional for the customer)",
    " Preguntar el cumpleaños (opcional para el cliente)": " Ask their birthday (optional for the customer)",
    " Solo para clientes que ya vinieron": " Only for customers who already came",
    "A domicilio": "At your place",
    "A domicilio: ": "At the customer's place: ",
    "CUIT o número fiscal": "Tax number",
    "CUIT o número fiscal: {0}": "Tax number: {0}",
    "Cambios de horario por turno": "Time changes per booking",
    "Cuántas veces el cliente lo cambia con su link. 0 no pone límite.": "How many times the customer can change it with their link. 0 sets no limit.",
    "Cómo los conocieron": "How they heard of you",
    "Dirección donde te atendemos": "Address where we see you",
    "El link tiene que empezar con https://": "The link has to start with https://",
    "Elegí una opción": "Pick one",
    "Entrar a la videollamada": "Join the video call",
    "Es por videollamada. ": "It's a video call. ",
    "Es por videollamada: el link te llega con la reserva.": "It's a video call: the link comes with your booking.",
    "Falta la dirección": "The address is missing",
    "Falta tu email": "Your email is missing",
    "Foto de portada (link)": "Cover picture (link)",
    "Link de videollamada": "Video call link",
    "Lo cambió 1 vez": "Changed once",
    "Lo cambió {0} veces": "Changed {0} times",
    "Me lo recomendaron": "Someone recommended it",
    "Nos conoció: {0}": "Heard of us: {0}",
    "Otro": "Other",
    "Para quienes ya vinieron": "For returning customers",
    "Para un servicio online: el cliente lo recibe al reservar. Vacío es en persona.": "For an online service: the customer gets it when booking. Empty is in person.",
    "Pasé por la puerta": "I walked by",
    "Por ejemplo: cuando quieras, reservá otro día.": "For example: book another day whenever you like.",
    "Por videollamada": "By video call",
    "Sale en los comprobantes.": "It shows on receipts.",
    "Se suma al aviso de que el turno se canceló.": "Added to the message that the booking was cancelled.",
    "Solo el día y el mes, para saludarte.": "Only the day and month, to greet you.",
    "Solo para clientes que ya vinieron.": "Only for customers who already came.",
    "Te atendemos en: {0}": "We see you at: {0}",
    "Te quedan {0} cambios de horario.": "You have {0} time changes left.",
    "Texto al cancelar": "Text on cancellation",
    "Tu cumpleaños (opcional)": "Your birthday (optional)",
    "Una imagen publicada en internet, con https. Se ve arriba de tu página.": "A picture online, with https. It shows at the top of your page.",
    "Vamos a tu domicilio: escribí la dirección en tus datos.": "We come to you: write the address in your details.",
    "Ya no se puede cambiar de horario, solo cancelar.": "It can't change time anymore, only be cancelled.",
    "¿Cómo nos conociste? (opcional)": "How did you hear of us? (optional)",
    "Este servicio es para clientes que ya vinieron. Elegí otro servicio.": "This service is for returning customers. Pick another service.",
    "Ya cambiaste este turno las veces que permite el negocio.": "You already changed this booking as many times as the business allows.",
    "El negocio pide un email para reservar.": "The business needs an email to book.",
    "Escribí la dirección donde te atendemos.": "Write the address where we see you.",
    " Aviso de llegada en la puerta: ": " Arrival screen at the door: ",
    " Confirmo yo cada reserva de este servicio": " I accept each booking of this service myself",
    " Seña solo la primera vez: quien ya vino reserva sin seña": " Deposit only the first time: returning customers book without one",
    " Ya pasó el plazo de devolución: la seña no se devuelve.": " The refund deadline has passed: the deposit isn't given back.",
    "Aparecen como botones en la nota de cada turno, para no escribir siempre lo mismo.": "They show as buttons on each booking's note, so you don't type the same thing every time.",
    "Avisar que llegué": "I'm here",
    "Devolver la seña hasta (horas antes)": "Refund the deposit until (hours before)",
    "Escribí el teléfono con el que reservaste": "Type the phone you booked with",
    "Este negocio no usa el aviso de llegada en la puerta.": "This business doesn't use the arrival screen.",
    "Frases guardadas": "Phrases saved",
    "Frases para la nota interna": "Phrases for the internal note",
    "Guardar frases": "Save phrases",
    "Hasta 12 frases.": "Up to 12 phrases.",
    "Llegué": "I'm here",
    "Los que más faltaron": "Who missed the most",
    "No encontramos un turno para ahora con ese teléfono. Avisale a alguien del equipo.": "We found no booking for now with that phone. Let someone on the team know.",
    "Por cobrar": "To collect",
    "Por ejemplo: ¡Gracias por elegirnos!": "For example: thanks for choosing us!",
    "Se suma a la primera confirmación de quien reserva por primera vez.": "Added to the first confirmation of someone booking for the first time.",
    "Si cancela más tarde, la seña queda para el negocio. 0 siempre la devuelve.": "Cancelling later, the business keeps the deposit. 0 always refunds it.",
    "Sin seña si ya viniste": "No deposit if you came before",
    "Texto para clientes nuevos": "Text for new customers",
    "Tu teléfono": "Your phone",
    "Turnos atendidos que quedaron sin pagar del todo, de los últimos 6 meses.": "Attended bookings not fully paid, from the last 6 months.",
    "Una por línea, por ejemplo: Pagó con transferencia": "One per line, for example: Paid by transfer",
    "abrí esta página en una tablet en la entrada": "open this page on a tablet at the entrance",
    "cancelados a último momento": "cancelled at the last minute",
    "menos de 24 h antes": "less than 24 h before",
    "{0} con {1}, a las {2}.": "{0} with {1}, at {2}.",
    "¡Hola {0}! Ya avisamos que llegaste.": "Hi {0}! We let them know you're here.",
    "¿Tenés turno? Avisá que llegaste.": "Have a booking? Let us know you're here.",
    " La nota es obligatoria": " The note is required",
    " Preguntar para quién es (un hijo, una mascota)": " Ask who it's for (a child, a pet)",
    " Solo para la primera visita": " Only for a first visit",
    " Un turno por día por cliente": " One booking a day per customer",
    " Una vez por cliente": " Once per customer",
    "(opcional)": "(optional)",
    "Botones al cobrar, separados por coma.": "Buttons when charging, separated by commas.",
    "Cliente frecuente": "Regular customer",
    "Cliente frecuente desde (visitas)": "Regular customer from (visits)",
    "Cobrado {0}": "Charged {0}",
    "Cobrar": "Charge",
    "Cobrar {0}": "Charge {0}",
    "El cliente elige uno al cancelar. Vacío le pide que lo escriba.": "The customer picks one when cancelling. Empty asks them to write it.",
    "Falta la nota": "The note is missing",
    "Hasta 8 motivos.": "Up to 8 reasons.",
    "La agenda lo marca. 0 no marca a nadie.": "The agenda tags them. 0 tags nobody.",
    "Las propinas van de 1 a 100%, hasta 5.": "Tips go from 1 to 100%, up to 5.",
    "Motivo si cancelás (opcional)": "Reason if you cancel (optional)",
    "Motivos para cancelar": "Reasons to cancel",
    "Nota para el negocio": "Note for the business",
    "Otro motivo": "Another reason",
    "Para: {0}": "For: {0}",
    "Por ejemplo: ¿qué te querés hacer?": "For example: what would you like done?",
    "Propina": "Tip",
    "Propinas sugeridas (%)": "Suggested tips (%)",
    "Qué escribir en la nota": "What to write in the note",
    "Se ve en el formulario de reserva. Vacío deja el texto de siempre.": "It shows on the booking form. Empty keeps the usual text.",
    "Si no es para vos: el nombre": "If it's not for you: the name",
    "Uno por línea, por ejemplo: Me surgió algo": "One per line, for example: Something came up",
    "solo primera visita": "first visit only",
    "una vez por cliente": "once per customer",
    "{0} h {1} min": "{0} h {1} min",
    "¿Para quién es? (opcional)": "Who is it for? (optional)",
    "Ya tenés un turno ese día: el negocio toma uno por día por cliente.": "You already have a booking that day: the business takes one a day per customer.",
    "Ya usaste este cupón.": "You already used this coupon.",
    "Este cupón es solo para la primera visita.": "This coupon is only for a first visit.",
    "Agregar una nota para el negocio": "Add a note for the business",
    "Avisaste que llegás {0} min tarde. ¿Cambió?": "You said you're {0} min late. Has it changed?",
    "Bajar como contactos del teléfono": "Download as phone contacts",
    "Bajar reseñas (CSV)": "Download reviews (CSV)",
    "Cambiar la nota para el negocio": "Change the note for the business",
    "Cuánto después del turno le pedimos la reseña. 0 al terminar.": "How long after the visit we ask for the review. 0 right after.",
    "Ese día el negocio ya no toma más turnos online. Probá otro día.": "The business takes no more online bookings that day. Try another day.",
    "Llega {0} min tarde": "{0} min late",
    "Los reportes lo comparan con lo gastado. 0 no compara.": "Reports compare it with what was spent. 0 doesn't compare.",
    "No quedan turnos por hoy.": "No bookings left today.",
    "Online, de lunes a domingo. 0 no pone límite.": "Online, Monday to Sunday. 0 sets no limit.",
    "Pantalla": "Screen",
    "Pantalla de sala": "Waiting-room screen",
    "Pedir reseña (horas después)": "Ask for a review (hours after)",
    "Presupuesto de gastos": "Expense budget",
    "Presupuesto de gastos del mes": "Monthly expense budget",
    "Se actualiza sola cada 30 segundos. Muestra solo el nombre de pila.": "It refreshes every 30 seconds. It shows first names only.",
    "Sumando todos los servicios. 0 no pone límite.": "All services together. 0 sets no limit.",
    "Turnos online por día (todo el negocio)": "Online bookings per day (whole business)",
    "Turnos por semana por cliente": "Bookings per week per customer",
    "Volver al panel": "Back to the panel",
    "Ya tenés los turnos de este servicio que se pueden reservar esa semana.": "You already have as many bookings of this service as that week allows.",
    "{0} sin respuesta": "{0} unanswered",
    "¿Llegás tarde? Avisale al negocio:": "Running late? Let the business know:",
    " No quiere recibir mensajes": " Doesn't want messages",
    " Preguntar obra social o prepaga (opcional para el cliente)": " Ask for health insurance (optional for the customer)",
    " Se reserva online (apagado: solo desde el panel)": " Bookable online (off: only from the panel)",
    "Código para reservar": "Booking code",
    "El código lleva letras, números o guiones.": "The code takes letters, numbers or dashes.",
    "Falta el código para reservar": "The booking code is missing",
    "Foto (link)": "Photo (link)",
    "Hasta el {0}": "Until {0}",
    "La fecha de inicio tiene que ser antes del final.": "The start date has to be before the end.",
    "Link: {0}": "Link: {0}",
    "Mensaje de la gift card": "Gift card message",
    "Mensajes (simulados)": "Messages (simulated)",
    "Obra social o prepaga": "Health insurance",
    "Obra social o prepaga y número (opcional)": "Health insurance and member number (optional)",
    "Obra social y número": "Insurance and number",
    "Para un servicio de temporada o que empieza más adelante. Vacío no limita.": "For a seasonal service or one that starts later. Empty sets no limit.",
    "Para {0}": "For {0}",
    "Por link de origen": "By link origin",
    "Página privada: solo reserva quien tiene el código. Podés compartir el link con ?codigo= al final.": "Private page: only people with the code can book. You can share the link with ?codigo= at the end.",
    "Se reserva desde": "Bookable from",
    "Se reserva hasta": "Bookable until",
    "Sin mensajes": "No messages",
    "Un mensaje (opcional)": "A message (optional)",
    "Una imagen publicada en internet, con https. Se ve al elegir con quién.": "A picture online, with https. It shows when choosing who.",
    "Vacío: página abierta": "Empty: open page",
    "{0} está de vacaciones hasta el {1}.": "{0} is on vacation until {1}.",
    "No se manda: pidió no recibir mensajes": "Not sent: asked for no messages",
    "Este negocio pide un código para reservar. Pedíselo al negocio.": "This business asks for a code to book. Ask the business for it.",
    "Ya tenés los turnos online que el negocio toma por persona en ese mes.": "You already have the online bookings the business takes per person that month.",
    "Falta tu DNI o documento.": "Your ID number is missing.",
    "Es para menos personas por reserva. Bajá la cantidad.": "It takes fewer people per booking. Lower the number.",
    "DNI o documento": "ID number",
    " (último momento, {0}% menos)": " (last minute, {0}% off)",
    "Último momento: {0}% menos en los turnos de la próxima hora.": "Last minute: {0}% off bookings in the next hour.",
    "Último momento: {0}% menos en los turnos de las próximas {1} horas.": "Last minute: {0}% off bookings in the next {1} hours.",
    "Hasta {0} por reserva": "Up to {0} per booking",
    "Código del turno: ": "Booking code: ",
    "Tus otros turnos acá": "Your other bookings here",
    "Para cambiarlos, usá el link que te llegó con cada uno.": "To change them, use the link you got with each one.",
    " No quiero recibir mensajes de {0} (recordatorios ni promociones)": " I don't want messages from {0} (no reminders or promotions)",
    "Le reenviamos los datos del turno (simulado)": "We sent the booking details again (simulated)",
    "Reenviar confirmación": "Resend confirmation",
    "Código: ": "Code: ",
    "DNI: {0}": "ID: {0}",
    "Último momento: horas antes": "Last minute: hours before",
    "Último momento: descuento (%)": "Last minute: discount (%)",
    "Turnos online por persona en el mes": "Online bookings per person a month",
    "Para que nadie acapare la agenda. 0 no pone límite.": "So no one takes up the whole agenda. 0 is no limit.",
    "Los turnos online que empiezan dentro de estas horas salen más baratos. 0 lo apaga.": "Online bookings that start within these hours cost less. 0 turns it off.",
    "La página lo anuncia y el precio ya lo trae.": "The page announces it and the price already includes it.",
    " Pedir DNI o documento al reservar (obligatorio)": " Ask for an ID number when booking (required)",
    "Foto del servicio": "Service photo",
    "Personas por reserva": "People per booking",
    "En una clase grupal, cuántos lugares toma una sola reserva como máximo. 0 es hasta el cupo.": "In a group class, the most places one booking takes. 0 is up to the capacity.",
    "Un link https a una imagen; se ve en la página de reservas.": "An https link to a picture; it shows on the booking page.",
    "Cobros por medio de pago": "Payments by method",
    "{0} cobros": "{0} payments",
    " + {0} de propina": " + {0} tip",
    "Buscar turnos por cliente o código": "Search bookings by customer or code",
    "Este cupón pide un monto mínimo que este turno no llega.": "This coupon needs a minimum amount this booking doesn't reach.",
    "Este cupón no vale para ese día de la semana.": "This coupon isn't good for that weekday.",
    "Dejala también en Google": "Leave it on Google too",
    "Nuestro equipo": "Our team",
    "De vacaciones hasta el {0}": "On vacation until {0}",
    "Fotos": "Photos",
    "Destacada": "Featured",
    "Ya no está destacada": "No longer featured",
    "Reseña destacada": "Review featured",
    "Quitar destacada": "Unfeature",
    "Destacar": "Feature",
    "Destacada: sale primera en tu página": "Featured: shows first on your page",
    "Fotos del lugar": "Photos of the place",
    "Link para reseñas en Google": "Google reviews link",
    "Por ejemplo: escribinos y te buscamos un lugar.": "For example: write to us and we'll find you a spot.",
    "Texto cuando no hay horarios": "Text when there are no times",
    "Hasta 6 fotos.": "Up to 6 photos.",
    "Hasta 6 links https, uno por línea. Se ven en tu página.": "Up to 6 https links, one per line. They show on your page.",
    "A quien te pone 4 o 5 estrellas le ofrecemos dejarla también ahí.": "Whoever gives you 4 or 5 stars is offered to leave it there too.",
    "Sale cuando un día o las próximas semanas están llenos.": "Shows when a day or the coming weeks are full.",
    "Sin mínimo": "No minimum",
    "Monto mínimo del turno": "Minimum booking amount",
    "solo {0}": "only {0}",
    "Días en que vale (ninguno es todos)": "Days it's good for (none is every day)",
    "Copiar el de todo el equipo": "Copy the whole team's",
    "Copiar el de {0}": "Copy {0}'s",
    "Calendario en el teléfono": "Calendar on the phone",
    "Pegá el link en Google Calendar, Apple o Outlook (Agregar calendario desde URL) y los turnos aparecen solos. Cada profesional puede tener el suyo.": "Paste the link in Google Calendar, Apple or Outlook (Add calendar from URL) and bookings show up by themselves. Each professional can have their own.",
    "¿Cambiar el link? El anterior deja de funcionar en todos los teléfonos.": "Change the link? The old one stops working on every phone.",
    "Link nuevo listo": "New link ready",
    "Cambiar el link": "Change the link",
    "Copiá el link:": "Copy the link:",
    "Link copiado": "Link copied",
    "Tu teléfono o el código del turno": "Your phone or the booking code",
    "No encontramos un turno para ahora con ese dato. Avisale a alguien del equipo.": "We couldn't find a booking for now with that. Tell someone on the team.",
    "Falta tu teléfono o el código": "Your phone or the code is missing",
    "Escribí el teléfono con el que reservaste o el código del turno": "Type the phone you booked with or the booking code",
    "Todavía no pasaron los días que este servicio necesita desde tu último turno.": "The days this service needs since your last booking haven't passed yet.",
    "QR para avisar que llegaste": "QR to say you arrived",
    "QR del turno {0}": "QR of booking {0}",
    "Mostralo o escanealo en la entrada.": "Show it or scan it at the entrance.",
    "De {0} a {1}": "From {0} to {1}",
    "Desde las {0}": "From {0}",
    "Hasta las {0}": "Until {0}",
    "Buscar por nombre, teléfono, email o DNI": "Search by name, phone, email or ID",
    "Días entre turnos del mismo cliente": "Days between bookings of the same customer",
    "Mensaje de seguimiento (días después)": "Follow-up message (days after)",
    "Por ejemplo: ¿cómo seguís? Si te molesta, escribinos.": "For example: how are you doing? If it bothers you, write to us.",
    "Texto del seguimiento": "Follow-up text",
    "Empieza desde las": "Starts from",
    "Empieza hasta las": "Starts until",
    "Online solo se reserva con inicio en esa franja. Vacío es todo el horario.": "Online it's only booked to start in that window. Empty is all hours.",
    "Por ejemplo 21 para un color o 30 para un control. 0 no pide nada.": "For example 21 for a color or 30 for a check-up. 0 asks nothing.",
    "Costo de {0}": "Cost of {0}",
    "Costo": "Cost",
    "Ganás {0} por unidad": "You make {0} per unit",
    " · ganancia {0}": " · profit {0}",
    "Por obra social": "By health insurance",
    "primera sesión, control": "first session, check-up",
    "Etiquetas del turno": "Booking labels",
    "Hasta 5 etiquetas.": "Up to 5 labels.",
    "Etiquetas guardadas": "Labels saved",
    "Guardar etiquetas": "Save labels",
    "Etiquetas del turno (separadas por coma, no las ve el cliente)": "Booking labels (comma separated, the customer doesn't see them)",
    "Te pedimos llegar {0} minutos antes.": "Please arrive {0} minutes early.",
    "Contale al negocio por qué cancelás.": "Tell the business why you're cancelling.",
    "El negocio pide el motivo para cancelar.": "The business asks for the reason to cancel.",
    "Obra social": "Health insurance",
    " · {0} no vinieron": " · {0} didn't come",
    "Estrellas": "Stars",
    "Día por día": "Day by day",
    "Faltas antes de la regla": "No-shows before the rule",
    "Después de esas faltas": "After those no-shows",
    "Pide seña siempre": "Always asks for a deposit",
    "No reserva más online": "Can't book online anymore",
    "Cuántas veces no vino antes de aplicar la regla de abajo. 0 la apaga.": "How many times they didn't come before the rule below applies. 0 turns it off.",
    " Las cancelaciones con menos de 24 h cuentan como faltas": " Cancellations less than 24 h before count as no-shows",
    " No ofrecer elegir profesional: toma quien esté libre": " Don't offer to pick a professional: whoever is free takes it",
    " Pedir el motivo al cancelar": " Ask for the reason when cancelling",
    "Cliente desde {0}": "Customer since {0}",
    "Llegar antes (minutos)": "Arrive early (minutes)",
    "Se lo pedimos en la confirmación y en su turno. 0 no dice nada.": "We ask them in the confirmation and on their booking. 0 says nothing.",
    " Pagar el total ahora ({0}% menos)": " Pay it all now ({0}% off)",
    "CUIT para la factura": "Tax ID for the invoice",
    " Necesito factura": " I need an invoice",
    "Factura: {0}": "Invoice: {0}",
    "Tolerancia: te esperamos hasta {0} minutos después de tu horario.": "Grace period: we wait up to {0} minutes after your time.",
    "Reservar el {0}": "Book on {0}",
    "Descuento por pagar todo online (%)": "Discount for paying it all online (%)",
    "Tolerancia (minutos)": "Grace period (minutes)",
    "Solo si dejás pagar el total online. 0 no descuenta.": "Only if you let them pay it all online. 0 gives no discount.",
    "Cuánto esperás a quien llega tarde. La página lo dice. 0 no dice nada.": "How long you wait for whoever comes late. The page says it. 0 says nothing.",
    " Ofrecer pedir factura con CUIT al reservar": " Offer to ask for an invoice with a tax ID when booking",
    "Ventas de gift cards y bonos": "Gift card and package sales",
    "Gift cards vendidas": "Gift cards sold",
    "Pagado con gift cards": "Paid with gift cards",
    "Bonos vendidos": "Packages sold",
    "{0} por {1}": "{0} for {1}",
    "Cupones usados": "Coupons used",
    "Pendientes del equipo": "Team to-dos",
    "Pendientes del equipo ({0})": "Team to-dos ({0})",
    "Por ejemplo: pedir shampoo": "For example: order shampoo",
    "Pendiente nuevo": "New to-do",
    "Para cualquiera": "For anyone",
    "Para cuándo": "By when",
    "en descuentos": "in discounts",
    "cupones, pago total y precios cambiados": "coupons, full payment and changed prices",
    "Lugares online": "Online places",
    " Recomendado: sale primero en la página": " Recommended: comes first on the page",
    "En una clase grupal, cuántos del cupo se reservan online; el resto lo das vos. 0 es todo el cupo.": "In a group class, how many of the places can be booked online; you give the rest. 0 is all of them.",
    "Recomendado": "Recommended",
    "Contacto de emergencia (nombre y teléfono, opcional)": "Emergency contact (name and phone, optional)",
    "Nombre y teléfono": "Name and phone",
    "Contacto de emergencia": "Emergency contact",
    "Emergencia: {0}": "Emergency: {0}",
    "Hola, tengo el turno {0} ({1}, {2}).": "Hi, I have booking {0} ({1}, {2}).",
    "Escribirle al negocio por WhatsApp": "Message the business on WhatsApp",
    "Promo: usá el código {0} y tenés {1} de descuento.": "Promo: use code {0} for {1} off.",
    "Hasta el {0}.": "Until {0}.",
    "Se aplica al reservar.": "It applies when you book.",
    "Usar": "Use",
    "¿Cancelar todos los próximos turnos de {0}? A cada uno le llega el aviso (simulado). Motivo:": "Cancel all of {0}'s coming bookings? Each one gets the message (simulated). Reason:",
    "Se canceló 1 turno": "1 booking cancelled",
    "Se cancelaron {0} turnos": "{0} bookings cancelled",
    "Cancelar sus próximos turnos": "Cancel their coming bookings",
    "Nuevo precio de este turno:": "New price for this booking:",
    "Motivo (queda en la nota del equipo, opcional):": "Reason (goes in the team's note, optional):",
    "Precio cambiado": "Price changed",
    "Cambiar precio": "Change price",
    "No puede quedar por debajo de lo que ya se pagó online.": "It can't go below what was already paid online.",
    " Mostrarlo en mi página como promo": " Show it on my page as a promo",
    "se ve en tu página": "shown on your page",
    "Estudio Sol · Av. Corrientes 1234": "Studio Sol · 1234 Main St",
    "Firma de los mensajes": "Message signature",
    "Sin mensajes desde": "No messages from",
    "Sin mensajes hasta": "No messages until",
    " Pedir un contacto de emergencia al reservar (opcional)": " Ask for an emergency contact when booking (optional)",
    "Va al final de cada mensaje que le llega al cliente.": "Goes at the end of every message the customer gets.",
    "Horas sin mensajes": "Quiet hours",
    "Recordatorios, reseñas y campañas que caigan en ese rango salen al terminar. Iguales es nunca.": "Reminders, review requests and campaigns that fall in that range go out when it ends. The same hour is never.",
    "Te invitó un amigo: tenés {0}% de descuento en tu primer turno.": "A friend invited you: you get {0}% off your first booking.",
    "Solo {0}": "{0} only",
    "Se dicta con {0} o más": "Goes ahead with {0} or more",
    "Invitá a un amigo: con tu código {0} tiene {1}% de descuento en su primer turno.": "Invite a friend: with your code {0} they get {1}% off their first booking.",
    "Turnos en {0}": "Bookings at {0}",
    "Compartir mi link": "Share my link",
    "Código: {0}": "Code: {0}",
    "Datos copiados": "Details copied",
    "Copiar los datos del turno": "Copy the booking details",
    "Incluye IVA {0}%": "Includes {0}% VAT",
    "vinieron invitados": "came invited",
    "con el código de un cliente": "with a customer's code",
    "de clientes que vuelven": "from returning customers",
    "{0} de primeras visitas": "{0} from first visits",
    "¿Marcar como atendidos todos los turnos confirmados que ya terminaron?": "Mark all confirmed bookings that already ended as attended?",
    "1 turno marcado como atendido": "1 booking marked as attended",
    "{0} turnos marcados como atendidos": "{0} bookings marked as attended",
    "Marcar atendidos los que pasaron": "Mark past ones attended",
    "¿Cuántos minutos dura este turno?": "How many minutes does this booking take?",
    "Entre 5 y 1440 minutos.": "Between 5 and 1440 minutes.",
    "Duración cambiada": "Length changed",
    "Cambiar duración": "Change length",
    "Profesional de siempre": "Usual professional",
    "Si reserva online sin elegir, le toca a quien elijas cuando está libre.": "If they book online without choosing, they get whoever you pick when free.",
    "Trajo 1 cliente": "Brought 1 customer",
    "Trajo {0} clientes": "Brought {0} customers",
    "Lo invitó {0}": "Invited by {0}",
    "Descuento por invitar": "Referral discount",
    "IVA incluido": "VAT included",
    " Marcar como atendidos solos los turnos confirmados que ya terminaron": " Mark confirmed bookings that already ended as attended on their own",
    "Descuento por invitar (%)": "Referral discount (%)",
    "Cada cliente tiene un código para invitar amigos: el primer turno del amigo tiene este descuento. 0 lo apaga.": "Each customer has a code to invite friends: the friend's first booking gets this discount. 0 turns it off.",
    "IVA incluido en los precios (%)": "VAT included in prices (%)",
    "Se muestra aparte en el comprobante. 0 no muestra nada.": "Shown apart on the receipt. 0 shows nothing.",
    "Mínimo para dictarla": "Minimum to hold it",
    "socio": "member",
    "Solo clientes con la etiqueta": "Only customers with the tag",
    "Una clase grupal se dicta con al menos esta cantidad; la página lo avisa. 0 no dice nada.": "A group class goes ahead with at least this many; the page says so. 0 says nothing.",
    "Para socios o alumnos: online solo lo reservan los clientes con esa etiqueta. Vacío es cualquiera.": "For members or students: online, only customers with that tag can book it. Empty is anyone.",
    "Este servicio es solo para clientes del negocio con acceso. Escribile al negocio.": "This service is only for the business's customers with access. Write to the business.",
    "Es un lugar en una clase grupal: cambiá la duración del servicio.": "It's a place in a group class: change the service's length.",
    "Pagado con saldo a favor {0}": "Paid with credit {0}",
    "El negocio te propone otro horario:": "The business proposes another time:",
    "Me sirve": "Works for me",
    "Prefiero el mío": "I'll keep mine",
    "Para pagar por transferencia: ": "To pay by transfer: ",
    "Antes hay que hacer {0}": "Requires {0} first",
    "Antes tiene que haber hecho": "Must have done before",
    "Nada": "Nothing",
    "Comisión de este servicio (%)": "This service's commission (%)",
    "por sesión": "per session",
    "Aclaración del precio": "Price note",
    "Online solo lo reservan quienes ya vinieron a ese servicio, como una evaluación antes del tratamiento.": "Online, only those who already came to that service can book it, like an assessment before a treatment.",
    "Para el profesional que lo da. 0 usa la comisión del profesional.": "For the professional who gives it. 0 uses the professional's commission.",
    " · {0} atendiendo": " · {0} attending",
    "Bajar CSV": "Download CSV",
    "Para este servicio primero tenés que haber hecho el anterior que pide el negocio.": "For this service you first need to have done the one the business asks for.",
    "Ya no hay un horario propuesto para este turno.": "There's no proposed time for this booking anymore.",
    "Elegí un horario que todavía no pasó.": "Pick a time that hasn't passed yet.",
    "Otro horario para proponer": "Another time to propose",
    "Elegí el día y la hora.": "Pick the day and time.",
    "Le propusimos el horario (simulado)": "We proposed the time (simulated)",
    "Proponer otro horario": "Propose another time",
    "Propuesto: {0}, esperando respuesta": "Proposed: {0}, waiting for an answer",
    "Pagado con saldo a favor: {0}": "Paid with credit: {0}",
    "Alias: estudio.sol · Titular: Ana Gómez": "Account: studio.sol · Holder: Ana Gómez",
    "Datos para transferir": "Transfer details",
    " Con aprobación, los clientes de confianza reservan sin esperar": " With approval on, trusted customers book without waiting",
    "Los ve el cliente en su turno mientras le queda algo por pagar.": "The customer sees them on their booking while something is left to pay.",
    "Saldo a favor: {0}": "Credit: {0}",
    "¿Cuánto sumás al saldo a favor? Negativo para descontar.": "How much do you add to their credit? Negative to take off.",
    "Motivo (queda en las notas, opcional):": "Reason (goes in the notes, optional):",
    "Saldo actualizado": "Credit updated",
    "Saldo a favor": "Credit",
    "En tu mes de cumpleaños tenés {0}% de descuento en tu primer turno.": "In your birthday month you get {0}% off your first booking.",
    "color, cortes, barba": "color, cuts, beard",
    "Especialidades": "Specialties",
    "Especialidades, separadas por coma (hasta 5)": "Specialties, comma separated (up to 5)",
    "Por qué (solo el equipo)": "Why (team only)",
    "Prefiere que lo contacten por": "Prefers to be reached by",
    "Cualquier medio": "Any way",
    "Llamada": "Call",
    "Motivo del bloqueo": "Reason for the block",
    "Bloqueado: {0}": "Blocked: {0}",
    "Prefiere {0}": "Prefers {0}",
    "llamada": "a call",
    "Próximo turno: {0}": "Next booking: {0}",
    "cancelaron los clientes": "cancelled by customers",
    "{0} canceló el negocio": "{0} by the business",
    "Descuentos": "Discounts",
    "Primeras visitas": "First visits",
    "Clientes que vuelven": "Returning customers",
    "Vinieron invitados": "Came invited",
    "Cancelaron los clientes": "Cancelled by customers",
    "Canceló el negocio": "Cancelled by the business",
    "¡Gracias por elegirnos! Te esperamos.": "Thanks for choosing us! See you soon.",
    "Mensaje después de reservar": "Message after booking",
    "Horas para aprobar": "Hours to approve",
    "Descuento de cumpleaños": "Birthday discount",
    " Mostrar las reseñas en mi página": " Show reviews on my page",
    "Horas para aprobar un pedido": "Hours to approve a request",
    "Si no lo aprobás en ese tiempo, el pedido se vence y libera el horario. 0 espera siempre.": "If you don't approve it in that time, the request expires and frees the time. 0 waits forever.",
    "Descuento de cumpleaños (%)": "Birthday discount (%)",
    "El primer turno online en el mes del cumpleaños del cliente. Conviene pedir el cumpleaños al reservar.": "The customer's first online booking in their birthday month. Best to ask for the birthday when booking.",
    "Lo ve el cliente en la página apenas reserva.": "The customer sees it on the page right after booking.",
    "¿Querés sumar {0}?": "Want to add {0}?",
    "Reservar {0}": "Book {0}",
    "Prefijo": "Prefix",
    "El prefijo lleva de 2 a 12 letras o números.": "The prefix takes 2 to 12 letters or numbers.",
    "Códigos creados": "Codes created",
    "Crear varios de un uso": "Create several one-use",
    "O muchos códigos de un solo uso con el mismo descuento, para volantes o un sorteo:": "Or many one-use codes with the same discount, for flyers or a raffle:",
    "¿Qué etiqueta les ponés a los {0} de esta lista?": "What tag do you put on the {0} in this list?",
    "Etiqueta puesta a {0} clientes": "Tag added to {0} customers",
    "Etiquetar esta lista": "Tag this list",
    "Anita": "Annie",
    "Cómo le gusta que lo llamen": "What they like to be called",
    "Le dicen {0}": "Goes by {0}",
    "Imprimir ficha": "Print card",
    "{0} atendidos": "{0} attended",
    "Ver {0} mes por mes": "See {0} month by month",
    "Ofrecer después de reservar": "Offer after booking",
    "Quien reserva este servicio ve un botón para sumar el otro el mismo día.": "Whoever books this service sees a button to add the other one the same day.",
    " Mostrar el equipo en mi página": " Show the team on my page",
    "Con turno próximo": "With an upcoming booking",
    "Bajar los códigos de un uso sin usar (CSV)": "Download unused one-use codes (CSV)",
    "Marcados": "Marked",
    "Marcado": "Marked",
    "Marca quitada": "Mark removed",
    "Turno marcado": "Booking marked",
    "Quitar marca": "Remove mark",
    "Marcar": "Mark",
    "Etiqueta en la página": "Tag on the page",
    "Unas pocas letras al lado del servicio, como -20% o Nuevo.": "A few letters next to the service, like -20% or New.",
    "Para este servicio. 0 usa el del negocio.": "For this service. 0 uses the business's.",
    "Solo con la etiqueta (opcional)": "Only with the tag (optional)",
    "Solo con la etiqueta": "Only with the tag",
    "Trajo estudios, Primera sesión, Pagó todo": "Brought test results, First session, Paid in full",
    "Notas rápidas": "Quick notes",
    " Con aprobación, los clientes que ya vinieron reservan sin esperar": " With approval on, customers who already came book without waiting",
    " Sumar el mapa al recordatorio": " Add the map to the reminder",
    "Notas rápidas, separadas por coma": "Quick notes, comma separated",
    "Botones para sumar a la nota de un turno con un toque.": "Buttons that add to a booking's note with one tap.",
    " · {0} clientes": " · {0} customers",
    " · ticket {0}": " · ticket {0}",
    "Este cupón es solo para algunos clientes del negocio.": "This coupon is only for some of the business's customers.",
    "Una sola vez por cliente": "Once per customer",
    "Ya atendimos 1 turno.": "We've attended 1 booking.",
    "Ya atendimos {0} turnos.": "We've attended {0} bookings.",
    "Precios con IVA incluido.": "Prices include VAT.",
    "Más faltas": "Most no-shows",
    "Con saldo a favor": "With credit",
    "Turnos próximos por cliente": "Coming bookings per customer",
    " Una sola vez por cliente (una clase de prueba, una primera consulta)": " Once per customer (a trial class, a first consultation)",
    " No mostrar cuánto dura": " Don't show how long it takes",
    "Cuántos de este servicio puede tener reservados a la vez online. 0 es sin límite.": "How many of this service they can have booked at once online. 0 is no limit.",
    " Mostrar en mi página cuántos turnos atendimos": " Show on my page how many bookings we've attended",
    "Este servicio se reserva una sola vez por cliente, y ya tenés uno.": "This service can be booked once per customer, and you already have one.",
    "Ya tenés el máximo de turnos próximos de este servicio.": "You already have the most coming bookings of this service.",
    "Vale desde": "Valid from",
    "Vale desde (opcional)": "Valid from (optional)",
    "desde el {0}": "from {0}",
    "Desde el {0}.": "From {0}.",
    "Calle, número y piso": "Street, number and floor",
    "Se guarda sola cuando reserva un servicio a domicilio.": "It's saved by itself when they book a service at their place.",
    "Sin email": "No email",
    "Cumplen este mes": "Birthdays this month",
    "Más cancelaciones": "Most cancellations",
    "Turnos por semana": "Bookings per week",
    "De lunes a domingo, contando los del panel. 0 no pone límite.": "Monday to Sunday, counting those from the panel. 0 sets no limit.",
    "Ticket": "Average ticket",
    "Este cupón todavía no empezó a valer.": "This coupon isn't valid yet.",
    "Sin confirmar asistencia": "Attendance not confirmed",
    "Cada cuánto empieza": "How often it starts",
    "Como el negocio": "Like the business",
    "Los horarios que se ofrecen para este servicio, por ejemplo cada 30 minutos aunque el negocio use 15.": "The times offered for this service, for example every 30 minutes even if the business uses 15.",
    "Código de {0}": "Code of {0}",
    "SKU o código de barras (opcional)": "SKU or barcode (optional)",
    "Buscar por nombre o código": "Search by name or code",
    "Buscar un producto": "Search a product",
    "Prefiere a la mañana": "Prefers mornings",
    "Prefiere a la tarde": "Prefers afternoons",
    "¿Cuándo preferís?": "When do you prefer?",
    "A cualquier hora": "Any time",
    "A la mañana": "In the morning",
    "A la tarde": "In the afternoon",
    " Mostrar mis bonos de sesiones en la página": " Show my session packages on the page",
    " · {0} cancelados": " · {0} cancelled",
    "vale {0} días": "valid {0} days",
    "Se compran en el local. Escribinos para pedir el tuyo.": "They're bought at the place. Write to us to get yours.",
    "Pasárselo a {0}": "Send it to {0}",
    "Nota: {0}": "Note: {0}",
    "Para pasarle turnos por WhatsApp. No se ve en tu página.": "To send them bookings by WhatsApp. It isn't shown on your page.",
    "Video (link)": "Video (link)",
    "Un link https a un video sobre el servicio; se ve al reservarlo.": "An https link to a video about the service; it's shown when booking it.",
    " Solo con link: no aparece en la lista de tu página, se reserva con su propio link": " Link only: it's not in your page's list, it's booked with its own link",
    "Ver el video": "Watch the video",
    "Empresa": "Company",
    "Solo con link": "Link only",
    "Link del servicio": "Service link",
    "Por día y hora": "By day and hour",
    "Suele venir por {0}": "Usually comes for {0}",
    "Gasta en promedio {0}": "Spends {0} on average",
    "Con comentario": "With a comment",
    "Sin tope": "No cap",
    "Tope del descuento": "Discount cap",
    "Tope del descuento, para porcentajes (opcional)": "Discount cap, for percentages (optional)",
    "tope {0}": "cap {0}",
    "Descuento de bienvenida (%)": "Welcome discount (%)",
    "El primer turno online de un cliente nuevo. 0 no da descuento.": "A new customer's first online booking. 0 gives no discount.",
    "Si es tu primer turno con nosotros tenés {0}% de descuento.": "If it's your first booking with us you get {0}% off.",
    "Lavado\nSecado": "Wash\nDry",
    "Qué incluye": "What it includes",
    "Qué incluye, uno por línea (opcional)": "What it includes, one per line (optional)",
    " La seña no se devuelve si el cliente cancela": " The deposit isn't returned if the customer cancels",
    "La seña de este servicio no se devuelve si cancelás.": "This service's deposit isn't returned if you cancel.",
    "Toma turnos desde": "Takes bookings from",
    "Toma turnos hasta": "Takes bookings until",
    "Para quien empieza o se va. Vacío es sin fecha.": "For someone who starts or leaves. Empty is no date.",
    "Sin categoría": "No category",
    "Categoría de {0}": "Category of {0}",
    "Cuidado del pelo, bebidas... (opcional)": "Hair care, drinks... (optional)",
    "Productos por categoría": "Products by category",
    "Clientes por etiqueta": "Customers by tag",
    "Turnos a la vez como máximo": "Most bookings at the same time",
    "Entre todos los profesionales, por ejemplo si el lugar es chico. 0 es sin límite.": "Across all professionals, for example if the place is small. 0 is no limit.",
    "Sin meta": "No goal",
    "Lo que querés que facture en el mes; los reportes muestran cuánto lleva.": "What you want them to bill in the month; the reports show how far along they are.",
    "pelo, tijera, mechas": "hair, scissors, highlights",
    "Otras palabras para encontrarlo": "Other words to find it",
    "El buscador de tu página también las usa. No se ven.": "Your page's search uses them too. They aren't shown.",
    " Archivado: no aparece en la lista de clientes": " Archived: not shown in the customer list",
    "Archivados": "Archived",
    "hoy": "today",
    "hace 1 día": "1 day ago",
    "hace {0} días": "{0} days ago",
    "vinieron más de una vez": "came more than once",
    " · {0} por hora": " · {0} per hour",
    " · {0}% de su meta": " · {0}% of their goal",
    "Más recientes": "Newest",
    "Mejores primero": "Best first",
    "Más bajas primero": "Lowest first",
    "Todas las estrellas": "All stars",
    "Reservados online": "Booked online",
    "Solo para algunos servicios (opcional)": "Only for some services (optional)",
    "Esta gift card es para otros servicios del negocio.": "This gift card is for other services of the business.",
    "Cumple ese día": "Birthday that day",
    "Nuevos": "New",
    " No mostrar la dirección en la página: se la pasamos a quien reserva": " Don't show the address on the page: those who book get it",
    "Código o código de barras": "Code or barcode",
    "Buscar por código": "Search by code",
    "No hay un producto con ese código.": "There's no product with that code.",
    "Por código": "By code",
    "Próximo cumpleaños": "Next birthday",
    "Ingresos por día de la semana": "Revenue by weekday",
    "La dirección te la pasamos cuando reservás.": "We'll give you the address when you book.",
    "Hola, quería consultar por {0}.": "Hi, I wanted to ask about {0}.",
    "Consultar por WhatsApp": "Ask on WhatsApp",
    "Cargados por mí": "Booked by me",
    "Lo cargó {0}": "Booked by {0}",
    "Turnos online por persona en la semana": "Online bookings per person in the week",
    "frecuente": "regular",
    "Etiqueta automática": "Automatic tag",
    "Después de cuántas visitas": "After how many visits",
    "De lunes a domingo. 0 no pone límite.": "Monday to Sunday. 0 sets no limit.",
    "La reciben solos los clientes que llegan a cierta cantidad de visitas atendidas.": "Customers get it by themselves when they reach a number of attended visits.",
    "0 no pone la etiqueta.": "0 doesn't add the tag.",
    "Usos por cliente": "Uses per customer",
    "Usos por cliente (opcional)": "Uses per customer (optional)",
    "hasta {0} por cliente": "up to {0} per customer",
    "Traé tus estudios": "Bring your test results",
    "Nota para el cliente": "Note for the customer",
    "La ve el cliente en todos sus turnos.": "The customer sees it on all their bookings.",
    "Con alerta": "With an alert",
    "Ya tenés los turnos online que el negocio toma por persona esa semana.": "You already have the online bookings the business takes per person that week.",
    "hace un año": "a year ago",
    "{0}% este año": "{0}% this year",
    "de turnos online": "from online bookings",
    "{0} de los cargados en el panel": "{0} from those added in the panel",
    " · {0} nuevos": " · {0} new",
    "Se ve en el equipo de tu página.": "It's shown in your page's team.",
    "Proveedor de {0}": "Supplier of {0}",
    "Proveedor": "Supplier",
    "La última vez la atendió {0}": "Last time {0} attended them",
    "Le toca volver el {0}": "Due back on {0}",
    "Con nota": "With a note",
    "Con seña paga": "Deposit paid",
    "entre visitas, en promedio": "between visits, on average",
    " · {0} de propinas": " · {0} in tips",
    " · {0}% de faltas": " · {0}% no-shows",
    " Modo simple": " Simple mode",
    "Modo simple": "Simple mode",
    "Abrí las reservas online": "Open online booking",
    "Agregar los marcados": "Add the ticked ones",
    "Cargar servicios de ejemplo": "Add sample services",
    "Cargá tus servicios": "Add your services",
    "Elegí tu rubro, marcá lo que hacés y poné el precio. Después podés cambiar todo.": "Pick your kind of business, tick what you offer and write the price. You can change everything later.",
    "Horarios comunes:": "Usual hours:",
    "Listo: revisalo y tocá Guardar horarios.": "Done: check it and tap Save hours.",
    "Marcá al menos un servicio.": "Tick at least one service.",
    "Modo simple apagado: todas las opciones a la vista.": "Simple mode off: every option on screen.",
    "Modo simple: solo lo básico a la vista.": "Simple mode: only the basics on screen.",
    "Más opciones": "More options",
    "Para empezar a recibir turnos: {0} de {1}": "To start taking bookings: {0} of {1}",
    "Poné el precio de cada servicio marcado.": "Write the price of each ticked service.",
    "Poné los horarios de cada persona": "Set everyone's hours",
    "Primero cargá un servicio en Servicios.": "First add a service in Services.",
    "Rubro": "Kind of business",
    "Se agregaron {0} servicios": "{0} services added",
    "Solo lo básico a la vista": "Only the basics on screen",
    "Lun a vie, 9 a 18": "Mon to Fri, 9 to 6",
    "Lun a vie, 9 a 13 y 14 a 18": "Mon to Fri, 9 to 1 and 2 to 6",
    "Lun a sáb, 9 a 13 y 16 a 20": "Mon to Sat, 9 to 1 and 4 to 8",
    "Mar a sáb, 10 a 20": "Tue to Sat, 10 to 8",
    "Todos los días, 10 a 22": "Every day, 10 to 10",
    "Peluquería": "Hair salon",
    "Consultorio": "Clinic",
    "Estética": "Beauty",
    "Canchas": "Courts",
    "Clases": "Classes",
    "Salas": "Rooms",
    " (queda 1 minuto)": " (1 minute left)",
    " (quedan {0} minutos)": " ({0} minutes left)",
    "Agregar email, nota u otros datos (opcional)": "Add an email, a note or other details (optional)",
    "Otra fecha": "Another date",
    "Tu turno": "Your booking",
    "Ya tenés un turno ese día: {0} a las {1}.": "You already have a booking that day: {0} at {1}.",
    "¿Quisiste decir {0}?": "Did you mean {0}?",
    " · en {0} h {1} min": " · in {0} h {1} min",
    " · en {0} min": " · in {0} min",
    "Lo último que reservaste": "What you booked last",
    "Reservar otro turno en {0}": "Book another time at {0}",
    "Si podés, agregá tu apellido: así el negocio te encuentra más fácil.": "If you can, add your last name: it helps the business find you.",
    "Sin conexión: revisá internet antes de reservar.": "No connection: check the internet before booking.",
    "Todo el día": "All day",
    "Cambiar de servicio": "Change service",
    "Cambiar de servicio…": "Change service…",
    "Copiar": "Copy",
    "Código copiado": "Code copied",
    "Código {0}.": "Code {0}.",
    "En el local: {0}": "At the place: {0}",
    "Es para otra persona": "It's for someone else",
    "Hola, reservé {0} para el {1}.": "Hi, I booked {0} for {1}.",
    "Lo antes posible": "As soon as possible",
    "Podés cancelarlo o cambiarlo hasta el {0} a las {1}.": "You can cancel or change it until {0} at {1}.",
    "Ya no se puede cancelar online: falta poco para el turno.": "It can't be cancelled online anymore: the booking is close.",
    " Aparecer en /explorar, el buscador de negocios de Turnos": " Show up on /explorar, Turnos' business finder",
    " Avisame si se libera un horario antes": " Let me know if an earlier time opens up",
    " Avisarle por WhatsApp cada turno nuevo online y cuando llega su cliente (simulado)": " Tell them on WhatsApp about each new online booking and when their customer arrives (simulated)",
    " Avisarme por WhatsApp cuando reservan para hoy (simulado)": " Tell me on WhatsApp when someone books for today (simulated)",
    " Buscamos gente para sumarse": " We're looking for people to join",
    " Buscar gente: los clientes pueden publicar que les falta gente en su turno (por ejemplo, un partido)": " Find players: customers can post that their booking needs more people (a match, for example)",
    " Equipo parejo: si eligen \"cualquiera\", va al que tiene menos turnos ese día": " Even team: \"anyone\" goes to whoever has the fewest bookings that day",
    " Fila sin turno: los que llegan se anotan desde /{0}/fila": " Walk-in line: people who arrive sign up at /{0}/fila",
    " Horarios pegados: online solo los que quedan justo antes o después de otro turno, sin huecos chicos": " Packed times: online shows only times right before or after another booking, with no small gaps",
    " Leí y acepto": " I've read it and agree",
    " Mostrar \"Consultar\" en vez del precio": " Show \"Ask\" instead of the price",
    " Online solo el primer horario libre de cada día": " Online, only the first free time of each day",
    " Paga con dos medios": " Pays with two methods",
    " Pedir una foto de referencia al reservar (opcional para el cliente)": " Ask for a reference photo when booking (optional for the customer)",
    " Se puede pedir al reservar, para retirarlo en el turno": " Can be ordered when booking, to pick up at the visit",
    " Si el cliente cancela a tiempo, la seña queda como saldo a favor en vez de devolverla": " If the customer cancels in time, the deposit stays as credit instead of being refunded",
    " Sin horario: el cliente pide día y franja, y vos le das la hora": " No set time: the customer asks for a day and part of the day, and you give them the time",
    " Vender los bonos de sesiones en la página (pago simulado)": " Sell session packages on the page (simulated payment)",
    "1 a 2 días": "1 to 2 days",
    "3 a 7 días": "3 to 7 days",
    "A la noche": "In the evening",
    "A qué hora reservan online": "What time they book online",
    "Abrir la página de la fila": "Open the line page",
    "Aceptó el consentimiento": "Agreed to the consent",
    "Agenda de mañana al equipo": "Tomorrow's schedule to the team",
    "Al reservar con este teléfono, elegí usar tu bono. Vence el {0}.": "When you book with this phone, choose to use your package. It expires on {0}.",
    "Alto contraste": "High contrast",
    "Anotarme": "Sign me up",
    "Anotarme en la fila": "Join the line",
    "Aprobado": "Approved",
    "Aprobar": "Approve",
    "Atajos": "Shortcuts",
    "Atajos arriba de la página": "Shortcuts at the top of the page",
    "Avisos de turnos nuevos, la agenda de mañana, la fila y entradas desde un dispositivo nuevo. También simulados.": "Notices of new bookings, tomorrow's schedule, the line and sign-ins from a new device. Also simulated.",
    "Año": "Year",
    "Borrado": "Deleted",
    "Borrar clientes que no vienen hace mucho": "Erase customers who haven't come in a long time",
    "Borrar sus datos": "Erase their data",
    "Botones como \"Me quiero cortar\" que muestran solo esos servicios. Hasta 6.": "Buttons like \"I want a haircut\" that show only those services. Up to 6.",
    "Busca {0} más": "Looking for {0} more",
    "Buscan gente para sumarse": "They're looking for people to join",
    "Buscando {0} para sumarse": "Looking for {0} to join",
    "Buscar": "Search",
    "Buscar clientes, turnos o secciones": "Search customers, bookings or sections",
    "Buscar en el panel": "Search the panel",
    "Buscar negocios cerca": "Find businesses nearby",
    "Cada entrada y salida": "Each clock-in and clock-out",
    "Cada profesional por servicio": "Each professional by service",
    "Cada uno pone {0}.": "Each person pays {0}.",
    "Campos que querés anotar en cada ficha, separados por coma. Hasta 10.": "Fields you want to note on each record, separated by commas. Up to 10.",
    "Cancelaciones por día de la semana": "Cancellations by weekday",
    "Cerramos la sesión por no usarla.": "We signed you out because it wasn't in use.",
    "Cerrar esos días": "Close those days",
    "Cerrar la sesión del panel web sin uso (minutos)": "Sign out of the web panel when idle (minutes)",
    "Cerrar la sesión sin uso (minutos)": "Sign out when idle (minutes)",
    "Ciudad": "City",
    "Ciudad o barrio": "City or neighborhood",
    "Clases de la semana": "Classes this week",
    "Cobro pasado a {0}": "Payment moved to {0}",
    "Columnas: nombre, duración (minutos), precio y, si querés, categoría y descripción. Los nombres que ya existen se saltean. Quedan sin profesional: asignalo para que se reserven online.": "Columns: name, duration (minutes), price and, optionally, category and description. Names that already exist are skipped. They have no professional yet: assign one so they can be booked online.",
    "Comisión": "Commission",
    "Comodidades del lugar": "Amenities",
    "Completá tu nombre y teléfono.": "Fill in your name and phone.",
    "Comprar {0}": "Buy {0}",
    "Comprobante": "Receipt",
    "Con cuánta anticipación reservan": "How far ahead they book",
    "Con cuántos días de anticipación": "How many days ahead",
    "Con el segundo medio": "With the second method",
    "Consentimiento": "Consent",
    "Consultar": "Ask",
    "Contanos qué necesitás (opcional)": "Tell us what you need (optional)",
    "Copiar link": "Copy link",
    "Crear presupuesto": "Create quote",
    "Cuando sea": "Any time",
    "Cumplen años como clientes esta semana": "Customer anniversaries this week",
    "Dar turno": "Give a time",
    "Datos borrados": "Data erased",
    "Datos de la ficha": "Record fields",
    "Datos propios de cada cliente": "Your own customer fields",
    "De a 2 o más, {0}% menos por persona.": "For 2 or more, {0}% off per person.",
    "Dejaste {0} de propina. ¡Gracias!": "You left a {0} tip. Thank you!",
    "Descuento por anticipación (%)": "Early booking discount (%)",
    "Descuento por grupo (%)": "Group discount (%)",
    "Dividir entre amigos": "Split with friends",
    "Duración real contra la pensada": "Real length against the planned one",
    "Duró {0} min": "Took {0} min",
    "El archivo es muy grande.": "The file is too big.",
    "El cliente elige cuánto paga. Vacío cobra el precio de siempre.": "The customer chooses how much to pay. Empty charges the usual price.",
    "El cliente elige una, por ejemplo Pelo corto o Pelo largo. Cada una suma minutos y precio.": "The customer picks one, for example Short hair or Long hair. Each adds minutes and price.",
    "El cliente lo tiene que aceptar para reservar. Vacío no pide nada.": "The customer has to agree to book. Empty asks for nothing.",
    "El mismo día": "The same day",
    "El pago es simulado por ahora: no se cobra nada.": "The payment is simulated for now: nothing is charged.",
    "El saludo va solo a quienes aceptan promociones.": "The greeting goes only to those who accept promotions.",
    "Elegir": "Select",
    "Elegir varios": "Select several",
    "Elegí al menos un turno.": "Select at least one booking.",
    "Elegí el archivo.": "Choose the file.",
    "Elegí el monto. El código paga la seña o el turno en {0}.": "Choose the amount. The code pays the deposit or the visit at {0}.",
    "Elegí el precio que te quede bien. Todos reservan lo mismo.": "Choose the price that works for you. Everyone books the same thing.",
    "Elegí la opción": "Choose the option",
    "Elegí qué te querés hacer y reservá acá mismo.": "Choose what you want and book right here.",
    "Elegí tu zona": "Choose your area",
    "Elegí tu zona.": "Choose your area.",
    "Elegí una de las opciones del servicio.": "Choose one of the service's options.",
    "Empezar": "Start",
    "Empezar mi turno": "Start my shift",
    "Empezó": "Started",
    "En una clase grupal, por persona cuando reservan 2 o más.": "In a group class, per person when 2 or more book.",
    "En unos segundos vuelve al inicio para la próxima persona.": "In a few seconds it goes back to the start for the next person.",
    "Enter abre el primero · Esc cierra": "Enter opens the first · Esc closes",
    "Es tu visita número {0}": "It's your visit number {0}",
    "Esconde online ese porcentaje de horarios libres, siempre los mismos. 0 muestra todos.": "Hides that percentage of free times online, always the same ones. 0 shows them all.",
    "Escribí tu nombre.": "Write your name.",
    "Ese bono no se vende online.": "That package isn't sold online.",
    "Ese monto no está a la venta.": "That amount isn't for sale.",
    "Espera hace {0} min": "Waiting for {0} min",
    "Esta página se actualiza sola.": "This page updates by itself.",
    "Este negocio no tiene fila online.": "This business has no online line.",
    "Este negocio no tiene la fila sin turno.": "This business has no walk-in line.",
    "Este negocio no vende bonos por la página.": "This business doesn't sell packages on its page.",
    "Este negocio no vende gift cards online.": "This business doesn't sell gift cards online.",
    "Este servicio no se reserva con horario: elegí el día y el negocio te confirma la hora.": "This service isn't booked with a time: choose the day and the business confirms the time.",
    "Este servicio se pide sin horario: el negocio te escribe para coordinar.": "This service is requested without a time: the business writes to you to arrange it.",
    "Este servicio se reserva con horario.": "This service is booked with a time.",
    "Estás trabajando desde hace un rato.": "You've been working for a while.",
    "Explorar negocios": "Explore businesses",
    "Falta 1": "1 missing",
    "Falta aceptar el consentimiento": "You still need to agree to the consent",
    "Falta aceptar el consentimiento del servicio.": "You still need to agree to the service's consent.",
    "Falta pagar la seña: pedile el link al mostrador.": "The deposit isn't paid yet: ask the front desk for the link.",
    "Falta tu zona": "Your area is missing",
    "Faltan {0}": "{0} missing",
    "Feriados cargados como días cerrados": "Holidays added as closed days",
    "Feriados de Argentina": "Argentina's holidays",
    "Fichaje": "Time clock",
    "Fila": "Line",
    "Fila de {0}": "{0}'s line",
    "Foto de referencia": "Reference photo",
    "Foto de referencia (opcional)": "Reference photo (optional)",
    "Foto enviada.": "Photo sent.",
    "Fotos de trabajos": "Work photos",
    "Fotos de trabajos (links https, uno por línea)": "Work photos (https links, one per line)",
    "Gift cards para vender online": "Gift cards to sell online",
    "Gift cards para vender online (montos)": "Gift cards to sell online (amounts)",
    "Gift cards por vencer": "Gift cards about to expire",
    "Guardado": "Saved",
    "Habla {0}": "Speaks {0}",
    "Hasta 5 precios, con números.": "Up to 5 prices, as numbers.",
    "Hasta 6 montos de gift card.": "Up to 6 gift card amounts.",
    "Hasta 6 opciones.": "Up to 6 options.",
    "Hasta 8; se ven en el equipo de tu página.": "Up to 8; they show in the team on your page.",
    "Hay 1 persona antes que vos.": "There's 1 person ahead of you.",
    "Hay {0} personas antes que vos.": "There are {0} people ahead of you.",
    "Hola {0}, quedó pendiente {1} de tu turno de {2} del {3}.": "Hi {0}, {1} is still due for your {2} on {3}.",
    "Hola {0}, te paso el presupuesto de {1}: {2}": "Hi {0}, here's the quote from {1}: {2}",
    "Hola {0}.": "Hi {0}.",
    "Hola, quiero sumarme al turno {0} ({1}).": "Hi, I'd like to join the booking {0} ({1}).",
    "Horarios fijos": "Fixed times",
    "Horarios, equipo y descuentos": "Times, team and discounts",
    "Horas de turnos por día": "Booked hours per day",
    "Horas de {0}": "Hours in {0}",
    "Idiomas": "Languages",
    "Idiomas que habla, separados por coma": "Languages they speak, separated by commas",
    "Importar": "Import",
    "Importar servicios desde un CSV": "Import services from a CSV",
    "Imprimir liquidación": "Print settlement",
    "Inglés, portugués": "English, Portuguese",
    "La fila está apagada. Prendela en Negocio.": "The line is off. Turn it on in Business.",
    "La foto tiene que ser JPG, PNG o WebP de hasta 2 MB.": "The photo must be JPG, PNG or WebP up to 2 MB.",
    "La imagen pesa más de 2 MB.": "The image is over 2 MB.",
    "Le avisamos (simulado)": "We let them know (simulated)",
    "Le avisamos que pase (simulado)": "We told them to come in (simulated)",
    "Le llega a {0}. El pago es simulado por ahora.": "It goes to {0}. The payment is simulated for now.",
    "Liquidación de {0} · {1}": "Settlement for {0} · {1}",
    "Llegó {0}": "Arrived {0}",
    "Lo que más destacan en las reseñas": "What reviews praise most",
    "Los clientes las compran en tu página (pago simulado por ahora). Vacío no vende.": "Customers buy them on your page (simulated payment for now). Empty sells none.",
    "Los feriados fijos, con Carnaval y Viernes Santo según la Pascua. Los trasladables y los puentes cambian cada año por decreto: cargalos a mano en Días cerrados.": "The fixed holidays, with Carnival and Good Friday worked out from Easter. Movable holidays and bridge days change every year by decree: add them by hand in Closed days.",
    "Los horarios fijos van como 09:00, separados por comas.": "Fixed times go like 09:00, separated by commas.",
    "Los que llegan sin turno se anotan en {0}/{1}/fila. Esta lista se actualiza sola.": "Walk-ins sign up at {0}/{1}/fila. This list updates by itself.",
    "Los turnos con seña no se pueden repetir todas las semanas. Reservá de a uno.": "Bookings with a deposit can't repeat every week. Book them one at a time.",
    "Mandamos la agenda de mañana a {0} del equipo (simulado)": "We sent tomorrow's schedule to {0} on the team (simulated)",
    "Mandar una foto de referencia": "Send a reference photo",
    "Mandarla por WhatsApp": "Send it on WhatsApp",
    "Mandarles un saludo": "Send them a greeting",
    "Mandarlo al grupo": "Send it to the group",
    "Marcar atendidos": "Mark attended",
    "Mensaje (opcional)": "Message (optional)",
    "Mensajes al equipo y al negocio": "Messages to the team and the business",
    "Mismo día y hora. Si alguna semana no hay lugar, te avisamos cuál.": "Same day and time. If a week has no room, we'll tell you which.",
    "Monto con el segundo medio": "Amount with the second method",
    "Más de 7 días": "More than 7 days",
    "Más de tu página": "More on your page",
    "Más del mes": "More about the month",
    "Nadie reservó en el mes: {0}": "Nobody booked this month: {0}",
    "Negocios que reservan con Turnos y eligieron aparecer acá.": "Businesses that take bookings with Turnos and chose to show up here.",
    "No": "No",
    "No buscamos a nadie": "We're not looking for anyone",
    "No encontramos esa foto.": "We couldn't find that photo.",
    "No encontramos ese presupuesto. Revisá el link.": "We couldn't find that quote. Check the link.",
    "No encontramos negocios con esa búsqueda.": "We found no businesses for that search.",
    "No estás en turno.": "You're not on shift.",
    "No había lugar: {0}.": "There was no room: {0}.",
    "No hay nadie esperando.": "Nobody is waiting.",
    "No hay notas de visitas anteriores.": "No notes from earlier visits.",
    "Nombre del cliente": "Customer's name",
    "Nombre o servicio": "Name or service",
    "Nota para quien se sume (opcional)": "Note for whoever joins (optional)",
    "Notas anteriores": "Earlier notes",
    "Novedades": "News",
    "Nuevo presupuesto": "New quote",
    "O anotate en la fila": "Or join the line",
    "Online no toma más que esto en un día. Vacío no pone límite.": "Online takes no more than this in a day. Empty sets no limit.",
    "Online solo empieza a esas horas, separadas por comas. Vacío usa el paso de siempre.": "Online only starts at those times, separated by commas. Empty uses the usual step.",
    "Opciones del servicio": "Service options",
    "Otro ítem": "Another item",
    "Otro ítem; precio (opcional)": "Another item; price (optional)",
    "Pagar y recibir el código": "Pay and get the code",
    "Pagar {0}": "Pay {0}",
    "Para no guardar datos de más. Se borran nombre, teléfono, email y notas; los turnos quedan en los reportes sin nombre.": "So you don't keep more data than you need. Name, phone, email and notes are erased; the bookings stay in the reports without a name.",
    "Para quién es (opcional)": "Who it's for (optional)",
    "Para servicios a domicilio: el cliente elige su zona y se suma el recargo.": "For home services: the customer picks their area and the surcharge is added.",
    "Para una computadora compartida. 0 no la cierra.": "For a shared computer. 0 never signs out.",
    "Parecer ocupado (%)": "Look busy (%)",
    "Pasado {0} min": "{0} min over",
    "Pasar el cobro a otro profesional": "Move the payment to another professional",
    "Pausa antes (minutos)": "Break before (minutes)",
    "Pedido enviado: el dueño lo tiene que aprobar.": "Request sent: the owner has to approve it.",
    "Pedido, falta aprobar": "Requested, waiting for approval",
    "Pedimos confirmar a {0} (simulado)": "We asked {0} to confirm (simulated)",
    "Pedir el pago": "Ask for payment",
    "Pedir que borren mis datos": "Ask to erase my data",
    "Pedir que confirmen": "Ask them to confirm",
    "Pedir turno": "Request a booking",
    "Pediste que borren tus datos. El negocio lo va a hacer.": "You asked to erase your data. The business will do it.",
    "Peluquería, consultorio, cancha...": "Hair salon, practice, court...",
    "Peluquería, consultorio...": "Hair salon, practice...",
    "Pide turno sin horario": "Requests a booking without a time",
    "Pidieron borrar sus datos": "Asked to erase their data",
    "Pidió que borren sus datos.": "Asked to erase their data.",
    "Podés transferir a: {0}": "You can transfer to: {0}",
    "Poné el nombre y al menos un ítem.": "Add the name and at least one item.",
    "Por ejemplo 10% para quien reserva con 7 días o más.": "For example 10% for those who book 7 days or more ahead.",
    "Por ejemplo: Sé que el tratamiento puede causar enrojecimiento.": "For example: I know the treatment can cause redness.",
    "Por ejemplo: nivel intermedio": "For example: intermediate level",
    "Por zona": "By area",
    "Precio a consultar": "Price on request",
    "Precios a elegir": "Prices to choose from",
    "Precios a elegir (pagá lo que puedas)": "Prices to choose from (pay what you can)",
    "Presupuesto": "Quote",
    "Presupuesto creado": "Quote created",
    "Presupuesto de {0}": "Quote from {0}",
    "Presupuestos": "Quotes",
    "Propina online {0}": "Online tip {0}",
    "Quedan {0} min": "{0} min left",
    "Quiero sumarme": "I want to join",
    "Regalar una gift card": "Give a gift card",
    "Regalá una gift card": "Give a gift card",
    "Repetir cada semana": "Repeat every week",
    "Repetir cada semana hasta": "Repeat every week for up to",
    "Repetir cada semana hasta (semanas)": "Repeat every week for up to (weeks)",
    "Reservando con {0} días o más de anticipación tenés {1}% de descuento.": "Booking {0} days or more ahead gets you {1}% off.",
    "Reservar ahora": "Book now",
    "Reservar otro a la misma hora (venimos varios)": "Book another at the same time (several of us are coming)",
    "Reservar turno": "Book",
    "Reservas por hora del día": "Bookings by hour of the day",
    "Retira: {0}": "Picks up: {0}",
    "Revisá las novedades: fecha como 2027-01-10 y un título.": "Check the news: a date like 2027-01-10 and a title.",
    "Revisá las zonas.": "Check the areas.",
    "Revisá los atajos: cada uno lleva un texto y servicios que existan.": "Check the shortcuts: each needs a text and services that exist.",
    "Ruta del día ({0})": "Today's route ({0})",
    "Salir de la fila": "Leave the line",
    "Saliste de la fila.": "You left the line.",
    "Saludo mandado a {0} (simulado)": "Greeting sent to {0} (simulated)",
    "Se fue": "Left",
    "Se ven en tu página, la más nueva primero. Hasta 10.": "They show on your page, newest first. Up to 10.",
    "Sección": "Section",
    "Segundo medio": "Second method",
    "Segundo medio de pago": "Second payment method",
    "Sin fotos.": "No photos.",
    "Sin seña: el cliente puede reservar el mismo horario las semanas siguientes. 0 no ofrece.": "Without a deposit: the customer can book the same time on the following weeks. 0 doesn't offer it.",
    "Sin turno: anotate y te avisamos cuando te toque.": "No booking: sign up and we'll tell you when it's your turn.",
    "Sin venir hace": "Not coming for",
    "Solo esta vez": "Just this time",
    "Son demasiadas semanas para repetir este servicio.": "That's too many weeks to repeat this service.",
    "Suele venir los {0} a las {1}": "Usually comes on {0} at {1}",
    "Sumar otro servicio a continuación": "Add another service right after",
    "Sumar otro servicio a las {0}…": "Add another service at {0}…",
    "Talle, tipo de piel, mascota": "Size, skin type, pet",
    "También quedaron reservados: {0}.": "Also booked: {0}.",
    "Te guardamos: {0} (se paga en el local)": "We're keeping for you: {0} (paid at the place)",
    "Te queda 1 sesión en el bono": "You have 1 session left in your package",
    "Te quedan {0} sesiones en el bono": "You have {0} sessions left in your package",
    "Te regalo una gift card de {0} en {1}. Código: {2}": "Here's a {0} gift card for {1}. Code: {2}",
    "Tel. de quien viene: {0}": "Phone of who's coming: {0}",
    "Teléfono (opcional)": "Phone (optional)",
    "Teléfono de esa persona (opcional, le llega el recordatorio)": "That person's phone (optional, they get the reminder)",
    "Terminado": "Finished",
    "Terminar": "Finish",
    "Terminar mi turno": "End my shift",
    "Texto grande": "Large text",
    "Tiempo libre antes de cada turno, para preparar el lugar.": "Free time before each booking, to get the place ready.",
    "Tiene turno y quiere uno antes": "Has a booking and wants an earlier one",
    "Tiene turnos por venir: cancelalos antes de borrar sus datos.": "They have upcoming bookings: cancel them before erasing their data.",
    "Tienen saldo y vencen en los próximos 30 días.": "They have balance and expire in the next 30 days.",
    "Todavía no hay mensajes al equipo.": "No messages to the team yet.",
    "Todavía no hiciste presupuestos.": "You haven't made any quotes yet.",
    "Tu código: ": "Your code: ",
    "Tu nombre": "Your name",
    "Tu teléfono, para avisarte (opcional)": "Your phone, to let you know (optional)",
    "Una imagen de hasta 2 MB.": "An image up to 2 MB.",
    "Una por línea: fecha; título; texto. Por ejemplo: 2027-01-10; Llegó el verano; Abrimos los sábados": "One per line: date; title; text. For example: 2027-01-10; Summer is here; We open on Saturdays",
    "Una por línea: zona; recargo. Por ejemplo: Palermo; 0": "One per line: area; surcharge. For example: Palermo; 0",
    "Uno de los productos ya no está o no alcanza el stock.": "One of the products is gone or there isn't enough stock.",
    "Uno por línea: nombre; minutos de más; precio de más. Por ejemplo: Pelo largo; 15; 3000": "One per line: name; extra minutes; extra price. For example: Long hair; 15; 3000",
    "Uno por línea: texto; servicios separados por coma. Por ejemplo: Me quiero cortar; Corte, Corte y barba": "One per line: text; services separated by commas. For example: I want a haircut; Haircut, Haircut and beard",
    "Vale hasta el {0}.": "Valid until {0}.",
    "Venció el {0}.": "Expired on {0}.",
    "Ver mi lugar en la fila": "See my place in line",
    "Volver a la web de {0}": "Back to {0}'s website",
    "Y la semana siguiente": "And the following week",
    "Y las {0} semanas siguientes": "And the following {0} weeks",
    "Ya mandaste el comprobante. Podés mandar otro.": "You already sent the receipt. You can send another.",
    "Ya mandaste el máximo de fotos para este turno.": "You've already sent the most photos for this booking.",
    "Ya te atendieron. ¡Gracias!": "You've been seen. Thank you!",
    "Zona": "Area",
    "Zona: {0}": "Area: {0}",
    "Zonas a domicilio": "Home service areas",
    "bonos vendidos online": "packages sold online",
    "de anticipación al reservar online": "ahead when booking online",
    "de propinas online": "in online tips",
    "falta 1": "1 missing",
    "faltan {0}": "{0} missing",
    "gift cards vendidas online": "gift cards sold online",
    "hace más de 60 días, de todo el historial": "over 60 days ago, of all time",
    "no acepta promos": "doesn't accept promos",
    "pidieron lista de espera": "asked for the waitlist",
    "queda 1 lugar": "1 spot left",
    "quedan {0} lugares": "{0} spots left",
    "sigue": "ongoing",
    "trabajando": "working",
    "turnos cambiados de horario": "bookings moved to another time",
    "turnos en los próximos 30 días": "bookings in the next 30 days",
    "vinieron por primera vez": "came for the first time",
    "vinieron una sola vez": "came only once",
    "visitas a tu página": "visits to your page",
    "{0} clientes borrados": "{0} customers erased",
    "{0} de {1} cambiados": "{0} of {1} changed",
    "{0} en {1}, {2}: son {3} en total, {4} cada uno.": "{0} at {1}, {2}: it's {3} in total, {4} each.",
    "{0} huecos libres": "{0} free gaps",
    "{0} meses": "{0} months",
    "{0} min menos": "{0} min less",
    "{0} min más": "{0} min more",
    "{0} recibieron aviso": "{0} got a notice",
    "{0} retiran productos": "{0} pick up products",
    "{0} servicios nuevos, {1} filas salteadas": "{0} new services, {1} rows skipped",
    "{0} volvieron en 60 días": "{0} came back within 60 days",
    "{0}% terminó reservando": "{0}% ended up booking",
    "¡Listo! Pagaste {0} (pago simulado).": "Done! You paid {0} (simulated payment).",
    "¡Listo! Tenés {0} sesiones de {1} (pago simulado).": "Done! You have {0} sessions of {1} (simulated payment).",
    "¡Listo! {0} te escribe para darte el horario del {1}.": "Done! {0} will write to you with the time for {1}.",
    "¡Listo, {0}!": "Done, {0}!",
    "¡Sos el próximo!": "You're next!",
    "¡Te toca! Acercate.": "It's your turn! Come over.",
    "¿Borrar el presupuesto de {0}?": "Delete {0}'s quote?",
    "¿Borrar los datos de los clientes sin turnos hace más de {0} meses? No se puede deshacer.": "Erase the data of customers with no bookings in over {0} months? This can't be undone.",
    "¿Borrar los datos de {0}? No se puede deshacer.": "Erase {0}'s data? This can't be undone.",
    "¿Cuánto querés pagar?": "How much do you want to pay?",
    "¿Cuántos faltan?": "How many are missing?",
    "¿En qué momento?": "At what time of day?",
    "¿Entre cuántos?": "Split between how many?",
    "¿Pedirle a {0} que borre tus datos? Tus turnos que vienen no se cancelan solos.": "Ask {0} to erase your data? Your upcoming bookings aren't cancelled by themselves.",
    "¿Preferís cambiarlo de día u hora en vez de cancelarlo?": "Would you rather move it to another day or time instead of cancelling?",
    "¿Querés dejar una propina?": "Would you like to leave a tip?",
    "¿Querés que te guardemos un producto? Lo pagás en el local": "Want us to keep a product for you? You pay at the place",
    "¿Qué necesitás?": "What do you need?",
    "¿Qué te gustó más? (opcional)": "What did you like most? (optional)",
    "¿Te falta gente? Publicalo en la página": "Need more people? Post it on the page",
    "¿Ya transferiste? Mandá el comprobante": "Already transferred? Send the receipt",
    "¿{0} {1} turnos?": "{0} {1} bookings?",
    "Wi-Fi": "Wi-Fi",
    "Estacionamiento": "Parking",
    "Acceso para silla de ruedas": "Wheelchair access",
    "Aire acondicionado": "Air conditioning",
    "Pago con tarjeta": "Card payment",
    "Se aceptan mascotas": "Pets welcome",
    "Apto para chicos": "Kid friendly",
    "Café o algo para tomar": "Coffee or something to drink",
    "Duchas": "Showers",
    "Lockers": "Lockers",
    "Turno nuevo": "New booking",
    "Reservaron para hoy": "Booked for today",
    "Agenda de mañana": "Tomorrow's schedule",
    "Dispositivo nuevo": "New device",
    "Llegó su cliente": "Their customer arrived",
    "Llamado de la fila": "Called from the line",
    "Pedido de confirmación": "Confirmation request",
    "Aniversario": "Anniversary",
    "Bono por vencer": "Package about to expire",
    "Ya te atendemos": "We're ready for you",
    "Puntualidad": "Punctuality",
    "La atención": "The service",
    "La limpieza": "Cleanliness",
    "El resultado": "The result",
    "El precio": "The price",
    "El ambiente": "The atmosphere",
    "Año nuevo": "New Year's Day",
    "Carnaval": "Carnival",
    "Día de la Memoria": "Day of Remembrance",
    "Malvinas": "Malvinas Day",
    "Viernes Santo": "Good Friday",
    "Día del Trabajador": "Labor Day",
    "Revolución de Mayo": "May Revolution",
    "Día de la Bandera": "Flag Day",
    "Día de la Independencia": "Independence Day",
    "Inmaculada Concepción": "Immaculate Conception",
    "Navidad": "Christmas",
    "Mes": "Month",
    "Cancelar igual": "Cancel anyway",
    " Atención preferente (mayores, embarazadas, discapacidad)": " Priority service (older people, pregnant women, disability)",
    " Atención preferente (mayores, embarazadas, personas con discapacidad)": " Priority service (older people, pregnant women, people with a disability)",
    " Copiar solos los gastos fijos del mes anterior": " Copy last month's fixed expenses by themselves",
    " Resumen de ayer a mi WhatsApp cada día (simulado)": " Yesterday's summary to my WhatsApp every day (simulated)",
    " Resumen de la semana los lunes (simulado)": " The week's summary on Mondays (simulated)",
    " Solo para clientes con membresía": " Only for customers with a membership",
    " Venderlo en la página (pago simulado)": " Sell it on the page (simulated payment)",
    "3 días": "3 days",
    "Abrir la fila": "Open the line",
    "Activar el plan": "Turn the plan on",
    "Agendar seguimiento": "Schedule a follow-up",
    "Al marcar el turno como atendido se descuentan del stock.": "Marking the booking attended takes them from the stock.",
    "Alquiler del sillón por mes": "Chair rent per month",
    "Anotado": "Added",
    "Anotar": "Add",
    "Anotar a alguien sin celular": "Add someone without a phone",
    "Archivo guardado": "File saved",
    "Atajo: S llama al siguiente.": "Shortcut: S calls the next one.",
    "Atención preferente": "Priority service",
    "Avisamos a {0} clientes (simulado)": "We told {0} customers (simulated)",
    "Avisar a los clientes de un profesional": "Tell a professional's customers",
    "Avisaste que necesitás: {0}": "You said you need: {0}",
    "Bajar a {0}": "Move {0} down",
    "Bajar la lista": "Download the list",
    "Bajar mis datos": "Download my data",
    "Buscar cliente": "Find a customer",
    "Buscar cliente para la membresía": "Find a customer for the membership",
    "Buscar lugar": "Find a time",
    "Cancelar tarde: menos de (horas)": "Late cancellation: less than (hours)",
    "Canceló tarde": "Cancelled late",
    "Cantidad de {0}": "Amount of {0}",
    "Cargo": "Fee",
    "Cargo por cancelar tarde": "Late cancellation fee",
    "Cargo por no venir": "No-show fee",
    "Cargos (simulados, quedan como deuda del cliente)": "Fees (simulated, kept as the customer's debt)",
    "Cargos por cancelar tarde y no venir": "Late cancellation and no-show fees",
    "Cargos que deben": "Fees owed",
    "Cargá productos en Productos para usarlos como insumos.": "Add products in Products to use them as supplies.",
    "Cerrado. Cancelamos {0} turnos y les avisamos (simulado).": "Closed. We cancelled {0} bookings and told them (simulated).",
    "Cerrar el resto del día": "Close the rest of the day",
    "Cerrar la fila por hoy": "Close the line for today",
    "Clientes en riesgo": "Customers at risk",
    "Cobrado": "Paid",
    "Cobrados": "Paid",
    "Cobros de hoy fuera de turnos": "Today's payments outside bookings",
    "Como le quede cómodo al negocio": "Whatever suits the business",
    "Compartir la propina con": "Share the tip with",
    "Con tolerancia, quien no aparece en ese tiempo después de llamarlo sale de la fila. Los minutos por persona calculan la espera.": "With a tolerance, whoever doesn't show up that long after being called leaves the line. The minutes per person estimate the wait.",
    "Costo de insumos por turno: {0}": "Supplies cost per booking: {0}",
    "Crear link de un solo uso": "Create a one-use link",
    "Crear plan": "Create plan",
    "Cómo anduvo la fila (30 días)": "How the line went (30 days)",
    "Cómo pagó el primer mes": "How they paid the first month",
    "Cómo preferís que te escriban": "How you'd like to be contacted",
    "Dar membresía": "Give membership",
    "Dar una": "Give one",
    "Dar una membresía en el local": "Give a membership at the counter",
    "De esos, fijos": "Of those, fixed",
    "Debe {0}": "Owes {0}",
    "Debe {0} en cargos. ": "Owes {0} in fees. ",
    "Descripción del plan": "Plan description",
    "Descuento en cada turno (%)": "Discount on each booking (%)",
    "Día del seguimiento": "Follow-up day",
    "Días": "Days",
    "Días solo por orden de llegada (sin turnos online)": "Walk-in only days (no online bookings)",
    "El archivo tiene que pesar menos de 2 MB.": "The file has to be under 2 MB.",
    "El archivo tiene que ser una foto o un PDF de menos de 2 MB.": "The file has to be a picture or a PDF under 2 MB.",
    "El mes: punto de equilibrio y proyección": "The month: break-even and projection",
    "Elegí a otro profesional para compartir la propina.": "Pick another professional to share the tip.",
    "Elegí cliente y plan.": "Pick a customer and a plan.",
    "En camino": "On the way",
    "En curso": "In progress",
    "En la agenda, un botón arranca la nota de la visita con este texto.": "In the agenda, a button starts the visit's note with this text.",
    "Equipo: horas, pago por hora y alquiler": "Team: hours, hourly pay and rent",
    "Esa persona ya no está esperando.": "That person isn't waiting anymore.",
    "Escribí el nombre.": "Write the name.",
    "Escribí la fórmula.": "Write the formula.",
    "Ese cargo ya se cobró o se perdonó.": "That fee was already paid or waived.",
    "Ese día se atiende solo por orden de llegada, sin turnos online.": "That day is walk-in only, with no online bookings.",
    "Ese plan no existe o está pausado.": "That plan doesn't exist or is paused.",
    "Espera aproximada: {0} min": "Approximate wait: {0} min",
    "Este link es para otro servicio.": "This link is for another service.",
    "Este link no existe o lo borraron.": "This link doesn't exist or was deleted.",
    "Este link ya se usó para reservar.": "This link was already used to book.",
    "Este servicio es solo para clientes con membresía.": "This service is only for customers with a membership.",
    "Estoy en camino": "I'm on my way",
    "Está pausada.": "It's paused.",
    "Facturación por hora del día": "Revenue by hour of the day",
    "Faltan {0} para cubrir los gastos del mes.": "{0} still needed to cover the month's expenses.",
    "Faltas por servicio y por hora": "No-shows by service and by hour",
    "Fila sin turno": "Walk-in line",
    "Fila, cargos y resúmenes": "Line, fees and summaries",
    "Fotos y archivos": "Pictures and files",
    "Fórmula o receta": "Formula or recipe",
    "Fórmulas": "Formulas",
    "Gastos": "Expenses",
    "Generados": "Added",
    "Guardar fórmula": "Save formula",
    "Guardar insumos": "Save supplies",
    "Hola, quería hacer un pedido:": "Hi, I'd like to place an order:",
    "Horarios más pedidos": "Busiest times",
    "Horas libres de las próximas 2 semanas": "Free hours in the next 2 weeks",
    "Hoy atendemos solo por orden de llegada.": "Today we only take walk-ins.",
    "Hoy no hubo cobros de cargos ni membresías.": "No fees or memberships were paid today.",
    "Ingresó": "Came in",
    "Insumos guardados": "Supplies saved",
    "Insumos que usa": "Supplies it uses",
    "Insumos usados en el mes": "Supplies used this month",
    "La fila abrió": "The line is open",
    "La fila cerró por hoy": "The line closed for today",
    "La fila cerró por hoy.": "The line closed for today.",
    "La fila está cerrada por hoy: nadie más se puede anotar.": "The line is closed for today: nobody else can join.",
    "La fila está llena por ahora. Probá en un rato.": "The line is full for now. Try again in a while.",
    "Le avisaste al negocio que estás en camino.": "You told the business you're on your way.",
    "Le quedan {0} turnos incluidos": "{0} included bookings left",
    "Le quedan {0} turnos incluidos.": "{0} included bookings left.",
    "Libres ahora: {0}": "Free now: {0}",
    "Link creado": "Link created",
    "Links de un solo uso": "One-use links",
    "Lista de compras": "Shopping list",
    "Llamado {0}": "Called {0}",
    "Llamamos al siguiente (simulado)": "We called the next one (simulated)",
    "Llamar a {0}": "Call {0}",
    "Llamar al siguiente (S)": "Call the next one (S)",
    "Llegaron": "Arrived",
    "Lo antes posible con cada profesional": "Soonest with each professional",
    "Lo vas a ver en la agenda ese día": "You'll see it in the agenda that day",
    "Los gastos del mes ya están cubiertos.": "The month's expenses are already covered.",
    "Margen por servicio (insumos)": "Margin by service (supplies)",
    "Membresía": "Membership",
    "Membresía creada": "Membership created",
    "Membresía, cargos y ficha": "Membership, fees and records",
    "Membresías": "Memberships",
    "Membresías y cargos": "Memberships and fees",
    "Miembro": "Member",
    "Miembros": "Members",
    "Miembros activos": "Active members",
    "Minutos por persona": "Minutes per person",
    "Mitad para {0}": "Half for {0}",
    "Más números": "More numbers",
    "Máximo de personas en la fila": "Most people in the line",
    "Nadie atrasado por ahora.": "Nobody is overdue for now.",
    "Nadie debe cargos.": "Nobody owes fees.",
    "Nadie libre ahora.": "Nobody is free now.",
    "Nadie tiene membresía todavía.": "Nobody has a membership yet.",
    "Necesita: {0}": "Needs: {0}",
    "No debe cargos.": "Owes no fees.",
    "No encontramos esa membresía.": "We couldn't find that membership.",
    "No encontramos ese cargo.": "We couldn't find that fee.",
    "No falta nada por ahora.": "Nothing is running out for now.",
    "No hay clientes a quienes avisar.": "There are no customers to tell.",
    "No hay lugar en los próximos 60 días.": "No room in the next 60 days.",
    "No se cobra ninguna tarjeta: el cargo queda anotado y se paga en el local. 0 no cobra.": "No card is charged: the fee is written down and paid at the counter. 0 charges nothing.",
    "Nombre de quien llegó": "Name of who arrived",
    "Nombre del plan": "Plan name",
    "Nota con plantilla": "Note from template",
    "Nota del equipo": "Team note",
    "Nuevo plan": "New plan",
    "N° {0}": "No. {0}",
    "Otros cobros y propinas": "Other payments and tips",
    "Pago por hora": "Hourly pay",
    "Para quién es el link": "Who the link is for",
    "Para tu turno: {0}": "For your booking: {0}",
    "Parte del cargo para el profesional (%)": "Professional's part of the fee (%)",
    "Pasá": "Come in",
    "Pasó la tolerancia": "Past the grace time",
    "Pausada": "Paused",
    "Pausar": "Pause",
    "Pausar el plan": "Pause the plan",
    "Pedir por WhatsApp": "Order by WhatsApp",
    "Pendientes": "Pending",
    "Perdonado": "Waived",
    "Perdonados": "Waived",
    "Perdonar": "Waive",
    "Plan": "Plan",
    "Plan creado": "Plan created",
    "Plan mensual": "Monthly plan",
    "Plan {0}: se renueva el {1}.": "{0} plan: renews on {1}.",
    "Planes": "Plans",
    "Plantilla de la nota del equipo": "Team note template",
    "Poné un nombre y un precio.": "Add a name and a price.",
    "Por ejemplo: 7.1 + 20 vol, 35 min": "For example: 7.1 + 20 vol, 35 min",
    "Por ejemplo: Fórmula: · Tiempo: · Próxima vez:": "For example: Formula: · Time: · Next time:",
    "Por ejemplo: venir con el pelo seco": "For example: come with dry hair",
    "Por hora": "By hour",
    "Por llegar": "Coming",
    "Por orden de llegada, sin turnos online: {0}.": "Walk-in only, no online bookings: {0}.",
    "Por servicio": "By service",
    "Precio por mes": "Price per month",
    "Promedio": "Average",
    "Propinas: {0}": "Tips: {0}",
    "Proyección del mes": "The month's projection",
    "Próximo turno ({0})": "Next booking ({0})",
    "Qué hacer": "What to do",
    "Qué incluye (opcional)": "What it includes (optional)",
    "Qué traer o cómo prepararse": "What to bring or how to get ready",
    "Rampa, silla, un lugar tranquilo...": "A ramp, a chair, a quiet place...",
    "Reanudar": "Resume",
    "Reservado para lo que queda": "Booked for the rest",
    "Reservás con tu link personal: sirve para un solo turno.": "You're booking with your personal link: it works for one booking.",
    "Resúmenes y gastos": "Summaries and expenses",
    "Sacar de la página": "Take off the page",
    "Se anotan hasta las": "They join until",
    "Se renueva el {0}": "Renews on {0}",
    "Se ve al reservar, en su turno y en la confirmación.": "Shown when booking, on their booking and in the confirmation.",
    "Se vende en la página": "Sold on the page",
    "Seguimiento": "Follow-up",
    "Servicio del link": "The link's service",
    "Servicios para revisar (poca demanda)": "Services to review (low demand)",
    "Si cancelás ahora, hay un cargo de {0}.": "If you cancel now, there's a {0} fee.",
    "Si cancelás con menos de {0} h, hay un cargo de {1}.": "If you cancel less than {0} h ahead, there's a {1} fee.",
    "Si no venís, hay un cargo de {0}.": "If you don't come, there's a {0} fee.",
    "Si podés, elegí otro horario: vas a esperar menos.": "If you can, pick another time: you'll wait less.",
    "Sin cobros de cargos ni membresías.": "No fees or memberships paid.",
    "Sin fórmulas.": "No formulas.",
    "Sin insumos usados.": "No supplies used.",
    "Sin lugar": "No room",
    "Sin membresía. ": "No membership. ",
    "Sin proveedor": "No supplier",
    "Sin registrar el pago": "Without recording a payment",
    "Sin turnos": "No bookings",
    "Sin usar": "Not used",
    "Solo miembros": "Members only",
    "Solo para clientes con membresía.": "Only for customers with a membership.",
    "Subir a {0}": "Move {0} up",
    "Subir archivo": "Upload a file",
    "Subir foto (antes y después) o PDF, hasta 2 MB": "Upload a picture (before and after) or a PDF, up to 2 MB",
    "Suele venir cada": "Usually comes every",
    "Sumarme": "Join",
    "Sumarme a {0}": "Join {0}",
    "Tablero": "Board",
    "Te quedan {0} turnos incluidos este mes.": "You have {0} included bookings left this month.",
    "Tenés el plan {0}.": "You have the {0} plan.",
    "Tenés un link personal para reservar una vez.": "You have a personal link to book once.",
    "Tenés {0} de cargos pendientes con {1}. Se pagan en el local.": "You owe {0} in fees to {1}. They're paid at the counter.",
    "Terminados": "Done",
    "Toda para {0}": "All for {0}",
    "Todavía no hay datos.": "No data yet.",
    "Todavía no hay planes.": "No plans yet.",
    "Tolerancia al llamarlo (minutos)": "Grace time after calling (minutes)",
    "Tu número: {0}": "Your number: {0}",
    "Turnos incluidos por mes": "Bookings included per month",
    "Un link para una persona: reserva una vez y deja de andar.": "A link for one person: they book once and it stops working.",
    "Usado": "Used",
    "Vamos con 20 minutos de demora": "We're running 20 minutes late",
    "Vender en la página": "Sell on the page",
    "Ver la semana": "See the week",
    "Visitas": "Visits",
    "WhatsApp del proveedor": "Supplier's WhatsApp",
    "WhatsApp del proveedor de {0}": "WhatsApp of {0}'s supplier",
    "Ya hay 20 archivos en esta ficha.": "This card already has 20 files.",
    "Ya pasó la hora para anotarse en la fila hoy.": "It's past the time to join the line today.",
    "Ya tiene una membresía.": "They already have a membership.",
    "alquiler {0}": "rent {0}",
    "cargos {0}": "fees {0}",
    "espera promedio": "average wait",
    "facturó {0}": "billed {0}",
    "insumos {0}": "supplies {0}",
    "pago {0}": "pay {0}",
    "por mes": "per month",
    "queda {0}": "leaves {0}",
    "se anotaron": "joined",
    "se fueron": "left",
    "sin lugar en 2 semanas": "no room in 2 weeks",
    "suele venir cada {0}": "usually every {0}",
    "y {0} más": "and {0} more",
    "{0} (hasta las {1})": "{0} (until {1})",
    "{0} clientes atrasados; en cada visita dejan {1} en total.": "{0} customers overdue; together they leave {1} per visit.",
    "{0} h libres": "{0} h free",
    "{0} h reservadas": "{0} h booked",
    "{0} para el profesional": "{0} for the professional",
    "{0} por hora": "{0} per hour",
    "{0} por mes": "{0} per month",
    "{0} turnos en 60 días": "{0} bookings in 60 days",
    "{0} turnos incluidos por mes": "{0} bookings included per month",
    "{0}% menos en cada turno": "{0}% off every booking",
    "{0}: quedan {1}, comprar {2}": "{0}: {1} left, buy {2}",
    "¡Listo! Ya sos parte de {0}. Se renueva el {1}. Pago simulado: no se cobró nada.": "Done! You're now part of {0}. It renews on {1}. Simulated payment: nothing was charged.",
    "¿Borrar {0}?": "Delete {0}?",
    "¿Necesitás algo para venir? (opcional)": "Do you need anything to come? (optional)",
    "¿Por qué cerrás el resto del día? Lo reciben los clientes que faltan.": "Why are you closing the rest of the day? The customers still to come get it.",
    "¿Terminar la membresía de {0}?": "End {0}'s membership?",
  },
  pt: {
    "El negocio no toma reservas online por las faltas anteriores. Escribile directamente.": "O negócio não aceita agendamentos online por causa de faltas anteriores. Fale direto com ele.",
    "Este servicio no se ofrece ese día. Probá otro.": "Este serviço não é oferecido nesse dia. Tente outro.",
    "Se reserva online: {0}.": "Reservas online: {0}.",
    "Antes de venir: {0}": "Antes de vir: {0}",
    "Ese día ya no quedan lugares para este servicio. Probá otro día.": "Esse dia não tem mais vagas para este serviço. Tente outro dia.",
    "Ya tenés el máximo de turnos que este negocio toma por persona. Esperá a que pase uno o escribile directamente.": "Você já tem o máximo de horários que este negócio aceita por pessoa. Espere um passar ou fale direto com ele.",
    "Este servicio es solo para la primera visita. Elegí otro servicio.": "Este serviço é só para a primeira visita. Escolha outro serviço.",
    "Solo para la primera visita": "Só para a primeira visita",
    "Política de {0}": "Política de {0}",
    " Leí y acepto la política del negocio": " Li e aceito a política do negócio",
    "Para reservar tenés que aceptar la política del negocio.": "Para agendar você precisa aceitar a política do negócio.",
    "Respuesta de {0}:": "Resposta de {0}:",
    "No queda nada para pagar online en este turno.": "Não falta nada para pagar online neste agendamento.",
    "Pagar el resto": "Pagar o restante",
    "Pagar el resto online": "Pagar o restante online",
    "otro medio": "outro meio",
    "tarjeta": "cartão",
    "transferencia": "transferência",
    "efectivo": "dinheiro",
    "Propina: {0}. ¡Gracias!": "Gorjeta: {0}. Obrigado!",
    "Pagado en el local": "Pago no local",
    "Ese horario lo acaban de tomar. Elegí otro.": "Alguém acabou de reservar esse horário. Escolha outro.",
    "Ese horario ya no está libre. Elegí otro.": "Esse horário não está mais livre. Escolha outro.",
    "Si querés, contale al negocio por qué cancelás.": "Se quiser, conte ao estabelecimento por que está cancelando.",
    "Motivo: {0}": "Motivo: {0}",
    "Ya pasó el límite para cambiar o cancelar este turno. Escribile al negocio.": "Já passou o prazo para mudar ou cancelar este horário. Fale com o estabelecimento.",
    "Este turno ya no está activo.": "Este agendamento não está mais ativo.",
    "No encontramos ese negocio. Revisá el link.": "Não encontramos esse estabelecimento. Confira o link.",
    "No encontramos ese turno. Revisá el link.": "Não encontramos esse agendamento. Confira o link.",
    "No se pudo abrir el pago. Probá de nuevo en un rato.": "Não foi possível abrir o pagamento. Tente de novo daqui a pouco.",
    "El negocio no toma reservas online de este número. Escribile directamente.": "O estabelecimento não aceita reservas online deste número. Fale direto com ele.",
    "Falta responder una pregunta obligatoria.": "Falta responder uma pergunta obrigatória.",
    "Este turno no tiene una seña pendiente.": "Este agendamento não tem sinal pendente.",
    "Vas a poder dejar tu reseña después del turno.": "Você poderá deixar sua avaliação depois do atendimento.",
    "Ya dejaste una reseña para este turno.": "Você já avaliou este agendamento.",
    "No encontramos ese pago.": "Não encontramos esse pagamento.",
    "Ese cupón no existe, venció o no sirve para este servicio.": "Esse cupom não existe, venceu ou não vale para este serviço.",
    "Esa gift card no existe, venció o no tiene saldo.": "Esse vale-presente não existe, venceu ou não tem saldo.",
    "No encontramos un bono con sesiones para este servicio a tu teléfono. Revisá el número.": "Não encontramos um pacote com sessões para este serviço no seu telefone. Confira o número.",
    "Ese extra ya no está disponible.": "Esse adicional não está mais disponível.",
    "En una clase grupal los extras no pueden sumar tiempo.": "Em uma aula em grupo, os adicionais não podem somar tempo.",
    "Este negocio no acepta el pago total online.": "Este estabelecimento não aceita o pagamento total online.",
    "Esperando que el negocio lo acepte": "Aguardando o estabelecimento aceitar",
    "Falta la seña": "Falta o sinal",
    "Vencido: la seña no llegó a tiempo": "Vencido: o sinal não chegou a tempo",
    "No asistió": "Não compareceu",
    "No se pudo conectar. Revisá tu conexión.": "Não foi possível conectar. Confira sua conexão.",
    "Revisá los datos: hay alguno que no es válido.": "Confira os dados: algum deles não é válido.",
    "Algo salió mal. Probá de nuevo.": "Algo deu errado. Tente de novo.",
    "Reintentar": "Tentar de novo",
    "Link o nombre del negocio": "Link ou nome do estabelecimento",
    "O el link de tu turno": "Ou o link do seu agendamento",
    "Reservá tu turno": "Agende seu horário",
    "Pegá el link que te pasó el negocio, o el de un turno que ya reservaste.": "Cole o link que o estabelecimento te passou, ou o de um horário que você já reservou.",
    "Ese link no parece de un negocio.": "Esse link não parece de um estabelecimento.",
    "Ver negocio": "Ver estabelecimento",
    "Ese link no parece de un turno.": "Esse link não parece de um agendamento.",
    "Ver mi turno": "Ver meu agendamento",
    "Mis turnos": "Meus agendamentos",
    "Los turnos que reserves desde este navegador van a aparecer acá.": "Os horários que você reservar neste navegador vão aparecer aqui.",
    "Llamar": "Ligar",
    "Ver en el mapa": "Ver no mapa",
    "Cómo llegar": "Como chegar",
    "desde {0}": "a partir de {0}",
    "Este servicio se cancela o cambia hasta {0} h antes.": "Este serviço pode ser cancelado ou mudado até {0} h antes.",
    "Horario de atención": "Horário de atendimento",
    "{0} a {1}": "{0} às {1}",
    "Cerrado": "Fechado",
    "Compartir": "Compartilhar",
    "Afiche con QR": "Cartaz com QR",
    "({0} reseñas)": "({0} avaliações)",
    "El negocio confirma cada pedido de turno antes de que quede reservado.": "O estabelecimento confirma cada pedido antes de ficar reservado.",
    "Tarjeta de fidelidad: cada {0} visitas, {1}.": "Cartão fidelidade: a cada {0} visitas, {1}.",
    "Tarjeta de fidelidad: cada {0} visitas tenés un premio.": "Cartão fidelidade: a cada {0} visitas você ganha um prêmio.",
    "Servicios": "Serviços",
    "Este negocio todavía no tiene servicios para reservar.": "Este estabelecimento ainda não tem serviços para reservar.",
    "Clase grupal, hasta {0} personas": "Aula em grupo, até {0} pessoas",
    " por persona": " por pessoa",
    " · seña {0}": " · sinal {0}",
    " · sin seña": " · sem sinal",
    "Podés cancelar o cambiar tu turno hasta {0} h antes.": "Você pode cancelar ou mudar seu horário até {0} h antes.",
    "Reseñas": "Avaliações",
    "¿Con quién?": "Com quem?",
    "Cualquiera": "Qualquer um",
    "Buscando horarios…": "Buscando horários…",
    "No hay horarios libres ese día.": "Não há horários livres nesse dia.",
    " · 1 lugar": " · 1 vaga",
    " · {0} lugares": " · {0} vagas",
    "Nombre y apellido": "Nome e sobrenome",
    "Teléfono": "Telefone",
    "Email (opcional)": "E-mail (opcional)",
    "Nota para el negocio (opcional)": "Observação para o estabelecimento (opcional)",
    "Cupón de descuento": "Cupom de desconto",
    "Código de gift card": "Código do vale-presente",
    "Personas": "Pessoas",
    "1 persona": "1 pessoa",
    "{0} personas": "{0} pessoas",
    " para {0} personas": " para {0} pessoas",
    " · pagás ahora {0}": " · você paga {0} agora",
    "Precio {0}": "Preço {0}",
    "descuento {0}": "desconto {0}",
    "seña {0}": "sinal {0}",
    "la gift card paga {0}": "o vale-presente paga {0}",
    "pagás ahora {0}": "você paga {0} agora",
    "no pagás nada ahora": "nada a pagar agora",
    "¿Tenés un cupón, gift card o bono?": "Tem um cupom, vale-presente ou pacote?",
    " Usar una sesión de mi bono": " Usar uma sessão do meu pacote",
    "Avisame si se libera un horario": "Me avise se liberar um horário",
    "Listo, te avisamos si se libera un horario de {0} el {1}.": "Pronto, avisamos se liberar um horário de {0} em {1}.",
    "Tus datos": "Seus dados",
    " Quiero recibir novedades y promociones de {0}": " Quero receber novidades e promoções de {0}",
    " Pagar el total ahora": " Pagar o total agora",
    "El negocio tiene que aceptar tu pedido. Te avisamos cuando lo haga.": "O estabelecimento precisa aceitar seu pedido. Avisamos quando aceitar.",
    "Para confirmar el turno pagás una seña de {0}. Te guardamos el horario mientras pagás.": "Para confirmar, você paga um sinal de {0}. Guardamos o horário enquanto você paga.",
    "¿Cuántas personas?": "Quantas pessoas?",
    "¿Querés agregar algo?": "Quer adicionar algo?",
    "El precio cambia según el horario.": "O preço muda conforme o horário.",
    "¿Cuándo?": "Quando?",
    " · {0} personas": " · {0} pessoas",
    "Seña {0}": "Sinal {0}",
    " · pagada": " · pago",
    "Con {0}": "Com {0}",
    "Descuento {0}": "Desconto {0}",
    "Pagado con gift card {0}": "Pago com vale-presente {0}",
    "Usaste una sesión de tu bono": "Você usou uma sessão do seu pacote",
    "¡Completaste tu tarjeta de fidelidad!": "Você completou seu cartão fidelidade!",
    " Tu premio: {0}.": " Seu prêmio: {0}.",
    "Tarjeta de fidelidad: {0} de {1} visitas": "Cartão fidelidade: {0} de {1} visitas",
    "El negocio te tiene que devolver la seña.": "O estabelecimento precisa devolver seu sinal.",
    "Te guardamos el horario hasta las {0}.": "Guardamos o horário até as {0}.",
    "Pagar la seña": "Pagar o sinal",
    "Intentar el pago de nuevo": "Tentar pagar de novo",
    "Te avisamos cuando el negocio acepte tu pedido.": "Avisamos quando o estabelecimento aceitar seu pedido.",
    "Confirmaste que venís. ¡Te esperamos!": "Você confirmou que vem. Te esperamos!",
    "Confirmar que voy": "Confirmar que vou",
    "Ver comprobante": "Ver comprovante",
    "Podés cambiarlo o cancelarlo hasta el {0}.": "Você pode mudar ou cancelar até {0}.",
    "Cambiar día u hora": "Mudar dia ou horário",
    " El negocio te devuelve la seña.": " O estabelecimento devolve seu sinal.",
    "¿Cancelar tu turno de {0}?": "Cancelar seu horário de {0}?",
    "Cancelar turno": "Cancelar horário",
    "Actualizar": "Atualizar",
    "Guardá este link: con él ves, cambiás o cancelás tu turno.": "Guarde este link: com ele você vê, muda ou cancela seu horário.",
    "Tu reseña: ": "Sua avaliação: ",
    ". ¡Gracias!": ". Obrigado!",
    "Comentario (opcional)": "Comentário (opcional)",
    "Enviar reseña": "Enviar avaliação",
    "¿Cómo te fue?": "Como foi?",
    "¡Listo!": "Pronto!",
    "Guardá el link de tu turno: con él lo ves, cambiás o cancelás.": "Guarde o link do seu horário: com ele você vê, muda ou cancela.",
    "{0} en {1}": "{0} em {1}",
    "Agregar a mi calendario": "Adicionar à minha agenda",
    "← Volver al turno": "← Voltar ao agendamento",
    "Comprobante {0}": "Comprovante {0}",
    "{0} con {1}": "{0} com {1}",
    "Pagado online": "Pago online",
    "Pagado con gift card": "Pago com vale-presente",
    "A pagar en el local": "A pagar no local",
    "Pagado con una sesión de tu bono.": "Pago com uma sessão do seu pacote.",
    "El negocio te tiene que devolver lo que pagaste.": "O estabelecimento precisa devolver o que você pagou.",
    "Pago del {0}: {1}": "Pagamento de {0}: {1}",
    "Emitido el {0}. No es una factura.": "Emitido em {0}. Não é uma nota fiscal.",
    "Imprimir o guardar en PDF": "Imprimir ou salvar em PDF",
    "Precio por horario": "Preço por horário",
    "Descuento": "Desconto",
    "Cupón {0}": "Cupom {0}",
    "Reservá tu turno escaneando el código": "Agende seu horário escaneando o código",
    "Para tu web, el turnero se puede poner con este código:": "Para o seu site, coloque o agendador com este código:",
    "Este servicio ya no se puede reservar online. Escribile al negocio.": "Este serviço não pode mais ser reservado online. Fale com o estabelecimento.",
    "Pasar el turno a este horario": "Passar o horário para este",
    "Listo, cambiamos tu turno.": "Pronto, mudamos seu horário.",
    "Cambiar turno": "Mudar horário",
    "{0} · ahora: {1}": "{0} · agora: {1}",
    "Volver": "Voltar",
    "Pago aprobado (simulado).": "Pagamento aprovado (simulado).",
    "Pagar el turno": "Pagar o horário",
    "Pago de prueba: no se cobra nada. Cuando el negocio conecte Mercado Pago, acá vas a ver su página de pago.": "Pagamento de teste: nada é cobrado. Quando o estabelecimento conectar o Mercado Pago, você verá a página de pagamento aqui.",
    "Aprobar pago de prueba": "Aprovar pagamento de teste",
    "Rechazar pago de prueba": "Recusar pagamento de teste",
    "Este pago ya está aprobado.": "Este pagamento já está aprovado.",
    "Este pago fue rechazado.": "Este pagamento foi recusado.",
    "Volver al turno": "Voltar ao agendamento",
    "No encontramos esta página": "Não encontramos esta página",
    "Ir al inicio": "Ir para o início",
    "Cargando…": "Carregando…",
    "Oscuro": "Escuro",
    "Saltar al contenido": "Pular para o conteúdo",
    "Preferencias": "Preferências",
    "o": "ou",
    "Tenés 1 turno guardado en este navegador": "Você tem 1 horário salvo neste navegador",
    "Tenés {0} turnos guardados en este navegador": "Você tem {0} horários salvos neste navegador",
    "Abierto ahora": "Aberto agora",
    "Cerrado ahora": "Fechado agora",
    "sin seña": "sem sinal",
    "por persona": "por pessoa",
    "Mapa": "Mapa",
    "Reservá online en minutos": "Agende online em minutos",
    "No hay servicios que coincidan.": "Nenhum serviço corresponde.",
    "Buscar un servicio": "Buscar um serviço",
    "Categorías": "Categorias",
    "Todos": "Todos",
    "Hoy": "Hoje",
    "Mañana": "Amanhã",
    "Buscando…": "Buscando…",
    "No hay horarios libres en los próximos días.": "Não há horários livres nos próximos dias.",
    "Primer horario libre": "Primeiro horário livre",
    "Ver el próximo día con lugar": "Ver o próximo dia com vaga",
    "Por la mañana": "Manhã",
    "Por la tarde": "Tarde",
    "Por la noche": "Noite",
    "Revisá el teléfono: tiene pocos números.": "Confira o telefone: tem poucos números.",
    "Revisá el email.": "Confira o e-mail.",
    "Elegí un horario": "Escolha um horário",
    "Pasos": "Etapas",
    "Horario": "Horário",
    "Confirmar": "Confirmar",
    "Falta tu nombre": "Falta seu nome",
    "Falta tu teléfono": "Falta seu telefone",
    "Faltan las preguntas del negocio": "Faltam as perguntas do estabelecimento",
    "Falta aceptar la política": "Falta aceitar a política",
    "lo confirma el negocio": "o estabelecimento confirma",
    " Recordar mis datos en este navegador": " Lembrar meus dados neste navegador",
    "Así la próxima vez no los escribís de nuevo.": "Assim da próxima vez você não digita de novo.",
    "Reservar un turno": "Agendar um horário",
    "No tenés turnos próximos.": "Você não tem horários próximos.",
    "Todavía no tenés turnos pasados.": "Você ainda não tem horários passados.",
    "Próximos ({0})": "Próximos ({0})",
    "Pasados ({0})": "Passados ({0})",
    "¡Pedido enviado!": "Pedido enviado!",
    "¡Turno reservado!": "Horário agendado!",
    "Tené tus turnos a mano": "Tenha seus horários à mão",
    "Instalá Turnos en tu teléfono: abre al toque, también sin conexión.": "Instale o Turnos no seu celular: abre na hora, mesmo sem conexão.",
    "Instalar": "Instalar",
    "Sin conexión: te mostramos lo último que guardaste.": "Sem conexão: mostramos o que você viu por último.",
    "Volvió la conexión.": "A conexão voltou.",
    "completo": "lotado",
    "Los horarios son los de {0}, donde está el negocio.": "Os horários são de {0}, onde fica o estabelecimento.",
    "Reservar de nuevo": "Agendar de novo",
    "No pudimos tomar la reserva. Probá de nuevo.": "Não conseguimos fazer o agendamento. Tente de novo.",
    "Hiciste muchos pedidos seguidos. Esperá unos minutos y probá de nuevo.": "Muitos pedidos seguidos. Espere alguns minutos e tente de novo.",
    "Hoy {0}": "Hoje {0}",
    "Mañana {0}": "Amanhã {0}",
    "Avisaste que llegaste. Ya te llaman.": "Você avisou que chegou. Já vão te chamar.",
    "Ya llegué": "Cheguei",
    "Todavía no: podés avisar que llegaste desde media hora antes de tu turno.": "Ainda não: você pode avisar que chegou a partir de meia hora antes do seu horário.",
    "Negocios recientes": "Negócios recentes",
    "Borrar": "Limpar",
    "Preguntas frecuentes": "Perguntas frequentes",
    "turnos": "horários",
    "atendidos": "atendidos",
    "del día": "do dia",
    "Ahora": "Agora",
    "Sigue": "Próximo",
    "No hay turnos este día.": "Não há horários neste dia.",
    "Hola, {0}": "Olá, {0}",
    "Salir": "Sair",
    "Día anterior": "Dia anterior",
    "Día siguiente": "Próximo dia",
    "Elegir día": "Escolher dia",
    "Los horarios son los de {0}.": "Os horários são de {0}.",
    "¿Por qué se cancela? (opcional, lo ve el cliente)": "Por que é cancelado? (opcional, o cliente vê)",
    "Listo: {0}": "Pronto: {0}",
    "Llegó": "Chegou",
    "Confirmó que viene": "Confirmou que vem",
    "Seña pagada": "Sinal pago",
    "Atendido": "Atendido",
    "No vino": "Não veio",
    "Cancelar": "Cancelar",
    "Email": "Email",
    "Contraseña": "Senha",
    "Entrar": "Entrar",
    "Panel del negocio": "Painel do negócio",
    "Entrá con el email y la contraseña de tu cuenta para ver la agenda.": "Entre com o email e a senha da sua conta para ver a agenda.",
    "¿Todavía no tenés cuenta? Creala desde la app de Turnos.": "Ainda não tem conta? Crie pelo app Turnos.",
    "¿Tenés un negocio? ": "Tem um negócio? ",
    "Entrá al panel": "Entre no painel",
    "El email o la contraseña no coinciden.": "O email ou a senha não conferem.",
    "Demasiados intentos. Esperá unos minutos y probá de nuevo.": "Muitas tentativas. Espere alguns minutos e tente de novo.",
    "Nuevo": "Novo",
    "La semana": "A semana",
    "Buscar turnos por cliente": "Buscar horários por cliente",
    "Imprimir el día": "Imprimir o dia",
    "{0} turnos encontrados": "{0} horários encontrados",
    "No hay turnos de ese cliente.": "Não há horários desse cliente.",
    "Primero cargá un servicio desde la app.": "Primeiro cadastre um serviço pelo app.",
    "Servicio": "Serviço",
    "Profesional o recurso": "Profissional ou recurso",
    "Hora": "Hora",
    "Nota (opcional)": "Nota (opcional)",
    "Ese servicio no tiene quién lo dé.": "Ninguém faz esse serviço.",
    "Guardar turno": "Salvar horário",
    "Turno guardado": "Horário salvo",
    "Nuevo turno · {0}": "Novo horário · {0}",
    "Con quién": "Com quem",
    "Horarios libres, o elegí cualquier hora:": "Horários livres, ou escolha qualquer hora:",
    "Nuevo turno": "Novo horário",
    "¿A qué hora lo pasás? (HH:MM, el mismo día)": "Para que hora você muda? (HH:MM, no mesmo dia)",
    "Escribí la hora como 14:30.": "Escreva a hora como 14:30.",
    "Turno movido a las {0}": "Horário movido para {0}",
    "Cambiar hora": "Mudar hora",
    "Hola {0}, te escribo de {1} por tu turno de {2} del {3} a las {4}.": "Olá {0}, aqui é {1} sobre seu horário de {2} em {3} às {4}.",
    "Ahora, sin turno ({0})": "Agora, sem horário ({0})",
    "Turnos para tu negocio": "Turnos para o seu negócio",
    "Tus clientes reservan solos, a cualquier hora": "Seus clientes reservam sozinhos, a qualquer hora",
    "Una página de reservas con tu marca, la seña para que no te falten, y la agenda del día en el celular y en la computadora. Para peluquerías, consultorios, canchas, estudios, talleres y cualquier negocio con turnos.": "Uma página de reservas com a sua marca, o sinal para que não faltem, e a agenda do dia no celular e no computador. Para salões, consultórios, quadras, estúdios, oficinas e qualquer negócio com horários.",
    "Entrar al panel": "Entrar no painel",
    "Ver cómo reserva un cliente": "Ver como um cliente reserva",
    "Para tus clientes": "Para seus clientes",
    "Reservan en un minuto": "Reservam em um minuto",
    "Eligen servicio, profesional, día y hora. Ven primero el horario libre más cercano y los días llenos.": "Escolhem serviço, profissional, dia e hora. Veem primeiro o horário livre mais próximo e os dias lotados.",
    "Seña al reservar": "Sinal ao reservar",
    "Pagan una seña o el total, y el turno queda guardado mientras pagan.": "Pagam um sinal ou o total, e o horário fica guardado enquanto pagam.",
    "Cambian o cancelan solos": "Mudam ou cancelam sozinhos",
    "Con su link, hasta las horas que vos digas. Avisan que van, y que ya llegaron.": "Com o link, até as horas que você definir. Avisam que vão, e que já chegaram.",
    "Recordatorios": "Lembretes",
    "Antes del turno, después para dejar una reseña, y en su cumpleaños si aceptan promociones.": "Antes do horário, depois para deixar uma avaliação, e no aniversário se aceitarem promoções.",
    "Para tu negocio": "Para o seu negócio",
    "La agenda del día": "A agenda do dia",
    "Quién viene ahora, quién sigue y quién llegó. Atendido, no vino o cancelar en un toque, y deshacer.": "Quem está agora, quem vem depois e quem chegou. Atendido, não veio ou cancelar com um toque, e desfazer.",
    "Clientes": "Clientes",
    "Historial, notas, etiquetas, alertas, faltas, fidelidad y los que hace mucho no vienen.": "Histórico, notas, etiquetas, alertas, faltas, fidelidade e os que não vêm há tempo.",
    "Tu marca": "Sua marca",
    "Tu color, tu link, afiche con QR, widget para tu web, preguntas frecuentes y reseñas con respuesta.": "Sua cor, seu link, cartaz com QR, widget para o seu site, perguntas frequentes e avaliações com resposta.",
    "Caja y reportes": "Caixa e relatórios",
    "Cobros en el local, gastos, meta del mes, horarios más pedidos y mejores clientes.": "Pagamentos no local, despesas, meta do mês, horários mais procurados e melhores clientes.",
    "Esta versión es de prueba: los pagos y los mensajes a clientes están simulados.": "Esta é uma versão de teste: os pagamentos e as mensagens aos clientes são simulados.",
    "Mirá qué hace Turnos": "Veja o que o Turnos faz",
    "Cerrado el {0}{1}.": "Fechado em {0}{1}.",
    "Cerrado del {0} al {1}{2}.": "Fechado de {0} a {1}{2}.",
    "Secciones del panel": "Seções do painel",
    "Agenda": "Agenda",
    "Reportes": "Relatórios",
    "1 cliente": "1 cliente",
    "{0} clientes": "{0} clientes",
    "{0} turnos · {1} vino · {2} faltó · {3} canceló": "{0} horários · {1} veio · {2} faltou · {3} cancelou",
    "Última visita: {0}": "Última visita: {0}",
    "Bloqueado": "Bloqueado",
    "Sin seña": "Sem sinal",
    "Tiene premio": "Tem prêmio",
    "Etiquetas": "Etiquetas",
    "Buscar por nombre, teléfono o email": "Buscar por nome, telefone ou email",
    "Los reportes los ve el dueño del negocio.": "Os relatórios são do dono do negócio.",
    "igual que antes": "igual a antes",
    "+{0}% que antes": "+{0}% que antes",
    "{0}% que antes": "{0}% que antes",
    "Mes anterior": "Mês anterior",
    "Este mes": "Este mês",
    "Mes siguiente": "Próximo mês",
    "ingresos": "receita",
    "faltas": "faltas",
    "ocupación": "ocupação",
    "clientes nuevos": "clientes novos",
    "Meta del mes": "Meta do mês",
    "Turnos": "Horários",
    "Atendidos": "Atendidos",
    "Ingresos": "Receita",
    "Mejores clientes": "Melhores clientes",
    "{0} visitas": "{0} visitas",
    "Nota interna": "Nota interna",
    "Nota guardada": "Nota salva",
    "Guardar nota": "Salvar nota",
    "Precio: {0}": "Preço: {0}",
    "Seña pagada: {0}": "Sinal pago: {0}",
    "Seña: {0}": "Sinal: {0}",
    "Cobrado en el local: {0}": "Pago no local: {0}",
    "Cupón: {0}": "Cupom: {0}",
    "Extra: {0} (+{1})": "Extra: {0} (+{1})",
    "Detalles y nota interna": "Detalhes e nota interna",
    "Nota interna (no la ve el cliente)": "Nota interna (o cliente não vê)",
    "frecuente, vip": "frequente, vip",
    "Guardar": "Salvar",
    "Cliente guardado": "Cliente salvo",
    "Notas (solo el equipo)": "Notas (só a equipe)",
    "Alerta en sus turnos": "Alerta nos horários",
    "Etiquetas, separadas por comas": "Etiquetas, separadas por vírgulas",
    " Reserva sin seña": " Reserva sem sinal",
    " No puede reservar online": " Não pode reservar online",
    "Editar": "Editar",
    "Estos datos los cambia el dueño del negocio.": "O dono do negócio muda estes dados.",
    "Aviso en tu página": "Aviso na sua página",
    "Guardar aviso": "Salvar aviso",
    "Aviso guardado": "Aviso salvo",
    "Pregunta": "Pergunta",
    "Respuesta": "Resposta",
    "Quitar": "Remover",
    "Hasta 15 preguntas.": "Até 15 perguntas.",
    "Agregar pregunta": "Adicionar pergunta",
    "Cada pregunta necesita su respuesta.": "Cada pergunta precisa da resposta.",
    "Preguntas guardadas": "Perguntas salvas",
    "Guardar preguntas": "Salvar perguntas",
    "Cierre quitado": "Fechamento removido",
    "No hay cierres cargados.": "Nenhum fechamento.",
    "Desde": "De",
    "Hasta": "Até",
    "Motivo (opcional)": "Motivo (opcional)",
    "Motivo": "Motivo",
    "Revisá las fechas.": "Confira as datas.",
    "Cierre guardado": "Fechamento salvo",
    "Agregar cierre": "Adicionar fechamento",
    "Se ve arriba de todo, por ejemplo por feriados o una dirección nueva. Vacío no muestra nada.": "Aparece no topo, por exemplo por feriados ou um endereço novo. Vazio não mostra nada.",
    "Lo que los clientes suelen preguntar, con tu respuesta.": "O que os clientes costumam perguntar, com a sua resposta.",
    "Días cerrado": "Dias fechado",
    "Nadie puede reservar esos días, y tu página lo avisa.": "Ninguém pode reservar nesses dias, e sua página avisa.",
    "Negocio": "Negócio",
    "Bajar los turnos del mes (CSV)": "Baixar os horários do mês (CSV)",
    "Atajos: ← y → cambian el día, T vuelve a hoy, N carga un turno.": "Atalhos: ← e → mudam o dia, T volta para hoje, N cria um horário.",
    "{0} no tiene lugar. Ver 1 horario con otro profesional": "{0} não tem horário. Ver 1 horário com outro profissional",
    "{0} no tiene lugar. Ver {1} horarios con otros profesionales": "{0} não tem horário. Ver {1} horários com outros profissionais",
    "{0} en {1}, {2}": "{0} em {1}, {2}",
    "Compartir día y lugar": "Compartilhar dia e lugar",
    "Cambiá el precio o apagá un servicio sin abrir la app. El resto se edita en la app.": "Mude o preço ou desligue um serviço sem abrir o app. O resto se edita no app.",
    "Precio de {0}": "Preço de {0}",
    "Revisá el precio.": "Confira o preço.",
    "{0} guardado": "{0} salvo",
    "{0} min": "{0} min",
    "Precio": "Preço",
    " Se reserva online": " Reservado online",
    " Activo": " Ativo",
    "{0} llegó": "{0} chegou",
    " Toma turnos": " Recebe agendamentos",
    "+ {0} de propina": "+ {0} de gorjeta",
    "Abiertas: los clientes reservan solos desde tu página.": "Abertas: os clientes agendam sozinhos pela sua página.",
    "Agregar": "Adicionar",
    "Agregar gasto": "Adicionar despesa",
    "Agregar profesional": "Adicionar profissional",
    "Alquiler": "Aluguel",
    "Avisado": "Avisado",
    "Avisar por WhatsApp": "Avisar pelo WhatsApp",
    "Cada horario tiene que empezar antes de terminar.": "Cada horário precisa começar antes de terminar.",
    "Caja": "Caixa",
    "Cargar un gasto": "Lançar uma despesa",
    "Categoría": "Categoria",
    "Clientes que pidieron que les avises si se libera un lugar. Cuando alguien cancela, les llega un aviso (simulado).": "Clientes que pediram para ser avisados se abrir uma vaga. Quando alguém cancela, eles recebem um aviso (simulado).",
    "Cobros": "Cobranças",
    "Cobros en el local": "Cobranças no local",
    "Datos y presentación": "Dados e apresentação",
    "Desde el día": "A partir do dia",
    "Desde la hora (opcional)": "A partir da hora (opcional)",
    "Detalle": "Detalhe",
    "Detalle (opcional)": "Detalhe (opcional)",
    "Días y horas libres": "Dias e horas de folga",
    "Enviados": "Enviados",
    "Equipo": "Equipe",
    "Escribir por WhatsApp": "Escrever pelo WhatsApp",
    "Espera": "Espera",
    "Estado": "Status",
    "Gasto guardado": "Despesa salva",
    "Gasto quitado": "Despesa removida",
    "Gastos del día": "Despesas do dia",
    "Guardado: nadie puede reservar con {0} en ese rato.": "Salvo: ninguém pode agendar com {0} nesse período.",
    "Guardar datos": "Salvar dados",
    "Guardar horarios": "Salvar horários",
    "Guardar respuesta": "Salvar resposta",
    "Hasta el día": "Até o dia",
    "Hasta la hora (opcional)": "Até a hora (opcional)",
    "Hola {0}, se liberó un lugar para {1} el {2}. ¿Lo querés?": "Oi {0}, abriu uma vaga para {1} em {2}. Você quer?",
    "Hola, quería pedir un turno para {0}.": "Oi, queria marcar um horário para {0}.",
    "Horario semanal": "Horário semanal",
    "Horarios guardados": "Horários salvos",
    "Insumos": "Insumos",
    "Limpieza": "Limpeza",
    "Los horarios los cambia el dueño del negocio.": "Os horários são alterados pelo dono do negócio.",
    "Los mensajes están simulados: no le llegan a nadie todavía. Acá ves qué se mandaría y cuándo.": "As mensagens são simuladas: ainda não chegam a ninguém. Aqui você vê o que seria enviado e quando.",
    "Medio": "Meio",
    "Medio de pago": "Forma de pagamento",
    "Mensajes": "Mensagens",
    "Monto": "Valor",
    "Mostrar": "Mostrar",
    "Nadie está esperando un lugar.": "Ninguém está esperando uma vaga.",
    "No hay gastos cargados este día.": "Não há despesas neste dia.",
    "No hay mensajes para mostrar.": "Não há mensagens para mostrar.",
    "No hubo cobros en el local este día.": "Não houve cobranças no local neste dia.",
    "No toma turnos": "Não recebe agendamentos",
    "Nombre": "Nome",
    "Nombre del profesional": "Nome do profissional",
    "Oculta en tu página": "Oculta na sua página",
    "Ocultar": "Ocultar",
    "Otros": "Outros",
    "Pausadas: tu página lo avisa y nadie puede reservar online. Vos seguís cargando turnos desde el panel o la app.": "Pausadas: sua página avisa e ninguém pode agendar online. Você continua lançando horários pelo painel ou pelo app.",
    "Peluquera, consultorio, cancha...": "Cabeleireira, consultório, quadra...",
    "Poné un nombre.": "Coloque um nome.",
    "Poné una categoría.": "Coloque uma categoria.",
    "Por ahora este negocio no toma reservas online. Escribile o llamá para pedir un turno.": "Por enquanto este negócio não aceita agendamentos online. Escreva ou ligue para marcar.",
    "Por ahora {0} no toma reservas online. Escribile o llamá para pedir un turno.": "Por enquanto {0} não aceita agendamentos online. Escreva ou ligue para marcar.",
    "Por medio de pago": "Por forma de pagamento",
    "Por profesional": "Por profissional",
    "Presentación": "Apresentação",
    "Programados": "Programados",
    "Propinas": "Gorjetas",
    "Quitado": "Removido",
    "Quitado de la lista": "Removido da lista",
    "Reservas online": "Agendamentos online",
    "Reservas online abiertas": "Agendamentos online abertos",
    "Reservas online pausadas": "Agendamentos online pausados",
    "Reseña oculta": "Avaliação oculta",
    "Reseña visible": "Avaliação visível",
    "Respuesta guardada": "Resposta salva",
    "Respuesta quitada": "Resposta removida",
    "Respuesta:": "Resposta:",
    "Revisá el monto.": "Confira o valor.",
    "Rol": "Função",
    "Sin días libres cargados.": "Nenhuma folga lançada.",
    "Sin hora, toma el día entero.": "Sem hora, vale o dia inteiro.",
    "Sueldos": "Salários",
    "Sumar a alguien": "Adicionar alguém",
    "Todavía no hay reseñas. Después de cada turno atendido, el cliente recibe el pedido (simulado).": "Ainda não há avaliações. Depois de cada atendimento, o cliente recebe o pedido (simulado).",
    "Tomar reservas online": "Aceitar agendamentos online",
    "Tu respuesta, se ve en tu página": "Sua resposta, aparece na sua página",
    "Un profesional, un consultorio o una cancha: lo que se reserva.": "Um profissional, um consultório ou uma quadra: o que se agenda.",
    "Unas palabras para tu página (opcional)": "Algumas palavras para sua página (opcional)",
    "Vacaciones, trámite...": "Férias, um compromisso...",
    "Ver el día": "Ver o dia",
    "en el local": "no local",
    "entró en total": "entrou no total",
    "gastos": "despesas",
    "online": "online",
    "promedio": "média",
    "propinas": "gorjetas",
    "reseñas visibles": "avaliações visíveis",
    "resultado": "resultado",
    "sin respuesta": "sem resposta",
    "y": "e",
    "{0} agregado. Asignale servicios desde la app.": "{0} adicionado. Atribua serviços pelo app.",
    "{0} de propina": "{0} de gorjeta",
    "Efectivo": "Dinheiro",
    "Transferencia": "Transferência",
    "Tarjeta": "Cartão",
    "Otro medio": "Outro meio",
    "Online": "Online",
    "Turno reservado": "Horário agendado",
    "Pedido de turno": "Pedido de horário",
    "Turno confirmado": "Horário confirmado",
    "Pedido de seña": "Pedido de sinal",
    "Recordatorio": "Lembrete",
    "Turno cambiado": "Horário alterado",
    "Turno cancelado": "Horário cancelado",
    "Pedido rechazado": "Pedido recusado",
    "Lugar libre": "Vaga livre",
    "Pedido de reseña": "Pedido de avaliação",
    "Fidelidad": "Fidelidade",
    "Campaña": "Campanha",
    "Invitación a volver": "Convite para voltar",
    "Cumpleaños": "Aniversário",
    "Aviso de seña": "Aviso de sinal",
    "Programado": "Programado",
    "Enviado": "Enviado",
    "Reemplazado": "Substituído",
    "No se mandó": "Não enviado",
    "Total": "Total",
    "Total {0}": "Total {0}",
    " A la venta": " À venda",
    " Color propio para tu página": " Cor própria para sua página",
    " Confirmo cada pedido antes de que quede reservado": " Confirmo cada pedido antes de ficar agendado",
    " Cuento stock": " Controlo estoque",
    "0 no manda recordatorio.": "0 não envia lembrete.",
    "0 no pone límite.": "0 não põe limite.",
    "A quiénes": "Para quem",
    "Activar": "Ativar",
    "Actividad": "Atividade",
    "Activo": "Ativo",
    "Agregar producto": "Adicionar produto",
    "Agregar un producto": "Adicionar um produto",
    "Al día siguiente se abren solas. Vacío: hasta que las abras vos.": "No dia seguinte abrem sozinhos. Vazio: até você abrir.",
    "Alguien que ya no está": "Alguém que não está mais",
    "Anticipación mínima (horas)": "Antecedência mínima (horas)",
    "Anticipación mínima en horas": "Antecedência mínima em horas",
    "Apagado": "Desligado",
    "Apagar": "Desligar",
    "Campaña enviada (simulada)": "Campanha enviada (simulada)",
    "Campañas": "Campanhas",
    "Cancelar o cambiar hasta (horas antes)": "Cancelar ou mudar até (horas antes)",
    "Cantidad": "Quantidade",
    "Cargar venta": "Lançar venda",
    "Color de tu página": "Cor da sua página",
    "Crear cupón": "Criar cupom",
    "Crear gift card": "Criar vale-presente",
    "Cupones": "Cupons",
    "Cupón creado": "Cupom criado",
    "Código": "Código",
    "Datos del negocio": "Dados do negócio",
    "Datos guardados": "Dados salvos",
    "Del {0} al {1}": "De {0} a {1}",
    "Descripción": "Descrição",
    "Descuento (% o $)": "Desconto (% ou R$)",
    "Después el horario se libera.": "Depois o horário é liberado.",
    "Dirección": "Endereço",
    "Día": "Dia",
    "Días para adelante": "Dias à frente",
    "El cliente escribe el código al reservar y el descuento sale del precio.": "O cliente digita o código ao agendar e o desconto sai do preço.",
    "El código lleva de 3 a 30 letras, números o guiones.": "O código tem de 3 a 30 letras, números ou hífens.",
    "Elegí el día.": "Escolha o dia.",
    "Enviadas": "Enviadas",
    "Enviar campaña": "Enviar campanha",
    "Escribí el mensaje.": "Escreva a mensagem.",
    "Ese día vale este horario en lugar del de siempre.": "Nesse dia vale este horário em vez do de sempre.",
    "Esta semana": "Esta semana",
    "Etiqueta": "Etiqueta",
    "Gift card creada": "Vale-presente criado",
    "Gift card de {0}": "Vale-presente de {0}",
    "Gift cards": "Vales-presente",
    "Guardar horario especial": "Salvar horário especial",
    "Guardar reglas": "Salvar regras",
    "Hasta cuándo se puede reservar.": "Até quando se pode agendar.",
    "Hola {nombre}, esta semana tenés 10% en todos los servicios.": "Oi {nombre}, esta semana você tem 10% em todos os serviços.",
    "Horario especial guardado": "Horário especial salvo",
    "Horarios especiales por fecha": "Horários especiais por data",
    "La actividad del equipo la ve el dueño del negocio.": "A atividade da equipe é vista pelo dono do negócio.",
    "Las promociones las maneja el dueño del negocio.": "As promoções são do dono do negócio.",
    "Le llega a 1 cliente.": "Chega a 1 cliente.",
    "Le llega a {0} clientes.": "Chega a {0} clientes.",
    "Lo que ven tus clientes en tu página.": "O que seus clientes veem na sua página.",
    "Lo que vendés en el local. Las ventas se cargan en la caja y entran en el resultado del día.": "O que você vende no local. As vendas entram no caixa e no resultado do dia.",
    "Mensaje": "Mensagem",
    "Mensaje ({nombre} se cambia por el nombre)": "Mensagem ({nombre} vira o nome)",
    "Minutos para pagar la seña": "Minutos para pagar o sinal",
    "Monto fijo": "Valor fixo",
    "Nadie hizo cambios en estos días.": "Ninguém fez mudanças nesses dias.",
    "Nadie reserva con menos tiempo que esto.": "Ninguém agenda com menos tempo que isso.",
    "No hay cupones.": "Não há cupons.",
    "No hay gift cards.": "Não há vales-presente.",
    "No hay productos a la venta. Cargalos en Productos.": "Não há produtos à venda. Cadastre em Produtos.",
    "No se vendieron productos este día.": "Nenhum produto vendido neste dia.",
    "Nombre del negocio": "Nome do negócio",
    "Nombre del producto": "Nome do produto",
    "Opcional": "Opcional",
    "Para quién": "Para quem",
    "Para quién (opcional)": "Para quem (opcional)",
    "Pausadas hasta el {0}: tu página lo avisa y al día siguiente se abren solas. Vos seguís cargando turnos desde el panel o la app.": "Pausadas até {0}: sua página avisa e no dia seguinte abrem sozinhas. Você continua lançando horários pelo painel ou pelo app.",
    "Pausar hasta (opcional)": "Pausar até (opcional)",
    "Porcentaje": "Porcentagem",
    "Producto": "Produto",
    "Producto agregado": "Produto adicionado",
    "Productos": "Produtos",
    "Productos vendidos": "Produtos vendidos",
    "Promos": "Promoções",
    "Quedan {0}": "Restam {0}",
    "Quién": "Quem",
    "Quién del equipo cargó, cambió o cobró cada turno desde el panel.": "Quem da equipe lançou, mudou ou cobrou cada horário pelo painel.",
    "Recordatorio (horas antes)": "Lembrete (horas antes)",
    "Reglas guardadas": "Regras salvas",
    "Reglas para reservar": "Regras para agendar",
    "Revisá el descuento.": "Confira o desconto.",
    "Revisá el stock.": "Confira o estoque.",
    "Revisá la cantidad.": "Confira a quantidade.",
    "Revisá los números.": "Confira os números.",
    "Saldo {0} de {1}": "Saldo {0} de {1}",
    "Semana anterior": "Semana anterior",
    "Semana siguiente": "Próxima semana",
    "Shampoo, pelotas, agua...": "Xampu, bolas, água...",
    "Simuladas: no le llegan a nadie todavía. Solo van a clientes que aceptan promociones.": "Simuladas: ainda não chegam a ninguém. Só vão para clientes que aceitam promoções.",
    "Sin horarios especiales.": "Sem horários especiais.",
    "Sin límite": "Sem limite",
    "Sin stock": "Sem estoque",
    "Sin venir hace (días)": "Sem vir há (dias)",
    "Stock": "Estoque",
    "Stock de {0}": "Estoque de {0}",
    "Te regalo {0} en {1}. Código: {2}. Reservá en {3}": "Te dou {0} em {1}. Código: {2}. Agende em {3}",
    "Tipo": "Tipo",
    "Todavía no cargaste productos.": "Você ainda não cadastrou produtos.",
    "Todos los que aceptan promociones": "Todos que aceitam promoções",
    "Turnos por persona a la vez": "Horários por pessoa ao mesmo tempo",
    "Un código con saldo para regalar. Se usa al reservar y paga la seña o el turno.": "Um código com saldo para presentear. Usa-se ao agendar e paga o sinal ou o horário.",
    "Usos": "Usos",
    "Vacío: no cuento stock": "Vazio: sem controle de estoque",
    "Vale hasta": "Vale até",
    "Vale hasta (opcional)": "Vale até (opcional)",
    "Vence": "Vence",
    "Vence (opcional)": "Vence (opcional)",
    "Vender un producto": "Vender um produto",
    "Venta cargada": "Venda lançada",
    "Ver a cuántos llega": "Ver a quantos chega",
    "Vuelve al horario de siempre": "Volta ao horário de sempre",
    "cerrado": "fechado",
    "hasta el {0}": "até {0}",
    "pasó al {0} {1}": "passou para {0} {1}",
    "quedan {0}": "restam {0}",
    "turno del {0} {1}": "horário de {0} {1}",
    "vence el {0}": "vence em {0}",
    "{0} activo": "{0} ativo",
    "{0} apagado": "{0} desligado",
    "{0} de descuento": "{0} de desconto",
    "{0} de {1} usos": "{0} de {1} usos",
    "{0} no toma reservas online hasta el {1}. Escribile o llamá para pedir un turno.": "{0} não aceita agendamentos online até {1}. Escreva ou ligue para marcar.",
    "{0} usos": "{0} usos",
    "{0}% de descuento": "{0}% de desconto",
    "Cargó un turno": "Lançou um horário",
    "Cargó un turno fijo": "Lançou um horário fixo",
    "Canceló un turno fijo": "Cancelou um horário fixo",
    "Cambió el estado": "Mudou o status",
    "Cambió el horario": "Mudou o horário",
    "Escribió una nota": "Escreveu uma nota",
    "Cobró": "Cobrou",
    "Deshizo un cobro": "Desfez uma cobrança",
    "por confirmar": "a confirmar",
    "esperando la seña": "aguardando o sinal",
    "confirmado": "confirmado",
    "cancelado": "cancelado",
    "vencido": "vencido",
    "atendido": "atendido",
    "no vino": "não veio",
    " Color en la agenda": " Cor na agenda",
    " Obligatoria": " Obrigatória",
    "+{0} min": "+{0} min",
    "Agregar extra": "Adicionar extra",
    "Archivo CSV": "Arquivo CSV",
    "Bajar clientes (CSV)": "Baixar clientes (CSV)",
    "Bono creado": "Pacote criado",
    "Bonos de sesiones": "Pacotes de sessões",
    "Color en la agenda": "Cor na agenda",
    "Con columnas nombre y telefono; email, etiquetas y notas son opcionales. Un teléfono que ya está actualiza a ese cliente.": "Com colunas nombre e telefono; email, etiquetas e notas são opcionais. Um telefone que já existe atualiza esse cliente.",
    "Cortes, color, clases...": "Cortes, cor, aulas...",
    "Crear bono": "Criar pacote",
    "Crear regla": "Criar regra",
    "Crear servicio": "Criar serviço",
    "Cualquier servicio": "Qualquer serviço",
    "Cumpleaños que vienen": "Próximos aniversários",
    "Duplicar": "Duplicar",
    "Duración (minutos)": "Duração (minutos)",
    "Días para usarlo": "Dias para usar",
    "El cliente paga varias sesiones juntas y las usa al reservar. Se venden desde el cliente en la app.": "O cliente paga várias sessões juntas e usa ao agendar. São vendidos pelo cliente no app.",
    "El porcentaje va de -90 a 200, sin el 0.": "A porcentagem vai de -90 a 200, sem o 0.",
    "Elegí al menos un día.": "Escolha pelo menos um dia.",
    "Elegí quién da el servicio.": "Escolha quem faz o serviço.",
    "Elegí un archivo o pegá las filas.": "Escolha um arquivo ou cole as linhas.",
    "En {0} días": "Em {0} dias",
    "Extra": "Extra",
    "Extra agregado": "Extra adicionado",
    "Extras": "Extras",
    "Filas CSV": "Linhas CSV",
    "Guardar servicio": "Salvar serviço",
    "Hace más de 60 días que no vienen": "Não vêm há mais de 60 dias",
    "Hasta 10 preguntas.": "Até 10 perguntas.",
    "Hasta {0} personas": "Até {0} pessoas",
    "Hola {0}, hace mucho que no te vemos en {1}. Reservá tu próximo turno en {2}": "Oi {0}, faz tempo que não te vemos em {1}. Agende seu próximo horário em {2}",
    "Importar clientes": "Importar clientes",
    "Importar o bajar clientes": "Importar ou baixar clientes",
    "Indicaciones para el cliente": "Instruções para o cliente",
    "Invitar a volver": "Convidar a voltar",
    "La duración va de 5 a 1440 minutos.": "A duração vai de 5 a 1440 minutos.",
    "La seña en porcentaje va de 1 a 100.": "O sinal em porcentagem vai de 1 a 100.",
    "Lavado, barba, alquiler de paleta...": "Lavagem, barba, aluguel de raquete...",
    "Lo que el cliente puede sumar al reservar.": "O que o cliente pode somar ao agendar.",
    "Mañanas más baratas": "Manhãs mais baratas",
    "Minutos": "Minutos",
    "Minutos que suma": "Minutos que soma",
    "No hay bonos.": "Não há pacotes.",
    "No hay reglas de precio.": "Não há regras de preço.",
    "Nombre de la regla": "Nome da regra",
    "Nombre del bono": "Nome do pacote",
    "Nombre del extra": "Nome do extra",
    "Nombre del servicio": "Nome do serviço",
    "Nuevo servicio": "Novo serviço",
    "Pack 4 clases": "Pacote 4 aulas",
    "Para qué servicio": "Para qual serviço",
    "Pausa después (minutos)": "Intervalo depois (minutos)",
    "Personas a la vez": "Pessoas ao mesmo tempo",
    "Porcentaje (negativo baja)": "Porcentagem (negativa baixa)",
    "Porcentaje del precio": "Porcentagem do preço",
    "Precio del bono": "Preço do pacote",
    "Precio del extra": "Preço do extra",
    "Precios por horario": "Preços por horário",
    "Preguntas al reservar": "Perguntas ao agendar",
    "Quién lo da": "Quem faz",
    "Regla creada": "Regra criada",
    "Revisá la seña.": "Confira o sinal.",
    "Saludar": "Cumprimentar",
    "Servicio creado": "Serviço criado",
    "Servicio duplicado": "Serviço duplicado",
    "Sesiones": "Sessões",
    "Seña": "Sinal",
    "Sin extras.": "Sem extras.",
    "Solo desde el panel": "Só pelo painel",
    "Todavía no hay servicios.": "Ainda não há serviços.",
    "Todos los servicios": "Todos os serviços",
    "Un porcentaje más o menos según el día y la hora del turno. La página muestra el precio que corresponde.": "Uma porcentagem a mais ou a menos conforme o dia e a hora. A página mostra o preço certo.",
    "Valor de la seña": "Valor do sinal",
    "Valor de la seña (% o $)": "Valor do sinal (% ou R$)",
    "Vení con el pelo limpio, traé ropa cómoda...": "Venha com o cabelo limpo, traga roupa confortável...",
    "cualquier servicio": "qualquer serviço",
    "todos los servicios": "todos os serviços",
    "{0} días": "{0} dias",
    "{0} nuevos, {1} actualizados, {2} filas salteadas.": "{0} novos, {1} atualizados, {2} linhas puladas.",
    "{0} sesiones": "{0} sessões",
    "¡Feliz cumpleaños, {0}! Te saluda {1}.": "Feliz aniversário, {0}! Um abraço de {1}.",
    "¿Tenés alguna alergia?": "Tem alguma alergia?",
    " Cerrar el día para que nadie reserve": " Fechar o dia para ninguém agendar",
    "1 turno cancelado": "1 horário cancelado",
    "1 turno online nuevo desde tu última visita": "1 horário online novo desde sua última visita",
    "Almuerzo, trámite...": "Almoço, um compromisso...",
    "Avisar a todos": "Avisar todos",
    "Aviso a todos los del día": "Aviso para todos do dia",
    "Aviso enviado a 1 cliente (simulado)": "Aviso enviado a 1 cliente (simulado)",
    "Aviso enviado a {0} clientes (simulado)": "Aviso enviado a {0} clientes (simulado)",
    "Aviso para los clientes del día": "Aviso para os clientes do dia",
    "Bloquear": "Bloquear",
    "Bloquear un rato": "Bloquear um período",
    "Cancela cada turno activo, avisa a los clientes y marca las señas pagadas para devolver.": "Cancela cada horário ativo, avisa os clientes e marca os sinais pagos para devolver.",
    "Cancelar el día": "Cancelar o dia",
    "Cancelar todo el día": "Cancelar o dia todo",
    "Compartir los horarios libres": "Compartilhar os horários livres",
    "Confirmar los de mañana": "Confirmar os de amanhã",
    "Corte de luz, enfermedad...": "Falta de luz, doença...",
    "En una lista": "Em uma lista",
    "Enviar a todos": "Enviar para todos",
    "Guardada": "Salva",
    "Hola {0}, te esperamos mañana a las {1} para {2} en {3}. ¿Confirmás?": "Oi {0}, te esperamos amanhã às {1} para {2} em {3}. Confirma?",
    "Horarios libres": "Horários livres",
    "Le llega a cada cliente con turno este día. Simulado.": "Chega a cada cliente com horário neste dia. Simulado.",
    "Link de {0}": "Link de {0}",
    "Los de mañana sin confirmar": "Os de amanhã sem confirmar",
    "Motivo (lo ven los clientes)": "Motivo (os clientes veem)",
    "No hay servicios online.": "Não há serviços online.",
    "No quedan horarios libres para ese servicio este día.": "Não restam horários livres para esse serviço neste dia.",
    "Nota del día": "Nota do dia",
    "Nota del día para el equipo: quién cubre, una entrega...": "Nota do dia para a equipe: quem cobre, uma entrega...",
    "Nota quitada": "Nota removida",
    "Pedir confirmación": "Pedir confirmação",
    "Profesional": "Profissional",
    "Rato bloqueado": "Período bloqueado",
    "Sin nota": "Sem nota",
    "Sin turnos.": "Sem horários.",
    "Tiene nota del día": "Tem nota do dia",
    "Todos los de mañana ya confirmaron, o no hay turnos.": "Todos de amanhã já confirmaram, ou não há horários.",
    "Turnos con {0}": "Horários com {0}",
    "Turnos con {0}.": "Horários com {0}.",
    "Vamos 20 minutos atrasados, perdón.": "Estamos 20 minutos atrasados, desculpe.",
    "Ver todos los profesionales": "Ver todos os profissionais",
    "{0} me quedan lugares para {1}: {2}. Reservá en {3}": "{0} ainda tenho vagas para {1}: {2}. Agende em {3}",
    "{0} turnos cancelados": "{0} horários cancelados",
    "{0} turnos online nuevos desde tu última visita": "{0} horários online novos desde sua última visita",
    "¿Cancelar todos los turnos del {0}? A cada cliente le llega el aviso (simulado).": "Cancelar todos os horários de {0}? Cada cliente recebe o aviso (simulado).",
    "Aviso del día": "Aviso do dia",
    " Avisar a los clientes (simulado)": " Avisar os clientes (simulado)",
    "1 cliente parece repetido": "1 cliente parece repetido",
    "1 turno en el mes": "1 horário no mês",
    "A": "Para",
    "Agregar respuesta": "Adicionar resposta",
    "Arqueo de caja": "Conferência do caixa",
    "Caja cerrada": "Caixa fechado",
    "Cambio al abrir": "Troco na abertura",
    "Cerrar la caja": "Fechar o caixa",
    "Clientes juntados": "Clientes unidos",
    "Contar de nuevo": "Contar de novo",
    "De": "De",
    "De dónde vienen los turnos": "De onde vêm os horários",
    "Debería haber": "Deveria haver",
    "Efectivo contado": "Dinheiro contado",
    "Elegí dos profesionales distintos.": "Escolha dois profissionais diferentes.",
    "Entró en efectivo {0} con propinas y salió {1} en gastos.": "Entrou {0} em dinheiro com gorjetas e saiu {1} em despesas.",
    "Faltan {0}.": "Faltam {0}.",
    "Guardar respuestas": "Salvar respostas",
    "Hasta 10 respuestas.": "Até 10 respostas.",
    "Juntar": "Unir",
    "La caja cierra justa.": "O caixa fecha certinho.",
    "Lista de precios": "Lista de preços",
    "Mensaje del turno": "Mensagem do horário",
    "Mensajes que mandás seguido, listos en el botón de WhatsApp de cada turno. {nombre}, {dia} y {hora} se completan solos.": "Mensagens que você manda sempre, prontas no botão de WhatsApp de cada horário. {nombre}, {dia} e {hora} se completam sozinhos.",
    "Nota": "Nota",
    "Nota del arqueo": "Nota da conferência",
    "Pasa cada turno del día que el otro pueda tomar: que haga el servicio y esté libre a esa hora.": "Passa cada horário do dia que o outro possa assumir: que faça o serviço e esteja livre nessa hora.",
    "Pasar a otro profesional": "Passar para outro profissional",
    "Pasar los turnos": "Passar os horários",
    "Pasar los turnos a otro profesional": "Passar os horários para outro profissional",
    "Pasé {0} turnos.": "Passei {0} horários.",
    "Pasé {0} turnos; {1} quedaron porque el otro está ocupado o no hace ese servicio.": "Passei {0} horários; {1} ficaram porque o outro está ocupado ou não faz esse serviço.",
    "Precios": "Preços",
    "Precios de {0}": "Preços de {0}",
    "Reservá en {0}": "Reserve em {0}",
    "Respuesta rápida {0}": "Resposta rápida {0}",
    "Respuestas guardadas": "Respostas salvas",
    "Respuestas rápidas": "Respostas rápidas",
    "Sobran {0}.": "Sobram {0}.",
    "Todavía no hay respuestas rápidas.": "Ainda não há respostas rápidas.",
    "Ver el mes": "Ver o mês",
    "mismo nombre": "mesmo nome",
    "mismo teléfono": "mesmo telefone",
    "y {0} · {1}": "e {0} · {1}",
    "{0} clientes parecen repetidos": "{0} clientes parecem repetidos",
    "{0} online y {1} desde el panel": "{0} online e {1} pelo painel",
    "{0} turnos en el mes": "{0} horários no mês",
    "{0}% online": "{0}% online",
    "{0}: {1} turnos": "{0}: {1} horários",
    "¿Juntar a {0} con {1}? Sus turnos, notas y etiquetas pasan a {1}.": "Unir {0} com {1}? Os horários, notas e etiquetas passam para {1}.",
    "1 día": "1 dia",
    "Cumple años": "Faz aniversário",
    "Gastos por categoría": "Despesas por categoria",
    "Motivos de cancelación": "Motivos de cancelamento",
    "Primera vez": "Primeira vez",
    "Sin motivo": "Sem motivo",
    "Turnos por día de la semana": "Horários por dia da semana",
    "Visita {0}": "Visita {0}",
    "reservan con anticipación": "reservam com antecedência",
    "ticket promedio": "ticket médio",
    "{0} h": "{0} h",
    "{0} unidades": "{0} unidades",
    "Por confirmar": "A confirmar",
    "Confirmados": "Confirmados",
    "No vinieron": "Não vieram",
    "Cancelados": "Cancelados",
    "Aceptamos: {0}": "Aceitamos: {0}",
    "Avisar": "Avisar",
    "Avisar cuando queden": "Avisar quando restarem",
    "Año anterior": "Ano anterior",
    "Año siguiente": "Próximo ano",
    "Bonos por vencer": "Pacotes por vencer",
    "Consultá cuánto le queda a tu gift card.": "Veja quanto resta no seu vale-presente.",
    "Código de la gift card": "Código do vale-presente",
    "El año {0}": "O ano {0}",
    "El sitio web tiene que empezar con https://": "O site tem que começar com https://",
    "Escribí el código.": "Digite o código.",
    "Esta gift card ya no se puede usar.": "Este vale-presente não pode mais ser usado.",
    "Etiqueta cambiada en {0} clientes": "Etiqueta alterada em {0} clientes",
    "Etiqueta quitada de {0} clientes": "Etiqueta removida de {0} clientes",
    "Gift card": "Vale-presente",
    "Historial": "Histórico",
    "Hola {0}, te quedan {1} sesiones de {2} y vencen el {3}. ¿Reservamos?": "Oi {0}, você tem {1} sessões de {2} que vencem em {3}. Vamos reservar?",
    "Les quedan sesiones y vencen en las próximas dos semanas.": "Ainda têm sessões e vencem nas próximas duas semanas.",
    "Los más nuevos": "Os mais novos",
    "Medios de pago que aceptás": "Formas de pagamento que você aceita",
    "Mensaje frenado": "Mensagem cancelada",
    "Más gastaron": "Gastaram mais",
    "Más visitas": "Mais visitas",
    "No encontramos una gift card con ese código.": "Não encontramos um vale-presente com esse código.",
    "No mandar": "Não enviar",
    "No tiene turnos por venir.": "Não tem horários futuros.",
    "Nuevo nombre de la etiqueta": "Novo nome da etiqueta",
    "Ordenar": "Ordenar",
    "Por acabarse: {0}.": "Acabando: {0}.",
    "Por nombre": "Por nome",
    "Próximos turnos": "Próximos horários",
    "Quitar a todos": "Remover de todos",
    "Renombrar": "Renomear",
    "Saldo de gift card": "Saldo do vale-presente",
    "Saldo: {0}": "Saldo: {0}",
    "Sitio web": "Site",
    "Todavía no tiene historial.": "Ainda não tem histórico.",
    "Usala al reservar.": "Use ao reservar.",
    "Vale hasta el {0}. Usala al reservar.": "Vale até {0}. Use ao reservar.",
    "Ver productos": "Ver produtos",
    "Ver saldo": "Ver saldo",
    "Verde: lo que entró por turnos atendidos. Gris: gastos.": "Verde: o que entrou por horários atendidos. Cinza: despesas.",
    "canceló": "cancelou",
    "cumple el {0}": "aniversário em {0}",
    "faltó": "faltou",
    "gastó": "gastou",
    "usuario de la página": "usuário da página",
    "vino": "veio",
    "{0} turnos": "{0} horários",
    "{0} · {1} sesiones · vence el {2}": "{0} · {1} sessões · vence em {2}",
    "¿Quitar la etiqueta {0} de todos los clientes?": "Remover a etiqueta {0} de todos os clientes?",
    "Última visita": "Última visita",
    "‹ Todos los clientes": "‹ Todos os clientes",
    " Gasto fijo: se repite todos los meses": " Despesa fixa: repete todo mês",
    "Bajar esta lista (CSV)": "Baixar esta lista (CSV)",
    "Bajar este resumen (CSV)": "Baixar este resumo (CSV)",
    "Bajar {0}": "Descer {0}",
    "Clientes nuevos": "Clientes novos",
    "Compartir este servicio": "Compartilhar este serviço",
    "Copiar los gastos fijos del mes pasado": "Copiar as despesas fixas do mês passado",
    "Copié {0} gastos fijos del mes pasado": "Copiei {0} despesas fixas do mês passado",
    "Dato": "Dado",
    "Desde el panel": "Pelo painel",
    "El más pedido": "O mais pedido",
    "Faltas": "Faltas",
    "Faltó": "Faltou",
    "Gastó": "Gastou",
    "Los gastos fijos del mes pasado ya estaban": "As despesas fixas do mês passado já estavam",
    "Orden guardado": "Ordem salva",
    "Señas": "Sinais",
    "Solo mis turnos": "Só os meus horários",
    "Subir {0}": "Subir {0}",
    "Suele pedir {0}": "Costuma pedir {0}",
    "Ticket promedio": "Ticket médio",
    "Valor": "Valor",
    "Vino": "Veio",
    "con {0}": "com {0}",
    "fijo": "fixo",
    "viene cada {0} días más o menos": "vem a cada {0} dias mais ou menos",
    "App de Turnos": "App Turnos",
    "Bajar la actividad (CSV)": "Baixar a atividade (CSV)",
    "Bajar todos los datos (JSON)": "Baixar todos os dados (JSON)",
    "Cambiar la contraseña": "Trocar a senha",
    "Cerrar las otras sesiones": "Encerrar as outras sessões",
    "Cerré 1 sesión": "Encerrei 1 sessão",
    "Cerré {0} sesiones": "Encerrei {0} sessões",
    "Cliente": "Cliente",
    "Contraseña actual": "Senha atual",
    "Contraseña cambiada. Cerramos tus otras sesiones.": "Senha trocada. Encerramos suas outras sessões.",
    "Contraseña nueva": "Senha nova",
    "Cuándo": "Quando",
    "Desde el {0}": "Desde {0}",
    "Dónde está abierta tu cuenta": "Onde sua conta está aberta",
    "Esta sesión": "Esta sessão",
    "Filtrar reseñas": "Filtrar avaliações",
    "La contraseña nueva tiene que tener 10 caracteres o más.": "A senha nova precisa ter 10 caracteres ou mais.",
    "Las contraseñas nuevas no coinciden.": "As senhas novas não coincidem.",
    "Marcar atendidos los que ya pasaron": "Marcar como atendidos os que já passaram",
    "Marqué {0} turnos como atendidos": "Marquei {0} horários como atendidos",
    "Mi cuenta": "Minha conta",
    "No hay reseñas con ese filtro.": "Não há avaliações com esse filtro.",
    "No quedaban turnos confirmados que ya pasaran": "Não havia horários confirmados que já passaram",
    "Otro dispositivo": "Outro dispositivo",
    "Qué": "O quê",
    "Repetí la contraseña nueva": "Repita a senha nova",
    "Sin respuesta": "Sem resposta",
    "Todas": "Todas",
    "Todavía no hay reseñas.": "Ainda não há avaliações.",
    "Un archivo con todo lo que guarda Turnos de tu negocio: servicios, equipo, clientes, turnos, gastos y productos.": "Um arquivo com tudo o que o Turnos guarda do seu negócio: serviços, equipe, clientes, horários, despesas e produtos.",
    "Ver las {0} reseñas": "Ver as {0} avaliações",
    "Ver más": "Ver mais",
    " También el precio de cada profesional": " Também o preço de cada profissional",
    "0 no pone límite. Desde el panel podés dar más.": "0 não põe limite. Pelo painel você pode marcar mais.",
    "A {0}": "Para {0}",
    "Cambiar precios": "Mudar preços",
    "Clientes nuevos en el año: {0}": "Clientes novos no ano: {0}",
    "Con tus palabras: para qué usás el nombre y el teléfono de tus clientes. Tu página la muestra en su propia sección. Vacío no muestra nada.": "Com suas palavras: para que você usa o nome e o telefone dos seus clientes. Sua página mostra isso numa seção própria. Vazio não mostra nada.",
    "Cómo usamos tus datos": "Como usamos seus dados",
    "Después, online solo se reserva desde mañana. Vacío no corta.": "Depois, online só se reserva a partir de amanhã. Vazio não fecha.",
    "El precio anterior tiene que ser mayor que el precio.": "O preço anterior tem que ser maior que o preço.",
    "Guardar política": "Salvar política",
    "Oferta": "Oferta",
    "Política de privacidad": "Política de privacidade",
    "Política guardada": "Política salva",
    "Por ejemplo 2, para el mismo día. 0 no manda otro.": "Por exemplo 2, para o mesmo dia. 0 não manda outro.",
    "Por ejemplo: hay estacionamiento enfrente.": "Por exemplo: tem estacionamento em frente.",
    "Por ejemplo: traé ropa cómoda.": "Por exemplo: venha com roupa confortável.",
    "Precio anterior (oferta)": "Preço anterior (oferta)",
    "Precios cambiados": "Preços alterados",
    "Privacidad": "Privacidade",
    "Qué servicios": "Quais serviços",
    "Redondear": "Arredondar",
    "Revisá el porcentaje.": "Confira a porcentagem.",
    "Revisá el precio anterior.": "Confira o preço anterior.",
    "Se suma al final de cada recordatorio.": "É somado ao final de cada lembrete.",
    "Se suma al mensaje que confirma el turno.": "É somado à mensagem que confirma o horário.",
    "Se ve tachado al lado del precio, como oferta.": "Aparece riscado ao lado do preço, como oferta.",
    "Segundo recordatorio (horas antes)": "Segundo lembrete (horas antes)",
    "Sin redondear": "Sem arredondar",
    "Subir o bajar precios": "Subir ou baixar preços",
    "Texto al confirmar": "Texto ao confirmar",
    "Texto en el recordatorio": "Texto no lembrete",
    "Todos de una vez, por porcentaje. Con menos de 0 bajan.": "Todos de uma vez, por porcentagem. Abaixo de 0 eles baixam.",
    "Turnos online por día": "Horários online por dia",
    "Turnos para hoy hasta las": "Horários para hoje até as",
    "Vacío: sin oferta": "Vazio: sem oferta",
    "Ver": "Ver",
    "{0} clientes nuevos": "{0} clientes novos",
    "{0} no escribió todavía su política de privacidad.": "{0} ainda não escreveu sua política de privacidade.",
    "{0} servicios. Por ejemplo {1}: de {2} a {3}.": "{0} serviços. Por exemplo {1}: de {2} para {3}.",
    "¿Cambiar los precios {0}%? Los turnos ya reservados no cambian.": "Mudar os preços {0}%? Os horários já marcados não mudam.",
    " A domicilio: pedir la dirección del cliente al reservar": " A domicílio: pedir o endereço do cliente ao reservar",
    " Pedir email al reservar": " Pedir email ao reservar",
    " Preguntar cómo nos conocieron (opcional para el cliente)": " Perguntar como nos conheceram (opcional para o cliente)",
    " Preguntar el cumpleaños (opcional para el cliente)": " Perguntar o aniversário (opcional para o cliente)",
    " Solo para clientes que ya vinieron": " Só para clientes que já vieram",
    "A domicilio": "A domicílio",
    "A domicilio: ": "A domicílio: ",
    "CUIT o número fiscal": "Número fiscal",
    "CUIT o número fiscal: {0}": "Número fiscal: {0}",
    "Cambios de horario por turno": "Mudanças de horário por agendamento",
    "Cuántas veces el cliente lo cambia con su link. 0 no pone límite.": "Quantas vezes o cliente pode mudar com o link. 0 não põe limite.",
    "Cómo los conocieron": "Como conheceram você",
    "Dirección donde te atendemos": "Endereço onde atendemos você",
    "El link tiene que empezar con https://": "O link tem que começar com https://",
    "Elegí una opción": "Escolha uma opção",
    "Entrar a la videollamada": "Entrar na videochamada",
    "Es por videollamada. ": "É por videochamada. ",
    "Es por videollamada: el link te llega con la reserva.": "É por videochamada: o link chega com a reserva.",
    "Falta la dirección": "Falta o endereço",
    "Falta tu email": "Falta seu email",
    "Foto de portada (link)": "Foto de capa (link)",
    "Link de videollamada": "Link da videochamada",
    "Lo cambió 1 vez": "Mudou 1 vez",
    "Lo cambió {0} veces": "Mudou {0} vezes",
    "Me lo recomendaron": "Me recomendaram",
    "Nos conoció: {0}": "Nos conheceu: {0}",
    "Otro": "Outro",
    "Para quienes ya vinieron": "Para quem já veio",
    "Para un servicio online: el cliente lo recibe al reservar. Vacío es en persona.": "Para um serviço online: o cliente recebe ao reservar. Vazio é presencial.",
    "Pasé por la puerta": "Passei pela porta",
    "Por ejemplo: cuando quieras, reservá otro día.": "Por exemplo: quando quiser, reserve outro dia.",
    "Por videollamada": "Por videochamada",
    "Sale en los comprobantes.": "Aparece nos comprovantes.",
    "Se suma al aviso de que el turno se canceló.": "É somado ao aviso de que o horário foi cancelado.",
    "Solo el día y el mes, para saludarte.": "Só o dia e o mês, para te cumprimentar.",
    "Solo para clientes que ya vinieron.": "Só para clientes que já vieram.",
    "Te atendemos en: {0}": "Atendemos você em: {0}",
    "Te quedan {0} cambios de horario.": "Restam {0} mudanças de horário.",
    "Texto al cancelar": "Texto ao cancelar",
    "Tu cumpleaños (opcional)": "Seu aniversário (opcional)",
    "Una imagen publicada en internet, con https. Se ve arriba de tu página.": "Uma imagem publicada na internet, com https. Aparece no topo da sua página.",
    "Vamos a tu domicilio: escribí la dirección en tus datos.": "Vamos até você: escreva o endereço nos seus dados.",
    "Ya no se puede cambiar de horario, solo cancelar.": "Não dá mais para mudar o horário, só cancelar.",
    "¿Cómo nos conociste? (opcional)": "Como você nos conheceu? (opcional)",
    "Este servicio es para clientes que ya vinieron. Elegí otro servicio.": "Este serviço é para clientes que já vieram. Escolha outro serviço.",
    "Ya cambiaste este turno las veces que permite el negocio.": "Você já mudou este horário as vezes que o negócio permite.",
    "El negocio pide un email para reservar.": "O negócio pede um email para reservar.",
    "Escribí la dirección donde te atendemos.": "Escreva o endereço onde atendemos você.",
    " Aviso de llegada en la puerta: ": " Aviso de chegada na porta: ",
    " Confirmo yo cada reserva de este servicio": " Eu confirmo cada reserva deste serviço",
    " Seña solo la primera vez: quien ya vino reserva sin seña": " Sinal só na primeira vez: quem já veio reserva sem sinal",
    " Ya pasó el plazo de devolución: la seña no se devuelve.": " Já passou o prazo de devolução: o sinal não é devolvido.",
    "Aparecen como botones en la nota de cada turno, para no escribir siempre lo mismo.": "Aparecem como botões na nota de cada horário, para não escrever sempre o mesmo.",
    "Avisar que llegué": "Avisar que cheguei",
    "Devolver la seña hasta (horas antes)": "Devolver o sinal até (horas antes)",
    "Escribí el teléfono con el que reservaste": "Digite o telefone com que você reservou",
    "Este negocio no usa el aviso de llegada en la puerta.": "Este negócio não usa o aviso de chegada na porta.",
    "Frases guardadas": "Frases salvas",
    "Frases para la nota interna": "Frases para a nota interna",
    "Guardar frases": "Salvar frases",
    "Hasta 12 frases.": "Até 12 frases.",
    "Llegué": "Cheguei",
    "Los que más faltaron": "Quem mais faltou",
    "No encontramos un turno para ahora con ese teléfono. Avisale a alguien del equipo.": "Não encontramos um horário para agora com esse telefone. Avise alguém da equipe.",
    "Por cobrar": "A receber",
    "Por ejemplo: ¡Gracias por elegirnos!": "Por exemplo: obrigado por nos escolher!",
    "Se suma a la primera confirmación de quien reserva por primera vez.": "É somado à primeira confirmação de quem reserva pela primeira vez.",
    "Si cancela más tarde, la seña queda para el negocio. 0 siempre la devuelve.": "Se cancelar depois, o sinal fica com o negócio. 0 sempre devolve.",
    "Sin seña si ya viniste": "Sem sinal se você já veio",
    "Texto para clientes nuevos": "Texto para clientes novos",
    "Tu teléfono": "Seu telefone",
    "Turnos atendidos que quedaron sin pagar del todo, de los últimos 6 meses.": "Horários atendidos que ficaram sem pagar por completo, dos últimos 6 meses.",
    "Una por línea, por ejemplo: Pagó con transferencia": "Uma por linha, por exemplo: Pagou com transferência",
    "abrí esta página en una tablet en la entrada": "abra esta página num tablet na entrada",
    "cancelados a último momento": "cancelados em cima da hora",
    "menos de 24 h antes": "menos de 24 h antes",
    "{0} con {1}, a las {2}.": "{0} com {1}, às {2}.",
    "¡Hola {0}! Ya avisamos que llegaste.": "Olá {0}! Já avisamos que você chegou.",
    "¿Tenés turno? Avisá que llegaste.": "Tem horário? Avise que chegou.",
    " La nota es obligatoria": " A nota é obrigatória",
    " Preguntar para quién es (un hijo, una mascota)": " Perguntar para quem é (um filho, um pet)",
    " Solo para la primera visita": " Só para a primeira visita",
    " Un turno por día por cliente": " Um horário por dia por cliente",
    " Una vez por cliente": " Uma vez por cliente",
    "(opcional)": "(opcional)",
    "Botones al cobrar, separados por coma.": "Botões ao cobrar, separados por vírgula.",
    "Cliente frecuente": "Cliente frequente",
    "Cliente frecuente desde (visitas)": "Cliente frequente a partir de (visitas)",
    "Cobrado {0}": "Cobrado {0}",
    "Cobrar": "Cobrar",
    "Cobrar {0}": "Cobrar {0}",
    "El cliente elige uno al cancelar. Vacío le pide que lo escriba.": "O cliente escolhe um ao cancelar. Vazio pede que escreva.",
    "Falta la nota": "Falta a nota",
    "Hasta 8 motivos.": "Até 8 motivos.",
    "La agenda lo marca. 0 no marca a nadie.": "A agenda marca. 0 não marca ninguém.",
    "Las propinas van de 1 a 100%, hasta 5.": "As gorjetas vão de 1 a 100%, até 5.",
    "Motivo si cancelás (opcional)": "Motivo se cancelar (opcional)",
    "Motivos para cancelar": "Motivos para cancelar",
    "Nota para el negocio": "Nota para o negócio",
    "Otro motivo": "Outro motivo",
    "Para: {0}": "Para: {0}",
    "Por ejemplo: ¿qué te querés hacer?": "Por exemplo: o que você quer fazer?",
    "Propina": "Gorjeta",
    "Propinas sugeridas (%)": "Gorjetas sugeridas (%)",
    "Qué escribir en la nota": "O que escrever na nota",
    "Se ve en el formulario de reserva. Vacío deja el texto de siempre.": "Aparece no formulário de reserva. Vazio deixa o texto de sempre.",
    "Si no es para vos: el nombre": "Se não for para você: o nome",
    "Uno por línea, por ejemplo: Me surgió algo": "Um por linha, por exemplo: Surgiu um imprevisto",
    "solo primera visita": "só primeira visita",
    "una vez por cliente": "uma vez por cliente",
    "{0} h {1} min": "{0} h {1} min",
    "¿Para quién es? (opcional)": "Para quem é? (opcional)",
    "Ya tenés un turno ese día: el negocio toma uno por día por cliente.": "Você já tem um horário nesse dia: o negócio aceita um por dia por cliente.",
    "Ya usaste este cupón.": "Você já usou este cupom.",
    "Este cupón es solo para la primera visita.": "Este cupom é só para a primeira visita.",
    "Agregar una nota para el negocio": "Adicionar uma nota para o negócio",
    "Avisaste que llegás {0} min tarde. ¿Cambió?": "Você avisou que chega {0} min atrasado. Mudou?",
    "Bajar como contactos del teléfono": "Baixar como contatos do telefone",
    "Bajar reseñas (CSV)": "Baixar avaliações (CSV)",
    "Cambiar la nota para el negocio": "Mudar a nota para o negócio",
    "Cuánto después del turno le pedimos la reseña. 0 al terminar.": "Quanto tempo depois do horário pedimos a avaliação. 0 ao terminar.",
    "Ese día el negocio ya no toma más turnos online. Probá otro día.": "Nesse dia o negócio não aceita mais horários online. Tente outro dia.",
    "Llega {0} min tarde": "Chega {0} min atrasado",
    "Los reportes lo comparan con lo gastado. 0 no compara.": "Os relatórios comparam com o gasto. 0 não compara.",
    "No quedan turnos por hoy.": "Não restam horários hoje.",
    "Online, de lunes a domingo. 0 no pone límite.": "Online, de segunda a domingo. 0 não põe limite.",
    "Pantalla": "Tela",
    "Pantalla de sala": "Tela da sala",
    "Pedir reseña (horas después)": "Pedir avaliação (horas depois)",
    "Presupuesto de gastos": "Orçamento de gastos",
    "Presupuesto de gastos del mes": "Orçamento de gastos do mês",
    "Se actualiza sola cada 30 segundos. Muestra solo el nombre de pila.": "Atualiza sozinha a cada 30 segundos. Mostra só o primeiro nome.",
    "Sumando todos los servicios. 0 no pone límite.": "Somando todos os serviços. 0 não põe limite.",
    "Turnos online por día (todo el negocio)": "Horários online por dia (todo o negócio)",
    "Turnos por semana por cliente": "Horários por semana por cliente",
    "Volver al panel": "Voltar ao painel",
    "Ya tenés los turnos de este servicio que se pueden reservar esa semana.": "Você já tem os horários deste serviço que podem ser reservados nessa semana.",
    "{0} sin respuesta": "{0} sem resposta",
    "¿Llegás tarde? Avisale al negocio:": "Vai se atrasar? Avise o negócio:",
    " No quiere recibir mensajes": " Não quer receber mensagens",
    " Preguntar obra social o prepaga (opcional para el cliente)": " Perguntar plano de saúde (opcional para o cliente)",
    " Se reserva online (apagado: solo desde el panel)": " Reservável online (desligado: só pelo painel)",
    "Código para reservar": "Código para reservar",
    "El código lleva letras, números o guiones.": "O código leva letras, números ou hífens.",
    "Falta el código para reservar": "Falta o código para reservar",
    "Foto (link)": "Foto (link)",
    "Hasta el {0}": "Até {0}",
    "La fecha de inicio tiene que ser antes del final.": "A data de início tem que ser antes do fim.",
    "Link: {0}": "Link: {0}",
    "Mensaje de la gift card": "Mensagem do vale-presente",
    "Mensajes (simulados)": "Mensagens (simuladas)",
    "Obra social o prepaga": "Plano de saúde",
    "Obra social o prepaga y número (opcional)": "Plano de saúde e número (opcional)",
    "Obra social y número": "Plano e número",
    "Para un servicio de temporada o que empieza más adelante. Vacío no limita.": "Para um serviço de temporada ou que começa mais adiante. Vazio não limita.",
    "Para {0}": "Para {0}",
    "Por link de origen": "Por link de origem",
    "Página privada: solo reserva quien tiene el código. Podés compartir el link con ?codigo= al final.": "Página privada: só reserva quem tem o código. Você pode compartilhar o link com ?codigo= no final.",
    "Se reserva desde": "Reservável desde",
    "Se reserva hasta": "Reservável até",
    "Sin mensajes": "Sem mensagens",
    "Un mensaje (opcional)": "Uma mensagem (opcional)",
    "Una imagen publicada en internet, con https. Se ve al elegir con quién.": "Uma imagem publicada na internet, com https. Aparece ao escolher com quem.",
    "Vacío: página abierta": "Vazio: página aberta",
    "{0} está de vacaciones hasta el {1}.": "{0} está de férias até {1}.",
    "No se manda: pidió no recibir mensajes": "Não é enviada: pediu para não receber mensagens",
    "Este negocio pide un código para reservar. Pedíselo al negocio.": "Este negócio pede um código para reservar. Peça ao negócio.",
    "Ya tenés los turnos online que el negocio toma por persona en ese mes.": "Você já tem as reservas online que o negócio aceita por pessoa nesse mês.",
    "Falta tu DNI o documento.": "Falta seu documento.",
    "Es para menos personas por reserva. Bajá la cantidad.": "É para menos pessoas por reserva. Diminua a quantidade.",
    "DNI o documento": "Documento",
    " (último momento, {0}% menos)": " (última hora, {0}% a menos)",
    "Último momento: {0}% menos en los turnos de la próxima hora.": "Última hora: {0}% a menos nos horários da próxima hora.",
    "Último momento: {0}% menos en los turnos de las próximas {1} horas.": "Última hora: {0}% a menos nos horários das próximas {1} horas.",
    "Hasta {0} por reserva": "Até {0} por reserva",
    "Código del turno: ": "Código da reserva: ",
    "Tus otros turnos acá": "Suas outras reservas aqui",
    "Para cambiarlos, usá el link que te llegó con cada uno.": "Para alterá-las, use o link que você recebeu com cada uma.",
    " No quiero recibir mensajes de {0} (recordatorios ni promociones)": " Não quero receber mensagens de {0} (nem lembretes nem promoções)",
    "Le reenviamos los datos del turno (simulado)": "Reenviamos os dados da reserva (simulado)",
    "Reenviar confirmación": "Reenviar confirmação",
    "Código: ": "Código: ",
    "DNI: {0}": "Documento: {0}",
    "Último momento: horas antes": "Última hora: horas antes",
    "Último momento: descuento (%)": "Última hora: desconto (%)",
    "Turnos online por persona en el mes": "Reservas online por pessoa no mês",
    "Para que nadie acapare la agenda. 0 no pone límite.": "Para ninguém ocupar a agenda toda. 0 não tem limite.",
    "Los turnos online que empiezan dentro de estas horas salen más baratos. 0 lo apaga.": "As reservas online que começam dentro dessas horas saem mais baratas. 0 desliga.",
    "La página lo anuncia y el precio ya lo trae.": "A página anuncia e o preço já inclui.",
    " Pedir DNI o documento al reservar (obligatorio)": " Pedir documento ao reservar (obrigatório)",
    "Foto del servicio": "Foto do serviço",
    "Personas por reserva": "Pessoas por reserva",
    "En una clase grupal, cuántos lugares toma una sola reserva como máximo. 0 es hasta el cupo.": "Numa aula em grupo, quantos lugares uma reserva ocupa no máximo. 0 é até a lotação.",
    "Un link https a una imagen; se ve en la página de reservas.": "Um link https para uma imagem; aparece na página de reservas.",
    "Cobros por medio de pago": "Recebimentos por meio de pagamento",
    "{0} cobros": "{0} recebimentos",
    " + {0} de propina": " + {0} de gorjeta",
    "Buscar turnos por cliente o código": "Buscar reservas por cliente ou código",
    "Este cupón pide un monto mínimo que este turno no llega.": "Este cupom pede um valor mínimo que esta reserva não alcança.",
    "Este cupón no vale para ese día de la semana.": "Este cupom não vale para esse dia da semana.",
    "Dejala también en Google": "Deixe também no Google",
    "Nuestro equipo": "Nossa equipe",
    "De vacaciones hasta el {0}": "De férias até {0}",
    "Fotos": "Fotos",
    "Destacada": "Destaque",
    "Ya no está destacada": "Não está mais em destaque",
    "Reseña destacada": "Avaliação em destaque",
    "Quitar destacada": "Tirar destaque",
    "Destacar": "Destacar",
    "Destacada: sale primera en tu página": "Em destaque: aparece primeiro na sua página",
    "Fotos del lugar": "Fotos do lugar",
    "Link para reseñas en Google": "Link de avaliações no Google",
    "Por ejemplo: escribinos y te buscamos un lugar.": "Por exemplo: escreva pra gente e achamos um horário.",
    "Texto cuando no hay horarios": "Texto quando não há horários",
    "Hasta 6 fotos.": "Até 6 fotos.",
    "Hasta 6 links https, uno por línea. Se ven en tu página.": "Até 6 links https, um por linha. Aparecem na sua página.",
    "A quien te pone 4 o 5 estrellas le ofrecemos dejarla también ahí.": "Quem der 4 ou 5 estrelas é convidado a deixar lá também.",
    "Sale cuando un día o las próximas semanas están llenos.": "Aparece quando um dia ou as próximas semanas estão cheios.",
    "Sin mínimo": "Sem mínimo",
    "Monto mínimo del turno": "Valor mínimo da reserva",
    "solo {0}": "só {0}",
    "Días en que vale (ninguno es todos)": "Dias em que vale (nenhum é todos)",
    "Copiar el de todo el equipo": "Copiar o da equipe toda",
    "Copiar el de {0}": "Copiar o de {0}",
    "Calendario en el teléfono": "Calendário no celular",
    "Pegá el link en Google Calendar, Apple o Outlook (Agregar calendario desde URL) y los turnos aparecen solos. Cada profesional puede tener el suyo.": "Cole o link no Google Agenda, Apple ou Outlook (Adicionar agenda por URL) e as reservas aparecem sozinhas. Cada profissional pode ter o seu.",
    "¿Cambiar el link? El anterior deja de funcionar en todos los teléfonos.": "Trocar o link? O anterior para de funcionar em todos os celulares.",
    "Link nuevo listo": "Link novo pronto",
    "Cambiar el link": "Trocar o link",
    "Copiá el link:": "Copie o link:",
    "Link copiado": "Link copiado",
    "Tu teléfono o el código del turno": "Seu telefone ou o código da reserva",
    "No encontramos un turno para ahora con ese dato. Avisale a alguien del equipo.": "Não encontramos uma reserva para agora com esse dado. Avise alguém da equipe.",
    "Falta tu teléfono o el código": "Falta seu telefone ou o código",
    "Escribí el teléfono con el que reservaste o el código del turno": "Digite o telefone com que reservou ou o código da reserva",
    "Todavía no pasaron los días que este servicio necesita desde tu último turno.": "Ainda não passaram os dias que este serviço precisa desde sua última reserva.",
    "QR para avisar que llegaste": "QR para avisar que chegou",
    "QR del turno {0}": "QR da reserva {0}",
    "Mostralo o escanealo en la entrada.": "Mostre ou escaneie na entrada.",
    "De {0} a {1}": "Das {0} às {1}",
    "Desde las {0}": "A partir das {0}",
    "Hasta las {0}": "Até as {0}",
    "Buscar por nombre, teléfono, email o DNI": "Buscar por nome, telefone, email ou documento",
    "Días entre turnos del mismo cliente": "Dias entre reservas do mesmo cliente",
    "Mensaje de seguimiento (días después)": "Mensagem de acompanhamento (dias depois)",
    "Por ejemplo: ¿cómo seguís? Si te molesta, escribinos.": "Por exemplo: como você está? Se incomodar, escreva pra gente.",
    "Texto del seguimiento": "Texto do acompanhamento",
    "Empieza desde las": "Começa a partir das",
    "Empieza hasta las": "Começa até as",
    "Online solo se reserva con inicio en esa franja. Vacío es todo el horario.": "Online só se reserva com início nessa faixa. Vazio é o horário todo.",
    "Por ejemplo 21 para un color o 30 para un control. 0 no pide nada.": "Por exemplo 21 para uma coloração ou 30 para um controle. 0 não pede nada.",
    "Costo de {0}": "Custo de {0}",
    "Costo": "Custo",
    "Ganás {0} por unidad": "Você ganha {0} por unidade",
    " · ganancia {0}": " · lucro {0}",
    "Por obra social": "Por plano de saúde",
    "primera sesión, control": "primeira sessão, controle",
    "Etiquetas del turno": "Etiquetas da reserva",
    "Hasta 5 etiquetas.": "Até 5 etiquetas.",
    "Etiquetas guardadas": "Etiquetas salvas",
    "Guardar etiquetas": "Salvar etiquetas",
    "Etiquetas del turno (separadas por coma, no las ve el cliente)": "Etiquetas da reserva (separadas por vírgula, o cliente não vê)",
    "Te pedimos llegar {0} minutos antes.": "Pedimos que chegue {0} minutos antes.",
    "Contale al negocio por qué cancelás.": "Conte ao negócio por que está cancelando.",
    "El negocio pide el motivo para cancelar.": "O negócio pede o motivo para cancelar.",
    "Obra social": "Plano de saúde",
    " · {0} no vinieron": " · {0} não vieram",
    "Estrellas": "Estrelas",
    "Día por día": "Dia a dia",
    "Faltas antes de la regla": "Faltas antes da regra",
    "Después de esas faltas": "Depois dessas faltas",
    "Pide seña siempre": "Sempre pede sinal",
    "No reserva más online": "Não reserva mais online",
    "Cuántas veces no vino antes de aplicar la regla de abajo. 0 la apaga.": "Quantas vezes não veio antes de aplicar a regra abaixo. 0 desliga.",
    " Las cancelaciones con menos de 24 h cuentan como faltas": " Cancelamentos com menos de 24 h contam como faltas",
    " No ofrecer elegir profesional: toma quien esté libre": " Não oferecer escolher profissional: atende quem estiver livre",
    " Pedir el motivo al cancelar": " Pedir o motivo ao cancelar",
    "Cliente desde {0}": "Cliente desde {0}",
    "Llegar antes (minutos)": "Chegar antes (minutos)",
    "Se lo pedimos en la confirmación y en su turno. 0 no dice nada.": "Pedimos na confirmação e na reserva. 0 não diz nada.",
    " Pagar el total ahora ({0}% menos)": " Pagar o total agora ({0}% a menos)",
    "CUIT para la factura": "CNPJ/CPF para a nota fiscal",
    " Necesito factura": " Preciso de nota fiscal",
    "Factura: {0}": "Nota fiscal: {0}",
    "Tolerancia: te esperamos hasta {0} minutos después de tu horario.": "Tolerância: esperamos até {0} minutos depois do seu horário.",
    "Reservar el {0}": "Reservar em {0}",
    "Descuento por pagar todo online (%)": "Desconto por pagar tudo online (%)",
    "Tolerancia (minutos)": "Tolerância (minutos)",
    "Solo si dejás pagar el total online. 0 no descuenta.": "Só se você deixar pagar o total online. 0 não desconta.",
    "Cuánto esperás a quien llega tarde. La página lo dice. 0 no dice nada.": "Quanto você espera quem chega atrasado. A página diz. 0 não diz nada.",
    " Ofrecer pedir factura con CUIT al reservar": " Oferecer pedir nota fiscal ao reservar",
    "Ventas de gift cards y bonos": "Vendas de gift cards e pacotes",
    "Gift cards vendidas": "Gift cards vendidos",
    "Pagado con gift cards": "Pago com gift cards",
    "Bonos vendidos": "Pacotes vendidos",
    "{0} por {1}": "{0} por {1}",
    "Cupones usados": "Cupons usados",
    "Pendientes del equipo": "Pendências da equipe",
    "Pendientes del equipo ({0})": "Pendências da equipe ({0})",
    "Por ejemplo: pedir shampoo": "Por exemplo: pedir xampu",
    "Pendiente nuevo": "Nova pendência",
    "Para cualquiera": "Para qualquer um",
    "Para cuándo": "Para quando",
    "en descuentos": "em descontos",
    "cupones, pago total y precios cambiados": "cupons, pagamento total e preços alterados",
    "Lugares online": "Vagas online",
    " Recomendado: sale primero en la página": " Recomendado: aparece primeiro na página",
    "En una clase grupal, cuántos del cupo se reservan online; el resto lo das vos. 0 es todo el cupo.": "Numa aula em grupo, quantas vagas se reservam online; o resto você dá. 0 é todas.",
    "Recomendado": "Recomendado",
    "Contacto de emergencia (nombre y teléfono, opcional)": "Contato de emergência (nome e telefone, opcional)",
    "Nombre y teléfono": "Nome e telefone",
    "Contacto de emergencia": "Contato de emergência",
    "Emergencia: {0}": "Emergência: {0}",
    "Hola, tengo el turno {0} ({1}, {2}).": "Olá, tenho o horário {0} ({1}, {2}).",
    "Escribirle al negocio por WhatsApp": "Escrever ao negócio pelo WhatsApp",
    "Promo: usá el código {0} y tenés {1} de descuento.": "Promoção: use o código {0} e ganhe {1} de desconto.",
    "Hasta el {0}.": "Até {0}.",
    "Se aplica al reservar.": "Vale ao reservar.",
    "Usar": "Usar",
    "¿Cancelar todos los próximos turnos de {0}? A cada uno le llega el aviso (simulado). Motivo:": "Cancelar todos os próximos horários de {0}? Cada um recebe o aviso (simulado). Motivo:",
    "Se canceló 1 turno": "1 horário cancelado",
    "Se cancelaron {0} turnos": "{0} horários cancelados",
    "Cancelar sus próximos turnos": "Cancelar os próximos horários",
    "Nuevo precio de este turno:": "Novo preço deste horário:",
    "Motivo (queda en la nota del equipo, opcional):": "Motivo (fica na nota da equipe, opcional):",
    "Precio cambiado": "Preço alterado",
    "Cambiar precio": "Alterar preço",
    "No puede quedar por debajo de lo que ya se pagó online.": "Não pode ficar abaixo do que já foi pago online.",
    " Mostrarlo en mi página como promo": " Mostrar na minha página como promoção",
    "se ve en tu página": "aparece na sua página",
    "Estudio Sol · Av. Corrientes 1234": "Estúdio Sol · Av. Paulista 1234",
    "Firma de los mensajes": "Assinatura das mensagens",
    "Sin mensajes desde": "Sem mensagens a partir de",
    "Sin mensajes hasta": "Sem mensagens até",
    " Pedir un contacto de emergencia al reservar (opcional)": " Pedir um contato de emergência ao reservar (opcional)",
    "Va al final de cada mensaje que le llega al cliente.": "Vai no final de cada mensagem que o cliente recebe.",
    "Horas sin mensajes": "Horas sem mensagens",
    "Recordatorios, reseñas y campañas que caigan en ese rango salen al terminar. Iguales es nunca.": "Lembretes, avaliações e campanhas nesse intervalo saem quando ele termina. Iguais é nunca.",
    "Te invitó un amigo: tenés {0}% de descuento en tu primer turno.": "Um amigo te convidou: você tem {0}% de desconto no primeiro horário.",
    "Solo {0}": "Só {0}",
    "Se dicta con {0} o más": "Acontece com {0} ou mais",
    "Invitá a un amigo: con tu código {0} tiene {1}% de descuento en su primer turno.": "Convide um amigo: com seu código {0} ele tem {1}% de desconto no primeiro horário.",
    "Turnos en {0}": "Horários em {0}",
    "Compartir mi link": "Compartilhar meu link",
    "Código: {0}": "Código: {0}",
    "Datos copiados": "Dados copiados",
    "Copiar los datos del turno": "Copiar os dados do horário",
    "Incluye IVA {0}%": "Inclui {0}% de imposto",
    "vinieron invitados": "vieram convidados",
    "con el código de un cliente": "com o código de um cliente",
    "de clientes que vuelven": "de clientes que voltam",
    "{0} de primeras visitas": "{0} de primeiras visitas",
    "¿Marcar como atendidos todos los turnos confirmados que ya terminaron?": "Marcar como atendidos todos os horários confirmados que já terminaram?",
    "1 turno marcado como atendido": "1 horário marcado como atendido",
    "{0} turnos marcados como atendidos": "{0} horários marcados como atendidos",
    "Marcar atendidos los que pasaron": "Marcar atendidos os que passaram",
    "¿Cuántos minutos dura este turno?": "Quantos minutos dura este horário?",
    "Entre 5 y 1440 minutos.": "Entre 5 e 1440 minutos.",
    "Duración cambiada": "Duração alterada",
    "Cambiar duración": "Alterar duração",
    "Profesional de siempre": "Profissional de sempre",
    "Si reserva online sin elegir, le toca a quien elijas cuando está libre.": "Se reservar online sem escolher, fica com quem você escolher quando estiver livre.",
    "Trajo 1 cliente": "Trouxe 1 cliente",
    "Trajo {0} clientes": "Trouxe {0} clientes",
    "Lo invitó {0}": "Convidado por {0}",
    "Descuento por invitar": "Desconto por convite",
    "IVA incluido": "Imposto incluído",
    " Marcar como atendidos solos los turnos confirmados que ya terminaron": " Marcar sozinhos como atendidos os horários confirmados que já terminaram",
    "Descuento por invitar (%)": "Desconto por convite (%)",
    "Cada cliente tiene un código para invitar amigos: el primer turno del amigo tiene este descuento. 0 lo apaga.": "Cada cliente tem um código para convidar amigos: o primeiro horário do amigo tem este desconto. 0 desliga.",
    "IVA incluido en los precios (%)": "Imposto incluído nos preços (%)",
    "Se muestra aparte en el comprobante. 0 no muestra nada.": "Aparece separado no comprovante. 0 não mostra nada.",
    "Mínimo para dictarla": "Mínimo para acontecer",
    "socio": "sócio",
    "Solo clientes con la etiqueta": "Só clientes com a etiqueta",
    "Una clase grupal se dicta con al menos esta cantidad; la página lo avisa. 0 no dice nada.": "Uma aula em grupo acontece com pelo menos essa quantidade; a página avisa. 0 não diz nada.",
    "Para socios o alumnos: online solo lo reservan los clientes con esa etiqueta. Vacío es cualquiera.": "Para sócios ou alunos: online só reservam os clientes com essa etiqueta. Vazio é qualquer um.",
    "Este servicio es solo para clientes del negocio con acceso. Escribile al negocio.": "Este serviço é só para clientes do negócio com acesso. Escreva ao negócio.",
    "Es un lugar en una clase grupal: cambiá la duración del servicio.": "É uma vaga numa aula em grupo: altere a duração do serviço.",
    "Pagado con saldo a favor {0}": "Pago com saldo a favor {0}",
    "El negocio te propone otro horario:": "O negócio propõe outro horário:",
    "Me sirve": "Serve para mim",
    "Prefiero el mío": "Prefiro o meu",
    "Para pagar por transferencia: ": "Para pagar por transferência: ",
    "Antes hay que hacer {0}": "Antes é preciso fazer {0}",
    "Antes tiene que haber hecho": "Antes precisa ter feito",
    "Nada": "Nada",
    "Comisión de este servicio (%)": "Comissão deste serviço (%)",
    "por sesión": "por sessão",
    "Aclaración del precio": "Observação do preço",
    "Online solo lo reservan quienes ya vinieron a ese servicio, como una evaluación antes del tratamiento.": "Online só reservam quem já fez esse serviço, como uma avaliação antes do tratamento.",
    "Para el profesional que lo da. 0 usa la comisión del profesional.": "Para o profissional que atende. 0 usa a comissão do profissional.",
    " · {0} atendiendo": " · {0} atendendo",
    "Bajar CSV": "Baixar CSV",
    "Para este servicio primero tenés que haber hecho el anterior que pide el negocio.": "Para este serviço você precisa ter feito antes o que o negócio pede.",
    "Ya no hay un horario propuesto para este turno.": "Não há mais um horário proposto para este horário.",
    "Elegí un horario que todavía no pasó.": "Escolha um horário que ainda não passou.",
    "Otro horario para proponer": "Outro horário para propor",
    "Elegí el día y la hora.": "Escolha o dia e a hora.",
    "Le propusimos el horario (simulado)": "Propusemos o horário (simulado)",
    "Proponer otro horario": "Propor outro horário",
    "Propuesto: {0}, esperando respuesta": "Proposto: {0}, aguardando resposta",
    "Pagado con saldo a favor: {0}": "Pago com saldo a favor: {0}",
    "Alias: estudio.sol · Titular: Ana Gómez": "Chave Pix: estudio.sol · Titular: Ana Gómez",
    "Datos para transferir": "Dados para transferência",
    " Con aprobación, los clientes de confianza reservan sin esperar": " Com aprovação, clientes de confiança reservam sem esperar",
    "Los ve el cliente en su turno mientras le queda algo por pagar.": "O cliente vê no horário enquanto falta algo a pagar.",
    "Saldo a favor: {0}": "Saldo a favor: {0}",
    "¿Cuánto sumás al saldo a favor? Negativo para descontar.": "Quanto você soma ao saldo a favor? Negativo para descontar.",
    "Motivo (queda en las notas, opcional):": "Motivo (fica nas notas, opcional):",
    "Saldo actualizado": "Saldo atualizado",
    "Saldo a favor": "Saldo a favor",
    "En tu mes de cumpleaños tenés {0}% de descuento en tu primer turno.": "No mês do seu aniversário você tem {0}% de desconto no primeiro horário.",
    "color, cortes, barba": "cor, cortes, barba",
    "Especialidades": "Especialidades",
    "Especialidades, separadas por coma (hasta 5)": "Especialidades, separadas por vírgula (até 5)",
    "Por qué (solo el equipo)": "Por quê (só a equipe)",
    "Prefiere que lo contacten por": "Prefere ser contatado por",
    "Cualquier medio": "Qualquer meio",
    "Llamada": "Ligação",
    "Motivo del bloqueo": "Motivo do bloqueio",
    "Bloqueado: {0}": "Bloqueado: {0}",
    "Prefiere {0}": "Prefere {0}",
    "llamada": "ligação",
    "Próximo turno: {0}": "Próximo horário: {0}",
    "cancelaron los clientes": "cancelados pelos clientes",
    "{0} canceló el negocio": "{0} pelo negócio",
    "Descuentos": "Descontos",
    "Primeras visitas": "Primeiras visitas",
    "Clientes que vuelven": "Clientes que voltam",
    "Vinieron invitados": "Vieram convidados",
    "Cancelaron los clientes": "Cancelados pelos clientes",
    "Canceló el negocio": "Cancelados pelo negócio",
    "¡Gracias por elegirnos! Te esperamos.": "Obrigado por nos escolher! Te esperamos.",
    "Mensaje después de reservar": "Mensagem depois de reservar",
    "Horas para aprobar": "Horas para aprovar",
    "Descuento de cumpleaños": "Desconto de aniversário",
    " Mostrar las reseñas en mi página": " Mostrar as avaliações na minha página",
    "Horas para aprobar un pedido": "Horas para aprovar um pedido",
    "Si no lo aprobás en ese tiempo, el pedido se vence y libera el horario. 0 espera siempre.": "Se você não aprovar nesse tempo, o pedido vence e libera o horário. 0 espera sempre.",
    "Descuento de cumpleaños (%)": "Desconto de aniversário (%)",
    "El primer turno online en el mes del cumpleaños del cliente. Conviene pedir el cumpleaños al reservar.": "O primeiro horário online no mês de aniversário do cliente. Convém pedir o aniversário ao reservar.",
    "Lo ve el cliente en la página apenas reserva.": "O cliente vê na página logo depois de reservar.",
    "¿Querés sumar {0}?": "Quer somar {0}?",
    "Reservar {0}": "Reservar {0}",
    "Prefijo": "Prefixo",
    "El prefijo lleva de 2 a 12 letras o números.": "O prefixo leva de 2 a 12 letras ou números.",
    "Códigos creados": "Códigos criados",
    "Crear varios de un uso": "Criar vários de um uso",
    "O muchos códigos de un solo uso con el mismo descuento, para volantes o un sorteo:": "Ou muitos códigos de um só uso com o mesmo desconto, para panfletos ou um sorteio:",
    "¿Qué etiqueta les ponés a los {0} de esta lista?": "Que etiqueta você coloca nos {0} desta lista?",
    "Etiqueta puesta a {0} clientes": "Etiqueta colocada em {0} clientes",
    "Etiquetar esta lista": "Etiquetar esta lista",
    "Anita": "Aninha",
    "Cómo le gusta que lo llamen": "Como gosta de ser chamado",
    "Le dicen {0}": "Chamam de {0}",
    "Imprimir ficha": "Imprimir ficha",
    "{0} atendidos": "{0} atendidos",
    "Ver {0} mes por mes": "Ver {0} mês a mês",
    "Ofrecer después de reservar": "Oferecer depois de reservar",
    "Quien reserva este servicio ve un botón para sumar el otro el mismo día.": "Quem reserva este serviço vê um botão para somar o outro no mesmo dia.",
    " Mostrar el equipo en mi página": " Mostrar a equipe na minha página",
    "Con turno próximo": "Com horário próximo",
    "Bajar los códigos de un uso sin usar (CSV)": "Baixar os códigos de um uso não usados (CSV)",
    "Marcados": "Marcados",
    "Marcado": "Marcado",
    "Marca quitada": "Marca removida",
    "Turno marcado": "Horário marcado",
    "Quitar marca": "Remover marca",
    "Marcar": "Marcar",
    "Etiqueta en la página": "Etiqueta na página",
    "Unas pocas letras al lado del servicio, como -20% o Nuevo.": "Poucas letras ao lado do serviço, como -20% ou Novo.",
    "Para este servicio. 0 usa el del negocio.": "Para este serviço. 0 usa o do negócio.",
    "Solo con la etiqueta (opcional)": "Só com a etiqueta (opcional)",
    "Solo con la etiqueta": "Só com a etiqueta",
    "Trajo estudios, Primera sesión, Pagó todo": "Trouxe exames, Primeira sessão, Pagou tudo",
    "Notas rápidas": "Notas rápidas",
    " Con aprobación, los clientes que ya vinieron reservan sin esperar": " Com aprovação, clientes que já vieram reservam sem esperar",
    " Sumar el mapa al recordatorio": " Somar o mapa ao lembrete",
    "Notas rápidas, separadas por coma": "Notas rápidas, separadas por vírgula",
    "Botones para sumar a la nota de un turno con un toque.": "Botões para somar à nota de um horário com um toque.",
    " · {0} clientes": " · {0} clientes",
    " · ticket {0}": " · tíquete {0}",
    "Este cupón es solo para algunos clientes del negocio.": "Este cupom é só para alguns clientes do negócio.",
    "Una sola vez por cliente": "Uma só vez por cliente",
    "Ya atendimos 1 turno.": "Já atendemos 1 horário.",
    "Ya atendimos {0} turnos.": "Já atendemos {0} horários.",
    "Precios con IVA incluido.": "Preços com imposto incluído.",
    "Más faltas": "Mais faltas",
    "Con saldo a favor": "Com saldo a favor",
    "Turnos próximos por cliente": "Horários próximos por cliente",
    " Una sola vez por cliente (una clase de prueba, una primera consulta)": " Uma só vez por cliente (uma aula experimental, uma primeira consulta)",
    " No mostrar cuánto dura": " Não mostrar quanto dura",
    "Cuántos de este servicio puede tener reservados a la vez online. 0 es sin límite.": "Quantos deste serviço pode ter reservados ao mesmo tempo online. 0 é sem limite.",
    " Mostrar en mi página cuántos turnos atendimos": " Mostrar na minha página quantos horários atendemos",
    "Este servicio se reserva una sola vez por cliente, y ya tenés uno.": "Este serviço se reserva uma só vez por cliente, e você já tem um.",
    "Ya tenés el máximo de turnos próximos de este servicio.": "Você já tem o máximo de horários próximos deste serviço.",
    "Vale desde": "Vale a partir de",
    "Vale desde (opcional)": "Vale a partir de (opcional)",
    "desde el {0}": "a partir de {0}",
    "Desde el {0}.": "A partir de {0}.",
    "Calle, número y piso": "Rua, número e andar",
    "Se guarda sola cuando reserva un servicio a domicilio.": "É salvo sozinho quando reserva um serviço a domicílio.",
    "Sin email": "Sem e-mail",
    "Cumplen este mes": "Fazem aniversário este mês",
    "Más cancelaciones": "Mais cancelamentos",
    "Turnos por semana": "Horários por semana",
    "De lunes a domingo, contando los del panel. 0 no pone límite.": "De segunda a domingo, contando os do painel. 0 não põe limite.",
    "Ticket": "Tíquete médio",
    "Este cupón todavía no empezó a valer.": "Este cupom ainda não começou a valer.",
    "Sin confirmar asistencia": "Presença não confirmada",
    "Cada cuánto empieza": "A cada quanto começa",
    "Como el negocio": "Como o negócio",
    "Los horarios que se ofrecen para este servicio, por ejemplo cada 30 minutos aunque el negocio use 15.": "Os horários oferecidos para este serviço, por exemplo a cada 30 minutos mesmo que o negócio use 15.",
    "Código de {0}": "Código de {0}",
    "SKU o código de barras (opcional)": "SKU ou código de barras (opcional)",
    "Buscar por nombre o código": "Buscar por nome ou código",
    "Buscar un producto": "Buscar um produto",
    "Prefiere a la mañana": "Prefere de manhã",
    "Prefiere a la tarde": "Prefere à tarde",
    "¿Cuándo preferís?": "Quando você prefere?",
    "A cualquier hora": "A qualquer hora",
    "A la mañana": "De manhã",
    "A la tarde": "À tarde",
    " Mostrar mis bonos de sesiones en la página": " Mostrar meus pacotes de sessões na página",
    " · {0} cancelados": " · {0} cancelados",
    "vale {0} días": "vale {0} dias",
    "Se compran en el local. Escribinos para pedir el tuyo.": "São comprados no local. Escreva para pedir o seu.",
    "Pasárselo a {0}": "Passar para {0}",
    "Nota: {0}": "Nota: {0}",
    "Para pasarle turnos por WhatsApp. No se ve en tu página.": "Para passar horários por WhatsApp. Não aparece na sua página.",
    "Video (link)": "Vídeo (link)",
    "Un link https a un video sobre el servicio; se ve al reservarlo.": "Um link https para um vídeo sobre o serviço; aparece ao reservá-lo.",
    " Solo con link: no aparece en la lista de tu página, se reserva con su propio link": " Só com link: não aparece na lista da sua página, se reserva com seu próprio link",
    "Ver el video": "Ver o vídeo",
    "Empresa": "Empresa",
    "Solo con link": "Só com link",
    "Link del servicio": "Link do serviço",
    "Por día y hora": "Por dia e hora",
    "Suele venir por {0}": "Costuma vir para {0}",
    "Gasta en promedio {0}": "Gasta em média {0}",
    "Con comentario": "Com comentário",
    "Sin tope": "Sem teto",
    "Tope del descuento": "Teto do desconto",
    "Tope del descuento, para porcentajes (opcional)": "Teto do desconto, para porcentagens (opcional)",
    "tope {0}": "teto {0}",
    "Descuento de bienvenida (%)": "Desconto de boas-vindas (%)",
    "El primer turno online de un cliente nuevo. 0 no da descuento.": "O primeiro horário online de um cliente novo. 0 não dá desconto.",
    "Si es tu primer turno con nosotros tenés {0}% de descuento.": "Se for seu primeiro horário conosco você tem {0}% de desconto.",
    "Lavado\nSecado": "Lavagem\nSecagem",
    "Qué incluye": "O que inclui",
    "Qué incluye, uno por línea (opcional)": "O que inclui, um por linha (opcional)",
    " La seña no se devuelve si el cliente cancela": " O sinal não é devolvido se o cliente cancelar",
    "La seña de este servicio no se devuelve si cancelás.": "O sinal deste serviço não é devolvido se você cancelar.",
    "Toma turnos desde": "Recebe horários a partir de",
    "Toma turnos hasta": "Recebe horários até",
    "Para quien empieza o se va. Vacío es sin fecha.": "Para quem começa ou sai. Vazio é sem data.",
    "Sin categoría": "Sem categoria",
    "Categoría de {0}": "Categoria de {0}",
    "Cuidado del pelo, bebidas... (opcional)": "Cuidado do cabelo, bebidas... (opcional)",
    "Productos por categoría": "Produtos por categoria",
    "Clientes por etiqueta": "Clientes por etiqueta",
    "Turnos a la vez como máximo": "Máximo de horários ao mesmo tempo",
    "Entre todos los profesionales, por ejemplo si el lugar es chico. 0 es sin límite.": "Entre todos os profissionais, por exemplo se o lugar é pequeno. 0 é sem limite.",
    "Sin meta": "Sem meta",
    "Lo que querés que facture en el mes; los reportes muestran cuánto lleva.": "O que você quer que fature no mês; os relatórios mostram quanto já leva.",
    "pelo, tijera, mechas": "cabelo, tesoura, mechas",
    "Otras palabras para encontrarlo": "Outras palavras para encontrá-lo",
    "El buscador de tu página también las usa. No se ven.": "A busca da sua página também as usa. Não aparecem.",
    " Archivado: no aparece en la lista de clientes": " Arquivado: não aparece na lista de clientes",
    "Archivados": "Arquivados",
    "hoy": "hoje",
    "hace 1 día": "há 1 dia",
    "hace {0} días": "há {0} dias",
    "vinieron más de una vez": "vieram mais de uma vez",
    " · {0} por hora": " · {0} por hora",
    " · {0}% de su meta": " · {0}% da meta",
    "Más recientes": "Mais recentes",
    "Mejores primero": "Melhores primeiro",
    "Más bajas primero": "Mais baixas primeiro",
    "Todas las estrellas": "Todas as estrelas",
    "Reservados online": "Reservados online",
    "Solo para algunos servicios (opcional)": "Só para alguns serviços (opcional)",
    "Esta gift card es para otros servicios del negocio.": "Este vale-presente é para outros serviços do negócio.",
    "Cumple ese día": "Aniversário nesse dia",
    "Nuevos": "Novos",
    " No mostrar la dirección en la página: se la pasamos a quien reserva": " Não mostrar o endereço na página: quem reserva recebe",
    "Código o código de barras": "Código ou código de barras",
    "Buscar por código": "Buscar por código",
    "No hay un producto con ese código.": "Não há produto com esse código.",
    "Por código": "Por código",
    "Próximo cumpleaños": "Próximo aniversário",
    "Ingresos por día de la semana": "Receita por dia da semana",
    "La dirección te la pasamos cuando reservás.": "Passamos o endereço quando você reservar.",
    "Hola, quería consultar por {0}.": "Olá, queria perguntar sobre {0}.",
    "Consultar por WhatsApp": "Perguntar pelo WhatsApp",
    "Cargados por mí": "Cadastrados por mim",
    "Lo cargó {0}": "Cadastrado por {0}",
    "Turnos online por persona en la semana": "Horários online por pessoa na semana",
    "frecuente": "frequente",
    "Etiqueta automática": "Etiqueta automática",
    "Después de cuántas visitas": "Depois de quantas visitas",
    "De lunes a domingo. 0 no pone límite.": "De segunda a domingo. 0 não põe limite.",
    "La reciben solos los clientes que llegan a cierta cantidad de visitas atendidas.": "Os clientes recebem sozinhos ao chegar a certa quantidade de visitas atendidas.",
    "0 no pone la etiqueta.": "0 não coloca a etiqueta.",
    "Usos por cliente": "Usos por cliente",
    "Usos por cliente (opcional)": "Usos por cliente (opcional)",
    "hasta {0} por cliente": "até {0} por cliente",
    "Traé tus estudios": "Traga seus exames",
    "Nota para el cliente": "Nota para o cliente",
    "La ve el cliente en todos sus turnos.": "O cliente vê em todos os seus horários.",
    "Con alerta": "Com alerta",
    "Ya tenés los turnos online que el negocio toma por persona esa semana.": "Você já tem os horários online que o negócio aceita por pessoa nessa semana.",
    "hace un año": "há um ano",
    "{0}% este año": "{0}% este ano",
    "de turnos online": "de horários online",
    "{0} de los cargados en el panel": "{0} dos cadastrados no painel",
    " · {0} nuevos": " · {0} novos",
    "Se ve en el equipo de tu página.": "Aparece na equipe da sua página.",
    "Proveedor de {0}": "Fornecedor de {0}",
    "Proveedor": "Fornecedor",
    "La última vez la atendió {0}": "Da última vez foi atendido por {0}",
    "Le toca volver el {0}": "Deve voltar em {0}",
    "Con nota": "Com nota",
    "Con seña paga": "Sinal pago",
    "entre visitas, en promedio": "entre visitas, em média",
    " · {0} de propinas": " · {0} de gorjetas",
    " · {0}% de faltas": " · {0}% de faltas",
    " Modo simple": " Modo simples",
    "Modo simple": "Modo simples",
    "Abrí las reservas online": "Abra os agendamentos online",
    "Agregar los marcados": "Adicionar os marcados",
    "Cargar servicios de ejemplo": "Cadastrar serviços de exemplo",
    "Cargá tus servicios": "Cadastre seus serviços",
    "Elegí tu rubro, marcá lo que hacés y poné el precio. Después podés cambiar todo.": "Escolha seu ramo, marque o que você faz e coloque o preço. Depois dá para mudar tudo.",
    "Horarios comunes:": "Horários comuns:",
    "Listo: revisalo y tocá Guardar horarios.": "Pronto: confira e toque em Salvar horários.",
    "Marcá al menos un servicio.": "Marque pelo menos um serviço.",
    "Modo simple apagado: todas las opciones a la vista.": "Modo simples desligado: todas as opções na tela.",
    "Modo simple: solo lo básico a la vista.": "Modo simples: só o básico na tela.",
    "Más opciones": "Mais opções",
    "Para empezar a recibir turnos: {0} de {1}": "Para começar a receber agendamentos: {0} de {1}",
    "Poné el precio de cada servicio marcado.": "Coloque o preço de cada serviço marcado.",
    "Poné los horarios de cada persona": "Defina os horários de cada pessoa",
    "Primero cargá un servicio en Servicios.": "Primeiro cadastre um serviço em Serviços.",
    "Rubro": "Ramo",
    "Se agregaron {0} servicios": "{0} serviços adicionados",
    "Solo lo básico a la vista": "Só o básico na tela",
    "Lun a vie, 9 a 18": "Seg a sex, 9 às 18",
    "Lun a vie, 9 a 13 y 14 a 18": "Seg a sex, 9 às 13 e 14 às 18",
    "Lun a sáb, 9 a 13 y 16 a 20": "Seg a sáb, 9 às 13 e 16 às 20",
    "Mar a sáb, 10 a 20": "Ter a sáb, 10 às 20",
    "Todos los días, 10 a 22": "Todos os dias, 10 às 22",
    "Peluquería": "Cabeleireiro",
    "Consultorio": "Consultório",
    "Estética": "Estética",
    "Canchas": "Quadras",
    "Clases": "Aulas",
    "Salas": "Salas",
    " (queda 1 minuto)": " (falta 1 minuto)",
    " (quedan {0} minutos)": " (faltam {0} minutos)",
    "Agregar email, nota u otros datos (opcional)": "Adicionar e-mail, observação ou outros dados (opcional)",
    "Otra fecha": "Outra data",
    "Tu turno": "Seu horário",
    "Ya tenés un turno ese día: {0} a las {1}.": "Você já tem um horário nesse dia: {0} às {1}.",
    "¿Quisiste decir {0}?": "Você quis dizer {0}?",
    " · en {0} h {1} min": " · em {0} h {1} min",
    " · en {0} min": " · em {0} min",
    "Lo último que reservaste": "O último que você agendou",
    "Reservar otro turno en {0}": "Agendar outro horário em {0}",
    "Si podés, agregá tu apellido: así el negocio te encuentra más fácil.": "Se puder, coloque seu sobrenome: assim o negócio te encontra mais fácil.",
    "Sin conexión: revisá internet antes de reservar.": "Sem conexão: confira a internet antes de agendar.",
    "Todo el día": "O dia todo",
    "Cambiar de servicio": "Trocar de serviço",
    "Cambiar de servicio…": "Trocar de serviço…",
    "Copiar": "Copiar",
    "Código copiado": "Código copiado",
    "Código {0}.": "Código {0}.",
    "En el local: {0}": "No local: {0}",
    "Es para otra persona": "É para outra pessoa",
    "Hola, reservé {0} para el {1}.": "Olá, agendei {0} para {1}.",
    "Lo antes posible": "O quanto antes",
    "Podés cancelarlo o cambiarlo hasta el {0} a las {1}.": "Você pode cancelar ou mudar até {0} às {1}.",
    "Ya no se puede cancelar online: falta poco para el turno.": "Já não dá para cancelar online: falta pouco para o horário.",
    " Aparecer en /explorar, el buscador de negocios de Turnos": " Aparecer em /explorar, o buscador de negócios do Turnos",
    " Avisame si se libera un horario antes": " Me avise se abrir um horário antes",
    " Avisarle por WhatsApp cada turno nuevo online y cuando llega su cliente (simulado)": " Avisar por WhatsApp a cada novo horário online e quando o cliente chega (simulado)",
    " Avisarme por WhatsApp cuando reservan para hoy (simulado)": " Me avisar por WhatsApp quando reservarem para hoje (simulado)",
    " Buscamos gente para sumarse": " Procuramos gente para participar",
    " Buscar gente: los clientes pueden publicar que les falta gente en su turno (por ejemplo, un partido)": " Procurar gente: os clientes podem publicar que falta gente no horário deles (por exemplo, uma partida)",
    " Equipo parejo: si eligen \"cualquiera\", va al que tiene menos turnos ese día": " Equipe equilibrada: se escolherem \"qualquer um\", vai para quem tem menos horários no dia",
    " Fila sin turno: los que llegan se anotan desde /{0}/fila": " Fila sem horário: quem chega se inscreve em /{0}/fila",
    " Horarios pegados: online solo los que quedan justo antes o después de otro turno, sin huecos chicos": " Horários colados: online só os que ficam logo antes ou depois de outro horário, sem buracos pequenos",
    " Leí y acepto": " Li e aceito",
    " Mostrar \"Consultar\" en vez del precio": " Mostrar \"Consultar\" no lugar do preço",
    " Online solo el primer horario libre de cada día": " Online, só o primeiro horário livre de cada dia",
    " Paga con dos medios": " Paga com dois meios",
    " Pedir una foto de referencia al reservar (opcional para el cliente)": " Pedir uma foto de referência ao reservar (opcional para o cliente)",
    " Se puede pedir al reservar, para retirarlo en el turno": " Pode ser pedido ao reservar, para retirar no horário",
    " Si el cliente cancela a tiempo, la seña queda como saldo a favor en vez de devolverla": " Se o cliente cancelar a tempo, o sinal fica como crédito em vez de ser devolvido",
    " Sin horario: el cliente pide día y franja, y vos le das la hora": " Sem horário: o cliente pede dia e período, e você dá a hora",
    " Vender los bonos de sesiones en la página (pago simulado)": " Vender os pacotes de sessões na página (pagamento simulado)",
    "1 a 2 días": "1 a 2 dias",
    "3 a 7 días": "3 a 7 dias",
    "A la noche": "À noite",
    "A qué hora reservan online": "Que horas reservam online",
    "Abrir la página de la fila": "Abrir a página da fila",
    "Aceptó el consentimiento": "Aceitou o consentimento",
    "Agenda de mañana al equipo": "Agenda de amanhã para a equipe",
    "Al reservar con este teléfono, elegí usar tu bono. Vence el {0}.": "Ao reservar com este telefone, escolha usar seu pacote. Vence em {0}.",
    "Alto contraste": "Alto contraste",
    "Anotarme": "Me inscrever",
    "Anotarme en la fila": "Entrar na fila",
    "Aprobado": "Aprovado",
    "Aprobar": "Aprovar",
    "Atajos": "Atalhos",
    "Atajos arriba de la página": "Atalhos no topo da página",
    "Avisos de turnos nuevos, la agenda de mañana, la fila y entradas desde un dispositivo nuevo. También simulados.": "Avisos de horários novos, a agenda de amanhã, a fila e entradas de um dispositivo novo. Também simulados.",
    "Año": "Ano",
    "Borrado": "Apagado",
    "Borrar clientes que no vienen hace mucho": "Apagar clientes que não vêm há muito tempo",
    "Borrar sus datos": "Apagar os dados",
    "Botones como \"Me quiero cortar\" que muestran solo esos servicios. Hasta 6.": "Botões como \"Quero cortar\" que mostram só esses serviços. Até 6.",
    "Busca {0} más": "Procura mais {0}",
    "Buscan gente para sumarse": "Procuram gente para participar",
    "Buscando {0} para sumarse": "Procurando {0} para participar",
    "Buscar": "Buscar",
    "Buscar clientes, turnos o secciones": "Buscar clientes, horários ou seções",
    "Buscar en el panel": "Buscar no painel",
    "Buscar negocios cerca": "Buscar negócios perto",
    "Cada entrada y salida": "Cada entrada e saída",
    "Cada profesional por servicio": "Cada profissional por serviço",
    "Cada uno pone {0}.": "Cada um paga {0}.",
    "Campos que querés anotar en cada ficha, separados por coma. Hasta 10.": "Campos que você quer anotar em cada ficha, separados por vírgula. Até 10.",
    "Cancelaciones por día de la semana": "Cancelamentos por dia da semana",
    "Cerramos la sesión por no usarla.": "Encerramos a sessão por falta de uso.",
    "Cerrar esos días": "Fechar esses dias",
    "Cerrar la sesión del panel web sin uso (minutos)": "Encerrar a sessão do painel web sem uso (minutos)",
    "Cerrar la sesión sin uso (minutos)": "Encerrar a sessão sem uso (minutos)",
    "Ciudad": "Cidade",
    "Ciudad o barrio": "Cidade ou bairro",
    "Clases de la semana": "Aulas da semana",
    "Cobro pasado a {0}": "Pagamento passado para {0}",
    "Columnas: nombre, duración (minutos), precio y, si querés, categoría y descripción. Los nombres que ya existen se saltean. Quedan sin profesional: asignalo para que se reserven online.": "Colunas: nome, duração (minutos), preço e, se quiser, categoria e descrição. Nomes que já existem são pulados. Ficam sem profissional: atribua um para que sejam reservados online.",
    "Comisión": "Comissão",
    "Comodidades del lugar": "Comodidades do lugar",
    "Completá tu nombre y teléfono.": "Preencha seu nome e telefone.",
    "Comprar {0}": "Comprar {0}",
    "Comprobante": "Comprovante",
    "Con cuánta anticipación reservan": "Com quanta antecedência reservam",
    "Con cuántos días de anticipación": "Com quantos dias de antecedência",
    "Con el segundo medio": "Com o segundo meio",
    "Consentimiento": "Consentimento",
    "Consultar": "Consultar",
    "Contanos qué necesitás (opcional)": "Conte o que você precisa (opcional)",
    "Copiar link": "Copiar link",
    "Crear presupuesto": "Criar orçamento",
    "Cuando sea": "Quando for",
    "Cumplen años como clientes esta semana": "Fazem aniversário como clientes esta semana",
    "Dar turno": "Dar horário",
    "Datos borrados": "Dados apagados",
    "Datos de la ficha": "Dados da ficha",
    "Datos propios de cada cliente": "Dados próprios de cada cliente",
    "De a 2 o más, {0}% menos por persona.": "A partir de 2, {0}% menos por pessoa.",
    "Dejaste {0} de propina. ¡Gracias!": "Você deixou {0} de gorjeta. Obrigado!",
    "Descuento por anticipación (%)": "Desconto por antecedência (%)",
    "Descuento por grupo (%)": "Desconto por grupo (%)",
    "Dividir entre amigos": "Dividir entre amigos",
    "Duración real contra la pensada": "Duração real contra a prevista",
    "Duró {0} min": "Durou {0} min",
    "El archivo es muy grande.": "O arquivo é muito grande.",
    "El cliente elige cuánto paga. Vacío cobra el precio de siempre.": "O cliente escolhe quanto paga. Vazio cobra o preço de sempre.",
    "El cliente elige una, por ejemplo Pelo corto o Pelo largo. Cada una suma minutos y precio.": "O cliente escolhe uma, por exemplo Cabelo curto ou Cabelo longo. Cada uma soma minutos e preço.",
    "El cliente lo tiene que aceptar para reservar. Vacío no pide nada.": "O cliente tem que aceitar para reservar. Vazio não pede nada.",
    "El mismo día": "No mesmo dia",
    "El pago es simulado por ahora: no se cobra nada.": "O pagamento é simulado por enquanto: nada é cobrado.",
    "El saludo va solo a quienes aceptan promociones.": "A saudação vai só para quem aceita promoções.",
    "Elegir": "Escolher",
    "Elegir varios": "Escolher vários",
    "Elegí al menos un turno.": "Escolha pelo menos um horário.",
    "Elegí el archivo.": "Escolha o arquivo.",
    "Elegí el monto. El código paga la seña o el turno en {0}.": "Escolha o valor. O código paga o sinal ou o horário em {0}.",
    "Elegí el precio que te quede bien. Todos reservan lo mismo.": "Escolha o preço que for bom para você. Todos reservam o mesmo.",
    "Elegí la opción": "Escolha a opção",
    "Elegí qué te querés hacer y reservá acá mismo.": "Escolha o que você quer fazer e reserve aqui mesmo.",
    "Elegí tu zona": "Escolha sua zona",
    "Elegí tu zona.": "Escolha sua zona.",
    "Elegí una de las opciones del servicio.": "Escolha uma das opções do serviço.",
    "Empezar": "Começar",
    "Empezar mi turno": "Começar meu turno",
    "Empezó": "Começou",
    "En una clase grupal, por persona cuando reservan 2 o más.": "Em uma aula em grupo, por pessoa quando reservam 2 ou mais.",
    "En unos segundos vuelve al inicio para la próxima persona.": "Em alguns segundos volta ao início para a próxima pessoa.",
    "Enter abre el primero · Esc cierra": "Enter abre o primeiro · Esc fecha",
    "Es tu visita número {0}": "É sua visita número {0}",
    "Esconde online ese porcentaje de horarios libres, siempre los mismos. 0 muestra todos.": "Esconde online essa porcentagem de horários livres, sempre os mesmos. 0 mostra todos.",
    "Escribí tu nombre.": "Escreva seu nome.",
    "Ese bono no se vende online.": "Esse pacote não é vendido online.",
    "Ese monto no está a la venta.": "Esse valor não está à venda.",
    "Espera hace {0} min": "Esperando há {0} min",
    "Esta página se actualiza sola.": "Esta página se atualiza sozinha.",
    "Este negocio no tiene fila online.": "Este negócio não tem fila online.",
    "Este negocio no tiene la fila sin turno.": "Este negócio não tem a fila sem horário.",
    "Este negocio no vende bonos por la página.": "Este negócio não vende pacotes pela página.",
    "Este negocio no vende gift cards online.": "Este negócio não vende gift cards online.",
    "Este servicio no se reserva con horario: elegí el día y el negocio te confirma la hora.": "Este serviço não é reservado com horário: escolha o dia e o negócio confirma a hora.",
    "Este servicio se pide sin horario: el negocio te escribe para coordinar.": "Este serviço é pedido sem horário: o negócio escreve para combinar.",
    "Este servicio se reserva con horario.": "Este serviço é reservado com horário.",
    "Estás trabajando desde hace un rato.": "Você está trabalhando há um tempo.",
    "Explorar negocios": "Explorar negócios",
    "Falta 1": "Falta 1",
    "Falta aceptar el consentimiento": "Falta aceitar o consentimento",
    "Falta aceptar el consentimiento del servicio.": "Falta aceitar o consentimento do serviço.",
    "Falta pagar la seña: pedile el link al mostrador.": "Falta pagar o sinal: peça o link no balcão.",
    "Falta tu zona": "Falta sua zona",
    "Faltan {0}": "Faltam {0}",
    "Feriados cargados como días cerrados": "Feriados carregados como dias fechados",
    "Feriados de Argentina": "Feriados da Argentina",
    "Fichaje": "Ponto",
    "Fila": "Fila",
    "Fila de {0}": "Fila de {0}",
    "Foto de referencia": "Foto de referência",
    "Foto de referencia (opcional)": "Foto de referência (opcional)",
    "Foto enviada.": "Foto enviada.",
    "Fotos de trabajos": "Fotos de trabalhos",
    "Fotos de trabajos (links https, uno por línea)": "Fotos de trabalhos (links https, um por linha)",
    "Gift cards para vender online": "Gift cards para vender online",
    "Gift cards para vender online (montos)": "Gift cards para vender online (valores)",
    "Gift cards por vencer": "Gift cards a vencer",
    "Guardado": "Salvo",
    "Habla {0}": "Fala {0}",
    "Hasta 5 precios, con números.": "Até 5 preços, com números.",
    "Hasta 6 montos de gift card.": "Até 6 valores de gift card.",
    "Hasta 6 opciones.": "Até 6 opções.",
    "Hasta 8; se ven en el equipo de tu página.": "Até 8; aparecem na equipe da sua página.",
    "Hay 1 persona antes que vos.": "Tem 1 pessoa na sua frente.",
    "Hay {0} personas antes que vos.": "Tem {0} pessoas na sua frente.",
    "Hola {0}, quedó pendiente {1} de tu turno de {2} del {3}.": "Olá {0}, ficou pendente {1} do seu horário de {2} de {3}.",
    "Hola {0}, te paso el presupuesto de {1}: {2}": "Olá {0}, segue o orçamento de {1}: {2}",
    "Hola {0}.": "Olá {0}.",
    "Hola, quiero sumarme al turno {0} ({1}).": "Olá, quero participar do horário {0} ({1}).",
    "Horarios fijos": "Horários fixos",
    "Horarios, equipo y descuentos": "Horários, equipe e descontos",
    "Horas de turnos por día": "Horas de atendimento por dia",
    "Horas de {0}": "Horas de {0}",
    "Idiomas": "Idiomas",
    "Idiomas que habla, separados por coma": "Idiomas que fala, separados por vírgula",
    "Importar": "Importar",
    "Importar servicios desde un CSV": "Importar serviços de um CSV",
    "Imprimir liquidación": "Imprimir acerto",
    "Inglés, portugués": "Inglês, português",
    "La fila está apagada. Prendela en Negocio.": "A fila está desligada. Ligue em Negócio.",
    "La foto tiene que ser JPG, PNG o WebP de hasta 2 MB.": "A foto tem que ser JPG, PNG ou WebP de até 2 MB.",
    "La imagen pesa más de 2 MB.": "A imagem tem mais de 2 MB.",
    "Le avisamos (simulado)": "Avisamos (simulado)",
    "Le avisamos que pase (simulado)": "Avisamos para entrar (simulado)",
    "Le llega a {0}. El pago es simulado por ahora.": "Chega para {0}. O pagamento é simulado por enquanto.",
    "Liquidación de {0} · {1}": "Acerto de {0} · {1}",
    "Llegó {0}": "Chegou {0}",
    "Lo que más destacan en las reseñas": "O que mais destacam nas avaliações",
    "Los clientes las compran en tu página (pago simulado por ahora). Vacío no vende.": "Os clientes compram na sua página (pagamento simulado por enquanto). Vazio não vende.",
    "Los feriados fijos, con Carnaval y Viernes Santo según la Pascua. Los trasladables y los puentes cambian cada año por decreto: cargalos a mano en Días cerrados.": "Os feriados fixos, com Carnaval e Sexta-feira Santa pela Páscoa. Os móveis e as pontes mudam todo ano por decreto: carregue à mão em Dias fechados.",
    "Los horarios fijos van como 09:00, separados por comas.": "Os horários fixos vão como 09:00, separados por vírgulas.",
    "Los que llegan sin turno se anotan en {0}/{1}/fila. Esta lista se actualiza sola.": "Quem chega sem horário se inscreve em {0}/{1}/fila. Esta lista se atualiza sozinha.",
    "Los turnos con seña no se pueden repetir todas las semanas. Reservá de a uno.": "Horários com sinal não podem se repetir toda semana. Reserve um por vez.",
    "Mandamos la agenda de mañana a {0} del equipo (simulado)": "Mandamos a agenda de amanhã para {0} da equipe (simulado)",
    "Mandar una foto de referencia": "Mandar uma foto de referência",
    "Mandarla por WhatsApp": "Mandar por WhatsApp",
    "Mandarles un saludo": "Mandar uma saudação",
    "Mandarlo al grupo": "Mandar para o grupo",
    "Marcar atendidos": "Marcar atendidos",
    "Mensaje (opcional)": "Mensagem (opcional)",
    "Mensajes al equipo y al negocio": "Mensagens para a equipe e o negócio",
    "Mismo día y hora. Si alguna semana no hay lugar, te avisamos cuál.": "Mesmo dia e hora. Se alguma semana não tiver vaga, avisamos qual.",
    "Monto con el segundo medio": "Valor com o segundo meio",
    "Más de 7 días": "Mais de 7 dias",
    "Más de tu página": "Mais da sua página",
    "Más del mes": "Mais do mês",
    "Nadie reservó en el mes: {0}": "Ninguém reservou no mês: {0}",
    "Negocios que reservan con Turnos y eligieron aparecer acá.": "Negócios que reservam com o Turnos e escolheram aparecer aqui.",
    "No": "Não",
    "No buscamos a nadie": "Não procuramos ninguém",
    "No encontramos esa foto.": "Não encontramos essa foto.",
    "No encontramos ese presupuesto. Revisá el link.": "Não encontramos esse orçamento. Confira o link.",
    "No encontramos negocios con esa búsqueda.": "Não encontramos negócios com essa busca.",
    "No estás en turno.": "Você não está no turno.",
    "No había lugar: {0}.": "Não tinha vaga: {0}.",
    "No hay nadie esperando.": "Não tem ninguém esperando.",
    "No hay notas de visitas anteriores.": "Não há notas de visitas anteriores.",
    "Nombre del cliente": "Nome do cliente",
    "Nombre o servicio": "Nome ou serviço",
    "Nota para quien se sume (opcional)": "Nota para quem participar (opcional)",
    "Notas anteriores": "Notas anteriores",
    "Novedades": "Novidades",
    "Nuevo presupuesto": "Novo orçamento",
    "O anotate en la fila": "Ou entre na fila",
    "Online no toma más que esto en un día. Vacío no pone límite.": "Online não aceita mais que isso em um dia. Vazio não põe limite.",
    "Online solo empieza a esas horas, separadas por comas. Vacío usa el paso de siempre.": "Online só começa nesses horários, separados por vírgulas. Vazio usa o intervalo de sempre.",
    "Opciones del servicio": "Opções do serviço",
    "Otro ítem": "Outro item",
    "Otro ítem; precio (opcional)": "Outro item; preço (opcional)",
    "Pagar y recibir el código": "Pagar e receber o código",
    "Pagar {0}": "Pagar {0}",
    "Para no guardar datos de más. Se borran nombre, teléfono, email y notas; los turnos quedan en los reportes sin nombre.": "Para não guardar dados demais. Apagam-se nome, telefone, email e notas; os horários ficam nos relatórios sem nome.",
    "Para quién es (opcional)": "Para quem é (opcional)",
    "Para servicios a domicilio: el cliente elige su zona y se suma el recargo.": "Para serviços a domicílio: o cliente escolhe sua zona e soma-se a taxa.",
    "Para una computadora compartida. 0 no la cierra.": "Para um computador compartilhado. 0 não encerra.",
    "Parecer ocupado (%)": "Parecer ocupado (%)",
    "Pasado {0} min": "Passou {0} min",
    "Pasar el cobro a otro profesional": "Passar o pagamento para outro profissional",
    "Pausa antes (minutos)": "Pausa antes (minutos)",
    "Pedido enviado: el dueño lo tiene que aprobar.": "Pedido enviado: o dono tem que aprovar.",
    "Pedido, falta aprobar": "Pedido, falta aprovar",
    "Pedimos confirmar a {0} (simulado)": "Pedimos confirmação a {0} (simulado)",
    "Pedir el pago": "Pedir o pagamento",
    "Pedir que borren mis datos": "Pedir que apaguem meus dados",
    "Pedir que confirmen": "Pedir que confirmem",
    "Pedir turno": "Pedir horário",
    "Pediste que borren tus datos. El negocio lo va a hacer.": "Você pediu que apaguem seus dados. O negócio vai fazer isso.",
    "Peluquería, consultorio, cancha...": "Salão, consultório, quadra...",
    "Peluquería, consultorio...": "Salão, consultório...",
    "Pide turno sin horario": "Pede horário sem hora",
    "Pidieron borrar sus datos": "Pediram para apagar os dados",
    "Pidió que borren sus datos.": "Pediu que apaguem seus dados.",
    "Podés transferir a: {0}": "Você pode transferir para: {0}",
    "Poné el nombre y al menos un ítem.": "Coloque o nome e pelo menos um item.",
    "Por ejemplo 10% para quien reserva con 7 días o más.": "Por exemplo 10% para quem reserva com 7 dias ou mais.",
    "Por ejemplo: Sé que el tratamiento puede causar enrojecimiento.": "Por exemplo: Sei que o tratamento pode causar vermelhidão.",
    "Por ejemplo: nivel intermedio": "Por exemplo: nível intermediário",
    "Por zona": "Por zona",
    "Precio a consultar": "Preço a consultar",
    "Precios a elegir": "Preços a escolher",
    "Precios a elegir (pagá lo que puedas)": "Preços a escolher (pague o que puder)",
    "Presupuesto": "Orçamento",
    "Presupuesto creado": "Orçamento criado",
    "Presupuesto de {0}": "Orçamento de {0}",
    "Presupuestos": "Orçamentos",
    "Propina online {0}": "Gorjeta online {0}",
    "Quedan {0} min": "Faltam {0} min",
    "Quiero sumarme": "Quero participar",
    "Regalar una gift card": "Dar um gift card",
    "Regalá una gift card": "Dê um gift card",
    "Repetir cada semana": "Repetir toda semana",
    "Repetir cada semana hasta": "Repetir toda semana até",
    "Repetir cada semana hasta (semanas)": "Repetir toda semana até (semanas)",
    "Reservando con {0} días o más de anticipación tenés {1}% de descuento.": "Reservando com {0} dias ou mais de antecedência você tem {1}% de desconto.",
    "Reservar ahora": "Reservar agora",
    "Reservar otro a la misma hora (venimos varios)": "Reservar outro no mesmo horário (vamos em vários)",
    "Reservar turno": "Reservar horário",
    "Reservas por hora del día": "Reservas por hora do dia",
    "Retira: {0}": "Retira: {0}",
    "Revisá las novedades: fecha como 2027-01-10 y un título.": "Confira as novidades: data como 2027-01-10 e um título.",
    "Revisá las zonas.": "Confira as zonas.",
    "Revisá los atajos: cada uno lleva un texto y servicios que existan.": "Confira os atalhos: cada um leva um texto e serviços que existam.",
    "Ruta del día ({0})": "Rota do dia ({0})",
    "Salir de la fila": "Sair da fila",
    "Saliste de la fila.": "Você saiu da fila.",
    "Saludo mandado a {0} (simulado)": "Saudação enviada a {0} (simulado)",
    "Se fue": "Foi embora",
    "Se ven en tu página, la más nueva primero. Hasta 10.": "Aparecem na sua página, a mais nova primeiro. Até 10.",
    "Sección": "Seção",
    "Segundo medio": "Segundo meio",
    "Segundo medio de pago": "Segundo meio de pagamento",
    "Sin fotos.": "Sem fotos.",
    "Sin seña: el cliente puede reservar el mismo horario las semanas siguientes. 0 no ofrece.": "Sem sinal: o cliente pode reservar o mesmo horário nas semanas seguintes. 0 não oferece.",
    "Sin turno: anotate y te avisamos cuando te toque.": "Sem horário: entre e avisamos quando for sua vez.",
    "Sin venir hace": "Sem vir há",
    "Solo esta vez": "Só desta vez",
    "Son demasiadas semanas para repetir este servicio.": "São semanas demais para repetir este serviço.",
    "Suele venir los {0} a las {1}": "Costuma vir às {0} às {1}",
    "Sumar otro servicio a continuación": "Somar outro serviço em seguida",
    "Sumar otro servicio a las {0}…": "Somar outro serviço às {0}…",
    "Talle, tipo de piel, mascota": "Tamanho, tipo de pele, pet",
    "También quedaron reservados: {0}.": "Também ficaram reservados: {0}.",
    "Te guardamos: {0} (se paga en el local)": "Guardamos para você: {0} (paga no local)",
    "Te queda 1 sesión en el bono": "Resta 1 sessão no pacote",
    "Te quedan {0} sesiones en el bono": "Restam {0} sessões no pacote",
    "Te regalo una gift card de {0} en {1}. Código: {2}": "Te dou um gift card de {0} em {1}. Código: {2}",
    "Tel. de quien viene: {0}": "Tel. de quem vem: {0}",
    "Teléfono (opcional)": "Telefone (opcional)",
    "Teléfono de esa persona (opcional, le llega el recordatorio)": "Telefone dessa pessoa (opcional, recebe o lembrete)",
    "Terminado": "Terminado",
    "Terminar": "Terminar",
    "Terminar mi turno": "Terminar meu turno",
    "Texto grande": "Texto grande",
    "Tiempo libre antes de cada turno, para preparar el lugar.": "Tempo livre antes de cada horário, para preparar o lugar.",
    "Tiene turno y quiere uno antes": "Tem horário e quer um antes",
    "Tiene turnos por venir: cancelalos antes de borrar sus datos.": "Tem horários por vir: cancele antes de apagar os dados.",
    "Tienen saldo y vencen en los próximos 30 días.": "Têm saldo e vencem nos próximos 30 dias.",
    "Todavía no hay mensajes al equipo.": "Ainda não há mensagens para a equipe.",
    "Todavía no hiciste presupuestos.": "Você ainda não fez orçamentos.",
    "Tu código: ": "Seu código: ",
    "Tu nombre": "Seu nome",
    "Tu teléfono, para avisarte (opcional)": "Seu telefone, para avisar (opcional)",
    "Una imagen de hasta 2 MB.": "Uma imagem de até 2 MB.",
    "Una por línea: fecha; título; texto. Por ejemplo: 2027-01-10; Llegó el verano; Abrimos los sábados": "Uma por linha: data; título; texto. Por exemplo: 2027-01-10; Chegou o verão; Abrimos aos sábados",
    "Una por línea: zona; recargo. Por ejemplo: Palermo; 0": "Uma por linha: zona; taxa. Por exemplo: Palermo; 0",
    "Uno de los productos ya no está o no alcanza el stock.": "Um dos produtos não está mais disponível ou não há estoque suficiente.",
    "Uno por línea: nombre; minutos de más; precio de más. Por ejemplo: Pelo largo; 15; 3000": "Um por linha: nome; minutos a mais; preço a mais. Por exemplo: Cabelo longo; 15; 3000",
    "Uno por línea: texto; servicios separados por coma. Por ejemplo: Me quiero cortar; Corte, Corte y barba": "Um por linha: texto; serviços separados por vírgula. Por exemplo: Quero cortar; Corte, Corte e barba",
    "Vale hasta el {0}.": "Vale até {0}.",
    "Venció el {0}.": "Venceu em {0}.",
    "Ver mi lugar en la fila": "Ver meu lugar na fila",
    "Volver a la web de {0}": "Voltar ao site de {0}",
    "Y la semana siguiente": "E a semana seguinte",
    "Y las {0} semanas siguientes": "E as {0} semanas seguintes",
    "Ya mandaste el comprobante. Podés mandar otro.": "Você já mandou o comprovante. Pode mandar outro.",
    "Ya mandaste el máximo de fotos para este turno.": "Você já mandou o máximo de fotos para este horário.",
    "Ya te atendieron. ¡Gracias!": "Você já foi atendido. Obrigado!",
    "Zona": "Zona",
    "Zona: {0}": "Zona: {0}",
    "Zonas a domicilio": "Zonas a domicílio",
    "bonos vendidos online": "pacotes vendidos online",
    "de anticipación al reservar online": "de antecedência ao reservar online",
    "de propinas online": "em gorjetas online",
    "falta 1": "falta 1",
    "faltan {0}": "faltam {0}",
    "gift cards vendidas online": "gift cards vendidos online",
    "hace más de 60 días, de todo el historial": "há mais de 60 dias, de todo o histórico",
    "no acepta promos": "não aceita promoções",
    "pidieron lista de espera": "pediram lista de espera",
    "queda 1 lugar": "resta 1 vaga",
    "quedan {0} lugares": "restam {0} vagas",
    "sigue": "continua",
    "trabajando": "trabalhando",
    "turnos cambiados de horario": "horários mudados de hora",
    "turnos en los próximos 30 días": "horários nos próximos 30 dias",
    "vinieron por primera vez": "vieram pela primeira vez",
    "vinieron una sola vez": "vieram uma só vez",
    "visitas a tu página": "visitas à sua página",
    "{0} clientes borrados": "{0} clientes apagados",
    "{0} de {1} cambiados": "{0} de {1} mudados",
    "{0} en {1}, {2}: son {3} en total, {4} cada uno.": "{0} em {1}, {2}: são {3} no total, {4} cada um.",
    "{0} huecos libres": "{0} buracos livres",
    "{0} meses": "{0} meses",
    "{0} min menos": "{0} min a menos",
    "{0} min más": "{0} min a mais",
    "{0} recibieron aviso": "{0} receberam aviso",
    "{0} retiran productos": "{0} retiram produtos",
    "{0} servicios nuevos, {1} filas salteadas": "{0} serviços novos, {1} linhas puladas",
    "{0} volvieron en 60 días": "{0} voltaram em 60 dias",
    "{0}% terminó reservando": "{0}% acabou reservando",
    "¡Listo! Pagaste {0} (pago simulado).": "Pronto! Você pagou {0} (pagamento simulado).",
    "¡Listo! Tenés {0} sesiones de {1} (pago simulado).": "Pronto! Você tem {0} sessões de {1} (pagamento simulado).",
    "¡Listo! {0} te escribe para darte el horario del {1}.": "Pronto! {0} vai escrever para passar o horário de {1}.",
    "¡Listo, {0}!": "Pronto, {0}!",
    "¡Sos el próximo!": "Você é o próximo!",
    "¡Te toca! Acercate.": "É sua vez! Aproxime-se.",
    "¿Borrar el presupuesto de {0}?": "Apagar o orçamento de {0}?",
    "¿Borrar los datos de los clientes sin turnos hace más de {0} meses? No se puede deshacer.": "Apagar os dados dos clientes sem horários há mais de {0} meses? Não dá para desfazer.",
    "¿Borrar los datos de {0}? No se puede deshacer.": "Apagar os dados de {0}? Não dá para desfazer.",
    "¿Cuánto querés pagar?": "Quanto você quer pagar?",
    "¿Cuántos faltan?": "Quantos faltam?",
    "¿En qué momento?": "Em que momento?",
    "¿Entre cuántos?": "Entre quantos?",
    "¿Pedirle a {0} que borre tus datos? Tus turnos que vienen no se cancelan solos.": "Pedir a {0} que apague seus dados? Seus próximos horários não são cancelados sozinhos.",
    "¿Preferís cambiarlo de día u hora en vez de cancelarlo?": "Prefere mudar de dia ou hora em vez de cancelar?",
    "¿Querés dejar una propina?": "Quer deixar uma gorjeta?",
    "¿Querés que te guardemos un producto? Lo pagás en el local": "Quer que guardemos um produto? Você paga no local",
    "¿Qué necesitás?": "Do que você precisa?",
    "¿Qué te gustó más? (opcional)": "Do que você mais gostou? (opcional)",
    "¿Te falta gente? Publicalo en la página": "Falta gente? Publique na página",
    "¿Ya transferiste? Mandá el comprobante": "Já transferiu? Mande o comprovante",
    "¿{0} {1} turnos?": "{0} {1} horários?",
    "Wi-Fi": "Wi-Fi",
    "Estacionamiento": "Estacionamento",
    "Acceso para silla de ruedas": "Acesso para cadeira de rodas",
    "Aire acondicionado": "Ar-condicionado",
    "Pago con tarjeta": "Pagamento com cartão",
    "Se aceptan mascotas": "Aceitam-se pets",
    "Apto para chicos": "Bom para crianças",
    "Café o algo para tomar": "Café ou algo para beber",
    "Duchas": "Chuveiros",
    "Lockers": "Armários",
    "Turno nuevo": "Horário novo",
    "Reservaron para hoy": "Reservaram para hoje",
    "Agenda de mañana": "Agenda de amanhã",
    "Dispositivo nuevo": "Dispositivo novo",
    "Llegó su cliente": "O cliente chegou",
    "Llamado de la fila": "Chamado da fila",
    "Pedido de confirmación": "Pedido de confirmação",
    "Aniversario": "Aniversário",
    "Bono por vencer": "Pacote a vencer",
    "Ya te atendemos": "Já vamos te atender",
    "Puntualidad": "Pontualidade",
    "La atención": "O atendimento",
    "La limpieza": "A limpeza",
    "El resultado": "O resultado",
    "El precio": "O preço",
    "El ambiente": "O ambiente",
    "Año nuevo": "Ano-novo",
    "Carnaval": "Carnaval",
    "Día de la Memoria": "Dia da Memória",
    "Malvinas": "Malvinas",
    "Viernes Santo": "Sexta-feira Santa",
    "Día del Trabajador": "Dia do Trabalhador",
    "Revolución de Mayo": "Revolução de Maio",
    "Día de la Bandera": "Dia da Bandeira",
    "Día de la Independencia": "Dia da Independência",
    "Inmaculada Concepción": "Imaculada Conceição",
    "Navidad": "Natal",
    "Mes": "Mês",
    "Cancelar igual": "Cancelar mesmo assim",
    " Atención preferente (mayores, embarazadas, discapacidad)": " Atendimento preferencial (idosos, gestantes, deficiência)",
    " Atención preferente (mayores, embarazadas, personas con discapacidad)": " Atendimento preferencial (idosos, gestantes, pessoas com deficiência)",
    " Copiar solos los gastos fijos del mes anterior": " Copiar sozinhas as despesas fixas do mês anterior",
    " Resumen de ayer a mi WhatsApp cada día (simulado)": " Resumo de ontem no meu WhatsApp todo dia (simulado)",
    " Resumen de la semana los lunes (simulado)": " Resumo da semana às segundas (simulado)",
    " Solo para clientes con membresía": " Só para clientes com assinatura",
    " Venderlo en la página (pago simulado)": " Vender na página (pagamento simulado)",
    "3 días": "3 dias",
    "Abrir la fila": "Abrir a fila",
    "Activar el plan": "Ativar o plano",
    "Agendar seguimiento": "Agendar acompanhamento",
    "Al marcar el turno como atendido se descuentan del stock.": "Ao marcar o horário como atendido, saem do estoque.",
    "Alquiler del sillón por mes": "Aluguel da cadeira por mês",
    "Anotado": "Anotado",
    "Anotar": "Anotar",
    "Anotar a alguien sin celular": "Anotar alguém sem celular",
    "Archivo guardado": "Arquivo salvo",
    "Atajo: S llama al siguiente.": "Atalho: S chama o próximo.",
    "Atención preferente": "Atendimento preferencial",
    "Avisamos a {0} clientes (simulado)": "Avisamos {0} clientes (simulado)",
    "Avisar a los clientes de un profesional": "Avisar os clientes de um profissional",
    "Avisaste que necesitás: {0}": "Você avisou que precisa de: {0}",
    "Bajar a {0}": "Descer {0}",
    "Bajar la lista": "Baixar a lista",
    "Bajar mis datos": "Baixar meus dados",
    "Buscar cliente": "Buscar cliente",
    "Buscar cliente para la membresía": "Buscar cliente para a assinatura",
    "Buscar lugar": "Buscar horário",
    "Cancelar tarde: menos de (horas)": "Cancelar tarde: menos de (horas)",
    "Canceló tarde": "Cancelou tarde",
    "Cantidad de {0}": "Quantidade de {0}",
    "Cargo": "Cobrança",
    "Cargo por cancelar tarde": "Taxa por cancelar tarde",
    "Cargo por no venir": "Taxa por não comparecer",
    "Cargos (simulados, quedan como deuda del cliente)": "Taxas (simuladas, ficam como dívida do cliente)",
    "Cargos por cancelar tarde y no venir": "Taxas por cancelar tarde e não comparecer",
    "Cargos que deben": "Taxas devidas",
    "Cargá productos en Productos para usarlos como insumos.": "Cadastre produtos em Produtos para usá-los como insumos.",
    "Cerrado. Cancelamos {0} turnos y les avisamos (simulado).": "Fechado. Cancelamos {0} horários e avisamos (simulado).",
    "Cerrar el resto del día": "Fechar o resto do dia",
    "Cerrar la fila por hoy": "Fechar a fila por hoje",
    "Clientes en riesgo": "Clientes em risco",
    "Cobrado": "Cobrado",
    "Cobrados": "Cobradas",
    "Cobros de hoy fuera de turnos": "Recebimentos de hoje fora dos horários",
    "Como le quede cómodo al negocio": "Como for melhor para o negócio",
    "Compartir la propina con": "Dividir a gorjeta com",
    "Con tolerancia, quien no aparece en ese tiempo después de llamarlo sale de la fila. Los minutos por persona calculan la espera.": "Com tolerância, quem não aparece nesse tempo depois de chamado sai da fila. Os minutos por pessoa calculam a espera.",
    "Costo de insumos por turno: {0}": "Custo de insumos por horário: {0}",
    "Crear link de un solo uso": "Criar link de uso único",
    "Crear plan": "Criar plano",
    "Cómo anduvo la fila (30 días)": "Como foi a fila (30 dias)",
    "Cómo pagó el primer mes": "Como pagou o primeiro mês",
    "Cómo preferís que te escriban": "Como você prefere ser contatado",
    "Dar membresía": "Dar assinatura",
    "Dar una": "Dar uma",
    "Dar una membresía en el local": "Dar uma assinatura no local",
    "De esos, fijos": "Dessas, fixas",
    "Debe {0}": "Deve {0}",
    "Debe {0} en cargos. ": "Deve {0} em taxas. ",
    "Descripción del plan": "Descrição do plano",
    "Descuento en cada turno (%)": "Desconto em cada horário (%)",
    "Día del seguimiento": "Dia do acompanhamento",
    "Días": "Dias",
    "Días solo por orden de llegada (sin turnos online)": "Dias só por ordem de chegada (sem horários online)",
    "El archivo tiene que pesar menos de 2 MB.": "O arquivo tem que ter menos de 2 MB.",
    "El archivo tiene que ser una foto o un PDF de menos de 2 MB.": "O arquivo tem que ser uma foto ou um PDF de menos de 2 MB.",
    "El mes: punto de equilibrio y proyección": "O mês: ponto de equilíbrio e projeção",
    "Elegí a otro profesional para compartir la propina.": "Escolha outro profissional para dividir a gorjeta.",
    "Elegí cliente y plan.": "Escolha cliente e plano.",
    "En camino": "A caminho",
    "En curso": "Em andamento",
    "En la agenda, un botón arranca la nota de la visita con este texto.": "Na agenda, um botão começa a nota da visita com este texto.",
    "Equipo: horas, pago por hora y alquiler": "Equipe: horas, pagamento por hora e aluguel",
    "Esa persona ya no está esperando.": "Essa pessoa não está mais esperando.",
    "Escribí el nombre.": "Escreva o nome.",
    "Escribí la fórmula.": "Escreva a fórmula.",
    "Ese cargo ya se cobró o se perdonó.": "Essa taxa já foi cobrada ou perdoada.",
    "Ese día se atiende solo por orden de llegada, sin turnos online.": "Nesse dia o atendimento é só por ordem de chegada, sem horários online.",
    "Ese plan no existe o está pausado.": "Esse plano não existe ou está pausado.",
    "Espera aproximada: {0} min": "Espera aproximada: {0} min",
    "Este link es para otro servicio.": "Este link é para outro serviço.",
    "Este link no existe o lo borraron.": "Este link não existe ou foi apagado.",
    "Este link ya se usó para reservar.": "Este link já foi usado para agendar.",
    "Este servicio es solo para clientes con membresía.": "Este serviço é só para clientes com assinatura.",
    "Estoy en camino": "Estou a caminho",
    "Está pausada.": "Está pausada.",
    "Facturación por hora del día": "Faturamento por hora do dia",
    "Faltan {0} para cubrir los gastos del mes.": "Faltam {0} para cobrir as despesas do mês.",
    "Faltas por servicio y por hora": "Faltas por serviço e por hora",
    "Fila sin turno": "Fila sem horário",
    "Fila, cargos y resúmenes": "Fila, taxas e resumos",
    "Fotos y archivos": "Fotos e arquivos",
    "Fórmula o receta": "Fórmula ou receita",
    "Fórmulas": "Fórmulas",
    "Gastos": "Despesas",
    "Generados": "Geradas",
    "Guardar fórmula": "Salvar fórmula",
    "Guardar insumos": "Salvar insumos",
    "Hola, quería hacer un pedido:": "Olá, queria fazer um pedido:",
    "Horarios más pedidos": "Horários mais procurados",
    "Horas libres de las próximas 2 semanas": "Horas livres das próximas 2 semanas",
    "Hoy atendemos solo por orden de llegada.": "Hoje atendemos só por ordem de chegada.",
    "Hoy no hubo cobros de cargos ni membresías.": "Hoje não houve recebimentos de taxas nem assinaturas.",
    "Ingresó": "Entrou",
    "Insumos guardados": "Insumos salvos",
    "Insumos que usa": "Insumos que usa",
    "Insumos usados en el mes": "Insumos usados no mês",
    "La fila abrió": "A fila abriu",
    "La fila cerró por hoy": "A fila fechou por hoje",
    "La fila cerró por hoy.": "A fila fechou por hoje.",
    "La fila está cerrada por hoy: nadie más se puede anotar.": "A fila está fechada por hoje: ninguém mais pode entrar.",
    "La fila está llena por ahora. Probá en un rato.": "A fila está cheia por enquanto. Tente daqui a pouco.",
    "Le avisaste al negocio que estás en camino.": "Você avisou o negócio que está a caminho.",
    "Le quedan {0} turnos incluidos": "Restam {0} horários incluídos",
    "Le quedan {0} turnos incluidos.": "Restam {0} horários incluídos.",
    "Libres ahora: {0}": "Livres agora: {0}",
    "Link creado": "Link criado",
    "Links de un solo uso": "Links de uso único",
    "Lista de compras": "Lista de compras",
    "Llamado {0}": "Chamado {0}",
    "Llamamos al siguiente (simulado)": "Chamamos o próximo (simulado)",
    "Llamar a {0}": "Ligar para {0}",
    "Llamar al siguiente (S)": "Chamar o próximo (S)",
    "Llegaron": "Chegaram",
    "Lo antes posible con cada profesional": "O quanto antes com cada profissional",
    "Lo vas a ver en la agenda ese día": "Você vai ver na agenda nesse dia",
    "Los gastos del mes ya están cubiertos.": "As despesas do mês já estão cobertas.",
    "Margen por servicio (insumos)": "Margem por serviço (insumos)",
    "Membresía": "Assinatura",
    "Membresía creada": "Assinatura criada",
    "Membresía, cargos y ficha": "Assinatura, taxas e ficha",
    "Membresías": "Assinaturas",
    "Membresías y cargos": "Assinaturas e taxas",
    "Miembro": "Assinante",
    "Miembros": "Assinantes",
    "Miembros activos": "Assinantes ativos",
    "Minutos por persona": "Minutos por pessoa",
    "Mitad para {0}": "Metade para {0}",
    "Más números": "Mais números",
    "Máximo de personas en la fila": "Máximo de pessoas na fila",
    "Nadie atrasado por ahora.": "Ninguém atrasado por enquanto.",
    "Nadie debe cargos.": "Ninguém deve taxas.",
    "Nadie libre ahora.": "Ninguém livre agora.",
    "Nadie tiene membresía todavía.": "Ninguém tem assinatura ainda.",
    "Necesita: {0}": "Precisa de: {0}",
    "No debe cargos.": "Não deve taxas.",
    "No encontramos esa membresía.": "Não encontramos essa assinatura.",
    "No encontramos ese cargo.": "Não encontramos essa taxa.",
    "No falta nada por ahora.": "Não falta nada por enquanto.",
    "No hay clientes a quienes avisar.": "Não há clientes para avisar.",
    "No hay lugar en los próximos 60 días.": "Não há horário nos próximos 60 dias.",
    "No se cobra ninguna tarjeta: el cargo queda anotado y se paga en el local. 0 no cobra.": "Nenhum cartão é cobrado: a taxa fica anotada e se paga no local. 0 não cobra.",
    "Nombre de quien llegó": "Nome de quem chegou",
    "Nombre del plan": "Nome do plano",
    "Nota con plantilla": "Nota com modelo",
    "Nota del equipo": "Nota da equipe",
    "Nuevo plan": "Novo plano",
    "N° {0}": "Nº {0}",
    "Otros cobros y propinas": "Outros recebimentos e gorjetas",
    "Pago por hora": "Pagamento por hora",
    "Para quién es el link": "Para quem é o link",
    "Para tu turno: {0}": "Para o seu horário: {0}",
    "Parte del cargo para el profesional (%)": "Parte da taxa para o profissional (%)",
    "Pasá": "Pode entrar",
    "Pasó la tolerancia": "Passou da tolerância",
    "Pausada": "Pausada",
    "Pausar": "Pausar",
    "Pausar el plan": "Pausar o plano",
    "Pedir por WhatsApp": "Pedir pelo WhatsApp",
    "Pendientes": "Pendentes",
    "Perdonado": "Perdoada",
    "Perdonados": "Perdoadas",
    "Perdonar": "Perdoar",
    "Plan": "Plano",
    "Plan creado": "Plano criado",
    "Plan mensual": "Plano mensal",
    "Plan {0}: se renueva el {1}.": "Plano {0}: renova em {1}.",
    "Planes": "Planos",
    "Plantilla de la nota del equipo": "Modelo da nota da equipe",
    "Poné un nombre y un precio.": "Coloque um nome e um preço.",
    "Por ejemplo: 7.1 + 20 vol, 35 min": "Por exemplo: 7.1 + 20 vol, 35 min",
    "Por ejemplo: Fórmula: · Tiempo: · Próxima vez:": "Por exemplo: Fórmula: · Tempo: · Próxima vez:",
    "Por ejemplo: venir con el pelo seco": "Por exemplo: vir com o cabelo seco",
    "Por hora": "Por hora",
    "Por llegar": "Por chegar",
    "Por orden de llegada, sin turnos online: {0}.": "Por ordem de chegada, sem horários online: {0}.",
    "Por servicio": "Por serviço",
    "Precio por mes": "Preço por mês",
    "Promedio": "Média",
    "Propinas: {0}": "Gorjetas: {0}",
    "Proyección del mes": "Projeção do mês",
    "Próximo turno ({0})": "Próximo horário ({0})",
    "Qué hacer": "O que fazer",
    "Qué incluye (opcional)": "O que inclui (opcional)",
    "Qué traer o cómo prepararse": "O que trazer ou como se preparar",
    "Rampa, silla, un lugar tranquilo...": "Rampa, cadeira, um lugar tranquilo...",
    "Reanudar": "Retomar",
    "Reservado para lo que queda": "Agendado para o restante",
    "Reservás con tu link personal: sirve para un solo turno.": "Você agenda com seu link pessoal: serve para um só horário.",
    "Resúmenes y gastos": "Resumos e despesas",
    "Sacar de la página": "Tirar da página",
    "Se anotan hasta las": "Entram até as",
    "Se renueva el {0}": "Renova em {0}",
    "Se ve al reservar, en su turno y en la confirmación.": "Aparece ao agendar, no horário e na confirmação.",
    "Se vende en la página": "Vendido na página",
    "Seguimiento": "Acompanhamento",
    "Servicio del link": "Serviço do link",
    "Servicios para revisar (poca demanda)": "Serviços para revisar (pouca procura)",
    "Si cancelás ahora, hay un cargo de {0}.": "Se cancelar agora, há uma taxa de {0}.",
    "Si cancelás con menos de {0} h, hay un cargo de {1}.": "Se cancelar com menos de {0} h, há uma taxa de {1}.",
    "Si no venís, hay un cargo de {0}.": "Se não vier, há uma taxa de {0}.",
    "Si podés, elegí otro horario: vas a esperar menos.": "Se puder, escolha outro horário: vai esperar menos.",
    "Sin cobros de cargos ni membresías.": "Sem recebimentos de taxas nem assinaturas.",
    "Sin fórmulas.": "Sem fórmulas.",
    "Sin insumos usados.": "Sem insumos usados.",
    "Sin lugar": "Sem horário",
    "Sin membresía. ": "Sem assinatura. ",
    "Sin proveedor": "Sem fornecedor",
    "Sin registrar el pago": "Sem registrar o pagamento",
    "Sin turnos": "Sem horários",
    "Sin usar": "Sem uso",
    "Solo miembros": "Só assinantes",
    "Solo para clientes con membresía.": "Só para clientes com assinatura.",
    "Subir a {0}": "Subir {0}",
    "Subir archivo": "Enviar arquivo",
    "Subir foto (antes y después) o PDF, hasta 2 MB": "Enviar foto (antes e depois) ou PDF, até 2 MB",
    "Suele venir cada": "Costuma vir a cada",
    "Sumarme": "Entrar",
    "Sumarme a {0}": "Entrar em {0}",
    "Tablero": "Quadro",
    "Te quedan {0} turnos incluidos este mes.": "Restam {0} horários incluídos este mês.",
    "Tenés el plan {0}.": "Você tem o plano {0}.",
    "Tenés un link personal para reservar una vez.": "Você tem um link pessoal para agendar uma vez.",
    "Tenés {0} de cargos pendientes con {1}. Se pagan en el local.": "Você tem {0} de taxas pendentes com {1}. Pagam-se no local.",
    "Terminados": "Terminados",
    "Toda para {0}": "Toda para {0}",
    "Todavía no hay datos.": "Ainda não há dados.",
    "Todavía no hay planes.": "Ainda não há planos.",
    "Tolerancia al llamarlo (minutos)": "Tolerância ao chamar (minutos)",
    "Tu número: {0}": "Seu número: {0}",
    "Turnos incluidos por mes": "Horários incluídos por mês",
    "Un link para una persona: reserva una vez y deja de andar.": "Um link para uma pessoa: agenda uma vez e deixa de funcionar.",
    "Usado": "Usado",
    "Vamos con 20 minutos de demora": "Estamos com 20 minutos de atraso",
    "Vender en la página": "Vender na página",
    "Ver la semana": "Ver a semana",
    "Visitas": "Visitas",
    "WhatsApp del proveedor": "WhatsApp do fornecedor",
    "WhatsApp del proveedor de {0}": "WhatsApp do fornecedor de {0}",
    "Ya hay 20 archivos en esta ficha.": "Esta ficha já tem 20 arquivos.",
    "Ya pasó la hora para anotarse en la fila hoy.": "Já passou a hora de entrar na fila hoje.",
    "Ya tiene una membresía.": "Já tem uma assinatura.",
    "alquiler {0}": "aluguel {0}",
    "cargos {0}": "taxas {0}",
    "espera promedio": "espera média",
    "facturó {0}": "faturou {0}",
    "insumos {0}": "insumos {0}",
    "pago {0}": "pagamento {0}",
    "por mes": "por mês",
    "queda {0}": "sobra {0}",
    "se anotaron": "entraram",
    "se fueron": "saíram",
    "sin lugar en 2 semanas": "sem horário em 2 semanas",
    "suele venir cada {0}": "costuma vir a cada {0}",
    "y {0} más": "e mais {0}",
    "{0} (hasta las {1})": "{0} (até as {1})",
    "{0} clientes atrasados; en cada visita dejan {1} en total.": "{0} clientes atrasados; juntos deixam {1} por visita.",
    "{0} h libres": "{0} h livres",
    "{0} h reservadas": "{0} h agendadas",
    "{0} para el profesional": "{0} para o profissional",
    "{0} por hora": "{0} por hora",
    "{0} por mes": "{0} por mês",
    "{0} turnos en 60 días": "{0} horários em 60 dias",
    "{0} turnos incluidos por mes": "{0} horários incluídos por mês",
    "{0}% menos en cada turno": "{0}% a menos em cada horário",
    "{0}: quedan {1}, comprar {2}": "{0}: restam {1}, comprar {2}",
    "¡Listo! Ya sos parte de {0}. Se renueva el {1}. Pago simulado: no se cobró nada.": "Pronto! Você já faz parte de {0}. Renova em {1}. Pagamento simulado: nada foi cobrado.",
    "¿Borrar {0}?": "Apagar {0}?",
    "¿Necesitás algo para venir? (opcional)": "Precisa de algo para vir? (opcional)",
    "¿Por qué cerrás el resto del día? Lo reciben los clientes que faltan.": "Por que você vai fechar o resto do dia? Os clientes que faltam recebem.",
    "¿Terminar la membresía de {0}?": "Encerrar a assinatura de {0}?",
  },
};

function t(text, ...args) {
  const table = TRANSLATIONS[LANG];
  const shown = (table && table[text]) || text;
  return shown.replace(/\{(\d)\}/g, (_, index) => String(args[Number(index)]));
}

const ERRORS = {
  consent_required: "Falta aceptar el consentimiento del servicio.",
  has_upcoming: "Tiene turnos por venir: cancelalos antes de borrar sus datos.",
  invalid_amount: "Ese monto no está a la venta.",
  invalid_photo: "La foto tiene que ser JPG, PNG o WebP de hasta 2 MB.",
  invalid_product: "Uno de los productos ya no está o no alcanza el stock.",
  not_for_sale: "Este negocio no vende bonos por la página.",
  photo_not_found: "No encontramos esa foto.",
  queue_off: "Este negocio no tiene la fila sin turno.",
  quote_not_found: "No encontramos ese presupuesto. Revisá el link.",
  repeat_with_deposit: "Los turnos con seña no se pueden repetir todas las semanas. Reservá de a uno.",
  request_only: "Este servicio se pide sin horario: el negocio te escribe para coordinar.",
  too_many_photos: "Ya mandaste el máximo de fotos para este turno.",
  too_many_weeks: "Son demasiadas semanas para repetir este servicio.",
  variant_required: "Elegí una de las opciones del servicio.",
  zone_required: "Elegí tu zona.",
  not_requests: "Este servicio se reserva con horario.",
  invalid_credentials: "El email o la contraseña no coinciden.",
  too_many_attempts: "Demasiados intentos. Esperá unos minutos y probá de nuevo.",
  not_now: "Todavía no: podés avisar que llegaste desde media hora antes de tu turno.",
  slot_taken: "Ese horario lo acaban de tomar. Elegí otro.",
  slot_unavailable: "Ese horario ya no está libre. Elegí otro.",
  too_late: "Ya pasó el límite para cambiar o cancelar este turno. Escribile al negocio.",
  not_active: "Este turno ya no está activo.",
  business_not_found: "No encontramos ese negocio. Revisá el link.",
  booking_not_found: "No encontramos ese turno. Revisá el link.",
  payment_unavailable: "No se pudo abrir el pago. Probá de nuevo en un rato.",
  customer_blocked: "El negocio no toma reservas online de este número. Escribile directamente.",
  missing_answer: "Falta responder una pregunta obligatoria.",
  not_pending: "Este turno no tiene una seña pendiente.",
  nothing_due: "No queda nada para pagar online en este turno.",
  too_many_no_shows: "El negocio no toma reservas online por las faltas anteriores. Escribile directamente.",
  online_paused: "Por ahora este negocio no toma reservas online. Escribile o llamá para pedir un turno.",
  too_many_bookings: "Ya tenés el máximo de turnos que este negocio toma por persona. Esperá a que pase uno o escribile directamente.",
  day_full: "Ese día ya no quedan lugares para este servicio. Probá otro día.",
  day_not_offered: "Este servicio no se ofrece ese día. Probá otro.",
  new_customers_only: "Este servicio es solo para la primera visita. Elegí otro servicio.",
  returning_only: "Este servicio es para clientes que ya vinieron. Elegí otro servicio.",
  too_many_moves: "Ya cambiaste este turno las veces que permite el negocio.",
  email_required: "El negocio pide un email para reservar.",
  address_required: "Escribí la dirección donde te atendemos.",
  note_required: "Falta la nota",
  business_day_full: "Ese día el negocio ya no toma más turnos online. Probá otro día.",
  code_required: "Este negocio pide un código para reservar. Pedíselo al negocio.",
  week_limit: "Ya tenés los turnos de este servicio que se pueden reservar esa semana.",
  reason_required: "El negocio pide el motivo para cancelar.",
  below_paid: "No puede quedar por debajo de lo que ya se pagó online.",
  service_once: "Este servicio se reserva una sola vez por cliente, y ya tenés uno.",
  service_upcoming: "Ya tenés el máximo de turnos próximos de este servicio.",
  coupon_not_started: "Este cupón todavía no empezó a valer.",
  gift_card_service: "Esta gift card es para otros servicios del negocio.",
  business_week_limit: "Ya tenés los turnos online que el negocio toma por persona esa semana.",
  coupon_tag: "Este cupón es solo para algunos clientes del negocio.",
  needs_previous: "Para este servicio primero tenés que haber hecho el anterior que pide el negocio.",
  no_proposal: "Ya no hay un horario propuesto para este turno.",
  past_time: "Elegí un horario que todavía no pasó.",
  members_only: "Este servicio es solo para clientes del negocio con acceso. Escribile al negocio.",
  group_class: "Es un lugar en una clase grupal: cambiá la duración del servicio.",
  too_soon: "Todavía no pasaron los días que este servicio necesita desde tu último turno.",
  month_limit: "Ya tenés los turnos online que el negocio toma por persona en ese mes.",
  document_required: "Falta tu DNI o documento.",
  too_many_seats: "Es para menos personas por reserva. Bajá la cantidad.",
  one_per_day: "Ya tenés un turno ese día: el negocio toma uno por día por cliente.",
  coupon_used: "Ya usaste este cupón.",
  coupon_first_visit: "Este cupón es solo para la primera visita.",
  coupon_min_price: "Este cupón pide un monto mínimo que este turno no llega.",
  coupon_weekday: "Este cupón no vale para ese día de la semana.",
  policy_not_accepted: "Para reservar tenés que aceptar la política del negocio.",
  not_completed: "Vas a poder dejar tu reseña después del turno.",
  already_reviewed: "Ya dejaste una reseña para este turno.",
  payment_not_found: "No encontramos ese pago.",
  invalid_coupon: "Ese cupón no existe, venció o no sirve para este servicio.",
  invalid_gift_card: "Esa gift card no existe, venció o no tiene saldo.",
  no_package: "No encontramos un bono con sesiones para este servicio a tu teléfono. Revisá el número.",
  invalid_extra: "Ese extra ya no está disponible.",
  extra_time_class: "En una clase grupal los extras no pueden sumar tiempo.",
  full_payment_off: "Este negocio no acepta el pago total online.",
  spam_suspected: "No pudimos tomar la reserva. Probá de nuevo.",
  too_many_requests: "Hiciste muchos pedidos seguidos. Esperá unos minutos y probá de nuevo.",
  plan_only: "Este servicio es solo para clientes con membresía.",
  link_used: "Este link ya se usó para reservar.",
  link_not_found: "Este link no existe o lo borraron.",
  link_other_service: "Este link es para otro servicio.",
  walk_ins_only: "Ese día se atiende solo por orden de llegada, sin turnos online.",
  queue_closed: "La fila cerró por hoy.",
  queue_late: "Ya pasó la hora para anotarse en la fila hoy.",
  queue_full: "La fila está llena por ahora. Probá en un rato.",
  already_member: "Ya tiene una membresía.",
  plan_not_found: "Ese plan no existe o está pausado.",
  charge_closed: "Ese cargo ya se cobró o se perdonó.",
  charge_not_found: "No encontramos ese cargo.",
  invalid_file: "El archivo tiene que ser una foto o un PDF de menos de 2 MB.",
  too_many_files: "Ya hay 20 archivos en esta ficha.",
  invalid_tip_split: "Elegí a otro profesional para compartir la propina.",
  queue_empty: "No hay nadie esperando.",
  membership_not_found: "No encontramos esa membresía.",
  not_waiting: "Esa persona ya no está esperando.",
  no_recipients: "No hay clientes a quienes avisar.",
};

const STATUS = {
  pending_approval: "Esperando que el negocio lo acepte",
  pending_deposit: "Falta la seña",
  confirmed: "Confirmado",
  cancelled: "Cancelado",
  expired: "Vencido: la seña no llegó a tiempo",
  completed: "Atendido",
  no_show: "No asistió",
};

// The agenda's state chips: each groups the states that mean the same to the team.
const STATUS_GROUPS = {
  waiting: ["pending_approval", "pending_deposit"],
  confirmed: ["confirmed"],
  completed: ["completed"],
  missed: ["no_show"],
  cancelled: ["cancelled", "expired"],
};
const STATUS_GROUP_LABELS = { waiting: "Por confirmar", confirmed: "Confirmados", completed: "Atendidos", missed: "No vinieron", cancelled: "Cancelados" };

// From how many visits the agenda tags a customer as frequent; the panel reads it from the business.
const FREQUENT = { visits: 0, tips: [] };
// How customers said they heard of the business, when its page asks.
const HEARD_FROM = { instagram: "Instagram", google: "Google", friend: "Me lo recomendaron", walked_by: "Pasé por la puerta", other: "Otro" };

// How a payment was made, for the receipt.
const METHODS = { mock: "online", cash: "efectivo", transfer: "transferencia", card: "tarjeta", other: "otro medio" };
// What each simulated message is, and where it stands, for the panel.
const KINDS = {
  booked: "Turno reservado", requested: "Pedido de turno", confirmed: "Turno confirmado", deposit_requested: "Pedido de seña",
  reminder: "Recordatorio", moved: "Turno cambiado", cancelled: "Turno cancelado", rejected: "Pedido rechazado",
  waitlist: "Lugar libre", review_request: "Pedido de reseña", loyalty: "Fidelidad", campaign: "Campaña",
  rebook: "Invitación a volver", birthday: "Cumpleaños", deposit_reminder: "Aviso de seña", notice: "Aviso del día",
  confirm_ask: "Pedido de confirmación", anniversary: "Aniversario", package_ending: "Bono por vencer", called: "Ya te atendemos",
};
const STATUSES = { scheduled: "Programado", sent: "Enviado", cancelled: "Reemplazado", skipped: "No se mandó", muted: "No se manda: pidió no recibir mensajes" };
// What the team did, and the booking states, for the activity page.
const ACTIONS = {
  booking_created: "Cargó un turno", series_created: "Cargó un turno fijo", series_cancelled: "Canceló un turno fijo",
  status_changed: "Cambió el estado", booking_moved: "Cambió el horario", staff_note: "Escribió una nota",
  payment_taken: "Cobró", payment_undone: "Deshizo un cobro",
};
const BOOKING_STATES = {
  pending_approval: "por confirmar", pending_deposit: "esperando la seña", confirmed: "confirmado", cancelled: "cancelado",
  expired: "vencido", completed: "atendido", no_show: "no vino",
};

class ApiError extends Error {
  constructor(status, code) {
    super(code || `HTTP ${status}`);
    this.status = status;
    this.code = code;
  }
}

async function api(path, body, method = "POST") {
  const options = body === undefined
    ? (method === "DELETE" ? { method } : {})
    : { method, headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) };
  let response;
  try {
    response = await fetch(path, options);
  } catch {
    throw new ApiError(0, "unreachable");
  }
  const text = await response.text();
  const data = text ? JSON.parse(text) : null;
  if (!response.ok) {
    const detail = data && data.detail;
    throw new ApiError(response.status, typeof detail === "string" ? detail : null);
  }
  return data;
}

function message(error) {
  if (error instanceof ApiError) {
    if (error.code === "unreachable") return t("No se pudo conectar. Revisá tu conexión.");
    if (ERRORS[error.code]) return t(ERRORS[error.code]);
    if (error.status === 422) return t("Revisá los datos: hay alguno que no es válido.");
  }
  return t("Algo salió mal. Probá de nuevo.");
}

function toast(text) {
  toastBox.textContent = text;
  toastBox.hidden = false;
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => { toastBox.hidden = true; }, 4000);
}

async function share(title, url) {
  if (navigator.share) {
    try {
      await navigator.share({ title, url });
      return;
    } catch {
      /* closed */
    }
  }
  try {
    await navigator.clipboard.writeText(url);
    toast("Link copiado.");
  } catch {
    toast(url);
  }
}

/** el("p", {class: "x"}, "text", child) builds an element; strings become text nodes. */
function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value === undefined || value === null || value === false) continue;
    if (key.startsWith("on")) node.addEventListener(key.slice(2), value);
    else if (key === "class") node.className = value;
    // Through the style object: the page's rules don't let markup carry inline styles.
    else if (key === "style") node.style.cssText = String(value);
    else node.setAttribute(key, value === true ? "" : String(value));
  }
  for (const child of children.flat(Infinity)) {
    if (child === null || child === undefined || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

/** Replaces the page; like el(), it skips empty parts (false, null) and flattens lists. */
function show(...nodes) {
  document.body.classList.remove("has-bar", "wide");
  app.replaceChildren(...nodes.flat(Infinity).filter((node) => node !== null && node !== undefined && node !== false && node !== ""));
  window.scrollTo(0, 0);
  // A screen reader starts reading the new page from its title.
  const title = app.querySelector("h1");
  if (title) {
    title.setAttribute("tabindex", "-1");
    title.focus({ preventScroll: true });
  }
}

/** Light or dark, or the phone's own setting ("auto"), kept in this browser. */
function applyTheme(theme) {
  if (theme === "light" || theme === "dark") document.documentElement.dataset.theme = theme;
  else delete document.documentElement.dataset.theme;
}

// Simple mode: fewer options on screen in the panel, and quicker ways to load the business.
const SIMPLE_KEY = "turnos-simple";

function simpleOn() {
  try { return localStorage.getItem(SIMPLE_KEY) === "1"; } catch { return false; }
}

function applySimple() {
  document.body.classList.toggle("simple", simpleOn());
}

/** The switch for simple mode, on every panel page. */
function simpleToggle() {
  const box = el("input", { type: "checkbox", class: "simple-switch", "aria-label": t("Modo simple") });
  box.checked = simpleOn();
  box.addEventListener("change", () => {
    try { localStorage.setItem(SIMPLE_KEY, box.checked ? "1" : "0"); } catch { /* private mode */ }
    applySimple();
    toast(box.checked ? t("Modo simple: solo lo básico a la vista.") : t("Modo simple apagado: todas las opciones a la vista."));
  });
  return el("label", { class: "check small simple-toggle no-print", title: t("Solo lo básico a la vista") }, box, t(" Modo simple"));
}

/** In simple mode a form shows its basic fields; "Más opciones" opens the rest. */
function simpleForm(form) {
  form.classList.add("simplified");
  [...form.children].forEach((child) => {
    if (!child.classList.contains("basic") && !child.classList.contains("agenda-actions")) child.classList.add("adv");
  });
  const more = el("button", { type: "button", class: "btn secondary small-btn more-options" }, t("Más opciones"));
  more.addEventListener("click", () => form.classList.add("show-adv"));
  form.insertBefore(more, form.querySelector(":scope > .agenda-actions"));
  return form;
}

/** The usual weeks, filled in one tap on the seven days. */
const HOURS_PRESETS = [
  ["Lun a vie, 9 a 18", [0, 1, 2, 3, 4], [["09:00", "18:00"]]],
  ["Lun a vie, 9 a 13 y 14 a 18", [0, 1, 2, 3, 4], [["09:00", "13:00"], ["14:00", "18:00"]]],
  ["Lun a sáb, 9 a 13 y 16 a 20", [0, 1, 2, 3, 4, 5], [["09:00", "13:00"], ["16:00", "20:00"]]],
  ["Mar a sáb, 10 a 20", [1, 2, 3, 4, 5], [["10:00", "20:00"]]],
  ["Todos los días, 10 a 22", [0, 1, 2, 3, 4, 5, 6], [["10:00", "22:00"]]],
];

/** In simple mode, what a new business still has to do before taking bookings. */
function setupCard(business, services, resources) {
  const active = resources.filter((r) => r.is_active);
  const steps = [
    [services.some((x) => x.is_active), t("Cargá tus servicios"), "/panel/servicios"],
    [active.length > 0 && active.every((r) => r.hours.length > 0), t("Poné los horarios de cada persona"), "/panel/equipo"],
    [!business.online_paused, t("Abrí las reservas online"), "/panel/negocio"],
  ];
  const done = steps.filter(([ok]) => ok).length;
  if (done === steps.length) return null;
  return el("section", { class: "card setup-card simple-only no-print" },
    el("h2", {}, t("Para empezar a recibir turnos: {0} de {1}", done, steps.length)),
    el("ol", {}, steps.map(([ok, label, href]) => el("li", { class: ok ? "done" : "" }, ok ? label : el("a", { href }, label)))));
}

function hoursPresets(rows) {
  return el("div", { class: "hours-presets" },
    el("span", { class: "small muted" }, t("Horarios comunes:")),
    HOURS_PRESETS.map(([label, days, ranges]) => el("button", { type: "button", class: "btn secondary small-btn hours-preset", onclick: () => {
      rows.forEach((row) => row.set(days.includes(Number(row.dataset.weekday)) ? ranges : []));
      toast(t("Listo: revisalo y tocá Guardar horarios."));
    } }, t(label))));
}

/** Usual services of each kind of business, to load the first ones in a few taps. */
const SERVICE_TEMPLATES = [
  ["Peluquería", [["Corte", 30], ["Corte y barba", 45], ["Color", 90], ["Peinado", 45]]],
  ["Consultorio", [["Primera consulta", 45], ["Consulta de control", 30], ["Consulta online", 30]]],
  ["Estética", [["Limpieza facial", 60], ["Manicura", 45], ["Depilación", 30], ["Masaje", 60]]],
  ["Canchas", [["Cancha de fútbol 5", 60], ["Cancha de pádel", 90], ["Cancha de tenis", 60]]],
  ["Clases", [["Clase grupal", 60, 10], ["Clase individual", 60], ["Clase de prueba", 45]]],
  ["Salas", [["Sala por hora", 60], ["Sala por 2 horas", 120], ["Sala por 3 horas", 180]]],
];

function serviceTemplatesBlock(resources, open) {
  const kind = el("select", { "aria-label": t("Rubro") }, SERVICE_TEMPLATES.map(([label], i) => el("option", { value: String(i) }, t(label))));
  const list = el("div", { class: "template-list" });
  const draw = () => {
    list.replaceChildren(...SERVICE_TEMPLATES[Number(kind.value)][1].map(([name, minutes, capacity]) => {
      const pick = el("input", { type: "checkbox", checked: true, "aria-label": name });
      const price = el("input", { type: "number", min: 0, step: "1", placeholder: t("Precio"), "aria-label": t("Precio de {0}", name) });
      const row = el("div", { class: "template-row" }, el("label", { class: "check small" }, pick, ` ${name} · ${t("{0} min", minutes)}`), price);
      row.read = () => (pick.checked ? { name, duration_minutes: minutes, capacity: capacity || 1, price: price.value } : null);
      return row;
    }));
  };
  kind.addEventListener("change", draw);
  draw();
  const add = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const chosen = [...list.children].map((row) => row.read()).filter(Boolean);
    if (!chosen.length) return toast(t("Marcá al menos un servicio."));
    if (chosen.some((x) => x.price === "" || Number(x.price) < 0)) return toast(t("Poné el precio de cada servicio marcado."));
    const ids = resources.filter((r) => r.is_active).map((r) => r.id);
    const ok = await busyDo(add, async () => {
      for (const x of chosen) {
        await api("/api/services", { name: x.name, description: "", duration_minutes: x.duration_minutes, capacity: x.capacity, price_minor: Math.round(Number(x.price) * 100), deposit_kind: "none", deposit_value: 0, resource_ids: ids });
      }
    }, t("Se agregaron {0} servicios", chosen.length));
    if (ok) route();
  } }, t("Agregar los marcados"));
  return el("details", { class: "card settings-block templates-block", open: open || null },
    el("summary", {}, el("strong", {}, t("Cargar servicios de ejemplo"))),
    el("p", { class: "small muted" }, t("Elegí tu rubro, marcá lo que hacés y poné el precio. Después podés cambiar todo.")),
    el("label", {}, t("Rubro"), kind), list, el("div", { class: "agenda-actions" }, add));
}

function savedTheme() {
  try { return localStorage.getItem(THEME_KEY) || "auto"; } catch { return "auto"; }
}

/** The header's language and theme pickers, and its texts in the chosen language. */
function setUpHeader() {
  applyTheme(savedTheme());
  applyReading();
  const header = document.querySelector("header");
  if (!header) return;
  const mine = header.querySelector(".mine");
  if (mine) mine.textContent = t("Mis turnos");
  const skip = document.querySelector(".skip");
  if (skip) skip.textContent = t("Saltar al contenido");
  const language = el("select", { "aria-label": t("Idioma"), class: "pref" },
    Object.entries(LANGS).map(([code, name]) => el("option", { value: code, selected: code === LANG }, name)));
  language.addEventListener("change", () => {
    try { localStorage.setItem(LANG_KEY, language.value); } catch { /* private mode */ }
    location.reload();
  });
  const theme = el("select", { "aria-label": t("Tema"), class: "pref" },
    [["auto", t("Automático")], ["light", t("Claro")], ["dark", t("Oscuro")]].map(([value, label]) =>
      el("option", { value, selected: value === savedTheme() }, label)));
  theme.addEventListener("change", () => {
    try { localStorage.setItem(THEME_KEY, theme.value); } catch { /* private mode */ }
    applyTheme(theme.value);
    applyBrand(applyBrand.last);
  });
  const menu = el("details", { class: "prefs-menu" },
    el("summary", { "aria-label": t("Preferencias"), title: t("Preferencias") }, icon("settings")),
    el("div", { class: "prefs" }, el("label", {}, t("Idioma"), language), el("label", {}, t("Tema"), theme), readingButtons()));
  // A click anywhere else closes the menu.
  document.addEventListener("click", (event) => {
    if (menu.open && !menu.contains(event.target)) menu.open = false;
  });
  header.append(menu);
}

function go(path) {
  history.pushState(null, "", path);
  route();
}

function money(minor, currency) {
  return new Intl.NumberFormat(LOCALE, { style: "currency", currency, maximumFractionDigits: 0 }).format(minor / 100);
}

function when(iso, timeZone) {
  return new Intl.DateTimeFormat(LOCALE, {
    timeZone, weekday: "short", day: "numeric", month: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).format(new Date(iso));
}

function clock(iso, timeZone) {
  return new Intl.DateTimeFormat(LOCALE, { timeZone, hour: "2-digit", minute: "2-digit", hourCycle: "h23" }).format(new Date(iso));
}

/** The calendar day of `date` in the business's time zone, as YYYY-MM-DD. */
function localDay(date, timeZone) {
  return new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(date);
}

function dayLabel(isoDay) {
  const [y, m, d] = isoDay.split("-").map(Number);
  return new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", weekday: "short", day: "numeric", month: "numeric" })
    .format(new Date(Date.UTC(y, m - 1, d)));
}

function nextDays(timeZone, count) {
  const days = [];
  const seen = new Set();
  for (let hours = 0; days.length < count && hours < (count + 2) * 24; hours += 12) {
    const day = localDay(new Date(Date.now() + hours * 3600_000), timeZone);
    if (!seen.has(day)) {
      seen.add(day);
      days.push(day);
    }
  }
  return days;
}

function stars(rating) {
  const full = Math.max(0, Math.min(5, Math.round(rating)));
  return el("span", { class: "stars", "aria-label": t("{0} de 5", full) }, "★".repeat(full) + "☆".repeat(5 - full));
}

const RECENT = "turnos.recent";

/** The businesses this browser opened lately, newest first: slug, name and color. */
function recentBusinesses() {
  try {
    const value = JSON.parse(localStorage.getItem(RECENT) || "[]");
    return Array.isArray(value) ? value.filter((item) => item && typeof item.slug === "string" && typeof item.name === "string").slice(0, 6) : [];
  } catch {
    return [];
  }
}

function rememberBusiness(business) {
  const entry = { slug: business.slug, name: business.name, color: business.brand_color || "" };
  const list = [entry, ...recentBusinesses().filter((item) => item.slug !== business.slug)].slice(0, 6);
  try { localStorage.setItem(RECENT, JSON.stringify(list)); } catch { /* private mode: nothing kept */ }
}

function savedTokens() {
  try {
    const value = JSON.parse(localStorage.getItem(STORE) || "[]");
    return Array.isArray(value) ? value.filter((item) => typeof item === "string") : [];
  } catch {
    return [];
  }
}

function saveToken(token) {
  const tokens = [token, ...savedTokens().filter((item) => item !== token)].slice(0, 30);
  try { localStorage.setItem(STORE, JSON.stringify(tokens)); } catch { /* private mode */ }
}

function chips(items, selected, onPick, cls = "") {
  return el("div", { class: `row ${cls}`.trim() }, items.map(([value, label, attrs = {}]) =>
    el("button", { type: "button", class: "chip", "aria-pressed": String(value === selected), ...attrs, onclick: () => onPick(value) }, label)));
}

function field(label, attrs) {
  const input = el(attrs.multiline ? "textarea" : "input", { ...attrs, multiline: undefined });
  return { node: el("label", {}, label, input), input };
}

// Answers kept for a short while, so going back and forth is instant. The server still checks
// every booking, so a time taken meanwhile is refused there.
const FRESH_MS = 30_000;
const kept = new Map();
function keptApi(url, ms = FRESH_MS) {
  const hit = kept.get(url);
  if (hit && Date.now() - hit.at < ms) return hit.value;
  const value = api(url).catch((error) => { kept.delete(url); throw error; });
  kept.set(url, { at: Date.now(), value });
  return value;
}
function forget(prefix) {
  [...kept.keys()].filter((url) => url.startsWith(prefix)).forEach((url) => kept.delete(url));
}
const businessUrl = (slug) => `/api/public/businesses/${encodeURIComponent(slug)}`;

/** The free times of a service's first day, fetched ahead when the customer points at it. */
function prefetchSlots(business, service) {
  const day = nextDays(business.timezone, 1)[0];
  keptApi(`${businessUrl(business.slug)}/availability?${new URLSearchParams({ service_id: service.id, day })}`).catch(() => {});
}

function failed(error) {
  show(el("p", {}, message(error)), el("button", { class: "btn secondary", onclick: route }, t("Reintentar")));
}

function icon(name) {
  const paths = {
    settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
    chat: '<path d="M21 11.5a8.4 8.4 0 0 1-12.3 7.4L3 21l2.1-5.6A8.4 8.4 0 1 1 21 11.5z"/>',
    phone: '<path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.7 2z"/>',
    camera: '<rect x="2" y="2" width="20" height="20" rx="5"/><circle cx="12" cy="12" r="4"/><circle cx="17.5" cy="6.5" r="1"/>',
    play: '<circle cx="12" cy="12" r="9"/><path d="M10 8.5l5.5 3.5-5.5 3.5z"/>',
    pin: '<path d="M12 22s-7-6.2-7-12a7 7 0 1 1 14 0c0 5.8-7 12-7 12z"/><circle cx="12" cy="10" r="2.5"/>',
    share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"/>',
    qr: '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><path d="M14 14h3v3h-3zM20 14v.01M14 20h.01M17 20h4v-3"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',
    bolt: '<path d="M13 2L4 14h7l-1 8 9-12h-7z"/>',
    check: '<path d="M20 6L9 17l-5-5"/>',
    calendar: '<rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/>',
    tag: '<path d="M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z"/><circle cx="7.5" cy="7.5" r="1.5"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  };
  const holder = document.createElement("span");
  holder.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false" class="ico">${paths[name] || ""}</svg>`;
  return holder.firstChild;
}

function skeleton() {
  return el("div", { "aria-hidden": "true" },
    el("div", { class: "skeleton sk-title" }),
    el("div", { class: "skeleton sk-line" }),
    el("div", { class: "skeleton sk-line", style: "width: 70%" }),
    el("div", { class: "skeleton sk-card" }),
    el("div", { class: "skeleton sk-card" }),
    el("div", { class: "skeleton sk-card" }));
}

/** The business's own color on its pages: on the hero always, and as the accent (buttons,
 * chosen days and times) in the light theme when white text reads well on it. */
function applyBrand(color) {
  applyBrand.last = color;
  const root = document.documentElement.style;
  ["--hero", "--accent", "--accent-strong", "--accent-soft", "--accent-ink"].forEach((name) => root.removeProperty(name));
  const meta = document.querySelector('meta[name="theme-color"]');
  const brand = safeColor(color);
  if (meta) meta.setAttribute("content", brand || "#2f6f5e");
  if (!brand) return;
  root.setProperty("--hero", brand);
  const theme = document.documentElement.dataset.theme;
  const dark = theme === "dark" || (!theme && window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches);
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(brand.slice(i, i + 2), 16) / 255)
    .map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  const luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b;
  if (dark || luminance > 0.183) return;
  root.setProperty("--accent", brand);
  root.setProperty("--accent-strong", `color-mix(in srgb, ${brand} 82%, #000)`);
  root.setProperty("--accent-soft", `color-mix(in srgb, ${brand} 12%, #fff)`);
  root.setProperty("--accent-ink", `color-mix(in srgb, ${brand} 70%, #000)`);
}

/** "Cerrado del lunes 4 al miércoles 6 de enero: Vacaciones", in the business's time zone. */
function closureText(closure, timeZone) {
  const first = localDay(new Date(closure.starts_at), timeZone);
  // The end is when it opens again; the last closed day is the one before, unless it ends mid-day.
  const endAt = new Date(closure.ends_at);
  const endClock = clock(closure.ends_at, timeZone);
  const last = endClock === "00:00" ? localDay(new Date(endAt.getTime() - 60_000), timeZone) : localDay(endAt, timeZone);
  const why = closure.reason ? `: ${closure.reason}` : "";
  if (first === last) return t("Cerrado el {0}{1}.", longDay(first), why);
  return t("Cerrado del {0} al {1}{2}.", longDay(first), longDay(last), why);
}

/** When a first free time is, short: "hoy 15:30", "mañana 9:00", "jue 9:00". */
function soonLabel(iso, timeZone) {
  const day = localDay(new Date(iso), timeZone);
  const today = localDay(new Date(), timeZone);
  const tomorrow = localDay(new Date(Date.now() + 86400_000), timeZone);
  const hm = clock(iso, timeZone);
  if (day === today) return t("Hoy {0}", hm);
  if (day === tomorrow) return t("Mañana {0}", hm);
  return `${dayLabel(day)} ${hm}`;
}

function initials(name) {
  return name.split(/\s+/).filter((word) => /\p{L}|\d/u.test(word[0] || "")).slice(0, 2).map((word) => word[0].toUpperCase()).join("") || "·";
}

function safeColor(value) {
  return typeof value === "string" && /^#[0-9a-fA-F]{6}$/.test(value) ? value : null;
}

function nowAt(timeZone) {
  const parts = Object.fromEntries(new Intl.DateTimeFormat("en-US", { timeZone, weekday: "short", hour: "2-digit", minute: "2-digit", hourCycle: "h23" })
    .formatToParts(new Date()).map((part) => [part.type, part.value]));
  return { weekday: ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].indexOf(parts.weekday), time: `${parts.hour}:${parts.minute}` };
}

function serviceCard(slug, business, service, suffix = "") {
  const color = safeColor(service.color);
  const ahead = () => prefetchSlots(business, service);
  return el("button", { class: "card service", "data-service": service.id, style: color ? `--svc: ${color}` : null, onpointerenter: ahead, onfocus: ahead, ontouchstart: ahead, onclick: () => go(`${base(slug)}/reservar/${service.id}${suffix}`) },
    safePhoto(service.photo_url) && el("img", { class: "svc-photo", src: service.photo_url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.remove() }),
    el("span", { class: "svc-main" },
      el("span", { class: "svc-name" }, service.name),
      service.description && el("span", { class: "svc-desc" }, service.description),
      el("span", { class: "tags" },
        !service.hide_duration && el("span", { class: "tag" }, `${service.duration_minutes} min`),
        service.once_per_customer && el("span", { class: "tag accent once-tag" }, t("Una sola vez por cliente")),
        service.capacity > 1 && el("span", { class: "tag accent" }, t("Clase grupal, hasta {0} personas", service.capacity)),
        service.capacity > 1 && service.max_seats > 0 && el("span", { class: "tag" }, t("Hasta {0} por reserva", service.max_seats)),
        (service.starts_from || service.starts_until) && el("span", { class: "tag" }, service.starts_from && service.starts_until
          ? t("De {0} a {1}", service.starts_from.slice(0, 5), service.starts_until.slice(0, 5))
          : service.starts_from ? t("Desde las {0}", service.starts_from.slice(0, 5)) : t("Hasta las {0}", service.starts_until.slice(0, 5))),
        service.new_customers_only && el("span", { class: "tag accent" }, t("Solo para la primera visita")),
        service.badge && el("span", { class: "tag ok own-badge" }, service.badge),
        service.featured && el("span", { class: "tag accent featured-tag" }, t("Recomendado")),
        service.only_tag && el("span", { class: "tag warn members-tag" }, t("Solo {0}", service.only_tag)),
        service.members_only && el("span", { class: "tag warn plan-only-tag" }, t("Solo miembros")),
        service.min_seats > 1 && el("span", { class: "tag min-seats" }, t("Se dicta con {0} o más", service.min_seats)),
        service.requires_service_name && el("span", { class: "tag warn needs-previous" }, t("Antes hay que hacer {0}", service.requires_service_name)),
        service.popular && el("span", { class: "tag ok popular-tag" }, t("El más pedido")),
        service.is_new && el("span", { class: "tag accent new-tag" }, t("Nuevo")),
        service.was_price_minor > 0 && el("span", { class: "tag ok offer-tag" }, t("Oferta")),
        service.online_meeting && el("span", { class: "tag accent" }, t("Por videollamada")),
        service.at_home && el("span", { class: "tag accent" }, t("A domicilio")),
        service.returning_only && el("span", { class: "tag" }, t("Para quienes ya vinieron")),
        service.available_from && service.available_from > localDay(new Date(), business.timezone) && el("span", { class: "tag accent" }, t("Desde el {0}", longDay(service.available_from))),
        service.available_until && el("span", { class: "tag warn" }, t("Hasta el {0}", longDay(service.available_until))),
        service.deposit_first_visit_only && service.deposit_minor > 0 && el("span", { class: "tag ok" }, t("Sin seña si ya viniste")),
        service.deposit_minor > 0
          ? el("span", { class: "tag warn" }, t("seña {0}", money(service.deposit_minor, business.currency)))
          : el("span", { class: "tag" }, t("sin seña")),
        el("span", { class: "tag accent soon", hidden: true }))),
    el("span", { class: "svc-side" },
      el("span", { class: "price" },
        service.was_price_minor > 0 && el("s", { class: "was-price" }, money(service.was_price_minor, business.currency)),
        priceLabel(service, business.currency), service.price_note ? el("small", { class: "per" }, service.price_note) : service.capacity > 1 ? el("small", { class: "per" }, t("por persona")) : null),
      el("span", { class: "go", "aria-hidden": "true" }, `${t("Reservar")} →`)));
}

function dayChipLabel(isoDay, index, today) {
  const [y, m, d] = isoDay.split("-").map(Number);
  const date = new Date(Date.UTC(y, m - 1, d));
  const weekday = new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", weekday: "short" }).format(date).replace(".", "");
  // The date as the full label writes it, without the weekday.
  const parts = new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", weekday: "short", day: "numeric", month: "numeric" }).formatToParts(date);
  const kept = parts.map((part) => part.type).reduce((acc, type, i) => (type === "day" || type === "month" ? [...acc, i] : acc), []);
  const dm = parts.slice(kept[0], kept[kept.length - 1] + 1).map((part) => part.value).join("");
  const top = isoDay === today ? t("Hoy") : index === 1 && today ? t("Mañana") : weekday;
  return [el("span", { class: "wd" }, top), el("span", { class: "dm" }, dm)];
}

function longDay(isoDay) {
  const [y, m, d] = isoDay.split("-").map(Number);
  return new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", weekday: "long", day: "numeric", month: "long" }).format(new Date(Date.UTC(y, m - 1, d)));
}

function partOfDay(iso, timeZone) {
  const hour = Number(new Intl.DateTimeFormat("en-US", { timeZone, hour: "2-digit", hourCycle: "h23" }).format(new Date(iso)));
  return hour < 12 ? 0 : hour < 19 ? 1 : 2;
}

/** When the phone is in another time zone, a line that says the times are the business's. */
function zoneNote(timeZone) {
  let own = "";
  try { own = Intl.DateTimeFormat().resolvedOptions().timeZone; } catch { /* unknown */ }
  if (!own || !timeZone || own === timeZone) return null;
  const city = timeZone.split("/").pop().replace(/_/g, " ");
  return el("p", { class: "notice small zone-note" }, t("Los horarios son los de {0}, donde está el negocio.", city));
}

/** The customer's details kept in this browser, when they asked for it. */
function savedMe() {
  try {
    const value = JSON.parse(localStorage.getItem(ME_KEY) || "null");
    return value && typeof value.full_name === "string" ? value : null;
  } catch {
    return null;
  }
}

function saveMe(customer) {
  try {
    if (customer) localStorage.setItem(ME_KEY, JSON.stringify({ full_name: customer.full_name, phone: customer.phone, email: customer.email || "" }));
    else localStorage.removeItem(ME_KEY);
  } catch { /* private mode */ }
}

function fromNow(iso) {
  const minutes = Math.round((new Date(iso).getTime() - Date.now()) / 60000);
  const rtf = new Intl.RelativeTimeFormat(LOCALE, { numeric: "auto" });
  if (Math.abs(minutes) < 60) return rtf.format(minutes, "minute");
  if (Math.abs(minutes) < 36 * 60) return rtf.format(Math.round(minutes / 60), "hour");
  return rtf.format(Math.round(minutes / 1440), "day");
}

function longWhen(iso, timeZone) {
  return new Intl.DateTimeFormat(LOCALE, { timeZone, weekday: "long", day: "numeric", month: "long", hour: "2-digit", minute: "2-digit", hourCycle: "h23" }).format(new Date(iso));
}

/** Where a booking can go from each status, from the panel; the server enforces the same. */
const PANEL_MOVES = {
  pending_approval: ["confirmed", "cancelled"],
  pending_deposit: ["confirmed", "cancelled"],
  confirmed: ["completed", "no_show", "cancelled"],
  completed: ["no_show"],
  no_show: ["completed"],
};
const MOVE_LABELS = { confirmed: "Confirmar", completed: "Atendido", no_show: "No vino", cancelled: "Cancelar" };

function shiftDay(isoDay, days) {
  const [y, m, d] = isoDay.split("-").map(Number);
  return new Date(Date.UTC(y, m - 1, d + days)).toISOString().slice(0, 10);
}

let panelKeys = null;
let PANEL_OWNER = false;
let PANEL_ZONE = "America/Argentina/Buenos_Aires";
let PANEL_BUSINESS = null;
let PANEL_QUICK_NOTES = [];
// Each professional's phone, by id, for the team to send them a booking.
let PANEL_PRO_PHONES = {};
document.addEventListener("keydown", (event) => { if (panelKeys) panelKeys(event); });

async function panelPage() {
  let me;
  try {
    me = await api("/api/auth/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return panelLogin();
    throw error;
  }
  const business = await api("/api/business");
  FREQUENT.visits = business.frequent_visits || 0;
  FREQUENT.tips = business.tip_percents || [];
  const zone = business.timezone;
  const asked = new URLSearchParams(location.search).get("dia");
  let day = /^\d{4}-\d{2}-\d{2}$/.test(asked || "") ? asked : localDay(new Date(), zone);
  const list = el("div", { class: "agenda-list", "aria-live": "polite" });
  const title = el("h2", { class: "agenda-day" });
  const summary = el("div", { class: "agenda-summary" });
  const week = el("div", { class: "week-strip no-print", role: "group", "aria-label": t("La semana") });
  let seenArrivals = null;
  let seenDay = null;
  const found = el("div", { class: "agenda-list found", hidden: true });
  const extrasBar = el("div", { class: "no-print" });
  const adding = el("div", { class: "no-print" });
  const owner = me.role === "owner";
  PANEL_OWNER = owner;
  PANEL_ZONE = zone;
  PANEL_BUSINESS = business;
  PANEL_QUICK_NOTES = business.quick_notes || [];
  const [resources, services] = await Promise.all([api("/api/resources"), api("/api/services")]);
  PANEL_RESOURCES = resources;
  PANEL_SERVICES = services;
  await loadClubFlags();
  PANEL_PRO_PHONES = Object.fromEntries(resources.filter((r) => (r.phone || "").replace(/\D/g, "").length >= 8).map((r) => [r.id, r.phone.replace(/\D/g, "")]));
  const tools = el("div", { class: "no-print" });
  const banner = el("div");
  const several = resources.filter((r) => r.is_active).length > 1;
  let columns = several && localStorage.getItem("turnos.panel.columns") === "1";
  const statusChips = el("div", { class: "filters status-chips no-print", role: "group", "aria-label": t("Estado") });
  // Someone with their own agenda can look at only their bookings.
  let onlyMine = Boolean(me.resource_id) && localStorage.getItem("turnos.panel.mine") === "1";
  const mineToggle = me.resource_id && el("button", { class: `chip mine-toggle${onlyMine ? " on" : ""}`, type: "button", "aria-pressed": String(onlyMine), onclick: (event) => {
    onlyMine = !onlyMine;
    localStorage.setItem("turnos.panel.mine", onlyMine ? "1" : "0");
    event.currentTarget.classList.toggle("on", onlyMine);
    event.currentTarget.setAttribute("aria-pressed", String(onlyMine));
    draw().catch(failed);
  } }, t("Solo mis turnos"));
  let shownStatus = null;
  let shownLabel = null;
  let onlyFlagged = false;
  let quick = null;
  const QUICK = {
    due: (b) => (b.rest_due_minor || 0) > 0 && !["cancelled", "expired"].includes(b.status),
    unconfirmed: (b) => b.status === "confirmed" && !b.attendance_confirmed_at && !b.arrived_at,
    first: (b) => b.visits_before === 0 && !["cancelled", "expired"].includes(b.status),
    online: (b) => b.source === "online",
    byMe: (b) => Boolean(b.created_by_name) && b.created_by_name === (me.full_name || me.email),
    noted: (b) => Boolean(b.note || b.staff_note),
    paid: (b) => b.deposit_paid && b.deposit_minor > 0,
  };
  const QUICK_LABELS = { due: "Por cobrar", unconfirmed: "Sin confirmar asistencia", first: "Primera vez", online: "Reservados online", byMe: "Cargados por mí", noted: "Con nota", paid: "Con seña paga" };
  let shownService = null;
  // The week around the day: how many bookings each day has, one tap to open it.
  const drawWeek = async () => {
    const start = shiftDay(day, -((new Date(`${day}T12:00:00Z`).getUTCDay() + 6) % 7));
    const days = [0, 1, 2, 3, 4, 5, 6].map((n) => shiftDay(start, n));
    const from = new Date(`${shiftDay(start, -1)}T00:00:00Z`).toISOString();
    const to = new Date(`${shiftDay(start, 8)}T00:00:00Z`).toISOString();
    const [all, notes] = await Promise.all([
      api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
      api(`/api/days/notes?from=${days[0]}&to=${days[6]}`).catch(() => []),
    ]);
    const noted = new Set(notes.map((n) => n.day));
    const counts = {};
    all.filter((b) => !["cancelled", "expired"].includes(b.status)).forEach((b) => {
      const d = localDay(new Date(b.starts_at), zone);
      counts[d] = (counts[d] || 0) + 1;
    });
    const today = localDay(new Date(), zone);
    week.replaceChildren(...days.map((d) => el("button", {
      class: `week-day${d === day ? " on" : ""}${d === today ? " today" : ""}${noted.has(d) ? " has-note" : ""}`,
      title: noted.has(d) ? t("Tiene nota del día") : null,
      "aria-pressed": String(d === day),
      onclick: () => goDay(d),
    }, el("span", { class: "wd" }, dayLabel(d).split(/[\s,]+/)[0]), el("strong", {}, String(Number(d.slice(8)))),
      el("span", { class: "count" }, counts[d] ? String(counts[d]) : "–"))));
  };
  const draw = async () => {
    drawWeek().catch(() => {});
    if (!tools.dataset.day || tools.dataset.day !== day) {
      tools.dataset.day = day;
      tools.replaceChildren(dayTools(day, business, owner, resources, services, () => draw().catch(failed)));
    }
    const label = longDay(day);
    title.textContent = label.charAt(0).toUpperCase() + label.slice(1);
    // Two days around the asked one, kept to the day in the business's own time zone.
    const from = new Date(`${shiftDay(day, -1)}T00:00:00Z`).toISOString();
    const to = new Date(`${shiftDay(day, 2)}T00:00:00Z`).toISOString();
    const all = await api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}${onlyMine ? "&mine=true" : ""}`);
    const bookings = all.filter((b) => localDay(new Date(b.starts_at), zone) === day).sort((a, b) => a.starts_at.localeCompare(b.starts_at));
    // Someone who said they arrived since the last look: the team hears it here.
    const arrivedNow = bookings.filter((b) => b.arrived_at && b.status === "confirmed").map((b) => b.id);
    if (seenArrivals !== null && seenDay === day) {
      bookings.filter((b) => arrivedNow.includes(b.id) && !seenArrivals.includes(b.id))
        .forEach((b) => toast(t("{0} llegó", b.customer.full_name)));
    }
    seenArrivals = arrivedNow;
    seenDay = day;
    const now = Date.now();
    const live = bookings.filter((b) => ACTIVE.includes(b.status));
    const current = live.find((b) => new Date(b.starts_at) <= now && now < new Date(b.ends_at));
    const following = live.filter((b) => new Date(b.starts_at) > now).sort((a, b) => a.starts_at.localeCompare(b.starts_at))[0];
    const counted = bookings.filter((b) => !["cancelled", "expired"].includes(b.status));
    const income = counted.reduce((sum, b) => sum + b.price_minor, 0);
    summary.replaceChildren(
      el("div", { class: "stat" }, el("strong", {}, String(counted.length)), el("span", {}, t("turnos"))),
      el("div", { class: "stat" }, el("strong", {}, String(bookings.filter((b) => b.status === "completed").length)), el("span", {}, t("atendidos"))),
      el("div", { class: "stat" }, el("strong", {}, money(income, business.currency)), el("span", {}, t("del día"))));
    const card = (b) => panelCard(b, zone, b === current ? t("Ahora") : b === following ? t("Sigue") : null, draw, business.name, business.quick_replies || []);
    list.classList.toggle("by-columns", columns);
    // The team's labels on the day's bookings, each a filter of its own.
    const dayLabels = [...new Set(bookings.flatMap((b) => b.labels || []))].sort();
    if (shownLabel && !dayLabels.includes(shownLabel)) shownLabel = null;
    const daySvcs = [...new Set(bookings.map((b) => b.service.name))].sort();
    if (shownService && !daySvcs.includes(shownService)) shownService = null;
    statusChips.replaceChildren(...statusFilter(bookings, shownStatus, (next) => { shownStatus = next; draw().catch(failed); }),
      ...dayLabels.map((label) => el("button", { type: "button", class: `chip label-chip${shownLabel === label ? " on" : ""}`, "aria-pressed": String(shownLabel === label),
        onclick: () => { shownLabel = shownLabel === label ? null : label; draw().catch(failed); } }, `# ${label}`)),
      bookings.some((b) => b.flagged) && el("button", { type: "button", class: `chip flag-chip${onlyFlagged ? " on" : ""}`, "aria-pressed": String(onlyFlagged),
        onclick: () => { onlyFlagged = !onlyFlagged; draw().catch(failed); } }, `★ ${t("Marcados")}`),
      ...Object.keys(QUICK).filter((key) => quick === key || bookings.some(QUICK[key])).map((key) => el("button", { type: "button", class: `chip quick-chip quick-${key}${quick === key ? " on" : ""}`, "aria-pressed": String(quick === key),
        onclick: () => { quick = quick === key ? null : key; draw().catch(failed); } }, t(QUICK_LABELS[key]))),
      ...(daySvcs.length > 1 ? daySvcs.map((name) => el("button", { type: "button", class: `chip service-chip${shownService === name ? " on" : ""}`, "aria-pressed": String(shownService === name),
        onclick: () => { shownService = shownService === name ? null : name; draw().catch(failed); } }, name)) : []));
    const shown = bookings.filter((b) => (shownStatus === null || STATUS_GROUPS[shownStatus].includes(b.status)) && (shownLabel === null || (b.labels || []).includes(shownLabel)) && (!onlyFlagged || b.flagged) && (quick === null || QUICK[quick](b)) && (shownService === null || b.service.name === shownService));
    list.replaceChildren(...(shown.length
      ? (columns ? [agendaColumns(shown, resources, card)] : shown.map(card))
      : [el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "🗓️"), t("No hay turnos este día."))]));
    extrasBar.replaceChildren(dayExtrasBar(bookings, day, zone, draw, bulkSelect(list, draw)), clubDayBar(bookings, day, zone, resources, services, draw));
  };
  const goDay = (next) => {
    day = next;
    history.replaceState(null, "", `/panel?dia=${day}`);
    draw().catch(failed);
  };
  // Bookings of a customer, any day: upcoming first.
  let searchTimer = null;
  const searchFor = (event) => {
    const text = event.target.value.trim();
    clearTimeout(searchTimer);
    if (text.length < 2) { found.hidden = true; found.replaceChildren(); return; }
    searchTimer = setTimeout(async () => {
      try {
        const results = await api(`/api/bookings/search?q=${encodeURIComponent(text)}`);
        found.hidden = false;
        found.replaceChildren(
          el("h3", { class: "category" }, results.length ? t("{0} turnos encontrados", results.length) : t("No hay turnos de ese cliente.")),
          ...results.slice(0, 20).map((b) => el("button", { class: "card found-item", onclick: () => goDay(localDay(new Date(b.starts_at), zone)) },
            el("strong", {}, b.customer.full_name),
            el("span", { class: "small muted" }, `${longDay(localDay(new Date(b.starts_at), zone))} · ${clock(b.starts_at, zone)} · ${b.service.name}`),
            el("span", { class: "status", "data-status": b.status }, t(STATUS[b.status] || b.status)))));
      } catch (error) {
        toast(message(error));
      }
    }, 250);
  };
  const logout = async () => {
    try { await api("/api/auth/logout", {}); } catch { /* already out */ }
    route();
  };
  show(
    el("div", { class: "panel-head" },
      el("div", {},
        el("h1", {}, business.name),
        el("p", { class: "muted small" }, t("Hola, {0}", me.full_name), " · ", el("a", { href: "/panel/cuenta", class: "account-link" }, t("Mi cuenta")), " · ", el("a", { href: "/panel/pantalla", class: "screen-link" }, t("Pantalla de sala")))),
      el("button", { class: "btn secondary small-btn no-print", onclick: logout }, t("Salir"))),
    panelTabs("agenda", me.role === "owner"),
    owner && setupCard(business, services, resources),
    el("div", { class: "search no-print" }, icon("search"),
      el("input", { type: "search", placeholder: t("Buscar turnos por cliente o código"), "aria-label": t("Buscar turnos por cliente"), oninput: searchFor })),
    found,
    el("div", { class: "day-nav no-print" },
      el("button", { class: "btn secondary small-btn", "aria-label": t("Día anterior"), onclick: () => goDay(shiftDay(day, -1)) }, "‹"),
      el("button", { class: "btn secondary small-btn", onclick: () => goDay(localDay(new Date(), zone)) }, t("Hoy")),
      el("button", { class: "btn secondary small-btn", "aria-label": t("Día siguiente"), onclick: () => goDay(shiftDay(day, 1)) }, "›"),
      el("input", { type: "date", class: "day-pick", value: day, "aria-label": t("Elegir día"), onchange: (event) => event.target.value && goDay(event.target.value) }),
      el("button", { class: "btn secondary small-btn", onclick: () => window.print() }, t("Imprimir el día")),
      el("button", { class: "btn secondary small-btn complete-past", onclick: async (event) => {
        const button = event.currentTarget;
        if (!window.confirm(t("¿Marcar como atendidos todos los turnos confirmados que ya terminaron?"))) return;
        button.classList.add("busy");
        try {
          const done = await api("/api/bookings/complete-past", {});
          toast(done.completed === 1 ? t("1 turno marcado como atendido") : t("{0} turnos marcados como atendidos", done.completed));
          route();
        } catch (error) {
          button.classList.remove("busy");
          toast(message(error));
        }
      } }, t("Marcar atendidos los que pasaron")),
      several && el("button", { class: "btn secondary small-btn columns-toggle", "aria-pressed": String(columns), onclick: (event) => {
        columns = !columns;
        localStorage.setItem("turnos.panel.columns", columns ? "1" : "0");
        event.currentTarget.setAttribute("aria-pressed", String(columns));
        event.currentTarget.textContent = columns ? t("En una lista") : t("Por profesional");
        draw().catch(failed);
      } }, columns ? t("En una lista") : t("Por profesional")),
      el("button", { class: "btn small-btn new-booking-open", onclick: async () => {
        if (adding.firstChild) return adding.replaceChildren();
        const form = await newBookingForm(business.slug, zone, day, () => { adding.replaceChildren(); draw().catch(failed); });
        if (form) adding.replaceChildren(form);
      } }, t("Nuevo turno"))),
    adding,
    banner,
    week,
    title,
    summary,
    tools,
    todosBlock(resources),
    mineToggle && el("div", { class: "filters no-print" }, mineToggle),
    statusChips,
    extrasBar,
    list,
    el("p", { class: "small muted" }, t("Los horarios son los de {0}.", zone.split("/").pop().replace(/_/g, " "))),
    el("p", { class: "small muted keys no-print" }, t("Atajos: ← y → cambian el día, T vuelve a hoy, N carga un turno.")),
  );
  document.body.classList.add("wide");
  // On a computer: ← and → change the day, T goes to today and N opens a new booking.
  panelKeys = (event) => {
    if (!document.body.contains(list)) return;
    if ((event.target.closest && event.target.closest("input, textarea, select")) || event.metaKey || event.ctrlKey || event.altKey) return;
    if (event.key === "ArrowLeft") goDay(shiftDay(day, -1));
    else if (event.key === "ArrowRight") goDay(shiftDay(day, 1));
    else if (event.key.toLowerCase() === "t") goDay(localDay(new Date(), zone));
    else if (event.key.toLowerCase() === "n") app.querySelector(".new-booking-open")?.click();
    else return;
    event.preventDefault();
  };
  await draw();
  newSinceBanner(business, goDay).then((node) => { if (node) banner.prepend(node); }).catch(() => {});
  api("/api/products").then((products) => {
    const low = products.filter((p) => p.is_active && p.stock !== null && (p.low_stock || p.stock === 0));
    if (low.length) banner.append(el("p", { class: "notice warn small low-stock-banner no-print" },
      t("Por acabarse: {0}.", low.map((p) => `${p.name} (${p.stock})`).join(", ")), " ", el("a", { href: "/panel/productos" }, t("Ver productos"))));
  }).catch(() => {});
  // New online bookings and arrivals show up by themselves while the page is open.
  const timer = setInterval(() => {
    if (!document.body.contains(list)) return clearInterval(timer);
    if (!document.hidden) draw().catch(() => {});
  }, 60_000);
}

function panelCard(booking, zone, badge, redraw, businessName = "", quick = []) {
  const change = (status) => async (event) => {
    let reason = "";
    if (status === "cancelled") {
      const answer = window.prompt(t("¿Por qué se cancela? (opcional, lo ve el cliente)"), "");
      if (answer === null) return;
      reason = answer.trim().slice(0, 200);
    }
    const button = event.currentTarget;
    button.classList.add("busy");
    try {
      await api(`/api/bookings/${booking.id}/status`, { status, ...(reason ? { cancel_reason: reason } : {}) });
      toast(t("Listo: {0}", t(STATUS[status])));
      await redraw();
    } catch (error) {
      button.classList.remove("busy");
      toast(message(error));
    }
  };
  const tags = [
    badge && el("span", { class: "tag accent" }, badge),
    booking.flagged && el("span", { class: "tag warn flagged-tag" }, `★ ${t("Marcado")}`),
    // Booked online in the last 12 hours: the team may not have seen it yet.
    booking.source === "online" && ACTIVE.includes(booking.status) && Date.now() - new Date(booking.created_at).getTime() < 12 * 3600_000 &&
      el("span", { class: "tag warn" }, t("Nuevo")),
    booking.arrived_at && booking.status === "confirmed" && el("span", { class: "tag ok" }, t("Llegó")),
    !booking.arrived_at && booking.attendance_confirmed_at && el("span", { class: "tag" }, t("Confirmó que viene")),
    booking.deposit_paid && el("span", { class: "tag" }, t("Seña pagada")),
    booking.customer.alert && el("span", { class: "tag warn" }, booking.customer.alert),
    visitTag(booking),
    birthdayTag(booking, zone),
    booking.attendee_name && el("span", { class: "tag accent" }, t("Para: {0}", booking.attendee_name)),
    booking.customer.insurance && el("span", { class: "tag insurance-tag" }, booking.customer.insurance),
    booking.ref && el("span", { class: "tag" }, t("Link: {0}", booking.ref)),
    ...(booking.labels || []).map((label) => el("span", { class: "tag accent booking-label" }, `# ${label}`)),
    booking.invoice_tax_id && el("span", { class: "tag warn invoice-tag" }, t("Factura: {0}", booking.invoice_tax_id)),
    booking.late_minutes && booking.status === "confirmed" && !booking.arrived_at && el("span", { class: "tag warn late-tag" }, t("Llega {0} min tarde", booking.late_minutes)),
    FREQUENT.visits > 0 && (booking.visits_before || 0) >= FREQUENT.visits && el("span", { class: "tag ok frequent-tag" }, t("Cliente frecuente")),
    booking.customer.birth_month && localDay(new Date(booking.starts_at), PANEL_ZONE).slice(5) === `${String(booking.customer.birth_month).padStart(2, "0")}-${String(booking.customer.birth_day || 0).padStart(2, "0")}` && el("span", { class: "tag accent birthday-tag" }, `🎂 ${t("Cumple ese día")}`),
    booking.move_count > 0 && el("span", { class: "tag moved-tag" }, booking.move_count === 1 ? t("Lo cambió 1 vez") : t("Lo cambió {0} veces", booking.move_count)),
    booking.heard_from && el("span", { class: "tag" }, t("Nos conoció: {0}", t(HEARD_FROM[booking.heard_from] || booking.heard_from))),
    ...booking.customer.tags.map((tag) => el("span", { class: "tag" }, tag)),
  ].filter(Boolean);
  const moves = PANEL_MOVES[booking.status] || [];
  // Another time the same day, for an active booking; only another booking stops it.
  const moveTime = async (event) => {
    const answer = window.prompt(t("¿A qué hora lo pasás? (HH:MM, el mismo día)"), clock(booking.starts_at, zone));
    if (answer === null) return;
    if (!/^([01]?\d|2[0-3]):[0-5]\d$/.test(answer.trim())) return toast(t("Escribí la hora como 14:30."));
    const button = event.currentTarget;
    button.classList.add("busy");
    try {
      const startsAt = zonedInstant(localDay(new Date(booking.starts_at), zone), answer.trim().padStart(5, "0"), zone);
      await api(`/api/bookings/${booking.id}/move`, { starts_at: startsAt });
      toast(t("Turno movido a las {0}", answer.trim()));
      await redraw();
    } catch (error) {
      button.classList.remove("busy");
      toast(message(error));
    }
  };
  const digits = booking.customer.phone.replace(/\D/g, "");
  const hello = t("Hola {0}, te escribo de {1} por tu turno de {2} del {3} a las {4}.", booking.customer.full_name, businessName,
    booking.service.name, longDay(localDay(new Date(booking.starts_at), zone)), clock(booking.starts_at, zone));
  return el("article", { class: `card agenda-card ${paymentState(booking)}`.trim(), "data-booking": booking.id, style: safeColor(booking.service.color) ? `--svc: ${booking.service.color}` : null },
    el("div", { class: "agenda-time" },
      el("strong", {}, clock(booking.starts_at, zone)),
      el("span", { class: "muted small" }, clock(booking.ends_at, zone))),
    el("div", { class: "agenda-body" },
      el("div", { class: "row between" },
        el("strong", { class: "who" }, booking.customer.full_name),
        el("span", { class: "status", "data-status": booking.status }, t(STATUS[booking.status] || booking.status))),
      el("div", { class: "small muted" }, `${booking.service.name} · ${booking.resource.name}`, booking.created_by_name ? el("span", { class: "created-by" }, ` · ${t("Lo cargó {0}", booking.created_by_name.split(" ")[0])}`) : ""),
      el("a", { class: "small", href: `tel:${booking.customer.phone.replace(/[^\d+]/g, "")}` }, booking.customer.phone),
      booking.note && el("p", { class: "small pre" }, booking.note),
      booking.customer_address && el("p", { class: "small home-address" }, t("A domicilio: "), el("a", { href: mapsUrl(booking.customer_address), target: "_blank", rel: "noopener" }, booking.customer_address)),
      tags.length > 0 && el("div", { class: "tags" }, tags),
      bookingDetails(booking, PANEL_OWNER),
      ...agendaExtras(booking, zone, redraw),
      chargeBox(booking, redraw),
      el("div", { class: "agenda-actions no-print" },
        moves.map((status) =>
          el("button", { class: `btn small-btn ${status === "cancelled" ? "danger-btn" : status === "completed" || status === "confirmed" ? "" : "secondary"}`, onclick: change(status) }, t(MOVE_LABELS[status]))),
        ACTIVE.includes(booking.status) && el("button", { class: "btn secondary small-btn move-time", onclick: moveTime }, t("Cambiar hora")),
        whatsappMenu(booking, zone, quick, hello),
        PANEL_PRO_PHONES[booking.resource.id] && el("a", { class: "btn secondary small-btn pro-whatsapp", target: "_blank", rel: "noopener",
          href: `https://wa.me/${PANEL_PRO_PHONES[booking.resource.id]}?text=${encodeURIComponent([longWhen(booking.starts_at, zone), `${booking.service.name} · ${booking.customer.full_name}`, booking.note && t("Nota: {0}", booking.note)].filter(Boolean).join("\n"))}` },
          t("Pasárselo a {0}", booking.resource.name.split(" ")[0])))));
}

function panelLogin() {
  const email = field(t("Email"), { type: "email", autocomplete: "username", required: true, autocapitalize: "off", spellcheck: "false" });
  const password = field(t("Contraseña"), { type: "password", autocomplete: "current-password", required: true });
  const submit = el("button", { class: "btn", type: "submit" }, t("Entrar"));
  const form = el("form", { class: "card login", onsubmit: async (event) => {
    event.preventDefault();
    submit.classList.add("busy");
    try {
      await api("/api/auth/login", { email: email.input.value.trim(), password: password.input.value });
      await route();
    } catch (error) {
      submit.classList.remove("busy");
      toast(message(error));
    }
  } }, email.node, password.node, submit);
  show(
    el("div", { class: "home-hero" },
      el("div", { class: "mark", "aria-hidden": "true" }),
      el("h1", {}, t("Panel del negocio")),
      el("p", { class: "muted" }, t("Entrá con el email y la contraseña de tu cuenta para ver la agenda."))),
    form,
    el("p", { class: "small muted center" }, t("¿Todavía no tenés cuenta? Creala desde la app de Turnos.")));
}

function zonedInstant(isoDay, hhmm, timeZone) {
  const [y, m, d] = isoDay.split("-").map(Number);
  const [h, min] = hhmm.split(":").map(Number);
  const wanted = Date.UTC(y, m - 1, d, h, min);
  // How far the zone is from UTC at that moment, read back from the clock it shows.
  const offsetAt = (at) => {
    const parts = Object.fromEntries(new Intl.DateTimeFormat("en-US", { timeZone, hourCycle: "h23", year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit" })
      .formatToParts(new Date(at)).map((part) => [part.type, part.value]));
    return Date.UTC(+parts.year, +parts.month - 1, +parts.day, +parts.hour, +parts.minute) - at;
  };
  let at = wanted - offsetAt(wanted);
  at = wanted - offsetAt(at);
  return new Date(at).toISOString();
}

async function newBookingForm(slug, zone, day, onDone) {
  const [services, resources] = await Promise.all([api("/api/services"), api("/api/resources")]);
  const active = services.filter((s) => s.is_active);
  if (active.length === 0) {
    toast(t("Primero cargá un servicio en Servicios."));
    return null;
  }
  const serviceBox = el("select", { "aria-label": t("Servicio") }, active.map((s) => el("option", { value: s.id }, s.name)));
  const resourceBox = el("select", { "aria-label": t("Profesional o recurso") });
  const timeBox = el("input", { type: "time", step: 300, value: "10:00", "aria-label": t("Hora") });
  const name = field(t("Nombre y apellido"), { required: true, maxlength: 120, autocapitalize: "words" });
  const phone = field(t("Teléfono"), { type: "tel", inputmode: "tel", required: true, maxlength: 30 });
  const note = field(t("Nota (opcional)"), { maxlength: 500 });
  const free = el("div", { class: "slots compact" });
  // Customers already on file who match the name, to fill name and phone in one tap.
  const known = el("div", { class: "filters known-customers" });
  let lookFor = null;
  name.input.addEventListener("input", () => {
    clearTimeout(lookFor);
    const q = name.input.value.trim();
    if (q.length < 2 || phone.input.value.trim()) return known.replaceChildren();
    lookFor = setTimeout(async () => {
      try {
        const found = await api(`/api/customers?search=${encodeURIComponent(q)}`);
        known.replaceChildren(...found.slice(0, 4).map((c) => el("button", { type: "button", class: "chip known-customer", onclick: () => {
          name.input.value = c.full_name;
          phone.input.value = c.phone;
          known.replaceChildren();
        } }, `${c.full_name} · ${c.phone}`)));
      } catch { known.replaceChildren(); }
    }, 250);
  });
  const fillResources = () => {
    const service = active.find((s) => String(s.id) === serviceBox.value);
    const giving = resources.filter((r) => r.is_active && service.resource_ids.includes(r.id));
    resourceBox.replaceChildren(...giving.map((r) => el("option", { value: r.id }, r.name)));
  };
  // Someone who walked in: right now, rounded down to five minutes.
  const nowChip = () => {
    if (day !== localDay(new Date(), zone)) return null;
    const [h, m] = clock(new Date().toISOString(), zone).split(":").map(Number);
    const at = `${String(h).padStart(2, "0")}:${String(m - (m % 5)).padStart(2, "0")}`;
    return el("button", { type: "button", class: "chip now-chip", onclick: () => { timeBox.value = at; } }, t("Ahora, sin turno ({0})", at));
  };
  const fillFree = async () => {
    free.replaceChildren(...[nowChip()].filter(Boolean));
    try {
      const found = await api(`/api/public/businesses/${slug}/availability?service_id=${serviceBox.value}&day=${day}&resource_id=${resourceBox.value}`);
      free.replaceChildren(...[nowChip()].filter(Boolean), ...found.slots.slice(0, 24).map((slot) => el("button", {
        type: "button", class: "chip", onclick: () => { timeBox.value = clock(slot.starts_at, zone); },
      }, clock(slot.starts_at, zone))));
    } catch { /* a service only for the panel has no free times to suggest */ }
  };
  serviceBox.addEventListener("change", () => { fillResources(); fillFree(); });
  resourceBox.addEventListener("change", fillFree);
  fillResources();
  fillFree();
  const submit = el("button", { class: "btn", type: "submit" }, t("Guardar turno"));
  const form = el("form", { class: "card new-booking", onsubmit: async (event) => {
    event.preventDefault();
    if (!resourceBox.value) return toast(t("Ese servicio no tiene quién lo dé."));
    submit.classList.add("busy");
    try {
      await api("/api/bookings", {
        service_id: Number(serviceBox.value),
        resource_id: Number(resourceBox.value),
        starts_at: zonedInstant(day, timeBox.value, zone),
        customer: { full_name: name.input.value.trim(), phone: phone.input.value.trim() },
        note: note.input.value.trim(),
      });
      toast(t("Turno guardado"));
      onDone();
    } catch (error) {
      submit.classList.remove("busy");
      toast(message(error));
    }
  } },
    el("h3", {}, t("Nuevo turno · {0}", longDay(day))),
    el("div", { class: "grid-2" },
      el("label", { class: "field" }, el("span", {}, t("Servicio")), serviceBox),
      el("label", { class: "field" }, el("span", {}, t("Con quién")), resourceBox)),
    el("label", { class: "field" }, el("span", {}, t("Hora")), timeBox),
    el("p", { class: "small muted" }, t("Horarios libres, o elegí cualquier hora:")),
    free,
    el("div", { class: "grid-2" }, name.node, phone.node),
    known,
    note.node,
    el("div", { class: "btn-row" }, submit, el("button", { class: "btn secondary", type: "button", onclick: onDone }, t("Cancelar"))));
  return form;
}

function businessesPage() {
  document.title = t("Turnos para tu negocio");
  const feature = (name, title, text) => el("div", { class: "card feature" },
    el("span", { class: "feature-icon" }, icon(name)), el("h3", {}, title), el("p", { class: "small muted" }, text));
  show(
    el("section", { class: "landing-hero" },
      el("div", { class: "mark", "aria-hidden": "true" }),
      el("h1", {}, t("Tus clientes reservan solos, a cualquier hora")),
      el("p", { class: "muted" }, t("Una página de reservas con tu marca, la seña para que no te falten, y la agenda del día en el celular y en la computadora. Para peluquerías, consultorios, canchas, estudios, talleres y cualquier negocio con turnos.")),
      el("div", { class: "btn-row center-row" },
        el("a", { class: "btn", href: "/panel" }, t("Entrar al panel")),
        el("a", { class: "btn secondary", href: "/" }, t("Ver cómo reserva un cliente")))),
    el("h2", {}, t("Para tus clientes")),
    el("div", { class: "features" },
      feature("calendar", t("Reservan en un minuto"), t("Eligen servicio, profesional, día y hora. Ven primero el horario libre más cercano y los días llenos.")),
      feature("check", t("Seña al reservar"), t("Pagan una seña o el total, y el turno queda guardado mientras pagan.")),
      feature("clock", t("Cambian o cancelan solos"), t("Con su link, hasta las horas que vos digas. Avisan que van, y que ya llegaron.")),
      feature("chat", t("Recordatorios"), t("Antes del turno, después para dejar una reseña, y en su cumpleaños si aceptan promociones."))),
    el("h2", {}, t("Para tu negocio")),
    el("div", { class: "features" },
      feature("bolt", t("La agenda del día"), t("Quién viene ahora, quién sigue y quién llegó. Atendido, no vino o cancelar en un toque, y deshacer.")),
      feature("search", t("Clientes"), t("Historial, notas, etiquetas, alertas, faltas, fidelidad y los que hace mucho no vienen.")),
      feature("qr", t("Tu marca"), t("Tu color, tu link, afiche con QR, widget para tu web, preguntas frecuentes y reseñas con respuesta.")),
      feature("share", t("Caja y reportes"), t("Cobros en el local, gastos, meta del mes, horarios más pedidos y mejores clientes."))),
    el("p", { class: "notice small" }, t("Esta versión es de prueba: los pagos y los mensajes a clientes están simulados.")),
  );
  document.body.classList.add("wide");
}

// The reviews tab, with how many wait for an answer once that's known.
let UNANSWERED = null;
function reviewsTab(tab) {
  const link = tab("resenas", t("Reseñas"));
  const draw = () => { if (UNANSWERED) link.append(el("span", { class: "tab-badge", "aria-label": t("{0} sin respuesta", UNANSWERED) }, String(UNANSWERED))); };
  if (UNANSWERED === null) {
    api("/api/reviews").then((list) => { UNANSWERED = list.filter((r) => !r.reply && !r.hidden).length; draw(); }).catch(() => {});
  } else draw();
  return link;
}

function panelTabs(active, owner) {
  const tab = (key, label) => el("a", { class: `tab${key === active ? " on" : ""}`, href: key === "agenda" ? "/panel" : `/panel/${key}`, "aria-current": key === active ? "page" : null }, label);
  // Simple mode hides the tabs most businesses don't need every day.
  const adv = (node) => { if (node && node.classList && key2(node) !== active) node.classList.add("adv-tab"); return node; };
  const key2 = (node) => (node.getAttribute("href") || "").replace("/panel/", "");
  applySimple();
  return el("nav", { class: "panel-tabs no-print", "aria-label": t("Secciones del panel") },
    tab("agenda", t("Agenda")), tab("clientes", t("Clientes")), tab("caja", t("Caja")), tab("servicios", t("Servicios")), adv(tab("productos", t("Productos"))), adv(tab("espera", t("Espera"))),
    tab("equipo", t("Equipo")), adv(tab("fila", t("Fila"))), adv(tab("presupuestos", t("Presupuestos"))), adv(tab("fichaje", t("Fichaje"))), adv(tab("membresias", t("Membresías"))),
    adv(tab("mensajes", t("Mensajes"))), adv(reviewsTab(tab)),
    owner && adv(tab("promos", t("Promos"))), owner && adv(tab("actividad", t("Actividad"))),
    owner && tab("reportes", t("Reportes")), owner && tab("negocio", t("Negocio")), simpleToggle());
}

async function panelCustomersPage() {
  let me;
  try {
    me = await api("/api/auth/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return panelLogin();
    throw error;
  }
  const business = await api("/api/business");
  const owner = me.role === "owner";
  const list = el("div", { class: "customer-list" });
  const state = { search: "", tag: null, inactive: false, upcoming: false, credit: false, noEmail: false, birthday: false, sort: "name" };
  const draw = async () => {
    const params = new URLSearchParams();
    if (!["name", "birthday"].includes(state.sort)) params.set("sort", state.sort);
    if (state.search.trim().length >= 2) params.set("search", state.search.trim());
    if (state.tag) params.set("tag", state.tag);
    if (state.inactive) params.set("inactive_days", "60");
    if (state.archived) params.set("archived", "true");
    const customers = (await api(`/api/customers?${params}`)).filter((c) => (!state.upcoming || c.next_booking_at) && (!state.credit || c.credit_minor > 0) && (!state.noEmail || !c.email) && (!state.withAlert || c.alert) && (!state.birthday || c.birth_month === Number(localDay(new Date(), PANEL_ZONE).slice(5, 7))));
    if (state.sort === "birthday") {
      // Soonest birthday first from today; those without one go last.
      const today = localDay(new Date(), PANEL_ZONE).slice(5);
      const key = (c) => {
        if (!c.birth_month) return "9";
        const md = `${String(c.birth_month).padStart(2, "0")}-${String(c.birth_day || 1).padStart(2, "0")}`;
        return (md >= today ? "0" : "1") + md;
      };
      customers.sort((a, b) => key(a).localeCompare(key(b)));
    }
    list.replaceChildren(
      el("div", { class: "row between" },
        el("p", { class: "small muted" }, customers.length === 1 ? t("1 cliente") : t("{0} clientes", customers.length)),
        customers.length > 0 && el("button", { class: "btn secondary small-btn list-csv no-print", type: "button", onclick: () => downloadCustomers(customers, business) }, t("Bajar esta lista (CSV)")),
        customers.length > 0 && el("button", { class: "btn secondary small-btn bulk-tag no-print", type: "button", onclick: async (event) => {
          const tag = (window.prompt(t("¿Qué etiqueta les ponés a los {0} de esta lista?", customers.length), "") || "").trim().slice(0, 30);
          if (!tag) return;
          let done = null;
          if (await busyDo(event.currentTarget, async () => { done = await api("/api/customers/tags/add", { customer_ids: customers.slice(0, 500).map((c) => c.id), tag }); })) {
            toast(t("Etiqueta puesta a {0} clientes", done.customers));
            draw().catch(failed);
          }
        } }, t("Etiquetar esta lista"))),
      ...customers.map((c) => el("article", { class: "card customer-row" },
        el("span", { class: "avatar sm", "aria-hidden": "true" }, initials(c.full_name)),
        el("div", { class: "customer-body" },
          el("div", { class: "row between" },
            el("a", { class: "customer-link", href: `/panel/clientes/${c.id}` }, el("strong", {}, c.full_name)),
            c.spent_minor > 0 && el("span", { class: "small" }, money(c.spent_minor, business.currency))),
          el("div", { class: "small muted" }, [c.phone, c.email].filter(Boolean).join(" · ")),
          el("div", { class: "small muted" }, t("{0} turnos · {1} vino · {2} faltó · {3} canceló", c.bookings, c.completed, c.no_shows, c.cancelled)),
          c.last_visit && el("div", { class: "small muted" }, t("Última visita: {0}", longDay(localDay(new Date(c.last_visit), business.timezone))), " · ", daysAgo(c.last_visit)),
          c.next_booking_at && el("div", { class: "small" }, t("Próximo turno: {0}", longWhen(c.next_booking_at, business.timezone))),
          c.alert && el("p", { class: "small notice warn" }, c.alert),
          c.notes && el("p", { class: "small pre" }, c.notes),
          el("div", { class: "tags" },
            c.blocked && el("span", { class: "tag warn" }, t("Bloqueado")),
            c.trusted && el("span", { class: "tag ok" }, t("Sin seña")),
            c.reward_ready && el("span", { class: "tag accent" }, t("Tiene premio")),
            ...c.tags.map((tag) => el("span", { class: "tag" }, tag))),
          el("div", { class: "agenda-actions" },
            el("button", { class: "btn secondary small-btn edit-customer", onclick: (event) => {
              const body = event.currentTarget.closest(".customer-body");
              if (body.querySelector(".customer-edit")) return;
              body.append(customerEditor(c, () => draw().catch(failed)));
            } }, t("Editar")),
            el("a", { class: "btn secondary small-btn", href: `tel:${c.phone.replace(/[^\d+]/g, "")}` }, t("Llamar")),
            c.phone.replace(/\D/g, "").length >= 8 && el("a", { class: "btn secondary small-btn", href: `https://wa.me/${c.phone.replace(/\D/g, "")}`, target: "_blank", rel: "noopener" }, "WhatsApp"),
            state.inactive && c.phone.replace(/\D/g, "").length >= 8 && el("a", {
              class: "btn secondary small-btn invite-back", target: "_blank", rel: "noopener",
              href: `https://wa.me/${c.phone.replace(/\D/g, "")}?text=${encodeURIComponent(t("Hola {0}, hace mucho que no te vemos en {1}. Reservá tu próximo turno en {2}", c.full_name.split(" ")[0], business.name, `${location.origin}/${business.slug}`))}`,
            }, t("Invitar a volver")))))));
  };
  const toggleChip = (key, cls, label) => {
    const chip = el("button", { type: "button", class: `chip ${cls}`, "aria-pressed": "false", onclick: () => {
      state[key] = !state[key];
      chip.classList.toggle("on", state[key]);
      chip.setAttribute("aria-pressed", String(state[key]));
      draw().catch(failed);
    } }, label);
    return chip;
  };
  const noMail = toggleChip("noEmail", "no-email-chip", t("Sin email"));
  const stored = toggleChip("archived", "archived-chip", t("Archivados"));
  const flagged = toggleChip("withAlert", "alert-chip", t("Con alerta"));
  const bdays = toggleChip("birthday", "birthday-chip", t("Cumplen este mes"));
  const owed = el("button", { type: "button", class: "chip credit-chip", "aria-pressed": "false", onclick: () => {
    state.credit = !state.credit;
    owed.classList.toggle("on", state.credit);
    owed.setAttribute("aria-pressed", String(state.credit));
    draw().catch(failed);
  } }, t("Con saldo a favor"));
  const away = el("button", { type: "button", class: "chip away-chip", "aria-pressed": "false", onclick: () => {
    state.inactive = !state.inactive;
    away.classList.toggle("on", state.inactive);
    away.setAttribute("aria-pressed", String(state.inactive));
    draw().catch(failed);
  } }, t("Hace más de 60 días que no vienen"));
  const booked = el("button", { type: "button", class: "chip upcoming-chip", "aria-pressed": "false", onclick: () => {
    state.upcoming = !state.upcoming;
    booked.classList.toggle("on", state.upcoming);
    booked.setAttribute("aria-pressed", String(state.upcoming));
    draw().catch(failed);
  } }, t("Con turno próximo"));
  const sortSelect = el("select", { class: "sort-select", "aria-label": t("Ordenar"), onchange: (event) => { state.sort = event.target.value; draw().catch(failed); } },
    [["name", t("Por nombre")], ["last_visit", t("Última visita")], ["visits", t("Más visitas")], ["spent", t("Más gastaron")], ["newest", t("Los más nuevos")], ["no_shows", t("Más faltas")], ["cancellations", t("Más cancelaciones")], ["birthday", t("Próximo cumpleaños")]].map(([value, label]) => el("option", { value }, label)));
  const tagTools = el("div", { class: "tag-tools no-print" });
  const tagEditor = (tag) => {
    const name = el("input", { maxlength: 30, value: tag, "aria-label": t("Nuevo nombre de la etiqueta") });
    const run = async (button, to) => {
      let done = null;
      await busyDo(button, async () => { done = await api("/api/customers/tags/rename", { tag, to }); });
      if (done) { toast(to ? t("Etiqueta cambiada en {0} clientes", done.customers) : t("Etiqueta quitada de {0} clientes", done.customers)); route(); }
    };
    const rename = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => name.value.trim() && name.value.trim() !== tag && run(rename, name.value.trim()) }, t("Renombrar"));
    const remove = el("button", { class: "btn danger small-btn", type: "button", onclick: () => window.confirm(t("¿Quitar la etiqueta {0} de todos los clientes?", tag)) && run(remove, "") }, t("Quitar a todos"));
    const csv = el("a", { class: "btn secondary small-btn", href: `/api/customers/export.csv?tag=${encodeURIComponent(tag)}`, download: "" }, t("Bajar CSV"));
    return [el("div", { class: "row tag-editor" }, name, rename, remove, csv)];
  };
  const [all, birthdays] = await Promise.all([api("/api/customers"), api("/api/customers/birthdays?days=30")]);
  const tags = [...new Set(all.flatMap((c) => c.tags))].sort();
  const filters = tags.length > 0 && el("div", { class: "filters", role: "group", "aria-label": t("Etiquetas") },
    [[null, t("Todos")], ...tags.map((tag) => [tag, tag])].map(([value, label]) => el("button", {
      class: `chip${value === null ? " on" : ""}`,
      "aria-pressed": String(value === null),
      onclick: (event) => {
        state.tag = value;
        filters.querySelectorAll(".chip").forEach((chip) => { chip.classList.remove("on"); chip.setAttribute("aria-pressed", "false"); });
        event.currentTarget.classList.add("on");
        event.currentTarget.setAttribute("aria-pressed", "true");
        tagTools.replaceChildren(...(owner && value ? tagEditor(value) : []));
        draw().catch(failed);
      },
    }, label)));
  let timer = null;
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("clientes", me.role === "owner"),
    el("div", { class: "search" }, icon("search"),
      el("input", { type: "search", placeholder: t("Buscar por nombre, teléfono, email o DNI"), "aria-label": t("Buscar por nombre, teléfono, email o DNI"), oninput: (event) => {
        state.search = event.target.value;
        clearTimeout(timer);
        timer = setTimeout(() => draw().catch(failed), 250);
      } })),
    el("div", { class: "filters" }, away, booked, owed, noMail, bdays, flagged, stored, sortSelect),
    filters,
    tagTools,
    birthdaysBlock(birthdays, all, business),
    duplicatesBlock(business, owner, () => route()),
    customersCareBlock(all, owner),
    owner && importBlock(),
    list,
  );
  document.body.classList.add("wide");
  await draw();
}

async function panelReportsPage() {
  let me;
  try {
    me = await api("/api/auth/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return panelLogin();
    throw error;
  }
  const business = await api("/api/business");
  const today = localDay(new Date(), business.timezone);
  const asked = new URLSearchParams(location.search).get("mes");
  const month = /^\d{4}-\d{2}$/.test(asked || "") ? asked : today.slice(0, 7);
  const [y, m] = month.split("-").map(Number);
  const first = `${month}-01`;
  const last = new Date(Date.UTC(y, m, 0)).toISOString().slice(0, 10);
  const shift = (n) => new Date(Date.UTC(y, m - 1 + n, 1)).toISOString().slice(0, 7);
  const monthName = new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", month: "long", year: "numeric" }).format(new Date(Date.UTC(y, m - 1, 1)));
  const head = [el("div", { class: "panel-head" }, el("h1", {}, business.name)), panelTabs("reportes", me.role === "owner")];
  if (me.role !== "owner") return show(...head, el("p", { class: "notice" }, t("Los reportes los ve el dueño del negocio.")));
  const report = await api(`/api/reports?from=${first}&to=${last}`);
  const stat = (value, label, extra) => el("div", { class: "stat" }, el("strong", {}, value), el("span", {}, label), extra && el("small", {}, extra));
  const percent = (value) => (value === null || value === undefined ? "–" : `${Math.round(value * 100)}%`);
  const change = (now, before) => {
    if (!report.previous || before === 0) return null;
    const diff = Math.round(((now - before) / before) * 100);
    return diff === 0 ? t("igual que antes") : diff > 0 ? t("+{0}% que antes", diff) : t("{0}% que antes", diff);
  };
  const goal = report.month_goal;
  show(
    ...head,
    el("div", { class: "day-nav no-print" },
      el("a", { class: "btn secondary small-btn", href: `/panel/reportes?mes=${shift(-1)}`, "aria-label": t("Mes anterior") }, "‹"),
      el("a", { class: "btn secondary small-btn", href: "/panel/reportes" }, t("Este mes")),
      el("a", { class: "btn secondary small-btn", href: `/panel/reportes?mes=${shift(1)}`, "aria-label": t("Mes siguiente") }, "›")),
    el("h2", { class: "agenda-day" }, monthName.charAt(0).toUpperCase() + monthName.slice(1)),
    el("div", { class: "agenda-summary report" },
      stat(money(report.revenue_minor, report.currency), t("ingresos"), report.previous && change(report.revenue_minor, report.previous.revenue_minor)),
      stat(String(report.completed), t("atendidos"), report.previous && change(report.completed, report.previous.completed)),
      stat(String(report.bookings), t("turnos")),
      stat(percent(report.no_show_rate), t("faltas")),
      stat(percent(report.occupancy), t("ocupación")),
      stat(String(report.new_customers), t("clientes nuevos")),
      report.year_ago && stat(money(report.year_ago.revenue_minor, report.currency), t("hace un año"), report.year_ago.revenue_minor > 0 ? t("{0}% este año", Math.round((report.revenue_minor / report.year_ago.revenue_minor) * 100)) : null),
      (report.online_revenue_minor > 0 && report.panel_revenue_minor > 0) && stat(money(report.online_revenue_minor, report.currency), t("de turnos online"), t("{0} de los cargados en el panel", money(report.panel_revenue_minor, report.currency))),
      report.average_days_between_visits !== null && report.average_days_between_visits !== undefined && stat(t("{0} días", Math.round(report.average_days_between_visits)), t("entre visitas, en promedio")),
      report.repeat_customers > 0 && stat(String(report.repeat_customers), t("vinieron más de una vez")),
      report.average_ticket_minor !== null && report.average_ticket_minor !== undefined && stat(money(report.average_ticket_minor, report.currency), t("ticket promedio")),
      report.average_lead_hours !== null && report.average_lead_hours !== undefined && stat(leadText(report.average_lead_hours), t("reservan con anticipación")),
      stat(String(report.late_cancellations || 0), t("cancelados a último momento"), t("menos de 24 h antes")),
      report.discounts_minor > 0 && stat(money(report.discounts_minor, report.currency), t("en descuentos"), t("cupones, pago total y precios cambiados")),
      (report.cancelled_by_customer > 0 || report.cancelled_by_business > 0) && stat(String(report.cancelled_by_customer || 0), t("cancelaron los clientes"), t("{0} canceló el negocio", report.cancelled_by_business || 0)),
      report.referrals > 0 && stat(String(report.referrals), t("vinieron invitados"), t("con el código de un cliente")),
      (report.first_visit_revenue_minor > 0 || report.returning_revenue_minor > 0) && stat(money(report.returning_revenue_minor, report.currency), t("de clientes que vuelven"), t("{0} de primeras visitas", money(report.first_visit_revenue_minor, report.currency)))),
    sourceBlock(report),
    weekdayBars(report.weekdays),
    dayBars(report.days, report.currency),
    report.expense_budget && el("div", { class: `card goal budget${report.expense_budget.expenses_minor > report.expense_budget.budget_minor ? " over" : ""}` },
      el("div", { class: "row between" }, el("strong", {}, t("Presupuesto de gastos")), el("span", {}, `${money(report.expense_budget.expenses_minor, report.currency)} / ${money(report.expense_budget.budget_minor, report.currency)}`)),
      el("div", { class: "bar", role: "progressbar", "aria-valuemin": "0", "aria-valuemax": "100", "aria-valuenow": String(Math.min(100, Math.round((report.expense_budget.expenses_minor / report.expense_budget.budget_minor) * 100))) },
        el("span", { style: `width: ${Math.min(100, Math.round((report.expense_budget.expenses_minor / report.expense_budget.budget_minor) * 100))}%` }))),
    goal && goal.goal_minor > 0 && el("div", { class: "card goal" },
      el("div", { class: "row between" }, el("strong", {}, t("Meta del mes")), el("span", {}, `${money(goal.revenue_minor, report.currency)} / ${money(goal.goal_minor, report.currency)}`)),
      el("div", { class: "bar", role: "progressbar", "aria-valuemin": "0", "aria-valuemax": "100", "aria-valuenow": String(Math.min(100, Math.round((goal.revenue_minor / goal.goal_minor) * 100))) },
        el("span", { style: `width: ${Math.min(100, Math.round((goal.revenue_minor / goal.goal_minor) * 100))}%` }))),
    el("p", { class: "no-print" }, el("button", { class: "btn secondary small-btn report-csv", type: "button", onclick: () => downloadReport(report, month) }, t("Bajar este resumen (CSV)")), " ", el("a", {
      class: "btn secondary small-btn", target: "_blank", rel: "noopener",
      href: `/api/bookings/export.csv?from=${encodeURIComponent(zonedInstant(first, "00:00", business.timezone))}&to=${encodeURIComponent(zonedInstant(shiftDay(last, 1), "00:00", business.timezone))}`,
    }, t("Bajar los turnos del mes (CSV)"))),
    report.services.length > 0 && el("h2", {}, t("Servicios")),
    report.services.length > 0 && el("div", { class: "card table-card" }, el("table", {},
      el("thead", {}, el("tr", {}, el("th", {}, t("Servicio")), el("th", {}, t("Turnos")), el("th", {}, t("Atendidos")), el("th", {}, t("Cancelados")), el("th", {}, t("No vinieron")), el("th", {}, t("Ingresos")), el("th", {}, t("Ticket")), el("th", {}, t("Nuevos")), el("th", {}, t("Estrellas")))),
      el("tbody", {}, report.services.map((s) => el("tr", {}, el("td", {}, s.name), el("td", {}, String(s.bookings)), el("td", {}, String(s.completed)), el("td", {}, String(s.cancelled || 0)), el("td", {}, String(s.no_shows || 0)), el("td", {}, money(s.revenue_minor, report.currency)), el("td", {}, s.average_ticket_minor ? money(s.average_ticket_minor, report.currency) : "–"), el("td", {}, String(s.new_customers || 0)), el("td", {}, s.rating_average === null || s.rating_average === undefined ? "–" : `${s.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })} ★`)))))),
    yearBlock(Number(month.slice(0, 4)), report.currency),
    reportTable(t("Motivos de cancelación"), (report.cancel_reasons || []).map((r) => [r.reason || t("Sin motivo"), String(r.count)])),
    reportTable(t("Por link de origen"), (report.refs || []).map((r) => [r.reason, String(r.count)])),
    reportTable(t("Cómo los conocieron"), (report.heard_from || []).map((r) => [t(HEARD_FROM[r.reason] || r.reason), String(r.count)])),
    reportTable(t("Los que más faltaron"), (report.top_no_shows || []).map((r) => [el("a", { href: `/panel/clientes/${r.customer_id}` }, r.name), String(r.no_shows)])),
    reportTable(t("Productos vendidos"), (report.products || []).map((p) => [p.name, t("{0} unidades", p.quantity), money(p.revenue_minor, report.currency) + (p.margin_minor !== null && p.margin_minor !== undefined ? t(" · ganancia {0}", money(p.margin_minor, report.currency)) : "")])),
    reportTable(t("Ventas de gift cards y bonos"), [
      report.gift_cards_sold_minor > 0 && [t("Gift cards vendidas"), money(report.gift_cards_sold_minor, report.currency)],
      report.gift_cards_used_minor > 0 && [t("Pagado con gift cards"), money(report.gift_cards_used_minor, report.currency)],
      report.packages_sold > 0 && [t("Bonos vendidos"), t("{0} por {1}", report.packages_sold, money(report.packages_minor, report.currency))],
    ].filter(Boolean)),
    reportTable(t("Cupones usados"), (report.coupons || []).map((c) => [c.reason, t("{0} turnos", c.count)])),
    (report.weekday_revenue || []).some((v) => v > 0) && reportTable(t("Ingresos por día de la semana"), report.weekday_revenue.map((v, d) => [weekdayNames([d]), money(v, report.currency)])),
    reportTable(t("Productos por categoría"), (report.product_categories || []).map((r) => [r.category || t("Sin categoría"), t("{0} unidades", r.quantity), money(r.revenue_minor, report.currency)])),
    reportTable(t("Clientes por etiqueta"), (report.tags || []).map((r) => [`# ${r.reason}`, t("{0} clientes", r.count)])),
    reportTable(t("Por obra social"), (report.insurances || []).map((r) => [r.reason, t("{0} clientes", r.count)])),
    reportTable(t("Gastos por categoría"), (report.expense_categories || []).map((c) => [c.category, money(c.amount_minor, report.currency)])),
    reportTable(t("Cobros por medio de pago"), (report.methods || []).map((m) => [capital(t(METHODS[m.method] || m.method)), t("{0} cobros", m.count), money(m.amount_minor, report.currency) + (m.tip_minor ? t(" + {0} de propina", money(m.tip_minor, report.currency)) : "")])),
    hourGrid(report.hour_grid || []),
    reportTable(t("Por profesional"), (report.resources || []).map((r) => [r.name, t("{0} turnos", r.bookings) + (r.no_shows ? t(" · {0} no vinieron", r.no_shows) : "") + (r.cancelled ? t(" · {0} cancelados", r.cancelled) : "") + (r.revenue_per_hour_minor ? t(" · {0} por hora", money(r.revenue_per_hour_minor, report.currency)) : "") + (r.goal_minor > 0 ? t(" · {0}% de su meta", Math.round((r.revenue_minor / r.goal_minor) * 100)) : "") + (r.new_customers ? t(" · {0} nuevos", r.new_customers) : "") + (r.tips_minor ? t(" · {0} de propinas", money(r.tips_minor, report.currency)) : "") + (r.no_show_rate ? t(" · {0}% de faltas", Math.round(r.no_show_rate * 100)) : ""), r.occupancy === null ? "–" : `${Math.round(r.occupancy * 100)}%`, money(r.revenue_minor, report.currency) + (r.attended_minutes ? t(" · {0} atendiendo", hoursText(r.attended_minutes)) : "")
        + (r.customers ? t(" · {0} clientes", r.customers) : "") + (r.average_ticket_minor ? t(" · ticket {0}", money(r.average_ticket_minor, report.currency)) : ""),
      r.rating_average === null || r.rating_average === undefined ? "–" : `${r.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })} ★ (${r.reviews})`])),
    reportExtrasBlock(report, month),
    clubReportsBlock(report.currency, month),
    report.top_customers.length > 0 && el("h2", {}, t("Mejores clientes")),
    report.top_customers.length > 0 && el("div", { class: "card table-card" }, el("table", {},
      el("tbody", {}, report.top_customers.map((c) => el("tr", {}, el("td", {}, c.name), el("td", {}, t("{0} visitas", c.visits)), el("td", {}, money(c.spent_minor, report.currency))))))),
  );
  document.body.classList.add("wide");
}

async function panelBusinessPage() {
  let me;
  try {
    me = await api("/api/auth/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return panelLogin();
    throw error;
  }
  let business = await api("/api/business");
  const servicesList = await api("/api/services").catch(() => []);
  const zone = business.timezone;
  const head = [el("div", { class: "panel-head" }, el("h1", {}, business.name)), panelTabs("negocio", me.role === "owner")];
  if (me.role !== "owner") return show(...head, el("p", { class: "notice" }, t("Estos datos los cambia el dueño del negocio.")));
  const saving = async (button, work, done) => {
    button.classList.add("busy");
    try {
      await work();
      toast(done);
    } catch (error) {
      toast(message(error));
    } finally {
      button.classList.remove("busy");
    }
  };
  // Online bookings on or paused for a while (holidays, a full week).
  const takes = el("input", { type: "checkbox", role: "switch", "aria-label": t("Tomar reservas online") });
  takes.checked = !business.online_paused;
  const pauseState = el("p", { class: "small muted pause-state" });
  const pauseUntil = el("input", { type: "date", min: localDay(new Date(), business.timezone), "aria-label": t("Pausar hasta (opcional)") });
  const untilField = el("label", { class: "pause-until" }, t("Pausar hasta (opcional)"), pauseUntil, el("small", { class: "field-hint block" }, t("Al día siguiente se abren solas. Vacío: hasta que las abras vos.")));
  const drawPause = () => {
    pauseState.textContent = business.online_paused
      ? (business.online_paused_until
        ? t("Pausadas hasta el {0}: tu página lo avisa y al día siguiente se abren solas. Vos seguís cargando turnos desde el panel o la app.", longDay(business.online_paused_until))
        : t("Pausadas: tu página lo avisa y nadie puede reservar online. Vos seguís cargando turnos desde el panel o la app."))
      : t("Abiertas: los clientes reservan solos desde tu página.");
    untilField.hidden = business.online_paused;
  };
  drawPause();
  takes.addEventListener("change", async () => {
    takes.disabled = true;
    try {
      const change = { online_paused: !takes.checked };
      if (!takes.checked && pauseUntil.value) change.online_paused_until = pauseUntil.value;
      business = await api("/api/business", change, "PATCH");
      toast(business.online_paused ? t("Reservas online pausadas") : t("Reservas online abiertas"));
    } catch (error) {
      takes.checked = !business.online_paused;
      toast(message(error));
    } finally {
      takes.disabled = false;
      drawPause();
    }
  });
  // The notice at the top of the page.
  const notice = el("textarea", { rows: 2, maxlength: 300, "aria-label": t("Aviso en tu página") });
  notice.value = business.announcement || "";
  const saveNotice = el("button", { class: "btn small-btn", type: "button", onclick: () => saving(saveNotice, async () => {
    business = await api("/api/business", { announcement: notice.value.trim() }, "PATCH");
  }, t("Aviso guardado")) }, t("Guardar aviso"));
  // How the business uses its customers' data, for its page.
  const privacy = el("textarea", { rows: 4, maxlength: 3000, "aria-label": t("Política de privacidad") });
  privacy.value = business.privacy_policy || "";
  // Phrases the team taps to add to a booking's internal note.
  const phrases = el("textarea", { rows: 4, maxlength: 1600, placeholder: t("Una por línea, por ejemplo: Pagó con transferencia"), "aria-label": t("Frases para la nota interna") });
  phrases.value = (business.note_templates || []).join("\n");
  const savePhrases = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const list = phrases.value.split("\n").map((line) => line.trim().slice(0, 120)).filter(Boolean);
    if (list.length > 12) return toast(t("Hasta 12 frases."));
    saving(savePhrases, async () => {
      business = await api("/api/business", { note_templates: list }, "PATCH");
    }, t("Frases guardadas"));
  } }, t("Guardar frases"));
  const savePrivacy = el("button", { class: "btn small-btn", type: "button", onclick: () => saving(savePrivacy, async () => {
    business = await api("/api/business", { privacy_policy: privacy.value.trim() }, "PATCH");
  }, t("Política guardada")) }, t("Guardar política"));
  // Questions and answers.
  const faqList = el("div", { class: "faq-edit" });
  const faqRow = (item = { question: "", answer: "" }) => {
    const question = el("input", { maxlength: 200, value: item.question, placeholder: t("Pregunta"), "aria-label": t("Pregunta") });
    const answer = el("textarea", { rows: 2, maxlength: 1000, placeholder: t("Respuesta"), "aria-label": t("Respuesta") });
    answer.value = item.answer;
    const row = el("div", { class: "card faq-row" }, question, answer,
      el("button", { class: "btn secondary small-btn", type: "button", onclick: () => row.remove() }, t("Quitar")));
    return row;
  };
  (business.faq || []).forEach((item) => faqList.append(faqRow(item)));
  const addFaq = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => {
    if (faqList.children.length >= 15) return toast(t("Hasta 15 preguntas."));
    faqList.append(faqRow());
  } }, t("Agregar pregunta"));
  const saveFaq = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const items = [...faqList.querySelectorAll(".faq-row")].map((row) => ({
      question: row.querySelector("input").value.trim(),
      answer: row.querySelector("textarea").value.trim(),
    })).filter((item) => item.question || item.answer);
    if (items.some((item) => !item.question || !item.answer)) return toast(t("Cada pregunta necesita su respuesta."));
    saving(saveFaq, async () => { business = await api("/api/business", { faq: items }, "PATCH"); }, t("Preguntas guardadas"));
  } }, t("Guardar preguntas"));
  // Days closed.
  const closures = el("ul", { class: "closure-list" });
  const drawClosures = async () => {
    const list = await api("/api/business/closures");
    const upcoming = list.filter((c) => new Date(c.ends_at) > new Date());
    closures.replaceChildren(...(upcoming.length ? upcoming.map((c) => el("li", { class: "card closure-item" },
      el("span", {}, closureText(c, zone)),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        await saving(event.currentTarget, () => api(`/api/business/closures/${c.id}`, undefined, "DELETE"), t("Cierre quitado"));
        drawClosures().catch(failed);
      } }, t("Quitar")))) : [el("li", { class: "small muted" }, t("No hay cierres cargados."))]));
  };
  const today = localDay(new Date(), zone);
  const from = el("input", { type: "date", value: today, min: today, "aria-label": t("Desde") });
  const to = el("input", { type: "date", value: today, min: today, "aria-label": t("Hasta") });
  const reason = el("input", { maxlength: 120, placeholder: t("Motivo (opcional)"), "aria-label": t("Motivo") });
  const addClosure = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (!from.value || !to.value || to.value < from.value) return toast(t("Revisá las fechas."));
    await saving(addClosure, () => api("/api/business/closures", {
      starts_at: zonedInstant(from.value, "00:00", zone),
      ends_at: zonedInstant(shiftDay(to.value, 1), "00:00", zone),
      reason: reason.value.trim(),
    }), t("Cierre guardado"));
    reason.value = "";
    drawClosures().catch(failed);
  } }, t("Agregar cierre"));
  // Services: price, online and on or off.
  const services = el("div", { class: "service-edit" });
  const drawServices = async () => {
    const list = await api("/api/services");
    services.replaceChildren(...list.map((service) => {
      const price = el("input", { type: "number", min: 0, step: "1", value: String(service.price_minor / 100), "aria-label": t("Precio de {0}", service.name) });
      const online = el("input", { type: "checkbox" });
      online.checked = service.online;
      const active = el("input", { type: "checkbox" });
      active.checked = service.is_active;
      const save = el("button", { class: "btn small-btn", type: "button", onclick: () => {
        const minor = Math.round(Number(price.value) * 100);
        if (!Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
        saving(save, () => api(`/api/services/${service.id}`, { price_minor: minor, online: online.checked, is_active: active.checked }, "PATCH"), t("{0} guardado", service.name));
      } }, t("Guardar"));
      return el("div", { class: "card service-row", "data-service": service.id },
        el("div", { class: "row between" }, el("strong", {}, service.name), el("span", { class: "small muted" }, t("{0} min", service.duration_minutes))),
        el("div", { class: "service-fields" },
          el("label", {}, t("Precio"), price),
          el("label", { class: "check small" }, online, t(" Se reserva online")),
          el("label", { class: "check small" }, active, t(" Activo")),
          save));
    }));
  };
  show(
    ...head,
    el("section", { class: "card settings-block pause-block" },
      el("div", { class: "row between" }, el("h2", {}, t("Reservas online")), el("label", { class: "switch" }, takes, el("span", { "aria-hidden": "true" }))),
      pauseState, untilField),
    businessProfileBlock(business, (saved) => { business = saved; }),
    businessRulesBlock(business, (saved) => { business = saved; }),
    agendaRulesBlock(business, (saved) => { business = saved; }),
    pageExtrasBlock(Object.assign(business, { services_list: servicesList }), (saved) => { business = saved; }),
    holidaysBlock(business),
    queueSettingsBlock(business, (saved) => { business = saved; }),
    el("section", { class: "card settings-block export-block" },
      el("h2", {}, t("Tus datos")),
      el("p", { class: "small muted" }, t("Un archivo con todo lo que guarda Turnos de tu negocio: servicios, equipo, clientes, turnos, gastos y productos.")),
      el("a", { class: "btn secondary small-btn", href: "/api/business/export.json", download: "" }, t("Bajar todos los datos (JSON)"))),
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Aviso en tu página")),
      el("p", { class: "small muted" }, t("Se ve arriba de todo, por ejemplo por feriados o una dirección nueva. Vacío no muestra nada.")),
      notice, el("div", { class: "agenda-actions" }, saveNotice)),
    el("section", { class: "card settings-block phrases-block" },
      el("h2", {}, t("Frases para la nota interna")),
      el("p", { class: "small muted" }, t("Aparecen como botones en la nota de cada turno, para no escribir siempre lo mismo.")),
      phrases, el("div", { class: "agenda-actions" }, savePhrases)),
    el("section", { class: "card settings-block privacy-block" },
      el("h2", {}, t("Política de privacidad")),
      el("p", { class: "small muted" }, t("Con tus palabras: para qué usás el nombre y el teléfono de tus clientes. Tu página la muestra en su propia sección. Vacío no muestra nada.")),
      privacy, el("div", { class: "agenda-actions" }, savePrivacy, business.privacy_policy && el("a", { class: "btn secondary small-btn", href: `/${business.slug}/privacidad`, target: "_blank", rel: "noopener" }, t("Ver")))),
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Preguntas frecuentes")),
      el("p", { class: "small muted" }, t("Lo que los clientes suelen preguntar, con tu respuesta.")),
      faqList, el("div", { class: "agenda-actions" }, addFaq, saveFaq)),
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Servicios")),
      el("p", { class: "small muted" }, t("Cambiá el precio o apagá un servicio sin abrir la app. El resto se edita en la app.")),
      services),
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Días cerrado")),
      el("p", { class: "small muted" }, t("Nadie puede reservar esos días, y tu página lo avisa.")),
      closures,
      el("div", { class: "grid-2" }, el("label", {}, t("Desde"), from), el("label", {}, t("Hasta"), to)),
      el("label", {}, t("Motivo"), reason),
      el("div", { class: "agenda-actions" }, addClosure)),
  );
  // Simple mode keeps online booking, the business's details and its days closed in view.
  [...app.querySelectorAll(":scope > section.settings-block")].forEach((block, i, all) => {
    if (!block.matches(".pause-block, .profile-block") && i !== all.length - 1) block.classList.add("adv-block");
  });
  document.body.classList.add("wide");
  await Promise.all([drawClosures(), drawServices()]);
}

function bookingDetails(booking, owner = false) {
  const currency = booking.currency;
  const note = el("textarea", { rows: 2, maxlength: 1000, "aria-label": t("Nota interna") });
  note.value = booking.staff_note || "";
  const save = el("button", { class: "btn secondary small-btn", type: "button", onclick: async () => {
    save.classList.add("busy");
    try {
      await api(`/api/bookings/${booking.id}/staff-note`, { note: note.value.trim() }, "PUT");
      toast(t("Nota guardada"));
    } catch (error) {
      toast(message(error));
    } finally {
      save.classList.remove("busy");
    }
  } }, t("Guardar nota"));
  const resend = ACTIVE.includes(booking.status) && el("button", { class: "btn secondary small-btn resend-btn", type: "button", onclick: async () => {
    resend.classList.add("busy");
    try {
      await api(`/api/bookings/${booking.id}/resend`, {});
      toast(t("Le reenviamos los datos del turno (simulado)"));
    } catch (error) {
      toast(message(error));
    } finally {
      resend.classList.remove("busy");
    }
  } }, t("Reenviar confirmación"));
  const labelBox = el("input", { maxlength: 160, value: (booking.labels || []).join(", "), placeholder: t("primera sesión, control"), "aria-label": t("Etiquetas del turno") });
  const saveLabels = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => {
    const labels = [...new Set(labelBox.value.split(",").map((x) => x.trim().slice(0, 30)).filter(Boolean))];
    if (labels.length > 5) return toast(t("Hasta 5 etiquetas."));
    busyDo(saveLabels, () => api(`/api/bookings/${booking.id}/labels`, { labels }, "PUT"), t("Etiquetas guardadas"));
  } }, t("Guardar etiquetas"));
  const changePrice = owner && el("button", { class: "btn secondary small-btn change-price", type: "button", onclick: () => {
    const typed = window.prompt(t("Nuevo precio de este turno:"), String(booking.price_minor / 100));
    if (typed === null) return;
    const price = Math.round(Number(typed.replace(",", ".")) * 100);
    if (!Number.isFinite(price) || price < 0) return toast(t("Revisá el precio."));
    const reason = window.prompt(t("Motivo (queda en la nota del equipo, opcional):"), "") || "";
    busyDo(changePrice, () => api(`/api/bookings/${booking.id}/price`, { price_minor: price, reason: reason.trim() }, "PUT"), t("Precio cambiado"));
  } }, t("Cambiar precio"));
  const flag = el("button", { class: "btn secondary small-btn flag-btn", type: "button", onclick: async () => {
    if (await busyDo(flag, () => api(`/api/bookings/${booking.id}/flag`, { flagged: !booking.flagged }, "PUT"), booking.flagged ? t("Marca quitada") : t("Turno marcado"))) route();
  } }, booking.flagged ? t("Quitar marca") : `★ ${t("Marcar")}`);
  const changeLength = ACTIVE.includes(booking.status) && el("button", { class: "btn secondary small-btn change-length", type: "button", onclick: () => {
    const now = Math.round((new Date(booking.ends_at) - new Date(booking.starts_at)) / 60000);
    const typed = window.prompt(t("¿Cuántos minutos dura este turno?"), String(now));
    if (typed === null) return;
    const minutes = Math.round(Number(typed));
    if (!Number.isFinite(minutes) || minutes < 5 || minutes > 1440) return toast(t("Entre 5 y 1440 minutos."));
    busyDo(changeLength, () => api(`/api/bookings/${booking.id}/duration`, { minutes }, "PUT"), t("Duración cambiada"));
  } }, t("Cambiar duración"));
  const proposeAt = el("input", { type: "datetime-local", "aria-label": t("Otro horario para proponer") });
  const propose = ACTIVE.includes(booking.status) && el("button", { class: "btn secondary small-btn propose-time", type: "button", onclick: () => {
    if (!proposeAt.value) return toast(t("Elegí el día y la hora."));
    const [isoDay, hhmm] = proposeAt.value.split("T");
    busyDo(propose, () => api(`/api/bookings/${booking.id}/propose`, { starts_at: zonedInstant(isoDay, hhmm, PANEL_ZONE) }), t("Le propusimos el horario (simulado)"));
  } }, t("Proponer otro horario"));
  const lines = [
    booking.code && el("li", {}, t("Código: "), el("span", { class: "booking-code" }, booking.code)),
    booking.customer.document && el("li", {}, t("DNI: {0}", booking.customer.document)),
    booking.customer.emergency_contact && el("li", {}, t("Emergencia: {0}", booking.customer.emergency_contact)),
    booking.proposed_starts_at && el("li", { class: "proposed" }, t("Propuesto: {0}, esperando respuesta", longWhen(booking.proposed_starts_at, PANEL_ZONE))),
    booking.credit_minor > 0 && el("li", {}, t("Pagado con saldo a favor: {0}", money(booking.credit_minor, currency))),
    el("li", {}, t("Precio: {0}", money(booking.price_minor + (booking.adjustment_minor || 0), currency))),
    booking.deposit_minor > 0 && el("li", {}, booking.deposit_paid ? t("Seña pagada: {0}", money(booking.deposit_minor, currency)) : t("Seña: {0}", money(booking.deposit_minor, currency))),
    booking.counter_paid_minor > 0 && el("li", {}, t("Cobrado en el local: {0}", money(booking.counter_paid_minor, currency))),
    booking.coupon_code && el("li", {}, t("Cupón: {0}", booking.coupon_code)),
    booking.seats > 1 && el("li", {}, t("{0} personas", booking.seats)),
    ...(booking.extras || []).map((extra) => el("li", {}, t("Extra: {0} (+{1})", extra.name, money(extra.price_minor, currency)))),
    ...(booking.answers || []).map((answer) => el("li", {}, `${answer.question} ${answer.answer || "–"}`)),
    booking.cancel_reason && el("li", {}, t("Motivo: {0}", booking.cancel_reason)),
  ].filter(Boolean);
  // The business's own phrases, one tap to add to the note.
  const chips = el("div", { class: "chips note-templates", hidden: true });
  keptApi("/api/business", 60_000).then((business) => {
    const phrases = business.note_templates || [];
    if (!phrases.length) return;
    chips.replaceChildren(...phrases.map((phrase) => el("button", { class: "chip", type: "button", onclick: () => {
      note.value = note.value.trim() ? `${note.value.trim()}\n${phrase}` : phrase;
      note.focus();
    } }, phrase)));
    chips.hidden = false;
  }).catch(() => {});
  return el("details", { class: "booking-details no-print" },
    el("summary", {}, t("Detalles y nota interna")),
    el("ul", { class: "small plain" }, lines),
    el("label", {}, t("Etiquetas del turno (separadas por coma, no las ve el cliente)"), labelBox),
    saveLabels,
    el("label", {}, t("Nota interna (no la ve el cliente)"), note),
    PANEL_QUICK_NOTES.length > 0 && el("div", { class: "row quick-notes" }, PANEL_QUICK_NOTES.map((phrase) => el("button", { class: "chip", type: "button", onclick: () => {
      note.value = [note.value.trim(), phrase].filter(Boolean).join(". ").slice(0, 1000);
      note.focus();
    } }, phrase))),
    chips,
    el("div", { class: "btn-row" }, save, resend, changePrice, changeLength, flag),
    propose && el("div", { class: "row propose-row" }, proposeAt, propose));
}

// The tags already in use, as chips that add themselves to the box.
// The team's specialties as chips that leave only who does that one.
function specialtyChips(team) {
  const all = [...new Set(team.flatMap((m) => m.specialties || []))].sort();
  if (all.length < 2) return null;
  let on = null;
  const row = el("div", { class: "filters specialty-filter", role: "group", "aria-label": t("Especialidades") });
  const draw = () => {
    row.replaceChildren(...all.map((s) => el("button", { type: "button", class: `chip${on === s ? " on" : ""}`, "aria-pressed": String(on === s), onclick: () => {
      on = on === s ? null : s;
      draw();
      document.querySelectorAll(".team-member").forEach((card) => { card.hidden = on !== null && !card.dataset.specialties.split("|").includes(on.toLowerCase()); });
    } }, s)));
  };
  draw();
  return row;
}

function daysAgo(iso) {
  const days = Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 86_400_000));
  return days === 0 ? t("hoy") : days === 1 ? t("hace 1 día") : t("hace {0} días", days);
}

function tagHints(box) {
  const holder = el("div", { class: "tags tag-hints no-print" });
  api("/api/customers/tags").then((used) => {
    const add = (tag) => {
      const now = box.value.split(",").map((x) => x.trim()).filter(Boolean);
      if (!now.includes(tag)) box.value = [...now, tag].join(", ");
    };
    holder.replaceChildren(...used.slice(0, 12).map((u) => el("button", { type: "button", class: "chip small", onclick: () => add(u.reason) }, `+ ${u.reason}`)));
  }).catch(() => {});
  return holder;
}

function customerEditor(customer, onSaved) {
  const notes = el("textarea", { rows: 3, maxlength: 1000 });
  notes.value = customer.notes || "";
  const alert = el("input", { maxlength: 200, value: customer.alert || "" });
  const tags = el("input", { maxlength: 300, value: customer.tags.join(", "), placeholder: t("frecuente, vip") });
  const trusted = el("input", { type: "checkbox" });
  trusted.checked = customer.trusted;
  const blocked = el("input", { type: "checkbox" });
  blocked.checked = customer.blocked;
  const archivedBox = el("input", { type: "checkbox" });
  archivedBox.checked = Boolean(customer.archived);
  const quiet = el("input", { type: "checkbox" });
  quiet.checked = Boolean(customer.no_messages);
  const insurance = el("input", { maxlength: 120, value: customer.insurance || "", placeholder: t("Obra social y número") });
  const emergencyBox = el("input", { maxlength: 160, value: customer.emergency_contact || "", placeholder: t("Nombre y teléfono") });
  const nickname = el("input", { maxlength: 60, value: customer.preferred_name || "", placeholder: t("Anita") });
  const publicNote = el("textarea", { rows: 2, maxlength: 300, placeholder: t("Traé tus estudios"), "aria-label": t("Nota para el cliente") });
  publicNote.value = customer.public_note || "";
  const companyBox = el("input", { maxlength: 120, value: customer.company || "", placeholder: t("Opcional"), "aria-label": t("Empresa") });
  const homeAddress = el("input", { maxlength: 300, value: customer.address || "", placeholder: t("Calle, número y piso"), "aria-label": t("Dirección") });
  const blockedWhy = el("input", { maxlength: 120, value: customer.blocked_reason || "", placeholder: t("Por qué (solo el equipo)") });
  const reach = el("select", { "aria-label": t("Prefiere que lo contacten por") },
    [["", t("Cualquier medio")], ["whatsapp", "WhatsApp"], ["llamada", t("Llamada")], ["email", "Email"], ["sms", "SMS"]].map(([value, label]) => el("option", { value, selected: (customer.contact_preference || "") === value }, label)));
  const usual = el("select", { "aria-label": t("Profesional de siempre") }, el("option", { value: "0" }, t("Cualquiera")));
  api("/api/resources").then((resources) => resources.forEach((r) => usual.append(el("option", { value: String(r.id), selected: r.id === customer.preferred_resource_id }, r.name)))).catch(() => {});
  const documentNo = el("input", { maxlength: 20, value: customer.document || "", inputmode: "numeric", pattern: "[A-Za-z0-9. \\-]{0,20}" });
  const save = el("button", { class: "btn small-btn", type: "submit" }, t("Guardar"));
  return el("form", { class: "customer-edit", onsubmit: async (event) => {
    event.preventDefault();
    save.classList.add("busy");
    try {
      await api(`/api/customers/${customer.id}`, {
        notes: notes.value.trim(),
        alert: alert.value.trim(),
        tags: [...new Set(tags.value.split(",").map((tag) => tag.trim()).filter(Boolean))].slice(0, 10),
        trusted: trusted.checked,
        blocked: blocked.checked,
        archived: archivedBox.checked,
        no_messages: quiet.checked,
        insurance: insurance.value.trim(),
        document: documentNo.value.trim(),
        emergency_contact: emergencyBox.value.trim(),
        preferred_resource_id: Number(usual.value),
        blocked_reason: blockedWhy.value.trim(),
        preferred_name: nickname.value.trim(),
        address: homeAddress.value.trim(),
        company: companyBox.value.trim(),
        public_note: publicNote.value.trim(),
        contact_preference: reach.value,
      }, "PATCH");
      toast(t("Cliente guardado"));
      onSaved();
    } catch (error) {
      save.classList.remove("busy");
      toast(message(error));
    }
  } },
    el("label", {}, t("Notas (solo el equipo)"), notes),
    el("label", {}, t("Nota para el cliente"), publicNote, el("small", { class: "field-hint block" }, t("La ve el cliente en todos sus turnos."))),
    el("label", {}, t("Alerta en sus turnos"), alert),
    el("label", {}, t("Etiquetas, separadas por comas"), tags),
    tagHints(tags),
    el("label", { class: "check small" }, trusted, t(" Reserva sin seña")),
    el("label", { class: "check small" }, blocked, t(" No puede reservar online")),
    el("label", { class: "check small" }, archivedBox, t(" Archivado: no aparece en la lista de clientes")),
    el("label", {}, t("Motivo del bloqueo"), blockedWhy),
    el("label", {}, t("Prefiere que lo contacten por"), reach),
    el("label", { class: "check small" }, quiet, t(" No quiere recibir mensajes")),
    el("label", {}, t("Obra social o prepaga"), insurance),
    el("label", {}, t("DNI o documento"), documentNo),
    el("label", {}, t("Contacto de emergencia"), emergencyBox),
    el("label", {}, t("Cómo le gusta que lo llamen"), nickname),
    el("label", {}, t("Empresa"), companyBox),
    el("label", {}, t("Dirección"), homeAddress, el("small", { class: "field-hint block" }, t("Se guarda sola cuando reserva un servicio a domicilio."))),
    el("label", {}, t("Profesional de siempre"), usual, el("small", { class: "field-hint block" }, t("Si reserva online sin elegir, le toca a quien elijas cuando está libre."))),
    el("div", { class: "agenda-actions" }, save,
      el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => event.currentTarget.closest(".customer-edit").remove() }, t("Cancelar")),
      el("button", { class: "btn danger small-btn cancel-upcoming", type: "button", onclick: async (event) => {
        const reason = window.prompt(t("¿Cancelar todos los próximos turnos de {0}? A cada uno le llega el aviso (simulado). Motivo:", customer.name), "");
        if (reason === null) return;
        const button = event.currentTarget;
        button.classList.add("busy");
        try {
          const done = await api(`/api/customers/${customer.id}/cancel-upcoming`, { reason: reason.trim() });
          toast(done.cancelled === 1 ? t("Se canceló 1 turno") : t("Se cancelaron {0} turnos", done.cancelled));
          onSaved();
        } catch (error) {
          button.classList.remove("busy");
          toast(message(error));
        }
      } }, t("Cancelar sus próximos turnos"))));
}

async function panelSession() {
  try {
    const me = await api("/api/auth/me");
    const business = await api("/api/business");
    FREQUENT.visits = business.frequent_visits || 0;
    FREQUENT.tips = business.tip_percents || [];
    idleLogout(business.idle_logout_minutes || 0);
    panelSearch.zone = business.timezone;
    return { me, business, owner: me.role === "owner" };
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      panelLogin();
      return null;
    }
    throw error;
  }
}

function capital(text) {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

async function busyDo(button, work, done) {
  button.classList.add("busy");
  try {
    await work();
    if (done) toast(done);
    return true;
  } catch (error) {
    toast(message(error));
    return false;
  } finally {
    button.classList.remove("busy");
  }
}

async function panelCashPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const today = localDay(new Date(), zone);
  const asked = new URLSearchParams(location.search).get("dia");
  const day = /^\d{4}-\d{2}-\d{2}$/.test(asked || "") ? asked : today;
  const [cash, products, team] = await Promise.all([api(`/api/cash?day=${day}`), api("/api/products"), api("/api/resources").catch(() => [])]);
  const cur = cash.currency;
  // The owner can move a payment to whoever really did the work.
  const reassign = (p) => owner && team.length > 1 && el("select", { class: "reassign no-print", "aria-label": t("Pasar el cobro a otro profesional"), onchange: async (event) => {
    const select = event.currentTarget;
    try {
      await api(`/api/cash/payments/${p.id}`, { resource_id: Number(select.value) }, "PATCH");
      toast(t("Cobro pasado a {0}", select.selectedOptions[0].textContent));
      route();
    } catch (error) { toast(message(error)); }
  } }, team.map((r) => el("option", { value: r.id, selected: r.id === p.resource_id || null }, r.name)));
  const productNames = new Map(products.map((p) => [p.id, p.name]));
  const names = new Map(cash.resources.map((r) => [r.resource_id, r.name]));
  const stat = (value, label, tone) => el("div", { class: `stat${tone ? ` ${tone}` : ""}` }, el("strong", {}, value), el("span", {}, label));
  const method = (key) => t(capital(METHODS[key] || key));
  // A day's expense, with what it was for and how it was paid.
  const category = el("input", { maxlength: 40, list: "expense-categories", placeholder: t("Insumos"), "aria-label": t("Categoría") });
  const description = el("input", { maxlength: 200, placeholder: t("Detalle (opcional)"), "aria-label": t("Detalle") });
  const amount = el("input", { type: "number", min: 1, step: "1", inputmode: "decimal", "aria-label": t("Monto") });
  const how = el("select", { "aria-label": t("Medio de pago") }, ["cash", "transfer", "card", "other"].map((key) => el("option", { value: key }, method(key))));
  const fixed = el("input", { type: "checkbox" });
  const copyFixed = el("button", { class: "btn secondary small-btn copy-fixed", type: "button", onclick: async () => {
    let done = null;
    await busyDo(copyFixed, async () => { done = await api("/api/expenses/copy-fixed", { month: day }); });
    if (!done) return;
    toast(done.copied ? t("Copié {0} gastos fijos del mes pasado", done.copied) : t("Los gastos fijos del mes pasado ya estaban"));
    route();
  } }, t("Copiar los gastos fijos del mes pasado"));
  const addExpense = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const minor = Math.round(Number(amount.value) * 100);
    if (!category.value.trim()) return toast(t("Poné una categoría."));
    if (!Number.isFinite(minor) || minor <= 0) return toast(t("Revisá el monto."));
    const ok = await busyDo(addExpense, () => api("/api/expenses", { day, category: category.value.trim(), description: description.value.trim(), amount_minor: minor, method: how.value, fixed: fixed.checked }), t("Gasto guardado"));
    if (ok) route();
  } }, t("Agregar gasto"));
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("caja", owner),
    el("div", { class: "day-nav no-print" },
      el("a", { class: "btn secondary small-btn", href: `/panel/caja?dia=${shiftDay(day, -1)}`, "aria-label": t("Día anterior") }, "‹"),
      el("a", { class: "btn secondary small-btn", href: "/panel/caja" }, t("Hoy")),
      el("a", { class: "btn secondary small-btn", href: `/panel/caja?dia=${shiftDay(day, 1)}`, "aria-label": t("Día siguiente") }, "›")),
    el("h2", { class: "agenda-day" }, capital(longDay(day))),
    cashClubBlock(day, cash.currency, zone),
    el("div", { class: "agenda-summary report cash-summary" },
      stat(money(cash.total_minor, cur), t("entró en total")),
      stat(money(cash.counter_minor, cur), t("en el local")),
      stat(money(cash.online_minor, cur), t("online")),
      stat(money(cash.tips_minor, cur), t("propinas")),
      stat(money(cash.expenses_minor, cur), t("gastos")),
      stat(money(cash.net_minor, cur), t("resultado"), cash.net_minor < 0 ? "bad" : "good")),
    cash.methods.length > 0 && el("h2", {}, t("Por medio de pago")),
    cash.methods.length > 0 && el("div", { class: "card table-card" }, el("table", {},
      el("thead", {}, el("tr", {}, el("th", {}, t("Medio")), el("th", {}, t("Cobros")), el("th", {}, t("Monto")), el("th", {}, t("Propinas")))),
      el("tbody", {}, cash.methods.map((m) => el("tr", {}, el("td", {}, method(m.method)), el("td", {}, String(m.count)), el("td", {}, money(m.amount_minor, cur)), el("td", {}, money(m.tip_minor, cur))))))),
    cash.resources.length > 1 && el("h2", {}, t("Por profesional")),
    cash.resources.length > 1 && el("div", { class: "card table-card" }, el("table", {},
      el("tbody", {}, cash.resources.map((r) => el("tr", {}, el("td", {}, r.name), el("td", {}, money(r.amount_minor, cur)), el("td", {}, t("{0} de propina", money(r.tip_minor, cur)))))))),
    el("h2", {}, t("Cobros en el local")),
    cash.payments.length === 0
      ? el("p", { class: "small muted" }, t("No hubo cobros en el local este día."))
      : el("ul", { class: "cash-list" }, cash.payments.map((p) => el("li", { class: "card cash-item" },
        el("strong", {}, clock(p.created_at, zone)),
        el("span", {}, [method(p.method), names.get(p.resource_id), p.note].filter(Boolean).join(" · ")),
        el("span", { class: "price" }, money(p.amount_minor, cur), p.tip_minor > 0 && el("small", { class: "per" }, t("+ {0} de propina", money(p.tip_minor, cur)))),
        reassign(p)))),
    el("h2", {}, t("Productos vendidos")),
    (cash.sales || []).length === 0
      ? el("p", { class: "small muted" }, t("No se vendieron productos este día."))
      : el("ul", { class: "cash-list" }, cash.sales.map((x) => el("li", { class: "card cash-item sale" },
        el("strong", {}, clock(x.created_at, zone)),
        el("span", {}, [`${x.quantity} × ${productNames.get(x.product_id) || t("Producto")}`, method(x.method)].join(" · ")),
        el("span", { class: "price" }, money(x.quantity * x.unit_price_minor, cur))))),
    day === today && el("section", { class: "card settings-block no-print sale-block" },
      el("h3", {}, t("Vender un producto")),
      saleBlock(products, cur, method)),
    cashCountBlock(day, cur),
    unpaidBlock(cur, zone),
    el("h2", {}, t("Gastos del día")),
    cash.expenses.length === 0
      ? el("p", { class: "small muted" }, t("No hay gastos cargados este día."))
      : el("ul", { class: "cash-list" }, cash.expenses.map((x) => el("li", { class: "card cash-item expense" },
        el("strong", {}, x.category),
        el("span", {}, [x.description, method(x.method), x.fixed && t("fijo")].filter(Boolean).join(" · ")),
        el("span", { class: "price" }, `− ${money(x.amount_minor, cur)}`),
        owner && el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
          if (await busyDo(event.currentTarget, () => api(`/api/expenses/${x.id}`, undefined, "DELETE"), t("Gasto quitado"))) route();
        } }, t("Quitar"))))),
    owner && el("section", { class: "card settings-block no-print" },
      el("h3", {}, t("Cargar un gasto")),
      el("datalist", { id: "expense-categories" }, [t("Insumos"), t("Alquiler"), t("Servicios"), t("Sueldos"), t("Limpieza"), t("Otros")].map((c) => el("option", { value: c }))),
      el("div", { class: "grid-2" }, el("label", {}, t("Categoría"), category), el("label", {}, t("Monto"), amount)),
      el("div", { class: "grid-2" }, el("label", {}, t("Detalle"), description), el("label", {}, t("Medio de pago"), how)),
      el("label", { class: "check small" }, fixed, t(" Gasto fijo: se repite todos los meses")),
      el("div", { class: "agenda-actions" }, addExpense, copyFixed)),
  );
  document.body.classList.add("wide");
}

async function panelWaitlistPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const list = el("div", { class: "waitlist" });
  const draw = async () => {
    const today = localDay(new Date(), business.timezone);
    const entries = (await api("/api/waitlist")).filter((e) => e.day >= today);
    if (entries.length === 0) {
      list.replaceChildren(el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "🕒"), t("Nadie está esperando un lugar.")));
      return;
    }
    const days = [...new Set(entries.map((e) => e.day))].sort();
    list.replaceChildren(...days.flatMap((d) => [
      el("h3", { class: "category" }, capital(longDay(d))),
      ...entries.filter((e) => e.day === d).map((e) => {
        const digits = e.customer_phone.replace(/\D/g, "");
        const text = t("Hola {0}, se liberó un lugar para {1} el {2}. ¿Lo querés?", e.customer_name.split(" ")[0], e.service_name, longDay(e.day));
        return el("article", { class: "card customer-row" },
          el("span", { class: "avatar sm", "aria-hidden": "true" }, initials(e.customer_name)),
          el("div", { class: "customer-body" },
            el("div", { class: "row between" }, el("strong", {}, e.customer_name),
              e.request && el("span", { class: "tag accent request-tag" }, t("Pide turno sin horario")),
              e.booking_id && el("span", { class: "tag earlier-tag" }, t("Tiene turno y quiere uno antes")),
              e.notified_at && el("span", { class: "tag ok" }, t("Avisado"))),
            e.note && el("p", { class: "small pre" }, e.note),
            el("div", { class: "small muted" }, [e.service_name, e.customer_phone, e.part_of_day === "morning" ? t("Prefiere a la mañana") : e.part_of_day === "afternoon" ? t("Prefiere a la tarde") : ""].filter(Boolean).join(" · ")),
            el("div", { class: "agenda-actions" },
              digits.length >= 8 && el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Avisar por WhatsApp")),
              el("a", { class: "btn secondary small-btn", href: `/panel?dia=${e.day}` }, e.request ? t("Dar turno") : t("Ver el día")),
              el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
                if (await busyDo(event.currentTarget, () => api(`/api/waitlist/${e.id}`, undefined, "DELETE"), t("Quitado de la lista"))) draw().catch(failed);
              } }, t("Quitar")))));
      }),
    ]));
  };
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("espera", owner),
    el("p", { class: "small muted" }, t("Clientes que pidieron que les avises si se libera un lugar. Cuando alguien cancela, les llega un aviso (simulado).")),
    list,
  );
  document.body.classList.add("wide");
  await draw();
}

async function panelReviewsPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const reviews = await api("/api/reviews");
  const shown = reviews.filter((r) => !r.hidden);
  const average = shown.length ? shown.reduce((sum, r) => sum + r.rating, 0) / shown.length : null;
  // By stars, or only those waiting for an answer.
  const filter = { stars: null, unanswered: false, commented: false };
  const list = el("div", { class: "review-list" });
  const drawReviews = () => {
    const picked = reviews.filter((r) => (filter.stars === null || r.rating === filter.stars) && (!filter.unanswered || !r.reply) && (!filter.commented || r.comment));
    list.replaceChildren(...(picked.length ? picked.map(card) : [el("p", { class: "small muted" }, t("No hay reseñas con ese filtro."))]));
  };
  const starChip = (value, label) => el("button", { type: "button", class: `chip${value === null ? " on" : ""}`, "data-stars": value === null ? "" : String(value), onclick: (event) => {
    filter.stars = value;
    reviewFilters.querySelectorAll("[data-stars]").forEach((chip) => chip.classList.toggle("on", chip === event.currentTarget));
    drawReviews();
  } }, label);
  const unanswered = el("button", { type: "button", class: "chip unanswered-chip", onclick: (event) => {
    filter.unanswered = !filter.unanswered;
    event.currentTarget.classList.toggle("on", filter.unanswered);
    drawReviews();
  } }, t("Sin respuesta"));
  const commented = el("button", { type: "button", class: "chip commented-chip", onclick: (event) => {
    filter.commented = !filter.commented;
    event.currentTarget.classList.toggle("on", filter.commented);
    drawReviews();
  } }, t("Con comentario"));
  const reviewFilters = el("div", { class: "filters review-filters", role: "group", "aria-label": t("Filtrar reseñas") },
    starChip(null, t("Todas")), [5, 4, 3, 2, 1].map((n) => starChip(n, "★".repeat(n))), unanswered, commented);
  const card = (review) => {
    const reply = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Tu respuesta, se ve en tu página"), "aria-label": t("Respuesta") });
    reply.value = review.reply || "";
    const save = el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(save, () => api(`/api/reviews/${review.id}`, { reply: reply.value.trim() }, "PATCH"), reply.value.trim() ? t("Respuesta guardada") : t("Respuesta quitada")) }, t("Guardar respuesta"));
    const hide = el("button", { class: "btn secondary small-btn", type: "button", onclick: async () => {
      if (await busyDo(hide, () => api(`/api/reviews/${review.id}`, { hidden: !review.hidden }, "PATCH"), review.hidden ? t("Reseña visible") : t("Reseña oculta"))) route();
    } }, review.hidden ? t("Mostrar") : t("Ocultar"));
    const pin = el("button", { class: "btn secondary small-btn pin-review", type: "button", onclick: async () => {
      if (await busyDo(pin, () => api(`/api/reviews/${review.id}`, { pinned: !review.pinned }, "PATCH"), review.pinned ? t("Ya no está destacada") : t("Reseña destacada"))) route();
    } }, review.pinned ? t("Quitar destacada") : t("Destacar"));
    return el("article", { class: `card review${review.hidden ? " hidden-review" : ""}`, "data-review": review.id },
      el("div", { class: "avatar sm", "aria-hidden": "true" }, initials(review.customer_name)),
      el("div", { class: "body" },
        el("div", { class: "who" }, el("span", {}, review.customer_name), stars(review.rating)),
        el("div", { class: "small muted" }, `${review.service_name} · ${capital(longDay(localDay(new Date(review.created_at), zone)))}`),
        review.hidden && el("span", { class: "tag warn" }, t("Oculta en tu página")),
        review.pinned && el("span", { class: "tag ok" }, t("Destacada: sale primera en tu página")),
        review.comment && el("p", { class: "small" }, review.comment),
        owner ? el("div", { class: "review-reply" }, reply, el("div", { class: "agenda-actions" }, save, hide, !review.hidden && pin))
          : review.reply && el("div", { class: "small reply" }, el("strong", {}, t("Respuesta:")), " ", review.reply)));
  };
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("resenas", owner),
    average !== null && el("div", { class: "agenda-summary report" },
      el("div", { class: "stat" }, el("strong", {}, average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })), el("span", {}, t("promedio"))),
      el("div", { class: "stat" }, el("strong", {}, String(shown.length)), el("span", {}, t("reseñas visibles"))),
      el("div", { class: "stat" }, el("strong", {}, String(reviews.filter((r) => !r.reply).length)), el("span", {}, t("sin respuesta")))),
    reviews.length > 0 && reviewFilters,
    owner && reviews.length > 0 && el("p", { class: "no-print" }, el("a", { class: "btn secondary small-btn reviews-csv", href: "/api/reviews/export.csv", target: "_blank", rel: "noopener" }, t("Bajar reseñas (CSV)"))),
    reviews.length === 0
      ? el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "⭐"), t("Todavía no hay reseñas. Después de cada turno atendido, el cliente recibe el pedido (simulado)."))
      : list,
  );
  drawReviews();
  document.body.classList.add("wide");
}

function hoursRow(weekday, ranges) {
  const hm = (value) => (value || "").slice(0, 5);
  const open = el("input", { type: "checkbox" });
  open.checked = ranges.length > 0;
  const pair = (range) => [
    el("input", { type: "time", value: hm(range && range.starts), "aria-label": t("Desde") }),
    el("input", { type: "time", value: hm(range && range.ends), "aria-label": t("Hasta") }),
  ];
  const first = pair(ranges[0] || { starts: "09:00", ends: "13:00" });
  const second = pair(ranges[1]);
  const row = el("div", { class: "hours-row", "data-weekday": weekday },
    el("label", { class: "check" }, open, " ", capital(weekdayNames([weekday]))),
    el("span", { class: "ranges" }, first[0], "–", first[1], el("span", { class: "small muted" }, t("y")), second[0], "–", second[1]));
  const sync = () => row.classList.toggle("closed", !open.checked);
  open.addEventListener("change", sync);
  sync();
  // Fills the day from a preset: no ranges closes it.
  row.set = (list) => {
    open.checked = list.length > 0;
    [first, second].forEach(([a, b], i) => { a.value = list[i] ? list[i][0] : ""; b.value = list[i] ? list[i][1] : ""; });
    sync();
  };
  row.read = () => {
    if (!open.checked) return [];
    return [first, second]
      .filter(([a, b]) => a.value && b.value)
      .map(([a, b]) => ({ weekday, starts: a.value, ends: b.value }));
  };
  return row;
}

async function panelTeamPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const resources = await api("/api/resources");
  const today = localDay(new Date(), zone);
  const block = (resource) => {
    // Name, a few words about them and whether they take bookings.
    const name = el("input", { maxlength: 80, value: resource.name, "aria-label": t("Nombre") });
    const kind = el("input", { maxlength: 40, value: resource.kind || "", placeholder: t("Peluquera, consultorio, cancha..."), "aria-label": t("Rol") });
    const bio = el("textarea", { rows: 2, maxlength: 300, placeholder: t("Unas palabras para tu página (opcional)"), "aria-label": t("Presentación") });
    bio.value = resource.bio || "";
    const specialties = el("input", { maxlength: 160, value: (resource.specialties || []).join(", "), placeholder: t("color, cortes, barba"), "aria-label": t("Especialidades") });
    const active = el("input", { type: "checkbox" });
    active.checked = resource.is_active;
    const hasColor = el("input", { type: "checkbox" });
    hasColor.checked = Boolean(resource.color);
    const color = el("input", { type: "color", value: resource.color || "#7c4dff", "aria-label": t("Color en la agenda") });
    const dailyLimit = el("input", { type: "number", min: 0, max: 200, step: "1", value: String(resource.daily_limit || 0), "aria-label": t("Turnos online por día") });
    const weeklyLimit = el("input", { type: "number", min: 0, max: 1000, step: "1", value: String(resource.weekly_limit || 0), "aria-label": t("Turnos por semana") });
    const bookable = el("input", { type: "checkbox" });
    bookable.checked = resource.online !== false;
    const proFrom = el("input", { type: "date", value: resource.available_from || "", "aria-label": t("Toma turnos desde") });
    const proInsta = el("input", { maxlength: 60, value: resource.instagram || "", placeholder: "usuario", "aria-label": "Instagram" });
    const proGoal = el("input", { type: "number", min: 0, step: "1", value: resource.monthly_goal_minor ? String(resource.monthly_goal_minor / 100) : "", placeholder: t("Sin meta"), "aria-label": t("Meta del mes") });
    const proUntil = el("input", { type: "date", value: resource.available_until || "", "aria-label": t("Toma turnos hasta") });
    const proPhone = el("input", { type: "tel", maxlength: 40, value: resource.phone || "", placeholder: "+54 9 11 ...", "aria-label": t("Teléfono") });
    const photo = el("input", { type: "url", maxlength: 300, value: resource.photo_url || "", placeholder: "https://", "aria-label": t("Foto (link)") });
    const dayHours = el("input", { type: "number", min: 0, max: 24, step: "0.5", value: resource.daily_minutes ? String(resource.daily_minutes / 60) : "", placeholder: t("Sin límite"), "aria-label": t("Horas de turnos por día") });
    const langs = el("input", { maxlength: 120, value: (resource.languages || []).join(", "), placeholder: t("Inglés, portugués"), "aria-label": t("Idiomas") });
    const works = el("textarea", { rows: 2, maxlength: 2400, placeholder: "https://...", "aria-label": t("Fotos de trabajos") });
    works.value = (resource.portfolio || []).join("\n");
    const notifyNew = el("input", { type: "checkbox", checked: resource.notify_new || null });
    const hourly = el("input", { type: "number", min: 0, step: "1", value: String((resource.hourly_rate_minor || 0) / 100), "aria-label": t("Pago por hora") });
    const chairRent = el("input", { type: "number", min: 0, step: "1", value: String((resource.chair_rent_minor || 0) / 100), "aria-label": t("Alquiler del sillón por mes") });
    const saveProfile = el("button", { class: "btn small-btn", type: "button", onclick: () => {
      if (!name.value.trim()) return toast(t("Poné un nombre."));
      const limit = Number(dailyLimit.value);
      const perWeek = Number(weeklyLimit.value);
      if (!Number.isInteger(limit) || limit < 0 || limit > 200 || !Number.isInteger(perWeek) || perWeek < 0 || perWeek > 1000) return toast(t("Revisá los números."));
      if (photo.value.trim() && !safePhoto(photo.value.trim())) return toast(t("El link tiene que empezar con https://"));
      busyDo(saveProfile, () => api(`/api/resources/${resource.id}`, { name: name.value.trim(), kind: kind.value.trim(), bio: bio.value.trim(), specialties: [...new Set(specialties.value.split(",").map((x) => x.trim().slice(0, 30)).filter(Boolean))].slice(0, 5), is_active: active.checked, color: hasColor.checked ? color.value.toUpperCase() : "", daily_limit: limit, weekly_limit: perWeek, phone: proPhone.value.trim(), available_from: proFrom.value || null, available_until: proUntil.value || null, monthly_goal_minor: Math.max(0, Math.round(Number(proGoal.value || 0) * 100)), instagram: proInsta.value.trim().replace(/^@/, ""), online: bookable.checked, photo_url: photo.value.trim(),
        daily_minutes: Math.max(0, Math.min(1440, Math.round((Number(dayHours.value) || 0) * 60))),
        languages: [...new Set(langs.value.split(",").map((x) => x.trim().slice(0, 80)).filter(Boolean))].slice(0, 6),
        portfolio: works.value.split(/\s+/).filter((x) => /^https:\/\/\S+$/.test(x)).slice(0, 8), notify_new: notifyNew.checked,
        hourly_rate_minor: Math.max(0, Math.round((Number(hourly.value) || 0) * 100)), chair_rent_minor: Math.max(0, Math.round((Number(chairRent.value) || 0) * 100)) }, "PATCH"), t("{0} guardado", name.value.trim()));
    } }, t("Guardar datos"));
    // The weekly hours.
    const rows = [0, 1, 2, 3, 4, 5, 6].map((d) => hoursRow(d, resource.hours.filter((h) => h.weekday === d)));
    const saveHours = el("button", { class: "btn small-btn", type: "button", onclick: () => {
      const hours = rows.flatMap((row) => row.read());
      if (hours.some((h) => h.starts >= h.ends)) return toast(t("Cada horario tiene que empezar antes de terminar."));
      busyDo(saveHours, () => api(`/api/resources/${resource.id}/hours`, { hours }, "PUT"), t("Horarios guardados"));
    } }, t("Guardar horarios"));
    // Days or hours off: holidays, a doctor's visit, a block in the agenda.
    const offList = el("ul", { class: "closure-list" });
    const drawOff = async () => {
      const list = (await api(`/api/resources/${resource.id}/time-off`)).filter((o) => new Date(o.ends_at) > new Date());
      offList.replaceChildren(...(list.length ? list.map((o) => el("li", { class: `card closure-item${o.pending ? " pending" : ""}` },
        el("span", {}, closureText(o, zone), o.pending && el("span", { class: "tag warn" }, ` ${t("Pedido, falta aprobar")}`)),
        owner && o.pending && el("button", { class: "btn small-btn approve-off", type: "button", onclick: async (event) => {
          if (await busyDo(event.currentTarget, () => api(`/api/resources/${resource.id}/time-off/${o.id}/approve`, {}), t("Aprobado"))) drawOff().catch(failed);
        } }, t("Aprobar")),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
          if (await busyDo(event.currentTarget, () => api(`/api/resources/${resource.id}/time-off/${o.id}`, undefined, "DELETE"), t("Quitado"))) drawOff().catch(failed);
        } }, t("Quitar")))) : [el("li", { class: "small muted" }, t("Sin días libres cargados."))]));
    };
    const fromDay = el("input", { type: "date", value: today, min: today, "aria-label": t("Desde el día") });
    const fromTime = el("input", { type: "time", "aria-label": t("Desde la hora (opcional)") });
    const toDay = el("input", { type: "date", value: today, min: today, "aria-label": t("Hasta el día") });
    const toTime = el("input", { type: "time", "aria-label": t("Hasta la hora (opcional)") });
    const reason = el("input", { maxlength: 120, placeholder: t("Vacaciones, trámite..."), "aria-label": t("Motivo") });
    const addOff = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
      if (!fromDay.value || !toDay.value) return toast(t("Revisá las fechas."));
      const starts = zonedInstant(fromDay.value, fromTime.value || "00:00", zone);
      const ends = toTime.value ? zonedInstant(toDay.value, toTime.value, zone) : zonedInstant(shiftDay(toDay.value, 1), "00:00", zone);
      if (new Date(starts) >= new Date(ends)) return toast(t("Revisá las fechas."));
      if (await busyDo(addOff, () => api(`/api/resources/${resource.id}/time-off`, { starts_at: starts, ends_at: ends, reason: reason.value.trim(), request: !owner }), (owner ? t("Guardado: nadie puede reservar con {0} en ese rato.", resource.name) : t("Pedido enviado: el dueño lo tiene que aprobar.")))) {
        reason.value = "";
        drawOff().catch(failed);
      }
    } }, t("Agregar"));
    const section = el("section", { class: "card settings-block team-member", "data-resource": resource.id },
      el("div", { class: "row between" },
        el("h2", {}, resource.name),
        !resource.is_active && el("span", { class: "tag warn" }, t("No toma turnos")),
        el("button", { class: "btn secondary small-btn pro-share", type: "button", onclick: () => share(t("Turnos con {0}", resource.name), `${location.origin}/${business.slug}?con=${resource.id}`) }, t("Link de {0}", resource.name))),
      owner && el("details", { class: "edit-block" },
        el("summary", {}, t("Datos y presentación")),
        el("div", { class: "grid-2" }, el("label", {}, t("Nombre"), name), el("label", {}, t("Rol"), kind)),
        el("label", {}, t("Presentación"), bio),
        el("label", {}, t("Especialidades, separadas por coma (hasta 5)"), specialties),
        el("div", { class: "row" }, el("label", { class: "check small" }, hasColor, t(" Color en la agenda")), color),
        el("label", {}, t("Turnos online por día"), dailyLimit, el("small", { class: "field-hint block" }, t("0 no pone límite. Desde el panel podés dar más."))),
        el("div", { class: "grid-2" }, el("label", {}, t("Toma turnos desde"), proFrom), el("label", {}, t("Toma turnos hasta"), proUntil)),
        el("small", { class: "field-hint block" }, t("Para quien empieza o se va. Vacío es sin fecha.")),
        el("label", {}, "Instagram", proInsta, el("small", { class: "field-hint block" }, t("Se ve en el equipo de tu página."))),
        el("label", {}, t("Meta del mes"), proGoal, el("small", { class: "field-hint block" }, t("Lo que querés que facture en el mes; los reportes muestran cuánto lleva."))),
        el("label", {}, t("Teléfono"), proPhone, el("small", { class: "field-hint block" }, t("Para pasarle turnos por WhatsApp. No se ve en tu página."))),
        el("label", {}, t("Turnos por semana"), weeklyLimit, el("small", { class: "field-hint block" }, t("De lunes a domingo, contando los del panel. 0 no pone límite."))),
        el("label", { class: "check small" }, bookable, t(" Se reserva online (apagado: solo desde el panel)")),
        el("label", {}, t("Foto (link)"), photo, el("small", { class: "field-hint block" }, t("Una imagen publicada en internet, con https. Se ve al elegir con quién."))),
        el("label", { class: "check small" }, active, t(" Toma turnos")),
        el("label", {}, t("Horas de turnos por día"), dayHours, el("small", { class: "field-hint block" }, t("Online no toma más que esto en un día. Vacío no pone límite."))),
        el("label", {}, t("Idiomas que habla, separados por coma"), langs),
        el("label", {}, t("Fotos de trabajos (links https, uno por línea)"), works, el("small", { class: "field-hint block" }, t("Hasta 8; se ven en el equipo de tu página."))),
        el("label", { class: "check small" }, notifyNew, t(" Avisarle por WhatsApp cada turno nuevo online y cuando llega su cliente (simulado)")),
        el("div", { class: "agenda-actions" }, saveProfile)),
      el("details", { class: "edit-block", open: owner ? null : true },
        el("summary", {}, t("Horario semanal")),
        owner && hoursPresets(rows),
        el("div", { class: "hours-edit" }, rows),
        owner ? el("div", { class: "agenda-actions" }, saveHours) : el("p", { class: "small muted" }, t("Los horarios los cambia el dueño del negocio."))),
      el("details", { class: "edit-block", open: true },
        el("summary", {}, t("Días y horas libres")),
        offList,
        el("div", { class: "grid-2" }, el("label", {}, t("Desde"), fromDay, fromTime), el("label", {}, t("Hasta"), toDay, toTime)),
        el("p", { class: "small muted" }, t("Sin hora, toma el día entero.")),
        el("label", {}, t("Motivo"), reason),
        el("div", { class: "agenda-actions" }, addOff)),
      specialDaysBlock(resource, owner));
    if (!owner) rows.forEach((row) => row.querySelectorAll("input").forEach((input) => { input.disabled = true; }));
    drawOff().catch(failed);
    return section;
  };
  const newName = el("input", { maxlength: 80, placeholder: t("Nombre"), "aria-label": t("Nombre del profesional") });
  const addMember = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (!newName.value.trim()) return toast(t("Poné un nombre."));
    if (await busyDo(addMember, () => api("/api/resources", { name: newName.value.trim() }), t("{0} agregado. Asignale servicios desde la app.", newName.value.trim()))) route();
  } }, t("Agregar profesional"));
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("equipo", owner),
    ...resources.map(block),
    owner && calendarFeedBlock(resources),
    owner && el("section", { class: "card settings-block no-print" },
      el("h2", {}, t("Sumar a alguien")),
      el("p", { class: "small muted" }, t("Un profesional, un consultorio o una cancha: lo que se reserva.")),
      newName, el("div", { class: "agenda-actions" }, addMember)),
  );
  document.body.classList.add("wide");
}

async function panelMessagesPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const all = await api("/api/notifications");
  const state = { status: null };
  const list = el("div", { class: "message-list" });
  const draw = () => {
    const shown = all.filter((n) => state.status === null || n.status === state.status);
    list.replaceChildren(...(shown.length ? shown.map((n) => el("article", { class: "card message-item", "data-status": n.status },
      el("div", { class: "row between" },
        el("strong", {}, t(KINDS[n.kind] || n.kind)),
        el("span", { class: `tag ${n.status === "sent" ? "ok" : n.status === "scheduled" ? "accent" : ""}` }, t(STATUSES[n.status] || n.status))),
      el("div", { class: "small muted" }, [n.customer_name, n.to, n.channel === "whatsapp" ? "WhatsApp" : n.channel, `${capital(dayLabel(localDay(new Date(n.send_at), zone)))} ${clock(n.send_at, zone)}`].filter(Boolean).join(" · ")),
      el("p", { class: "small pre" }, n.body),
      n.status === "scheduled" && el("div", { class: "agenda-actions" }, el("button", { class: "btn secondary small-btn stop-message", type: "button", onclick: async (event) => {
        let stopped = null;
        await busyDo(event.currentTarget, async () => { stopped = await api(`/api/notifications/${n.id}/cancel`, {}); }, t("Mensaje frenado"));
        if (stopped) { Object.assign(n, stopped); draw(); }
      } }, t("No mandar")))))
      : [el("p", { class: "small muted" }, t("No hay mensajes para mostrar."))]));
  };
  const filters = el("div", { class: "filters", role: "group", "aria-label": t("Estado") },
    [[null, t("Todos")], ["scheduled", t("Programados")], ["sent", t("Enviados")]].map(([value, label]) => el("button", {
      type: "button", class: `chip${value === null ? " on" : ""}`, "aria-pressed": String(value === null),
      onclick: (event) => {
        state.status = value;
        filters.querySelectorAll("button").forEach((b) => { b.classList.toggle("on", b === event.currentTarget); b.setAttribute("aria-pressed", String(b === event.currentTarget)); });
        draw();
      },
    }, label)));
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("mensajes", owner),
    el("p", { class: "notice small" }, t("Los mensajes están simulados: no le llegan a nadie todavía. Acá ves qué se mandaría y cuándo.")),
    quickRepliesBlock(business, owner),
    staffMessagesBlock(business),
    filters,
    list,
  );
  draw();
  document.body.classList.add("wide");
}

function pausedPage(slug, business, service) {
  const digits = (business.whatsapp || "").replace(/\D/g, "");
  const text = t("Hola, quería pedir un turno para {0}.", service.name);
  show(
    el("a", { class: "back", href: base(slug) }, `← ${business.name}`),
    el("h1", {}, service.name),
    el("p", { class: "meta" }, `${service.duration_minutes} min · ${priceLabel(service, business.currency)}`),
    el("p", { class: "notice warn paused" }, pausedText(business)),
    el("div", { class: "paused-actions" },
      digits.length >= 8 && el("a", { class: "btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Escribir por WhatsApp")),
      business.phone && el("a", { class: "btn secondary", href: `tel:${business.phone.replace(/[^\d+]/g, "")}` }, t("Llamar"))),
  );
}

function businessProfileBlock(business, saved) {
  const input = (value, attrs) => el("input", { value: value || "", ...attrs });
  const name = input(business.name, { maxlength: 80, "aria-label": t("Nombre del negocio") });
  const description = el("textarea", { rows: 3, maxlength: 500, "aria-label": t("Descripción") });
  description.value = business.description || "";
  const address = input(business.address, { maxlength: 200, autocomplete: "street-address", "aria-label": t("Dirección") });
  const phone = input(business.phone, { type: "tel", maxlength: 32, "aria-label": t("Teléfono") });
  const whatsapp = input(business.whatsapp, { type: "tel", maxlength: 32, "aria-label": "WhatsApp" });
  const instagram = input(business.instagram, { maxlength: 60, placeholder: "@", "aria-label": "Instagram" });
  const website = input(business.website, { type: "url", maxlength: 200, placeholder: "https://", "aria-label": t("Sitio web") });
  const facebook = input(business.facebook, { maxlength: 100, placeholder: t("usuario de la página"), "aria-label": "Facebook" });
  const tiktok = input(business.tiktok, { maxlength: 100, placeholder: "@", "aria-label": "TikTok" });
  const taxId = input(business.tax_id, { maxlength: 30, placeholder: "20-12345678-9", "aria-label": t("CUIT o número fiscal") });
  const cover = input(business.cover_url, { type: "url", maxlength: 300, placeholder: "https://", "aria-label": t("Foto de portada (link)") });
  const galleryBox = el("textarea", { rows: 3, maxlength: 1900, placeholder: "https://…", "aria-label": t("Fotos del lugar") });
  galleryBox.value = (business.gallery || []).join("\n");
  const googleReview = input(business.google_review_url || "", { type: "url", maxlength: 300, placeholder: "https://g.page/…", "aria-label": t("Link para reseñas en Google") });
  const noSlots = input(business.no_slots_message || "", { maxlength: 300, placeholder: t("Por ejemplo: escribinos y te buscamos un lugar."), "aria-label": t("Texto cuando no hay horarios") });
  const methodBoxes = ["cash", "transfer", "card", "other"].map((key) => {
    const box = el("input", { type: "checkbox", value: key });
    box.checked = (business.accepted_methods || []).includes(key);
    return el("label", { class: "check small" }, box, ` ${t(capital(METHODS[key]))}`);
  });
  const ownColor = el("input", { type: "checkbox" });
  ownColor.checked = Boolean(business.brand_color);
  const color = el("input", { type: "color", value: business.brand_color || "#3949ab", "aria-label": t("Color de tu página") });
  const preview = el("span", { class: "brand-preview", "aria-hidden": "true" });
  const paint = () => {
    color.disabled = !ownColor.checked;
    preview.style.background = ownColor.checked ? color.value : "var(--accent)";
  };
  color.addEventListener("input", paint);
  ownColor.addEventListener("change", paint);
  paint();
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (website.value.trim() && !/^https:\/\/\S+$/.test(website.value.trim())) return toast(t("El sitio web tiene que empezar con https://"));
    if (cover.value.trim() && !/^https:\/\/\S+$/.test(cover.value.trim())) return toast(t("El link tiene que empezar con https://"));
    const photos = galleryBox.value.split("\n").map((line) => line.trim()).filter(Boolean);
    if (photos.length > 6) return toast(t("Hasta 6 fotos."));
    if (photos.some((url) => !safePhoto(url)) || (googleReview.value.trim() && !safePhoto(googleReview.value.trim()))) return toast(t("El link tiene que empezar con https://"));
    busyDo(save, async () => {
      saved(await api("/api/business", {
        name: name.value.trim(), description: description.value.trim(), address: address.value.trim(),
        phone: phone.value.trim(), whatsapp: whatsapp.value.trim(), instagram: instagram.value.trim().replace(/^@/, ""),
        website: website.value.trim(), facebook: facebook.value.trim(), tiktok: tiktok.value.trim().replace(/^@/, ""),
        accepted_methods: methodBoxes.map((label) => label.querySelector("input")).filter((box) => box.checked).map((box) => box.value),
        brand_color: ownColor.checked ? color.value.toUpperCase() : "",
        tax_id: taxId.value.trim(), cover_url: cover.value.trim(),
        gallery: photos, google_review_url: googleReview.value.trim(), no_slots_message: noSlots.value.trim(),
      }, "PATCH"));
    }, t("Datos guardados"));
  } }, t("Guardar datos"));
  return el("section", { class: "card settings-block profile-block" },
    el("h2", {}, t("Datos del negocio")),
    el("p", { class: "small muted" }, t("Lo que ven tus clientes en tu página.")),
    el("label", {}, t("Nombre del negocio"), name),
    el("label", {}, t("Descripción"), description),
    el("label", {}, t("Dirección"), address),
    el("div", { class: "grid-2" }, el("label", {}, t("Teléfono"), phone), el("label", {}, "WhatsApp", whatsapp)),
    el("div", { class: "grid-2" }, el("label", {}, "Instagram", instagram), el("label", {}, "TikTok", tiktok)),
    el("div", { class: "grid-2" }, el("label", {}, "Facebook", facebook), el("label", {}, t("Sitio web"), website)),
    el("div", { class: "grid-2" },
      el("label", {}, t("CUIT o número fiscal"), taxId, el("small", { class: "field-hint block" }, t("Sale en los comprobantes."))),
      el("label", {}, t("Foto de portada (link)"), cover, el("small", { class: "field-hint block" }, t("Una imagen publicada en internet, con https. Se ve arriba de tu página.")))),
    el("label", {}, t("Fotos del lugar"), galleryBox, el("small", { class: "field-hint block" }, t("Hasta 6 links https, uno por línea. Se ven en tu página."))),
    el("div", { class: "grid-2" },
      el("label", {}, t("Link para reseñas en Google"), googleReview, el("small", { class: "field-hint block" }, t("A quien te pone 4 o 5 estrellas le ofrecemos dejarla también ahí."))),
      el("label", {}, t("Texto cuando no hay horarios"), noSlots, el("small", { class: "field-hint block" }, t("Sale cuando un día o las próximas semanas están llenos.")))),
    el("fieldset", { class: "methods-set" }, el("legend", { class: "small" }, t("Medios de pago que aceptás")), el("div", { class: "row" }, methodBoxes)),
    el("div", { class: "row" }, el("label", { class: "check small" }, ownColor, t(" Color propio para tu página")), color, preview),
    el("div", { class: "agenda-actions" }, save));
}

function businessRulesBlock(business, saved) {
  const number = (value, min, max, label) => el("input", { type: "number", min, max, step: "1", inputmode: "numeric", value: String(value), "aria-label": label });
  const notice = number(Math.round(business.min_notice_minutes / 60 * 10) / 10, 0, 720, t("Anticipación mínima en horas"));
  notice.step = "0.5";
  const days = number(business.max_days_ahead, 1, 365, t("Días para adelante"));
  const cancel = number(business.cancel_until_hours, 0, 720, t("Cancelar o cambiar hasta (horas antes)"));
  const hold = number(business.deposit_hold_minutes, 5, 1440, t("Minutos para pagar la seña"));
  const reminder = number(business.reminder_hours, 0, 168, t("Recordatorio (horas antes)"));
  const second = number(business.second_reminder_hours || 0, 0, 168, t("Segundo recordatorio (horas antes)"));
  const sameDay = el("input", { type: "time", value: business.same_day_until ? business.same_day_until.slice(0, 5) : "", "aria-label": t("Turnos para hoy hasta las") });
  const reminderText = el("input", { maxlength: 300, value: business.reminder_message || "", placeholder: t("Por ejemplo: hay estacionamiento enfrente."), "aria-label": t("Texto en el recordatorio") });
  const moves = number(business.max_moves || 0, 0, 20, t("Cambios de horario por turno"));
  const needEmail = el("input", { type: "checkbox" });
  needEmail.checked = Boolean(business.require_email);
  const askBirthday = el("input", { type: "checkbox" });
  askBirthday.checked = Boolean(business.ask_birthday);
  const askHeard = el("input", { type: "checkbox" });
  askHeard.checked = Boolean(business.ask_heard_from);
  const refundHours = number(business.refund_until_hours || 0, 0, 720, t("Devolver la seña hasta (horas antes)"));
  const welcome = el("input", { maxlength: 300, value: business.welcome_message || "", placeholder: t("Por ejemplo: ¡Gracias por elegirnos!"), "aria-label": t("Texto para clientes nuevos") });
  const door = el("input", { type: "checkbox" });
  door.checked = Boolean(business.door_check_in);
  const code = el("input", { maxlength: 30, value: business.booking_code || "", placeholder: t("Vacío: página abierta"), "aria-label": t("Código para reservar") });
  const askInsurance = el("input", { type: "checkbox" });
  askInsurance.checked = Boolean(business.ask_insurance);
  const askDocument = el("input", { type: "checkbox" });
  askDocument.checked = Boolean(business.ask_document);
  const noShows = number(business.no_show_limit || 0, 0, 20, t("Faltas antes de la regla"));
  const noShowRule = el("select", { "aria-label": t("Después de esas faltas") },
    el("option", { value: "deposit" }, t("Pide seña siempre")), el("option", { value: "block" }, t("No reserva más online")));
  noShowRule.value = business.no_show_rule || "deposit";
  const lateCount = el("input", { type: "checkbox" });
  lateCount.checked = Boolean(business.late_cancels_count);
  const fullOff = number(business.full_payment_discount_percent || 0, 0, 50, t("Descuento por pagar todo online (%)"));
  const tolerance = number(business.late_tolerance_minutes || 0, 0, 120, t("Tolerancia (minutos)"));
  const askInvoice = el("input", { type: "checkbox" });
  askInvoice.checked = Boolean(business.ask_invoice);
  const askEmergency = el("input", { type: "checkbox" });
  askEmergency.checked = Boolean(business.ask_emergency);
  const showCount = el("input", { type: "checkbox" });
  showCount.checked = Boolean(business.show_count);
  const parallel = el("input", { type: "number", min: 0, max: 100, step: "1", value: String(business.max_parallel || 0), "aria-label": t("Turnos a la vez como máximo") });
  const showPacks = el("input", { type: "checkbox" });
  showPacks.checked = Boolean(business.show_packages);
  const skipReturning = el("input", { type: "checkbox" });
  skipReturning.checked = Boolean(business.returning_skip_approval);
  const weekCap = number(business.weekly_limit || 0, 0, 50, t("Turnos online por persona en la semana"));
  const autoTag = el("input", { maxlength: 30, value: business.auto_tag || "", placeholder: t("frecuente"), "aria-label": t("Etiqueta automática") });
  const autoTagVisits = number(business.auto_tag_visits || 0, 0, 500, t("Después de cuántas visitas"));
  const hideAddress = el("input", { type: "checkbox" });
  hideAddress.checked = Boolean(business.hide_address);
  const mapReminder = el("input", { type: "checkbox" });
  mapReminder.checked = Boolean(business.map_in_reminder);
  const quickNotes = el("input", { maxlength: 400, value: (business.quick_notes || []).join(", "), placeholder: t("Trajo estudios, Primera sesión, Pagó todo"), "aria-label": t("Notas rápidas") });
  const showTeam = el("input", { type: "checkbox" });
  showTeam.checked = business.show_team !== false;
  const showReviews = el("input", { type: "checkbox" });
  showReviews.checked = business.show_reviews !== false;
  const successText = el("textarea", { rows: 2, maxlength: 300, placeholder: t("¡Gracias por elegirnos! Te esperamos."), "aria-label": t("Mensaje después de reservar") });
  successText.value = business.success_message || "";
  const expiry = el("input", { type: "number", min: 0, max: 336, step: "1", value: String(business.approval_expiry_hours || 0), "aria-label": t("Horas para aprobar") });
  const welcomeOff = el("input", { type: "number", min: 0, max: 100, step: "1", value: String(business.first_visit_percent || 0), "aria-label": t("Descuento de bienvenida (%)") });
  const birthdayOff = el("input", { type: "number", min: 0, max: 100, step: "1", value: String(business.birthday_percent || 0), "aria-label": t("Descuento de cumpleaños") });
  const skipTrusted = el("input", { type: "checkbox" });
  skipTrusted.checked = Boolean(business.trusted_skip_approval);
  const transferInfo = el("textarea", { rows: 2, maxlength: 300, placeholder: t("Alias: estudio.sol · Titular: Ana Gómez"), "aria-label": t("Datos para transferir") });
  transferInfo.value = business.transfer_info || "";
  const autoDone = el("input", { type: "checkbox" });
  autoDone.checked = Boolean(business.auto_complete);
  const referral = el("input", { type: "number", min: 0, max: 100, step: "1", value: String(business.referral_percent || 0), "aria-label": t("Descuento por invitar") });
  const tax = el("input", { type: "number", min: 0, max: 50, step: "0.5", value: String(business.tax_percent || 0), "aria-label": t("IVA incluido") });
  const signature = el("input", { maxlength: 80, value: business.message_signature || "", placeholder: t("Estudio Sol · Av. Corrientes 1234"), "aria-label": t("Firma de los mensajes") });
  const hourOptions = (selected) => Array.from({ length: 24 }, (_, h) => el("option", { value: String(h), selected: h === selected }, `${String(h).padStart(2, "0")}:00`));
  const quietFrom = el("select", { "aria-label": t("Sin mensajes desde") }, hourOptions(business.quiet_from || 0));
  const quietUntil = el("select", { "aria-label": t("Sin mensajes hasta") }, hourOptions(business.quiet_until || 0));
  const hidePick = el("input", { type: "checkbox" });
  hidePick.checked = Boolean(business.hide_resource_choice);
  const needReason = el("input", { type: "checkbox" });
  needReason.checked = Boolean(business.cancel_reason_required);
  const lastHours = number(business.last_minute_hours || 0, 0, 72, t("Último momento: horas antes"));
  const lastPercent = number(business.last_minute_percent || 0, 0, 90, t("Último momento: descuento (%)"));
  const monthCap = number(business.monthly_limit || 0, 0, 100, t("Turnos online por persona en el mes"));
  const dayCap = number(business.daily_online_limit || 0, 0, 1000, t("Turnos online por día (todo el negocio)"));
  const reviewDelay = number(business.review_delay_hours || 0, 0, 336, t("Pedir reseña (horas después)"));
  const budget = el("input", { type: "number", min: 0, step: "1", value: String((business.expense_budget_minor || 0) / 100), "aria-label": t("Presupuesto de gastos del mes") });
  const onePerDay = el("input", { type: "checkbox" });
  onePerDay.checked = Boolean(business.one_per_day);
  const frequent = number(business.frequent_visits || 0, 0, 500, t("Cliente frecuente desde (visitas)"));
  const tipList = el("input", { maxlength: 40, value: (business.tip_percents || []).join(", "), placeholder: "10, 15, 20", "aria-label": t("Propinas sugeridas (%)") });
  const reasonList = el("textarea", { rows: 3, maxlength: 700, placeholder: t("Uno por línea, por ejemplo: Me surgió algo"), "aria-label": t("Motivos para cancelar") });
  reasonList.value = (business.cancel_reasons || []).join("\n");
  const cancelText = el("input", { maxlength: 300, value: business.cancelled_message || "", placeholder: t("Por ejemplo: cuando quieras, reservá otro día."), "aria-label": t("Texto al cancelar") });
  const bookedText = el("input", { maxlength: 300, value: business.booked_message || "", placeholder: t("Por ejemplo: traé ropa cómoda."), "aria-label": t("Texto al confirmar") });
  const limit = number(business.max_active_bookings, 0, 50, t("Turnos por persona a la vez"));
  const approval = el("input", { type: "checkbox" });
  approval.checked = business.requires_approval;
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const read = (input, min, max) => {
      const value = Number(input.value);
      return Number.isFinite(value) && value >= min && value <= max ? value : null;
    };
    const values = [read(notice, 0, 720), read(days, 1, 365), read(cancel, 0, 720), read(hold, 5, 1440), read(reminder, 0, 168), read(limit, 0, 50), read(second, 0, 168), read(moves, 0, 20), read(refundHours, 0, 720), read(frequent, 0, 500), read(dayCap, 0, 1000), read(reviewDelay, 0, 336), read(lastHours, 0, 72), read(lastPercent, 0, 90), read(monthCap, 0, 100), read(noShows, 0, 20), read(fullOff, 0, 50), read(tolerance, 0, 120)];
    if (values.some((v) => v === null)) return toast(t("Revisá los números."));
    const [n, d, c, h, r, l, s2, mv, rf, fq, dc, rd, lh, lp, mc, ns, fo, tl] = values;
    if (!/^[A-Za-z0-9-]{0,30}$/.test(code.value.trim())) return toast(t("El código lleva letras, números o guiones."));
    const budgetMinor = Math.round(Number(budget.value || 0) * 100);
    if (!Number.isFinite(budgetMinor) || budgetMinor < 0) return toast(t("Revisá los números."));
    const tipPercents = tipList.value.split(/[,\s]+/).filter(Boolean).map(Number);
    if (tipPercents.length > 5 || tipPercents.some((p) => !Number.isInteger(p) || p < 1 || p > 100)) return toast(t("Las propinas van de 1 a 100%, hasta 5."));
    const cancelReasons = reasonList.value.split("\n").map((line) => line.trim().slice(0, 80)).filter(Boolean);
    if (cancelReasons.length > 8) return toast(t("Hasta 8 motivos."));
    busyDo(save, async () => {
      saved(await api("/api/business", {
        min_notice_minutes: Math.round(n * 60), max_days_ahead: Math.round(d), cancel_until_hours: Math.round(c),
        deposit_hold_minutes: Math.round(h), reminder_hours: Math.round(r), max_active_bookings: Math.round(l),
        requires_approval: approval.checked, second_reminder_hours: Math.round(s2),
        same_day_until: sameDay.value ? `${sameDay.value}:00` : null,
        reminder_message: reminderText.value.trim(), booked_message: bookedText.value.trim(),
        max_moves: Math.round(mv), require_email: needEmail.checked, ask_birthday: askBirthday.checked,
        ask_heard_from: askHeard.checked, cancelled_message: cancelText.value.trim(),
        refund_until_hours: Math.round(rf), welcome_message: welcome.value.trim(), door_check_in: door.checked,
        one_per_day: onePerDay.checked, frequent_visits: Math.round(fq), tip_percents: tipPercents, cancel_reasons: cancelReasons,
        daily_online_limit: Math.round(dc), review_delay_hours: Math.round(rd), expense_budget_minor: budgetMinor,
        booking_code: code.value.trim(), ask_insurance: askInsurance.checked,
        ask_document: askDocument.checked, last_minute_hours: Math.round(lh), last_minute_percent: Math.round(lp),
        monthly_limit: Math.round(mc), no_show_limit: Math.round(ns), no_show_rule: noShowRule.value,
        late_cancels_count: lateCount.checked, hide_address: hideAddress.checked, weekly_limit: Math.max(0, Math.min(50, Math.round(Number(weekCap.value) || 0))), auto_tag: autoTag.value.trim(), auto_tag_visits: Math.max(0, Math.min(500, Math.round(Number(autoTagVisits.value) || 0))), full_payment_discount_percent: Math.round(fo), late_tolerance_minutes: Math.round(tl), ask_invoice: askInvoice.checked, ask_emergency: askEmergency.checked, auto_complete: autoDone.checked, show_reviews: showReviews.checked, show_team: showTeam.checked, returning_skip_approval: skipReturning.checked, show_count: showCount.checked, show_packages: showPacks.checked, max_parallel: Math.max(0, Math.min(100, Math.round(Number(parallel.value) || 0))), map_in_reminder: mapReminder.checked,
        quick_notes: [...new Set(quickNotes.value.split(",").map((x) => x.trim().slice(0, 60)).filter(Boolean))].slice(0, 10), success_message: successText.value.trim(), approval_expiry_hours: Math.max(0, Math.min(336, Math.round(Number(expiry.value) || 0))), birthday_percent: Math.max(0, Math.min(100, Math.round(Number(birthdayOff.value) || 0))), first_visit_percent: Math.max(0, Math.min(100, Math.round(Number(welcomeOff.value) || 0))), trusted_skip_approval: skipTrusted.checked, transfer_info: transferInfo.value.trim(), referral_percent: Math.max(0, Math.min(100, Math.round(Number(referral.value) || 0))), tax_percent: Math.max(0, Math.min(50, Number(tax.value) || 0)), message_signature: signature.value.trim(), quiet_from: Number(quietFrom.value), quiet_until: Number(quietUntil.value), hide_resource_choice: hidePick.checked, cancel_reason_required: needReason.checked,
      }, "PATCH"));
    }, t("Reglas guardadas"));
  } }, t("Guardar reglas"));
  const row = (label, input, hint) => el("label", {}, label, input, hint && el("small", { class: "field-hint block" }, hint));
  return el("section", { class: "card settings-block rules-block" },
    el("h2", {}, t("Reglas para reservar")),
    el("div", { class: "grid-2" },
      row(t("Anticipación mínima (horas)"), notice, t("Nadie reserva con menos tiempo que esto.")),
      row(t("Días para adelante"), days, t("Hasta cuándo se puede reservar.")),
      row(t("Cancelar o cambiar hasta (horas antes)"), cancel),
      row(t("Minutos para pagar la seña"), hold, t("Después el horario se libera.")),
      row(t("Recordatorio (horas antes)"), reminder, t("0 no manda recordatorio.")),
      row(t("Turnos por persona a la vez"), limit, t("0 no pone límite.")),
      row(t("Segundo recordatorio (horas antes)"), second, t("Por ejemplo 2, para el mismo día. 0 no manda otro.")),
      row(t("Turnos para hoy hasta las"), sameDay, t("Después, online solo se reserva desde mañana. Vacío no corta.")),
      row(t("Cambios de horario por turno"), moves, t("Cuántas veces el cliente lo cambia con su link. 0 no pone límite.")),
      row(t("Devolver la seña hasta (horas antes)"), refundHours, t("Si cancela más tarde, la seña queda para el negocio. 0 siempre la devuelve.")),
      row(t("Cliente frecuente desde (visitas)"), frequent, t("La agenda lo marca. 0 no marca a nadie.")),
      row(t("Propinas sugeridas (%)"), tipList, t("Botones al cobrar, separados por coma.")),
      row(t("Turnos online por día (todo el negocio)"), dayCap, t("Sumando todos los servicios. 0 no pone límite.")),
      row(t("Pedir reseña (horas después)"), reviewDelay, t("Cuánto después del turno le pedimos la reseña. 0 al terminar.")),
      row(t("Presupuesto de gastos del mes"), budget, t("Los reportes lo comparan con lo gastado. 0 no compara.")),
      row(t("Turnos online por persona en el mes"), monthCap, t("Para que nadie acapare la agenda. 0 no pone límite.")),
      row(t("Turnos online por persona en la semana"), weekCap, t("De lunes a domingo. 0 no pone límite.")),
      row(t("Etiqueta automática"), autoTag, t("La reciben solos los clientes que llegan a cierta cantidad de visitas atendidas.")),
      row(t("Después de cuántas visitas"), autoTagVisits, t("0 no pone la etiqueta.")),
      row(t("Faltas antes de la regla"), noShows, t("Cuántas veces no vino antes de aplicar la regla de abajo. 0 la apaga.")),
      row(t("Después de esas faltas"), noShowRule),
      row(t("Descuento por pagar todo online (%)"), fullOff, t("Solo si dejás pagar el total online. 0 no descuenta.")),
      row(t("Tolerancia (minutos)"), tolerance, t("Cuánto esperás a quien llega tarde. La página lo dice. 0 no dice nada.")),
      row(t("Último momento: horas antes"), lastHours, t("Los turnos online que empiezan dentro de estas horas salen más baratos. 0 lo apaga.")),
      row(t("Último momento: descuento (%)"), lastPercent, t("La página lo anuncia y el precio ya lo trae."))),
    row(t("Motivos para cancelar"), reasonList, t("El cliente elige uno al cancelar. Vacío le pide que lo escriba.")),
    el("label", { class: "check small" }, onePerDay, t(" Un turno por día por cliente")),
    el("label", { class: "check small" }, askInsurance, t(" Preguntar obra social o prepaga (opcional para el cliente)")),
    el("label", { class: "check small" }, askDocument, t(" Pedir DNI o documento al reservar (obligatorio)")),
    el("label", { class: "check small" }, lateCount, t(" Las cancelaciones con menos de 24 h cuentan como faltas")),
    el("label", { class: "check small" }, hidePick, t(" No ofrecer elegir profesional: toma quien esté libre")),
    el("label", { class: "check small" }, needReason, t(" Pedir el motivo al cancelar")),
    el("label", { class: "check small" }, askInvoice, t(" Ofrecer pedir factura con CUIT al reservar")),
    el("label", { class: "check small" }, askEmergency, t(" Pedir un contacto de emergencia al reservar (opcional)")),
    el("label", { class: "check small" }, autoDone, t(" Marcar como atendidos solos los turnos confirmados que ya terminaron")),
    el("label", { class: "check small" }, skipTrusted, t(" Con aprobación, los clientes de confianza reservan sin esperar")),
    el("label", { class: "check small" }, showReviews, t(" Mostrar las reseñas en mi página")),
    el("label", { class: "check small" }, showTeam, t(" Mostrar el equipo en mi página")),
    el("label", { class: "check small" }, skipReturning, t(" Con aprobación, los clientes que ya vinieron reservan sin esperar")),
    el("label", { class: "check small" }, hideAddress, t(" No mostrar la dirección en la página: se la pasamos a quien reserva")),
    el("label", { class: "check small" }, mapReminder, t(" Sumar el mapa al recordatorio")),
    el("label", { class: "check small" }, showCount, t(" Mostrar en mi página cuántos turnos atendimos")),
    el("label", {}, t("Turnos a la vez como máximo"), parallel, el("small", { class: "field-hint block" }, t("Entre todos los profesionales, por ejemplo si el lugar es chico. 0 es sin límite."))),
    el("label", { class: "check small" }, showPacks, t(" Mostrar mis bonos de sesiones en la página")),
    row(t("Notas rápidas, separadas por coma"), quickNotes, t("Botones para sumar a la nota de un turno con un toque.")),
    row(t("Horas para aprobar un pedido"), expiry, t("Si no lo aprobás en ese tiempo, el pedido se vence y libera el horario. 0 espera siempre.")),
    row(t("Descuento de bienvenida (%)"), welcomeOff, t("El primer turno online de un cliente nuevo. 0 no da descuento.")),
    row(t("Descuento de cumpleaños (%)"), birthdayOff, t("El primer turno online en el mes del cumpleaños del cliente. Conviene pedir el cumpleaños al reservar.")),
    row(t("Mensaje después de reservar"), successText, t("Lo ve el cliente en la página apenas reserva.")),
    row(t("Datos para transferir"), transferInfo, t("Los ve el cliente en su turno mientras le queda algo por pagar.")),
    row(t("Descuento por invitar (%)"), referral, t("Cada cliente tiene un código para invitar amigos: el primer turno del amigo tiene este descuento. 0 lo apaga.")),
    row(t("IVA incluido en los precios (%)"), tax, t("Se muestra aparte en el comprobante. 0 no muestra nada.")),
    row(t("Firma de los mensajes"), signature, t("Va al final de cada mensaje que le llega al cliente.")),
    row(t("Horas sin mensajes"), el("div", { class: "grid-2" }, quietFrom, quietUntil), t("Recordatorios, reseñas y campañas que caigan en ese rango salen al terminar. Iguales es nunca.")),
    row(t("Código para reservar"), code, t("Página privada: solo reserva quien tiene el código. Podés compartir el link con ?codigo= al final.")),
    row(t("Texto en el recordatorio"), reminderText, t("Se suma al final de cada recordatorio.")),
    row(t("Texto al confirmar"), bookedText, t("Se suma al mensaje que confirma el turno.")),
    row(t("Texto al cancelar"), cancelText, t("Se suma al aviso de que el turno se canceló.")),
    row(t("Texto para clientes nuevos"), welcome, t("Se suma a la primera confirmación de quien reserva por primera vez.")),
    el("label", { class: "check small" }, door, t(" Aviso de llegada en la puerta: "), el("a", { href: `/${business.slug}/llegue`, target: "_blank", rel: "noopener" }, t("abrí esta página en una tablet en la entrada"))),
    el("label", { class: "check small" }, needEmail, t(" Pedir email al reservar")),
    el("label", { class: "check small" }, askBirthday, t(" Preguntar el cumpleaños (opcional para el cliente)")),
    el("label", { class: "check small" }, askHeard, t(" Preguntar cómo nos conocieron (opcional para el cliente)")),
    el("label", { class: "check small" }, approval, t(" Confirmo cada pedido antes de que quede reservado")),
    el("div", { class: "agenda-actions" }, save));
}

async function panelProductsPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const cur = business.currency;
  const products = await api("/api/products");
  const row = (p) => {
    const price = el("input", { type: "number", min: 0, step: "1", value: String(p.price_minor / 100), disabled: !owner, "aria-label": t("Precio de {0}", p.name) });
    const cost = el("input", { type: "number", min: 0, step: "1", value: p.cost_minor ? String(p.cost_minor / 100) : "", placeholder: t("Opcional"), disabled: !owner, "aria-label": t("Costo de {0}", p.name) });
    const counts = el("input", { type: "checkbox", disabled: !owner });
    counts.checked = p.stock !== null;
    const stock = el("input", { type: "number", min: 0, step: "1", value: p.stock === null ? "" : String(p.stock), disabled: !owner || p.stock === null, "aria-label": t("Stock de {0}", p.name) });
    const warnAt = el("input", { type: "number", min: 0, step: "1", value: String(p.low_stock_at ?? 3), disabled: !owner || p.stock === null, "aria-label": t("Avisar cuando queden") });
    counts.addEventListener("change", () => { stock.disabled = !counts.checked; warnAt.disabled = !counts.checked; if (counts.checked && stock.value === "") stock.value = "0"; });
    const active = el("input", { type: "checkbox", disabled: !owner });
    active.checked = p.is_active;
    const supplierBox = el("input", { maxlength: 80, value: p.supplier || "", disabled: !owner, placeholder: t("Opcional"), "aria-label": t("Proveedor de {0}", p.name) });
    const supplierPhone = el("input", { type: "tel", maxlength: 40, value: p.supplier_phone || "", disabled: !owner, placeholder: "+54 9 11 ...", "aria-label": t("WhatsApp del proveedor de {0}", p.name) });
    const onlineBox = el("input", { type: "checkbox", checked: p.online || null, disabled: !owner });
    const groupBox = el("input", { maxlength: 40, value: p.category || "", disabled: !owner, placeholder: t("Opcional"), "aria-label": t("Categoría de {0}", p.name) });
    const codeBox = el("input", { maxlength: 40, value: p.code || "", disabled: !owner, placeholder: t("Opcional"), "aria-label": t("Código de {0}", p.name) });
    const save = owner && el("button", { class: "btn small-btn", type: "button", onclick: () => {
      const minor = Math.round(Number(price.value) * 100);
      if (!Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
      const costMinor = Math.round(Number(cost.value || 0) * 100);
      if (!Number.isFinite(costMinor) || costMinor < 0) return toast(t("Revisá el precio."));
      const body = { price_minor: minor, cost_minor: costMinor, is_active: active.checked, track_stock: counts.checked, code: codeBox.value.trim(), category: groupBox.value.trim(), supplier: supplierBox.value.trim(), supplier_phone: supplierPhone.value.trim(), online: onlineBox.checked };
      if (counts.checked) {
        const units = Number(stock.value);
        if (!Number.isInteger(units) || units < 0) return toast(t("Revisá el stock."));
        body.stock = units;
        const warn = Number(warnAt.value);
        if (!Number.isInteger(warn) || warn < 0) return toast(t("Revisá el stock."));
        body.low_stock_at = warn;
      }
      busyDo(save, () => api(`/api/products/${p.id}`, body, "PATCH"), t("{0} guardado", p.name));
    } }, t("Guardar"));
    return el("div", { class: "card service-row product-row", "data-product": p.id, "data-search": `${p.name} ${p.code || ""}`.toLowerCase() },
      el("div", { class: "row between" }, el("strong", {}, p.name, p.code ? el("span", { class: "small muted product-code" }, ` · ${p.code}`) : ""),
        p.stock !== null && (p.low_stock || p.stock === 0) ? el("span", { class: "tag warn low-stock" }, p.stock === 0 ? t("Sin stock") : t("Quedan {0}", p.stock)) : el("span", { class: "small muted" }, money(p.price_minor, cur))),
      el("div", { class: "service-fields" },
        el("label", {}, t("Precio"), price),
        el("label", {}, t("Costo"), cost),
        p.cost_minor > 0 && p.price_minor > 0 && el("span", { class: "small muted margin" }, t("Ganás {0} por unidad", money(p.price_minor - p.cost_minor, cur))),
        el("label", { class: "check small" }, counts, t(" Cuento stock")),
        el("label", {}, t("Stock"), stock),
        el("label", {}, t("Avisar cuando queden"), warnAt),
        el("label", {}, t("Código"), codeBox),
        el("label", {}, t("Categoría"), groupBox),
        el("label", {}, t("Proveedor"), supplierBox),
        el("label", {}, t("WhatsApp del proveedor"), supplierPhone),
        el("label", { class: "check small" }, onlineBox, t(" Se puede pedir al reservar, para retirarlo en el turno")),
        el("label", { class: "check small" }, active, t(" A la venta")),
        save));
  };
  const name = el("input", { maxlength: 80, placeholder: t("Shampoo, pelotas, agua..."), "aria-label": t("Nombre del producto") });
  const price = el("input", { type: "number", min: 0, step: "1", "aria-label": t("Precio") });
  const stock = el("input", { type: "number", min: 0, step: "1", placeholder: t("Vacío: no cuento stock"), "aria-label": t("Stock") });
  const newSupplier = el("input", { maxlength: 80, placeholder: t("Opcional"), "aria-label": t("Proveedor") });
  const newGroup = el("input", { maxlength: 40, placeholder: t("Cuidado del pelo, bebidas... (opcional)"), "aria-label": t("Categoría") });
  const newCode = el("input", { maxlength: 40, placeholder: t("SKU o código de barras (opcional)"), "aria-label": t("Código") });
  const rows = el("div", { class: "service-edit" }, products.map(row));
  const findBox = products.length > 5 && el("div", { class: "search product-search" }, icon("search"),
    el("input", { type: "search", placeholder: t("Buscar por nombre o código"), "aria-label": t("Buscar un producto"), oninput: (event) => {
      const q = event.target.value.trim().toLowerCase();
      [...rows.children].forEach((card) => { card.hidden = Boolean(q) && !card.dataset.search.includes(q); });
    } }));
  const add = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const minor = Math.round(Number(price.value) * 100);
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (price.value === "" || !Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
    const body = { name: name.value.trim(), price_minor: minor };
    if (newCode.value.trim()) body.code = newCode.value.trim();
    if (newGroup.value.trim()) body.category = newGroup.value.trim();
    if (newSupplier.value.trim()) body.supplier = newSupplier.value.trim();
    if (stock.value !== "") body.stock = Number(stock.value);
    if (await busyDo(add, () => api("/api/products", body), t("Producto agregado"))) route();
  } }, t("Agregar producto"));
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("productos", owner),
    el("p", { class: "small muted" }, t("Lo que vendés en el local. Las ventas se cargan en la caja y entran en el resultado del día.")),
    products.length === 0
      ? el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "🧴"), t("Todavía no cargaste productos."))
      : [findBox, rows].filter(Boolean),
    owner && el("section", { class: "card settings-block no-print" },
      el("h2", {}, t("Agregar un producto")),
      el("label", {}, t("Nombre"), name),
      el("div", { class: "grid-2" }, el("label", {}, t("Precio"), price), el("label", {}, t("Stock"), stock)),
      el("label", {}, t("Código"), newCode),
      el("label", {}, t("Categoría"), newGroup),
      el("label", {}, t("Proveedor"), newSupplier),
      el("div", { class: "agenda-actions" }, add)),
  );
  document.body.classList.add("wide");
}

function saleBlock(products, cur, method) {
  const onSale = products.filter((p) => p.is_active && (p.stock === null || p.stock > 0));
  if (onSale.length === 0) return el("p", { class: "small muted" }, t("No hay productos a la venta. Cargalos en Productos."));
  const option = (p) => el("option", { value: String(p.id) }, `${p.name} · ${money(p.price_minor, cur)}${p.stock !== null ? ` · ${t("quedan {0}", p.stock)}` : ""}`);
  const groups = [...new Set(onSale.map((p) => p.category || ""))];
  const pick = el("select", { "aria-label": t("Producto") }, groups.length > 1
    ? groups.map((g) => el("optgroup", { label: g || t("Sin categoría") }, onSale.filter((p) => (p.category || "") === g).map(option)))
    : onSale.map(option));
  const quantity = el("input", { type: "number", min: 1, max: 1000, step: "1", value: "1", "aria-label": t("Cantidad") });
  const how = el("select", { "aria-label": t("Medio de pago") }, ["cash", "transfer", "card", "other"].map((key) => el("option", { value: key }, method(key))));
  const sell = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const units = Number(quantity.value);
    if (!Number.isInteger(units) || units < 1) return toast(t("Revisá la cantidad."));
    if (await busyDo(sell, () => api("/api/product-sales", { product_id: Number(pick.value), quantity: units, method: how.value }), t("Venta cargada"))) route();
  } }, t("Cargar venta"));
  const byCode = onSale.some((p) => p.code) && el("input", { class: "sale-code", maxlength: 40, placeholder: t("Código o código de barras"), "aria-label": t("Buscar por código"), onkeydown: (event) => {
    if (event.key !== "Enter") return;
    event.preventDefault();
    const found = onSale.find((p) => (p.code || "").toLowerCase() === event.target.value.trim().toLowerCase());
    if (!found) return toast(t("No hay un producto con ese código."));
    pick.value = String(found.id);
    event.target.value = "";
    quantity.focus();
  } });
  return el("div", { class: "sale-form" },
    byCode && el("label", {}, t("Por código"), byCode),
    el("label", {}, t("Producto"), pick),
    el("div", { class: "grid-2" }, el("label", {}, t("Cantidad"), quantity), el("label", {}, t("Medio de pago"), how)),
    el("div", { class: "agenda-actions" }, sell));
}

async function panelPromosPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const cur = business.currency;
  const head = [el("div", { class: "panel-head" }, el("h1", {}, business.name)), panelTabs("promos", owner)];
  if (!owner) return show(...head, el("p", { class: "notice" }, t("Las promociones las maneja el dueño del negocio.")));
  const [coupons, cards, campaigns, customers, packages, rules, services] = await Promise.all([api("/api/coupons"), api("/api/gift-cards"), api("/api/campaigns"), api("/api/customers"), api("/api/packages"), api("/api/price-rules"), api("/api/services")]);
  const toggle = (path, item, label) => el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
    if (await busyDo(event.currentTarget, () => api(path, { is_active: !item.is_active }, "PATCH"), item.is_active ? t("{0} apagado", label) : t("{0} activo", label))) route();
  } }, item.is_active ? t("Apagar") : t("Activar"));
  const today = localDay(new Date(), business.timezone);
  // Coupons: a code, a percentage or an amount off, with uses and an end date if wanted.
  const code = el("input", { maxlength: 30, placeholder: "VERANO10", autocapitalize: "characters", "aria-label": t("Código") });
  const kind = el("select", { "aria-label": t("Tipo") }, el("option", { value: "percent" }, t("Porcentaje")), el("option", { value: "fixed" }, t("Monto fijo")));
  const value = el("input", { type: "number", min: 1, step: "1", "aria-label": t("Descuento") });
  const uses = el("input", { type: "number", min: 1, step: "1", placeholder: t("Sin límite"), "aria-label": t("Usos") });
  const until = el("input", { type: "date", min: today, "aria-label": t("Vale hasta") });
  const since = el("input", { type: "date", min: today, "aria-label": t("Vale desde") });
  const oncePer = el("input", { type: "checkbox" });
  const firstOnly = el("input", { type: "checkbox" });
  const showPublic = el("input", { type: "checkbox" });
  const couponTag = el("input", { maxlength: 30, placeholder: t("Solo con la etiqueta (opcional)"), "aria-label": t("Solo con la etiqueta") });
  const perCustomer = el("input", { type: "number", min: 0, max: 100, step: "1", placeholder: t("Sin límite"), "aria-label": t("Usos por cliente") });
  const maxOff = el("input", { type: "number", min: 0, step: "1", placeholder: t("Sin tope"), "aria-label": t("Tope del descuento") });
  const minPrice = el("input", { type: "number", min: 0, step: "1", placeholder: t("Sin mínimo"), "aria-label": t("Monto mínimo del turno") });
  const couponDays = [0, 1, 2, 3, 4, 5, 6].map((i) => [weekdayNames([i]), i]).map(([name, i]) => el("label", { class: "check small" }, el("input", { type: "checkbox", value: String(i) }), ` ${name}`));
  const addCoupon = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (!/^[A-Za-z0-9-]{3,30}$/.test(code.value.trim())) return toast(t("El código lleva de 3 a 30 letras, números o guiones."));
    const amount = Number(value.value);
    if (!Number.isFinite(amount) || amount <= 0 || (kind.value === "percent" && amount > 100)) return toast(t("Revisá el descuento."));
    const body = { code: code.value.trim(), kind: kind.value, value: kind.value === "percent" ? Math.round(amount) : Math.round(amount * 100) };
    if (uses.value) body.max_uses = Number(uses.value);
    if (until.value) body.valid_until = until.value;
    if (since.value) body.valid_from = since.value;
    if (Number(perCustomer.value) > 0) body.max_uses_per_customer = Math.min(100, Math.round(Number(perCustomer.value)));
    if (kind.value === "percent" && Number(maxOff.value) > 0) body.max_discount_minor = Math.round(Number(maxOff.value) * 100);
    if (since.value && until.value && since.value > until.value) return toast(t("Revisá las fechas."));
    if (oncePer.checked) body.once_per_customer = true;
    if (firstOnly.checked) body.first_visit_only = true;
    if (showPublic.checked) body.public = true;
    if (couponTag.value.trim()) body.only_tag = couponTag.value.trim();
    if (minPrice.value) {
      const minimum = Math.round(Number(minPrice.value) * 100);
      if (!Number.isFinite(minimum) || minimum < 0) return toast(t("Revisá el monto."));
      body.min_price_minor = minimum;
    }
    const picked = couponDays.map((label) => label.querySelector("input")).filter((box) => box.checked).map((box) => Number(box.value));
    if (picked.length && picked.length < 7) body.weekdays = picked;
    if (await busyDo(addCoupon, () => api("/api/coupons", body), t("Cupón creado"))) route();
  } }, t("Crear cupón"));
  const batchPrefix = el("input", { maxlength: 12, placeholder: "RIFA", autocapitalize: "characters", "aria-label": t("Prefijo") });
  const batchCount = el("input", { type: "number", min: 1, max: 100, step: "1", value: "10", "aria-label": t("Cantidad") });
  const makeBatch = el("button", { class: "btn secondary small-btn coupon-batch", type: "button", onclick: async () => {
    if (!/^[A-Za-z0-9]{2,12}$/.test(batchPrefix.value.trim())) return toast(t("El prefijo lleva de 2 a 12 letras o números."));
    const amount = Number(value.value);
    if (!Number.isFinite(amount) || amount <= 0 || (kind.value === "percent" && amount > 100)) return toast(t("Revisá el descuento."));
    const body = { prefix: batchPrefix.value.trim(), count: Math.max(1, Math.min(100, Math.round(Number(batchCount.value) || 1))), kind: kind.value, value: kind.value === "percent" ? Math.round(amount) : Math.round(amount * 100) };
    if (until.value) body.valid_until = until.value;
    let made = null;
    if (await busyDo(makeBatch, async () => { made = await api("/api/coupons/batch", body); }, t("Códigos creados"))) {
      saveCsv(`codigos-${body.prefix.toLowerCase()}.csv`, [[t("Código"), t("Descuento"), t("Vale hasta")], ...made.map((c) => [c.code, couponText(c), c.valid_until || ""])]);
      route();
    }
  } }, t("Crear varios de un uso"));
  const couponText = (c) => (c.kind === "percent" ? t("{0}% de descuento", c.value) : t("{0} de descuento", money(c.value, cur)));
  // Gift cards: an amount, who it's for and when it ends.
  const amount = el("input", { type: "number", min: 1, step: "1", "aria-label": t("Monto") });
  const recipient = el("input", { maxlength: 120, placeholder: t("Para quién (opcional)"), "aria-label": t("Para quién") });
  const giftMessage = el("input", { maxlength: 300, placeholder: t("Un mensaje (opcional)"), "aria-label": t("Mensaje de la gift card") });
  const expires = el("input", { type: "date", min: today, "aria-label": t("Vence") });
  const cardServices = services.map((s) => el("label", { class: "check small" }, el("input", { type: "checkbox", value: String(s.id) }), ` ${s.name}`));
  const addCard = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const minor = Math.round(Number(amount.value) * 100);
    if (!Number.isFinite(minor) || minor <= 0) return toast(t("Revisá el monto."));
    const body = { amount_minor: minor, recipient: recipient.value.trim(), message: giftMessage.value.trim() };
    if (expires.value) body.expires_at = expires.value;
    const onlyFor = cardServices.map((label) => label.querySelector("input")).filter((box) => box.checked).map((box) => Number(box.value));
    if (onlyFor.length > 0) body.service_ids = onlyFor;
    if (await busyDo(addCard, () => api("/api/gift-cards", body), t("Gift card creada"))) route();
  } }, t("Crear gift card"));
  // Campaigns: who it reaches first, then the message (simulated, only to who accepts promotions).
  const tags = [...new Set(customers.flatMap((c) => c.tags))].sort();
  const tag = el("select", { "aria-label": t("Etiqueta") }, el("option", { value: "" }, t("Todos los que aceptan promociones")), tags.map((x) => el("option", { value: x }, x)));
  const inactive = el("input", { type: "number", min: 7, max: 3650, step: "1", placeholder: t("Opcional"), "aria-label": t("Sin venir hace (días)") });
  const body = el("textarea", { rows: 3, maxlength: 500, placeholder: t("Hola {nombre}, esta semana tenés 10% en todos los servicios."), "aria-label": t("Mensaje") });
  const reach = el("p", { class: "small muted", "aria-live": "polite" });
  const audience = () => {
    const filters = {};
    if (tag.value) filters.tag = tag.value;
    if (inactive.value) filters.inactive_days = Number(inactive.value);
    return filters;
  };
  const count = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => busyDo(count, async () => {
    const result = await api("/api/campaigns/audience", audience());
    reach.textContent = result.recipients === 1 ? t("Le llega a 1 cliente.") : t("Le llega a {0} clientes.", result.recipients);
  }) }, t("Ver a cuántos llega"));
  const send = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (body.value.trim().length < 5) return toast(t("Escribí el mensaje."));
    if (await busyDo(send, () => api("/api/campaigns", { ...audience(), body: body.value.trim() }), t("Campaña enviada (simulada)"))) route();
  } }, t("Enviar campaña"));
  show(
    ...head,
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Cupones")),
      coupons.some((c) => c.max_uses === 1 && c.uses === 0 && c.is_active) && el("button", { class: "btn secondary small-btn unused-codes", type: "button", onclick: () => {
        const unused = coupons.filter((c) => c.max_uses === 1 && c.uses === 0 && c.is_active);
        saveCsv("codigos-sin-usar.csv", [[t("Código"), t("Descuento"), t("Vale hasta")], ...unused.map((c) => [c.code, couponText(c), c.valid_until || ""])]);
      } }, t("Bajar los códigos de un uso sin usar (CSV)")),
      el("p", { class: "small muted" }, t("El cliente escribe el código al reservar y el descuento sale del precio.")),
      coupons.length === 0 ? el("p", { class: "small muted" }, t("No hay cupones.")) : el("ul", { class: "cash-list" }, coupons.map((c) => el("li", { class: `card cash-item promo-item${c.is_active ? "" : " off"}`, "data-coupon": c.id },
        el("strong", {}, c.code),
        el("span", {}, [couponText(c), c.max_uses ? t("{0} de {1} usos", c.uses, c.max_uses) : t("{0} usos", c.uses), c.valid_from && t("desde el {0}", longDay(c.valid_from)), c.valid_until && t("hasta el {0}", longDay(c.valid_until)), c.once_per_customer && t("una vez por cliente"), c.first_visit_only && t("solo primera visita"), c.public && t("se ve en tu página"), c.only_tag && t("solo {0}", c.only_tag), c.min_price_minor > 0 && t("desde {0}", money(c.min_price_minor, cur)), c.max_discount_minor > 0 && t("tope {0}", money(c.max_discount_minor, cur)), c.max_uses_per_customer > 0 && t("hasta {0} por cliente", c.max_uses_per_customer), (c.weekdays || []).length > 0 && t("solo {0}", weekdayNames(c.weekdays))].filter(Boolean).join(" · ")),
        el("span", { class: "tag" }, c.is_active ? t("Activo") : t("Apagado")),
        toggle(`/api/coupons/${c.id}`, c, c.code)))),
      el("div", { class: "grid-2" }, el("label", {}, t("Código"), code), el("label", {}, t("Tipo"), kind)),
      el("div", { class: "grid-2" }, el("label", {}, t("Descuento (% o $)"), value), el("label", {}, t("Usos"), uses)),
      el("label", {}, t("Vale desde (opcional)"), since),
      el("label", {}, t("Tope del descuento, para porcentajes (opcional)"), maxOff),
      el("label", {}, t("Usos por cliente (opcional)"), perCustomer),
      el("label", {}, t("Vale hasta (opcional)"), until),
      el("label", { class: "check small" }, oncePer, t(" Una vez por cliente")),
      el("label", { class: "check small" }, firstOnly, t(" Solo para la primera visita")),
      el("label", { class: "check small" }, showPublic, t(" Mostrarlo en mi página como promo")),
      couponTag,
      el("label", {}, t("Monto mínimo del turno"), minPrice),
      el("fieldset", { class: "coupon-days" }, el("legend", { class: "small" }, t("Días en que vale (ninguno es todos)")), el("div", { class: "row" }, couponDays)),
      el("div", { class: "agenda-actions" }, addCoupon),
      el("p", { class: "small muted" }, t("O muchos códigos de un solo uso con el mismo descuento, para volantes o un sorteo:")),
      el("div", { class: "row" }, batchPrefix, batchCount, makeBatch)),
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Gift cards")),
      el("p", { class: "small muted" }, t("Un código con saldo para regalar. Se usa al reservar y paga la seña o el turno.")),
      cards.length === 0 ? el("p", { class: "small muted" }, t("No hay gift cards.")) : el("ul", { class: "cash-list" }, cards.map((g) => el("li", { class: `card cash-item promo-item${g.is_active ? "" : " off"}`, "data-card": g.id },
        el("strong", {}, g.code),
        el("span", {}, [t("Saldo {0} de {1}", money(g.balance_minor, cur), money(g.amount_minor, cur)), g.recipient, g.expires_at && t("vence el {0}", longDay(g.expires_at)), (g.service_ids || []).length > 0 && t("solo {0}", services.filter((s) => g.service_ids.includes(s.id)).map((s) => s.name).join(", "))].filter(Boolean).join(" · ")),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: () => share(t("Gift card de {0}", business.name), t("Te regalo {0} en {1}. Código: {2}. Reservá en {3}", money(g.balance_minor, cur), business.name, g.code, `${location.origin}/${business.slug}`)) }, t("Compartir")),
        toggle(`/api/gift-cards/${g.id}`, g, g.code)))),
      el("div", { class: "grid-2" }, el("label", {}, t("Monto"), amount), el("label", {}, t("Vence (opcional)"), expires)),
      services.length > 1 && el("details", { class: "small gift-services" }, el("summary", {}, t("Solo para algunos servicios (opcional)")), el("div", { class: "check-grid" }, cardServices)),
      el("label", {}, t("Para quién"), recipient),
      el("label", {}, t("Mensaje de la gift card"), giftMessage),
      el("div", { class: "agenda-actions" }, addCard)),
    packagesBlock(packages, services, cur),
    expiringBlock(business),
    giftsExpiringBlock(business),
    priceRulesBlock(rules, services),
    el("section", { class: "card settings-block campaign-block" },
      el("h2", {}, t("Campañas")),
      el("p", { class: "notice small" }, t("Simuladas: no le llegan a nadie todavía. Solo van a clientes que aceptan promociones.")),
      el("div", { class: "grid-2" }, el("label", {}, t("A quiénes"), tag), el("label", {}, t("Sin venir hace (días)"), inactive)),
      el("label", {}, t("Mensaje ({nombre} se cambia por el nombre)"), body),
      reach,
      el("div", { class: "agenda-actions" }, count, send),
      campaigns.length > 0 && el("h3", {}, t("Enviadas")),
      campaigns.length > 0 && el("ul", { class: "cash-list" }, campaigns.slice(0, 10).map((c) => el("li", { class: "card message-item" },
        el("div", { class: "row between" }, el("strong", {}, capital(dayLabel(localDay(new Date(c.created_at), business.timezone)))), el("span", { class: "tag" }, c.recipients === 1 ? t("1 cliente") : t("{0} clientes", c.recipients))),
        el("p", { class: "small pre" }, c.body))))),
  );
  document.body.classList.add("wide");
}

function specialDaysBlock(resource, owner) {
  const list = el("ul", { class: "closure-list" });
  const hm = (value) => value.slice(0, 5);
  const draw = async () => {
    const days = await api(`/api/resources/${resource.id}/special-days`);
    list.replaceChildren(...(days.length ? days.map((d) => el("li", { class: "card closure-item" },
      el("span", {}, `${capital(longDay(d.day))}: ${d.hours.length ? d.hours.map((h) => t("{0} a {1}", hm(h.starts), hm(h.ends))).join(", ") : t("cerrado")}`),
      owner && el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/resources/${resource.id}/special-days/${d.day}`, { hours: [] }, "PUT"), t("Vuelve al horario de siempre"))) draw().catch(failed);
      } }, t("Quitar")))) : [el("li", { class: "small muted" }, t("Sin horarios especiales."))]));
  };
  const day = el("input", { type: "date", min: new Date().toISOString().slice(0, 10), "aria-label": t("Día") });
  const from = el("input", { type: "time", value: "10:00", "aria-label": t("Desde") });
  const to = el("input", { type: "time", value: "14:00", "aria-label": t("Hasta") });
  const save = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (!day.value) return toast(t("Elegí el día."));
    if (!from.value || !to.value || from.value >= to.value) return toast(t("Cada horario tiene que empezar antes de terminar."));
    if (await busyDo(save, () => api(`/api/resources/${resource.id}/special-days/${day.value}`, { hours: [{ starts: from.value, ends: to.value }] }, "PUT"), t("Horario especial guardado"))) draw().catch(failed);
  } }, t("Guardar horario especial"));
  draw().catch(failed);
  return el("details", { class: "edit-block special-days" },
    el("summary", {}, t("Horarios especiales por fecha")),
    el("p", { class: "small muted" }, t("Ese día vale este horario en lugar del de siempre.")),
    list,
    owner && el("div", { class: "special-form" },
      el("label", {}, t("Día"), day),
      el("div", { class: "grid-2" }, el("label", {}, t("Desde"), from), el("label", {}, t("Hasta"), to)),
      el("div", { class: "agenda-actions" }, save)));
}

async function panelActivityPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const head = [el("div", { class: "panel-head" }, el("h1", {}, business.name)), panelTabs("actividad", owner)];
  if (!owner) return show(...head, el("p", { class: "notice" }, t("La actividad del equipo la ve el dueño del negocio.")));
  const today = localDay(new Date(), zone);
  const asked = new URLSearchParams(location.search).get("hasta");
  const to = /^\d{4}-\d{2}-\d{2}$/.test(asked || "") ? asked : today;
  const from = shiftDay(to, -6);
  const entries = await api(`/api/activity?from=${from}&to=${to}`);
  const people = [...new Set(entries.map((e) => e.user_name).filter(Boolean))].sort();
  const state = { who: null };
  const list = el("ul", { class: "cash-list activity-list" });
  const draw = () => {
    const shown = entries.filter((e) => state.who === null || e.user_name === state.who);
    list.replaceChildren(...(shown.length ? shown.map((e) => el("li", { class: "card cash-item activity-item" },
      el("strong", {}, `${capital(dayLabel(localDay(new Date(e.at), zone)))} ${clock(e.at, zone)}`),
      el("span", {},
        el("span", { class: "block" }, [e.user_name || t("Alguien que ya no está"), t(ACTIONS[e.action] || e.action)].join(" · ")),
        el("span", { class: "small muted" }, [e.customer_name, e.service_name,
          e.booking_starts_at && t("turno del {0} {1}", dayLabel(localDay(new Date(e.booking_starts_at), zone)), clock(e.booking_starts_at, zone)),
          e.moved_to && t("pasó al {0} {1}", dayLabel(localDay(new Date(e.moved_to), zone)), clock(e.moved_to, zone)),
          e.action === "status_changed" && e.status && t(BOOKING_STATES[e.status] || e.status)].filter(Boolean).join(" · "))),
      e.amount_minor !== null && e.amount_minor !== undefined ? el("span", { class: "price" }, money(e.amount_minor, business.currency)) : el("span"))) : [el("li", { class: "small muted" }, t("Nadie hizo cambios en estos días."))]));
  };
  const filters = people.length > 1 && el("div", { class: "filters", role: "group", "aria-label": t("Quién") },
    [[null, t("Todos")], ...people.map((p) => [p, p])].map(([value, label]) => el("button", {
      type: "button", class: `chip${value === null ? " on" : ""}`, "aria-pressed": String(value === null),
      onclick: (event) => {
        state.who = value;
        filters.querySelectorAll("button").forEach((b) => { b.classList.toggle("on", b === event.currentTarget); b.setAttribute("aria-pressed", String(b === event.currentTarget)); });
        draw();
      },
    }, label)));
  show(
    ...head,
    el("div", { class: "day-nav no-print" },
      el("a", { class: "btn secondary small-btn", href: `/panel/actividad?hasta=${shiftDay(to, -7)}`, "aria-label": t("Semana anterior") }, "‹"),
      el("a", { class: "btn secondary small-btn", href: "/panel/actividad" }, t("Esta semana")),
      el("a", { class: "btn secondary small-btn", href: `/panel/actividad?hasta=${shiftDay(to, 7)}`, "aria-label": t("Semana siguiente") }, "›")),
    el("h2", { class: "agenda-day" }, t("Del {0} al {1}", longDay(from), longDay(to))),
    el("p", { class: "small muted" }, t("Quién del equipo cargó, cambió o cobró cada turno desde el panel.")),
    filters,
    entries.length > 0 && el("p", { class: "no-print" }, el("button", { class: "btn secondary small-btn activity-csv", type: "button", onclick: () => saveCsv(`actividad-${from}-${to}.csv`, [
      [t("Cuándo"), t("Quién"), t("Qué"), t("Cliente"), t("Servicio")],
      ...entries.filter((e) => state.who === null || e.user_name === state.who).map((e) => [`${localDay(new Date(e.at), zone)} ${clock(e.at, zone)}`, e.user_name, e.action, e.customer_name, e.service_name]),
    ]) }, t("Bajar la actividad (CSV)"))),
    list,
  );
  draw();
  document.body.classList.add("wide");
}

function pausedText(business) {
  return business.online_paused_until
    ? t("{0} no toma reservas online hasta el {1}. Escribile o llamá para pedir un turno.", business.name, longDay(business.online_paused_until))
    : t("Por ahora {0} no toma reservas online. Escribile o llamá para pedir un turno.", business.name);
}

function serviceForm(service, resources, cur, done, services = []) {
  const s = service || { name: "", description: "", duration_minutes: 30, buffer_minutes: 0, category: "", color: "", price_minor: 0, deposit_kind: "none", deposit_value: 0, online: true, capacity: 1, resource_ids: resources.filter((r) => r.is_active).map((r) => r.id).slice(0, 1), questions: [], customer_note: "" };
  const name = el("input", { maxlength: 80, value: s.name, "aria-label": t("Nombre del servicio") });
  const description = el("textarea", { rows: 2, maxlength: 500, "aria-label": t("Descripción") });
  description.value = s.description || "";
  const duration = el("input", { type: "number", min: 5, max: 1440, step: "5", value: String(s.duration_minutes), "aria-label": t("Duración (minutos)") });
  const buffer = el("input", { type: "number", min: 0, max: 240, step: "5", value: String(s.buffer_minutes || 0), "aria-label": t("Pausa después (minutos)") });
  const category = el("input", { maxlength: 60, value: s.category || "", placeholder: t("Cortes, color, clases..."), "aria-label": t("Categoría") });
  const ownColor = el("input", { type: "checkbox" });
  ownColor.checked = Boolean(s.color);
  const color = el("input", { type: "color", value: s.color || "#3949ab", "aria-label": t("Color en la agenda") });
  const price = el("input", { type: "number", min: 0, step: "1", value: String(s.price_minor / 100), "aria-label": t("Precio") });
  const wasPrice = el("input", { type: "number", min: 0, step: "1", value: s.was_price_minor ? String(s.was_price_minor / 100) : "", placeholder: t("Vacío: sin oferta"), "aria-label": t("Precio anterior (oferta)") });
  const bufferBefore = el("input", { type: "number", min: 0, max: 240, step: "5", value: String(s.buffer_before_minutes || 0), "aria-label": t("Pausa antes (minutos)") });
  const firstOnly = el("input", { type: "checkbox", checked: s.first_slot_only || null });
  const fixedBox = el("input", { maxlength: 200, value: (s.fixed_times || []).join(", "), placeholder: "09:00, 11:30, 16:00", "aria-label": t("Horarios fijos") });
  const repeatMax = el("input", { type: "number", min: 0, max: 12, step: "1", value: String(s.weekly_repeat_max || 0), "aria-label": t("Repetir cada semana hasta") });
  const hidePrice = el("input", { type: "checkbox", checked: s.price_hidden || null });
  const consentBox = el("textarea", { rows: 2, maxlength: 1000, placeholder: t("Por ejemplo: Sé que el tratamiento puede causar enrojecimiento."), "aria-label": t("Consentimiento") });
  consentBox.value = s.consent_text || "";
  const optionsBox = el("input", { maxlength: 100, value: (s.price_options || []).map((m) => m / 100).join(", "), placeholder: "10000, 15000, 20000", "aria-label": t("Precios a elegir") });
  const askPhoto = el("input", { type: "checkbox", checked: s.ask_photo || null });
  const variantsBox = el("textarea", { rows: 3, maxlength: 600, placeholder: t("Uno por línea: nombre; minutos de más; precio de más. Por ejemplo: Pelo largo; 15; 3000"), "aria-label": t("Opciones del servicio") });
  variantsBox.value = (s.variants || []).map((v) => `${v.name}; ${v.minutes || 0}; ${(v.price_minor || 0) / 100}`).join("\n");
  const requestOnly = el("input", { type: "checkbox", checked: s.request_only || null });
  const membersOnly = el("input", { type: "checkbox", checked: s.members_only || null });
  const teamTemplate = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Por ejemplo: Fórmula: · Tiempo: · Próxima vez:"), "aria-label": t("Plantilla de la nota del equipo") });
  teamTemplate.value = s.team_note_template || "";
  const prepare = el("input", { maxlength: 300, value: s.prepare_text || "", placeholder: t("Por ejemplo: venir con el pelo seco"), "aria-label": t("Qué traer o cómo prepararse") });
  const groupOff = el("input", { type: "number", min: 0, max: 80, step: "1", value: String(s.group_discount_percent || 0), "aria-label": t("Descuento por grupo (%)") });
  const kind = el("select", { "aria-label": t("Seña") }, [["none", t("Sin seña")], ["percent", t("Porcentaje del precio")], ["fixed", t("Monto fijo")]].map(([value, label]) => el("option", { value }, label)));
  kind.value = s.deposit_kind;
  const deposit = el("input", { type: "number", min: 0, step: "1", value: String(s.deposit_kind === "fixed" ? s.deposit_value / 100 : s.deposit_value || ""), "aria-label": t("Valor de la seña") });
  const syncDeposit = () => { deposit.disabled = kind.value === "none"; };
  kind.addEventListener("change", syncDeposit);
  syncDeposit();
  const capacity = el("input", { type: "number", min: 1, max: 200, step: "1", value: String(s.capacity || 1), "aria-label": t("Personas a la vez") });
  const online = el("input", { type: "checkbox" });
  online.checked = s.online !== false;
  const oncePer = el("input", { type: "checkbox" });
  oncePer.checked = Boolean(s.once_per_customer);
  const hideLength = el("input", { type: "checkbox" });
  hideLength.checked = Boolean(s.hide_duration);
  const ownStep = el("select", { "aria-label": t("Cada cuánto empieza") }, [[0, t("Como el negocio")], [10, "10 min"], [15, "15 min"], [20, "20 min"], [30, "30 min"], [45, "45 min"], [60, "60 min"], [90, "90 min"], [120, "120 min"]].map(([value, label]) => el("option", { value: String(value) }, label)));
  ownStep.value = String([0, 10, 15, 20, 30, 45, 60, 90, 120].includes(s.slot_step_minutes || 0) ? s.slot_step_minutes || 0 : 0);
  const maxComing = el("input", { type: "number", min: 0, max: 50, step: "1", value: String(s.max_upcoming || 0), "aria-label": t("Turnos próximos por cliente") });
  const featured = el("input", { type: "checkbox" });
  featured.checked = Boolean(s.featured);
  const onlineSeats = el("input", { type: "number", min: 0, max: 500, step: "1", value: String(s.online_capacity || 0), "aria-label": t("Lugares online") });
  const minSeats = el("input", { type: "number", min: 0, max: 500, step: "1", value: String(s.min_seats || 0), "aria-label": t("Mínimo para dictarla") });
  const onlyTag = el("input", { maxlength: 30, value: s.only_tag || "", placeholder: t("socio"), "aria-label": t("Solo clientes con la etiqueta") });
  const needs = el("select", { "aria-label": t("Antes tiene que haber hecho") }, el("option", { value: "0" }, t("Nada")),
    services.filter((x) => !service || x.id !== service.id).map((x) => el("option", { value: String(x.id), selected: x.id === s.requires_service_id }, x.name)));
  const suggest = el("select", { "aria-label": t("Ofrecer después de reservar") }, el("option", { value: "0" }, t("Nada")),
    services.filter((x) => !service || x.id !== service.id).map((x) => el("option", { value: String(x.id), selected: x.id === s.suggest_service_id }, x.name)));
  const ownCommission = el("input", { type: "number", min: 0, max: 100, step: "1", value: String(s.commission_percent || 0), "aria-label": t("Comisión de este servicio (%)") });
  const ownBadge = el("input", { maxlength: 20, value: s.badge || "", placeholder: "-20%", "aria-label": t("Etiqueta en la página") });
  const ownReminder = el("input", { type: "number", min: 0, max: 168, step: "1", value: String(s.reminder_hours || 0), "aria-label": t("Recordatorio (horas antes)") });
  const priceNote = el("input", { maxlength: 40, value: s.price_note || "", placeholder: t("por sesión"), "aria-label": t("Aclaración del precio") });
  const meeting = el("input", { type: "url", maxlength: 300, value: s.meeting_url || "", placeholder: "https://meet.google.com/...", "aria-label": t("Link de videollamada") });
  const video = el("input", { type: "url", maxlength: 300, value: s.video_url || "", placeholder: "https://...", "aria-label": t("Video (link)") });
  const keepDeposit = el("input", { type: "checkbox" });
  keepDeposit.checked = Boolean(s.deposit_non_refundable);
  const keywordsBox = el("input", { maxlength: 200, value: s.keywords || "", placeholder: t("pelo, tijera, mechas"), "aria-label": t("Otras palabras para encontrarlo") });
  const includesBox = el("textarea", { rows: 3, maxlength: 900, placeholder: t("Lavado\nSecado"), "aria-label": t("Qué incluye") });
  includesBox.value = (s.includes || []).join("\n");
  const linkOnly = el("input", { type: "checkbox" });
  linkOnly.checked = Boolean(s.unlisted);
  const photo = el("input", { type: "url", maxlength: 300, value: s.photo_url || "", placeholder: "https://...", "aria-label": t("Foto del servicio") });
  const maxSeats = el("input", { type: "number", min: 0, max: 500, step: "1", value: String(s.max_seats || 0), "aria-label": t("Personas por reserva") });
  const arriveEarly = el("input", { type: "number", min: 0, max: 120, step: "5", value: String(s.arrive_early_minutes || 0), "aria-label": t("Llegar antes (minutos)") });
  const gapDays = el("input", { type: "number", min: 0, max: 365, step: "1", value: String(s.min_days_between || 0), "aria-label": t("Días entre turnos del mismo cliente") });
  const followDays = el("input", { type: "number", min: 0, max: 365, step: "1", value: String(s.followup_days || 0), "aria-label": t("Mensaje de seguimiento (días después)") });
  const followText = el("input", { maxlength: 300, value: s.followup_message || "", placeholder: t("Por ejemplo: ¿cómo seguís? Si te molesta, escribinos."), "aria-label": t("Texto del seguimiento") });
  const startFrom = el("input", { type: "time", value: s.starts_from ? s.starts_from.slice(0, 5) : "", "aria-label": t("Empieza desde las") });
  const startUntil = el("input", { type: "time", value: s.starts_until ? s.starts_until.slice(0, 5) : "", "aria-label": t("Empieza hasta las") });
  const atHome = el("input", { type: "checkbox" });
  atHome.checked = Boolean(s.at_home);
  const returning = el("input", { type: "checkbox" });
  returning.checked = Boolean(s.returning_only);
  const noteHint = el("input", { maxlength: 120, value: s.note_hint || "", placeholder: t("Por ejemplo: ¿qué te querés hacer?"), "aria-label": t("Qué escribir en la nota") });
  const noteNeeded = el("input", { type: "checkbox" });
  noteNeeded.checked = Boolean(s.note_required);
  const attendee = el("input", { type: "checkbox" });
  attendee.checked = Boolean(s.asks_attendee);
  const fromDay = el("input", { type: "date", value: s.available_from || "", "aria-label": t("Se reserva desde") });
  const untilDay = el("input", { type: "date", value: s.available_until || "", "aria-label": t("Se reserva hasta") });
  const perWeek = el("input", { type: "number", min: 0, max: 50, step: "1", value: String(s.max_per_week || 0), "aria-label": t("Turnos por semana por cliente") });
  const approve = el("input", { type: "checkbox" });
  approve.checked = Boolean(s.requires_approval);
  const firstDeposit = el("input", { type: "checkbox" });
  firstDeposit.checked = Boolean(s.deposit_first_visit_only);
  const note = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Vení con el pelo limpio, traé ropa cómoda..."), "aria-label": t("Indicaciones para el cliente") });
  note.value = s.customer_note || "";
  const givers = resources.map((r) => {
    const box = el("input", { type: "checkbox", value: String(r.id) });
    box.checked = s.resource_ids.includes(r.id);
    return el("label", { class: "check small" }, box, ` ${r.name}`);
  });
  const questions = el("div", { class: "question-edit" });
  const questionRow = (q = { label: "", required: false }) => {
    const label = el("input", { maxlength: 120, value: q.label, placeholder: t("¿Tenés alguna alergia?"), "aria-label": t("Pregunta") });
    const required = el("input", { type: "checkbox" });
    required.checked = q.required;
    const row = el("div", { class: "question-row" }, label, el("label", { class: "check small" }, required, t(" Obligatoria")),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: () => row.remove() }, t("Quitar")));
    return row;
  };
  (s.questions || []).forEach((q) => questions.append(questionRow(q)));
  const addQuestion = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => {
    if (questions.children.length >= 10) return toast(t("Hasta 10 preguntas."));
    questions.append(questionRow());
  } }, t("Agregar pregunta"));
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const minutes = Number(duration.value);
    const minor = Math.round(Number(price.value) * 100);
    const ids = givers.map((g) => g.querySelector("input")).filter((b) => b.checked).map((b) => Number(b.value));
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (!Number.isInteger(minutes) || minutes < 5 || minutes > 1440) return toast(t("La duración va de 5 a 1440 minutos."));
    if (!Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
    const was = wasPrice.value.trim() === "" ? 0 : Math.round(Number(wasPrice.value) * 100);
    if (!Number.isFinite(was) || was < 0) return toast(t("Revisá el precio anterior."));
    if (was > 0 && was <= minor) return toast(t("El precio anterior tiene que ser mayor que el precio."));
    if (ids.length === 0) return toast(t("Elegí quién da el servicio."));
    if (meeting.value.trim() && !/^https:\/\/\S+$/.test(meeting.value.trim())) return toast(t("El link tiene que empezar con https://"));
    if (photo.value.trim() && !safePhoto(photo.value.trim())) return toast(t("El link tiene que empezar con https://"));
    if (fromDay.value && untilDay.value && fromDay.value > untilDay.value) return toast(t("La fecha de inicio tiene que ser antes del final."));
    let depositValue = 0;
    if (kind.value === "percent") {
      depositValue = Math.round(Number(deposit.value));
      if (!(depositValue >= 1 && depositValue <= 100)) return toast(t("La seña en porcentaje va de 1 a 100."));
    } else if (kind.value === "fixed") {
      depositValue = Math.round(Number(deposit.value) * 100);
      if (!(depositValue > 0)) return toast(t("Revisá la seña."));
    }
    const fixedTimes = [...new Set(fixedBox.value.split(/[,\s]+/).filter(Boolean))];
    if (fixedTimes.some((x) => !/^([01]\d|2[0-3]):[0-5]\d$/.test(x))) return toast(t("Los horarios fijos van como 09:00, separados por comas."));
    const priceOptions = optionsBox.value.split(/[,\s]+/).filter(Boolean).map((x) => Math.round(Number(x) * 100));
    if (priceOptions.some((x) => !Number.isFinite(x) || x < 0) || priceOptions.length > 5) return toast(t("Hasta 5 precios, con números."));
    const versions = variantsBox.value.split("\n").map((line) => line.split(";").map((x) => x.trim())).filter((parts) => parts[0])
      .map(([vname, vmin, vprice]) => ({ name: vname.slice(0, 80), minutes: Math.max(0, Math.round(Number(vmin) || 0)), price_minor: Math.max(0, Math.round((Number(vprice) || 0) * 100)) }));
    if (versions.length > 6) return toast(t("Hasta 6 opciones."));
    const asked = [...questions.querySelectorAll(".question-row")].map((row) => ({ label: row.querySelector("input").value.trim(), required: row.querySelector("input[type=checkbox]").checked })).filter((q) => q.label);
    const body = {
      name: name.value.trim(), description: description.value.trim(), duration_minutes: minutes,
      buffer_minutes: Math.max(0, Math.round(Number(buffer.value) || 0)), category: category.value.trim(),
      color: ownColor.checked ? color.value.toUpperCase() : "", price_minor: minor, was_price_minor: was, deposit_kind: kind.value,
      deposit_value: depositValue, online: online.checked, capacity: Math.max(1, Math.round(Number(capacity.value) || 1)),
      resource_ids: ids, questions: asked, customer_note: note.value.trim(),
      meeting_url: meeting.value.trim(), at_home: atHome.checked, returning_only: returning.checked,
      slot_step_minutes: Number(ownStep.value),
      once_per_customer: oncePer.checked, hide_duration: hideLength.checked, max_upcoming: Math.max(0, Math.min(50, Math.round(Number(maxComing.value) || 0))),
      featured: featured.checked, online_capacity: Math.max(0, Math.round(Number(onlineSeats.value) || 0)),
      min_seats: Math.max(0, Math.round(Number(minSeats.value) || 0)), only_tag: onlyTag.value.trim(),
      ...(service ? { requires_service_id: Number(needs.value) } : Number(needs.value) ? { requires_service_id: Number(needs.value) } : {}),
      ...(service ? { suggest_service_id: Number(suggest.value) } : Number(suggest.value) ? { suggest_service_id: Number(suggest.value) } : {}),
      commission_percent: Math.max(0, Math.min(100, Math.round(Number(ownCommission.value) || 0))), price_note: priceNote.value.trim(),
      badge: ownBadge.value.trim(), reminder_hours: Math.max(0, Math.min(168, Math.round(Number(ownReminder.value) || 0))),
      photo_url: photo.value.trim(), video_url: video.value.trim(), unlisted: linkOnly.checked, deposit_non_refundable: keepDeposit.checked, keywords: keywordsBox.value.trim(), includes: [...new Set(includesBox.value.split("\n").map((x) => x.trim().slice(0, 80)).filter(Boolean))].slice(0, 10), max_seats: Math.max(0, Math.round(Number(maxSeats.value) || 0)),
      min_days_between: Math.max(0, Math.round(Number(gapDays.value) || 0)),
      arrive_early_minutes: Math.min(120, Math.max(0, Math.round(Number(arriveEarly.value) || 0))),
      followup_days: Math.max(0, Math.round(Number(followDays.value) || 0)), followup_message: followText.value.trim(),
      starts_from: startFrom.value ? `${startFrom.value}:00` : null, starts_until: startUntil.value ? `${startUntil.value}:00` : null,
      requires_approval: approve.checked, deposit_first_visit_only: firstDeposit.checked,
      note_hint: noteHint.value.trim(), note_required: noteNeeded.checked, asks_attendee: attendee.checked,
      max_per_week: Math.max(0, Math.min(50, Math.round(Number(perWeek.value) || 0))),
      available_from: fromDay.value || null, available_until: untilDay.value || null,
      buffer_before_minutes: Math.max(0, Math.min(240, Math.round(Number(bufferBefore.value) || 0))),
      first_slot_only: firstOnly.checked, fixed_times: fixedTimes, weekly_repeat_max: Math.max(0, Math.min(12, Math.round(Number(repeatMax.value) || 0))),
      price_hidden: hidePrice.checked, consent_text: consentBox.value.trim(), price_options: priceOptions, ask_photo: askPhoto.checked,
      variants: versions, request_only: requestOnly.checked, group_discount_percent: Math.max(0, Math.min(80, Math.round(Number(groupOff.value) || 0))),
      members_only: membersOnly.checked, team_note_template: teamTemplate.value.trim(), prepare_text: prepare.value.trim(),
    };
    busyDo(save, async () => {
      done(service ? await api(`/api/services/${service.id}`, body, "PATCH") : await api("/api/services", body));
    }, service ? t("{0} guardado", body.name) : t("Servicio creado"));
  } }, service ? t("Guardar servicio") : t("Crear servicio"));
  return simpleForm(el("div", { class: "service-form" },
    el("div", { class: "grid-2 basic" }, el("label", {}, t("Nombre del servicio"), name), el("label", {}, t("Categoría"), category)),
    el("label", {}, t("Descripción"), description),
    el("div", { class: "grid-2 basic" }, el("label", {}, t("Duración (minutos)"), duration), el("label", {}, t("Pausa después (minutos)"), buffer)),
    el("div", { class: "grid-2 basic" }, el("label", {}, t("Precio"), price), el("label", {}, t("Personas a la vez"), capacity)),
    el("label", {}, t("Aclaración del precio"), priceNote),
    el("label", {}, t("Etiqueta en la página"), ownBadge, el("small", { class: "field-hint block" }, t("Unas pocas letras al lado del servicio, como -20% o Nuevo."))),
    el("label", {}, t("Recordatorio (horas antes)"), ownReminder, el("small", { class: "field-hint block" }, t("Para este servicio. 0 usa el del negocio."))),
    services.length > 0 && el("label", {}, t("Antes tiene que haber hecho"), needs, el("small", { class: "field-hint block" }, t("Online solo lo reservan quienes ya vinieron a ese servicio, como una evaluación antes del tratamiento."))),
    services.length > 0 && el("label", {}, t("Ofrecer después de reservar"), suggest, el("small", { class: "field-hint block" }, t("Quien reserva este servicio ve un botón para sumar el otro el mismo día."))),
    el("label", {}, t("Comisión de este servicio (%)"), ownCommission, el("small", { class: "field-hint block" }, t("Para el profesional que lo da. 0 usa la comisión del profesional."))),
    el("label", {}, t("Mínimo para dictarla"), minSeats, el("small", { class: "field-hint block" }, t("Una clase grupal se dicta con al menos esta cantidad; la página lo avisa. 0 no dice nada."))),
    el("label", {}, t("Solo clientes con la etiqueta"), onlyTag, el("small", { class: "field-hint block" }, t("Para socios o alumnos: online solo lo reservan los clientes con esa etiqueta. Vacío es cualquiera."))),
    el("label", {}, t("Lugares online"), onlineSeats, el("small", { class: "field-hint block" }, t("En una clase grupal, cuántos del cupo se reservan online; el resto lo das vos. 0 es todo el cupo."))),
    el("label", {}, t("Personas por reserva"), maxSeats, el("small", { class: "field-hint block" }, t("En una clase grupal, cuántos lugares toma una sola reserva como máximo. 0 es hasta el cupo."))),
    el("div", { class: "grid-2" },
      el("label", {}, t("Empieza desde las"), startFrom),
      el("label", {}, t("Empieza hasta las"), startUntil)),
    el("small", { class: "field-hint block" }, t("Online solo se reserva con inicio en esa franja. Vacío es todo el horario.")),
    el("label", {}, t("Llegar antes (minutos)"), arriveEarly, el("small", { class: "field-hint block" }, t("Se lo pedimos en la confirmación y en su turno. 0 no dice nada."))),
    el("label", {}, t("Días entre turnos del mismo cliente"), gapDays, el("small", { class: "field-hint block" }, t("Por ejemplo 21 para un color o 30 para un control. 0 no pide nada."))),
    el("div", { class: "grid-2" },
      el("label", {}, t("Mensaje de seguimiento (días después)"), followDays),
      el("label", {}, t("Texto del seguimiento"), followText)),
    el("label", {}, t("Foto del servicio"), photo, el("small", { class: "field-hint block" }, t("Un link https a una imagen; se ve en la página de reservas."))),
    el("label", {}, t("Video (link)"), video, el("small", { class: "field-hint block" }, t("Un link https a un video sobre el servicio; se ve al reservarlo."))),
    el("label", {}, t("Qué incluye, uno por línea (opcional)"), includesBox),
    el("label", {}, t("Otras palabras para encontrarlo"), keywordsBox, el("small", { class: "field-hint block" }, t("El buscador de tu página también las usa. No se ven."))),
    el("label", { class: "check small" }, keepDeposit, t(" La seña no se devuelve si el cliente cancela")),
    el("label", { class: "check small" }, linkOnly, t(" Solo con link: no aparece en la lista de tu página, se reserva con su propio link")),
    el("label", {}, t("Precio anterior (oferta)"), wasPrice, el("small", { class: "field-hint block" }, t("Se ve tachado al lado del precio, como oferta."))),
    el("label", {}, t("Link de videollamada"), meeting, el("small", { class: "field-hint block" }, t("Para un servicio online: el cliente lo recibe al reservar. Vacío es en persona."))),
    el("label", { class: "check small" }, atHome, t(" A domicilio: pedir la dirección del cliente al reservar")),
    el("label", { class: "check small" }, returning, t(" Solo para clientes que ya vinieron")),
    el("label", { class: "check small" }, approve, t(" Confirmo yo cada reserva de este servicio")),
    el("label", {}, t("Qué escribir en la nota"), noteHint, el("small", { class: "field-hint block" }, t("Se ve en el formulario de reserva. Vacío deja el texto de siempre."))),
    el("label", { class: "check small" }, noteNeeded, t(" La nota es obligatoria")),
    el("label", { class: "check small" }, attendee, t(" Preguntar para quién es (un hijo, una mascota)")),
    el("div", { class: "grid-2" }, el("label", {}, t("Se reserva desde"), fromDay), el("label", {}, t("Se reserva hasta"), untilDay)),
    el("small", { class: "field-hint block" }, t("Para un servicio de temporada o que empieza más adelante. Vacío no limita.")),
    el("label", {}, t("Turnos por semana por cliente"), perWeek, el("small", { class: "field-hint block" }, t("Online, de lunes a domingo. 0 no pone límite."))),
    el("label", { class: "check small" }, firstDeposit, t(" Seña solo la primera vez: quien ya vino reserva sin seña")),
    el("div", { class: "grid-2 basic" }, el("label", {}, t("Seña"), kind), el("label", {}, t("Valor de la seña (% o $)"), deposit)),
    el("div", { class: "row" }, el("label", { class: "check small" }, ownColor, t(" Color en la agenda")), color),
    el("fieldset", { class: `givers${resources.length > 1 ? " basic" : ""}` }, el("legend", { class: "small" }, t("Quién lo da")), givers),
    el("label", {}, t("Indicaciones para el cliente"), note),
    el("fieldset", { class: "questions" }, el("legend", { class: "small" }, t("Preguntas al reservar")), questions, addQuestion),
    el("label", { class: "check small" }, online, t(" Se reserva online")),
    el("label", { class: "check small" }, featured, t(" Recomendado: sale primero en la página")),
    el("label", { class: "check small" }, oncePer, t(" Una sola vez por cliente (una clase de prueba, una primera consulta)")),
    el("label", { class: "check small" }, hideLength, t(" No mostrar cuánto dura")),
    el("label", {}, t("Cada cuánto empieza"), ownStep, el("small", { class: "field-hint block" }, t("Los horarios que se ofrecen para este servicio, por ejemplo cada 30 minutos aunque el negocio use 15."))),
    el("label", {}, t("Turnos próximos por cliente"), maxComing, el("small", { class: "field-hint block" }, t("Cuántos de este servicio puede tener reservados a la vez online. 0 es sin límite."))),
    el("label", {}, t("Pausa antes (minutos)"), bufferBefore, el("small", { class: "field-hint block" }, t("Tiempo libre antes de cada turno, para preparar el lugar."))),
    el("label", {}, t("Horarios fijos"), fixedBox, el("small", { class: "field-hint block" }, t("Online solo empieza a esas horas, separadas por comas. Vacío usa el paso de siempre."))),
    el("label", { class: "check small" }, firstOnly, t(" Online solo el primer horario libre de cada día")),
    el("label", {}, t("Opciones del servicio"), variantsBox, el("small", { class: "field-hint block" }, t("El cliente elige una, por ejemplo Pelo corto o Pelo largo. Cada una suma minutos y precio."))),
    el("label", {}, t("Precios a elegir (pagá lo que puedas)"), optionsBox, el("small", { class: "field-hint block" }, t("El cliente elige cuánto paga. Vacío cobra el precio de siempre."))),
    el("label", {}, t("Descuento por grupo (%)"), groupOff, el("small", { class: "field-hint block" }, t("En una clase grupal, por persona cuando reservan 2 o más."))),
    el("label", {}, t("Repetir cada semana hasta (semanas)"), repeatMax, el("small", { class: "field-hint block" }, t("Sin seña: el cliente puede reservar el mismo horario las semanas siguientes. 0 no ofrece."))),
    el("label", {}, t("Consentimiento"), consentBox, el("small", { class: "field-hint block" }, t("El cliente lo tiene que aceptar para reservar. Vacío no pide nada."))),
    el("label", { class: "check small" }, hidePrice, t(" Mostrar \"Consultar\" en vez del precio")),
    el("label", { class: "check small" }, askPhoto, t(" Pedir una foto de referencia al reservar (opcional para el cliente)")),
    el("label", { class: "check small" }, requestOnly, t(" Sin horario: el cliente pide día y franja, y vos le das la hora")),
    el("label", { class: "check small" }, membersOnly, t(" Solo para clientes con membresía")),
    el("label", {}, t("Qué traer o cómo prepararse"), prepare, el("small", { class: "field-hint block" }, t("Se ve al reservar, en su turno y en la confirmación."))),
    el("label", {}, t("Plantilla de la nota del equipo"), teamTemplate, el("small", { class: "field-hint block" }, t("En la agenda, un botón arranca la nota de la visita con este texto."))),
    service && suppliesEditor(service, (PANEL_BUSINESS && PANEL_BUSINESS.currency) || "ARS"),
    el("div", { class: "agenda-actions" }, save)));
}

function extrasBlock(service, cur, owner) {
  const list = el("ul", { class: "cash-list" });
  const draw = async () => {
    const extras = await api(`/api/services/${service.id}/extras`);
    list.replaceChildren(...(extras.length ? extras.map((x) => el("li", { class: `card cash-item promo-item${x.is_active ? "" : " off"}` },
      el("strong", {}, x.name),
      el("span", {}, [money(x.price_minor, cur), x.minutes > 0 && t("+{0} min", x.minutes)].filter(Boolean).join(" · ")),
      el("span", { class: "tag" }, x.is_active ? t("Activo") : t("Apagado")),
      owner && el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/extras/${x.id}`, { is_active: !x.is_active }, "PATCH"))) draw().catch(failed);
      } }, x.is_active ? t("Apagar") : t("Activar")))) : [el("li", { class: "small muted" }, t("Sin extras."))]));
  };
  const name = el("input", { maxlength: 80, placeholder: t("Lavado, barba, alquiler de paleta..."), "aria-label": t("Nombre del extra") });
  const price = el("input", { type: "number", min: 0, step: "1", "aria-label": t("Precio del extra") });
  const minutes = el("input", { type: "number", min: 0, max: 240, step: "5", value: "0", "aria-label": t("Minutos que suma") });
  const add = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const minor = Math.round(Number(price.value) * 100);
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (price.value === "" || !Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
    if (await busyDo(add, () => api(`/api/services/${service.id}/extras`, { name: name.value.trim(), price_minor: minor, minutes: Math.max(0, Math.round(Number(minutes.value) || 0)) }), t("Extra agregado"))) {
      name.value = "";
      price.value = "";
      draw().catch(failed);
    }
  } }, t("Agregar extra"));
  draw().catch(failed);
  return el("details", { class: "edit-block extras-block" },
    el("summary", {}, t("Extras")),
    el("p", { class: "small muted" }, t("Lo que el cliente puede sumar al reservar.")),
    list,
    owner && el("div", { class: "grid-3" }, el("label", {}, t("Extra"), name), el("label", {}, t("Precio"), price), el("label", {}, t("Minutos"), minutes)),
    owner && el("div", { class: "agenda-actions" }, add));
}

async function panelServicesPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const cur = business.currency;
  const [services, resources] = await Promise.all([api("/api/services"), api("/api/resources")]);
  const names = new Map(resources.map((r) => [r.id, r.name]));
  const depositText = (s) => (s.deposit_kind === "none" ? t("sin seña") : t("seña {0}", money(s.deposit_minor, cur)));
  // Up or down one place: the booking page shows them in this order.
  const move = async (button, s, step) => {
    const ids = services.map((x) => x.id);
    const at = ids.indexOf(s.id);
    if (at + step < 0 || at + step >= ids.length) return;
    [ids[at], ids[at + step]] = [ids[at + step], ids[at]];
    if (await busyDo(button, () => api("/api/services/order", { ids }, "PUT"), t("Orden guardado"))) route();
  };
  const card = (s) => el("section", { class: `card settings-block service-card${s.is_active ? "" : " off"}`, "data-service": s.id },
    el("div", { class: "row between" },
      el("h2", {}, s.name),
      el("span", { class: "small muted" }, [t("{0} min", s.duration_minutes), money(s.price_minor, cur), depositText(s)].join(" · "))),
    el("div", { class: "tags" },
      s.category && el("span", { class: "tag" }, s.category),
      !s.online && el("span", { class: "tag warn" }, t("Solo desde el panel")),
      s.online && s.unlisted && el("span", { class: "tag accent unlisted-tag" }, t("Solo con link")),
      !s.is_active && el("span", { class: "tag warn" }, t("Apagado")),
      s.capacity > 1 && el("span", { class: "tag accent" }, t("Hasta {0} personas", s.capacity)),
      el("span", { class: "tag" }, s.resource_ids.map((id) => names.get(id)).filter(Boolean).join(", "))),
    owner && el("details", { class: "edit-block" }, el("summary", {}, t("Editar")), serviceForm(s, resources, cur, () => route(), services)),
    extrasBlock(s, cur, owner),
    owner && el("div", { class: "agenda-actions" },
      services.length > 1 && el("button", { class: "btn secondary small-btn move-up", type: "button", "aria-label": t("Subir {0}", s.name), disabled: services[0] === s, onclick: (event) => move(event.currentTarget, s, -1) }, "↑"),
      services.length > 1 && el("button", { class: "btn secondary small-btn move-down", type: "button", "aria-label": t("Bajar {0}", s.name), disabled: services[services.length - 1] === s, onclick: (event) => move(event.currentTarget, s, 1) }, "↓"),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/services/${s.id}/duplicate`, {}), t("Servicio duplicado"))) route();
      } }, t("Duplicar")),
      s.online && s.is_active && el("button", { class: "btn secondary small-btn copy-service-link", type: "button", onclick: () => share(s.name, `${location.origin}/${business.slug}/reservar/${s.id}`) }, t("Link del servicio")),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/services/${s.id}`, { is_active: !s.is_active }, "PATCH"), s.is_active ? t("{0} apagado", s.name) : t("{0} activo", s.name))) route();
      } }, s.is_active ? t("Apagar") : t("Activar"))));
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("servicios", owner),
    owner && serviceTemplatesBlock(resources, services.length === 0),
    owner && el("details", { class: "card settings-block new-service" },
      el("summary", {}, el("strong", {}, t("Nuevo servicio"))),
      serviceForm(null, resources, cur, () => route(), services)),
    owner && services.length > 0 && bulkPriceBlock(services, cur),
    owner && servicesCsvBlock(),
    services.length > 5 && el("div", { class: "search service-search no-print" }, icon("search"),
      el("input", { type: "search", placeholder: t("Buscar un servicio"), "aria-label": t("Buscar un servicio"), oninput: (event) => {
        const q = event.target.value.trim().toLowerCase();
        document.querySelectorAll(".service-card").forEach((node) => {
          const found = services.find((x) => String(x.id) === node.dataset.service);
          node.hidden = Boolean(q) && !(found && `${found.name} ${found.category || ""}`.toLowerCase().includes(q));
        });
      } })),
    services.length === 0
      ? el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "✂️"), t("Todavía no hay servicios."))
      : services.map(card),
  );
  document.body.classList.add("wide");
}

function packagesBlock(packages, services, cur) {
  const name = el("input", { maxlength: 80, placeholder: t("Pack 4 clases"), "aria-label": t("Nombre del bono") });
  const sessions = el("input", { type: "number", min: 1, max: 500, step: "1", value: "4", "aria-label": t("Sesiones") });
  const price = el("input", { type: "number", min: 0, step: "1", "aria-label": t("Precio del bono") });
  const days = el("input", { type: "number", min: 1, max: 730, step: "1", value: "30", "aria-label": t("Días para usarlo") });
  const which = el("select", { "aria-label": t("Para qué servicio") }, el("option", { value: "" }, t("Cualquier servicio")), services.map((s) => el("option", { value: String(s.id) }, s.name)));
  const add = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const minor = Math.round(Number(price.value) * 100);
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (price.value === "" || !Number.isFinite(minor) || minor < 0) return toast(t("Revisá el precio."));
    const body = { name: name.value.trim(), sessions: Number(sessions.value), price_minor: minor, valid_days: Number(days.value), service_ids: which.value ? [Number(which.value)] : [] };
    if (await busyDo(add, () => api("/api/packages", body), t("Bono creado"))) route();
  } }, t("Crear bono"));
  const serviceNames = new Map(services.map((s) => [s.id, s.name]));
  return el("section", { class: "card settings-block packages-block" },
    el("h2", {}, t("Bonos de sesiones")),
    el("p", { class: "small muted" }, t("El cliente paga varias sesiones juntas y las usa al reservar. Se venden desde el cliente en la app.")),
    packages.length === 0 ? el("p", { class: "small muted" }, t("No hay bonos.")) : el("ul", { class: "cash-list" }, packages.map((p) => el("li", { class: `card cash-item promo-item${p.is_active ? "" : " off"}`, "data-package": p.id },
      el("strong", {}, p.name),
      el("span", {}, [t("{0} sesiones", p.sessions), money(p.price_minor, cur), t("{0} días", p.valid_days), p.service_ids.length ? p.service_ids.map((id) => serviceNames.get(id)).filter(Boolean).join(", ") : t("cualquier servicio")].join(" · ")),
      el("span", { class: "tag" }, p.is_active ? t("Activo") : t("Apagado")),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/packages/${p.id}`, { is_active: !p.is_active }, "PATCH"))) route();
      } }, p.is_active ? t("Apagar") : t("Activar"))))),
    el("div", { class: "grid-2" }, el("label", {}, t("Nombre"), name), el("label", {}, t("Para qué servicio"), which)),
    el("div", { class: "grid-3" }, el("label", {}, t("Sesiones"), sessions), el("label", {}, t("Precio"), price), el("label", {}, t("Días para usarlo"), days)),
    el("div", { class: "agenda-actions" }, add));
}

function priceRulesBlock(rules, services) {
  const serviceNames = new Map(services.map((s) => [s.id, s.name]));
  const hm = (value) => value.slice(0, 5);
  const name = el("input", { maxlength: 80, placeholder: t("Mañanas más baratas"), "aria-label": t("Nombre de la regla") });
  const percent = el("input", { type: "number", min: -90, max: 200, step: "1", placeholder: "-20", "aria-label": t("Porcentaje (negativo baja)") });
  const from = el("input", { type: "time", value: "09:00", "aria-label": t("Desde") });
  const to = el("input", { type: "time", value: "12:00", "aria-label": t("Hasta") });
  const which = el("select", { "aria-label": t("Para qué servicio") }, el("option", { value: "" }, t("Todos los servicios")), services.map((s) => el("option", { value: String(s.id) }, s.name)));
  const days = [0, 1, 2, 3, 4, 5, 6].map((d) => {
    const box = el("input", { type: "checkbox", value: String(d) });
    box.checked = d < 5;
    return el("label", { class: "check small" }, box, ` ${capital(weekdayNames([d]).slice(0, 3))}`);
  });
  const add = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const value = Math.round(Number(percent.value));
    const weekdays = days.map((d) => d.querySelector("input")).filter((b) => b.checked).map((b) => Number(b.value));
    if (!name.value.trim()) return toast(t("Poné un nombre."));
    if (!Number.isFinite(value) || value === 0 || value < -90 || value > 200) return toast(t("El porcentaje va de -90 a 200, sin el 0."));
    if (weekdays.length === 0) return toast(t("Elegí al menos un día."));
    if (!from.value || !to.value || from.value >= to.value) return toast(t("Cada horario tiene que empezar antes de terminar."));
    const body = { name: name.value.trim(), percent: value, weekdays, starts: from.value, ends: to.value };
    if (which.value) body.service_id = Number(which.value);
    if (await busyDo(add, () => api("/api/price-rules", body), t("Regla creada"))) route();
  } }, t("Crear regla"));
  return el("section", { class: "card settings-block price-rules-block" },
    el("h2", {}, t("Precios por horario")),
    el("p", { class: "small muted" }, t("Un porcentaje más o menos según el día y la hora del turno. La página muestra el precio que corresponde.")),
    rules.length === 0 ? el("p", { class: "small muted" }, t("No hay reglas de precio.")) : el("ul", { class: "cash-list" }, rules.map((r) => el("li", { class: `card cash-item promo-item${r.is_active ? "" : " off"}`, "data-rule": r.id },
      el("strong", {}, `${r.percent > 0 ? "+" : ""}${r.percent}%`),
      el("span", {}, [r.name, weekdayNames(r.weekdays), t("{0} a {1}", hm(r.starts), hm(r.ends)), r.service_id ? serviceNames.get(r.service_id) : t("todos los servicios")].filter(Boolean).join(" · ")),
      el("span", { class: "tag" }, r.is_active ? t("Activo") : t("Apagado")),
      el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
        if (await busyDo(event.currentTarget, () => api(`/api/price-rules/${r.id}`, { is_active: !r.is_active }, "PATCH"))) route();
      } }, r.is_active ? t("Apagar") : t("Activar"))))),
    el("div", { class: "grid-2" }, el("label", {}, t("Nombre"), name), el("label", {}, t("Porcentaje (negativo baja)"), percent)),
    el("div", { class: "weekday-picks" }, days),
    el("div", { class: "grid-3" }, el("label", {}, t("Desde"), from), el("label", {}, t("Hasta"), to), el("label", {}, t("Para qué servicio"), which)),
    el("div", { class: "agenda-actions" }, add));
}

function birthdaysBlock(birthdays, customers, business) {
  if (birthdays.length === 0) return null;
  const phones = new Map(customers.map((c) => [c.id, c.phone]));
  return el("section", { class: "card settings-block birthdays-block" },
    el("h2", {}, t("Cumpleaños que vienen")),
    el("ul", { class: "cash-list" }, birthdays.map((b) => {
      const digits = (phones.get(b.customer_id) || "").replace(/\D/g, "");
      const text = t("¡Feliz cumpleaños, {0}! Te saluda {1}.", b.full_name.split(" ")[0], business.name);
      return el("li", { class: "card cash-item" },
        el("strong", {}, b.days_until === 0 ? t("Hoy") : b.days_until === 1 ? t("Mañana") : t("En {0} días", b.days_until)),
        el("span", {}, b.full_name),
        el("span"),
        digits.length >= 8 ? el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Saludar")) : el("span"));
    })));
}

function importBlock() {
  const file = el("input", { type: "file", accept: ".csv,text/csv", "aria-label": t("Archivo CSV") });
  const pasted = el("textarea", { rows: 4, placeholder: "nombre,telefono,email\nAna Gómez,1155550000,ana@mail.com", "aria-label": t("Filas CSV") });
  const result = el("p", { class: "small", "aria-live": "polite" });
  file.addEventListener("change", async () => {
    if (file.files && file.files[0]) pasted.value = await file.files[0].text();
  });
  const send = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    if (!pasted.value.trim()) return toast(t("Elegí un archivo o pegá las filas."));
    let done = null;
    await busyDo(send, async () => { done = await api("/api/customers/import", { csv: pasted.value }); });
    if (!done) return;
    result.textContent = t("{0} nuevos, {1} actualizados, {2} filas salteadas.", done.created, done.updated, done.skipped.length);
    if (done.created + done.updated > 0) setTimeout(() => route(), 1200);
  } }, t("Importar clientes"));
  return el("details", { class: "card settings-block import-block no-print" },
    el("summary", {}, el("strong", {}, t("Importar o bajar clientes"))),
    el("p", { class: "small muted" }, t("Con columnas nombre y telefono; email, etiquetas y notas son opcionales. Un teléfono que ya está actualiza a ese cliente.")),
    file, pasted, result,
    el("div", { class: "agenda-actions" }, send,
      el("a", { class: "btn secondary small-btn", href: "/api/customers/export.csv", target: "_blank", rel: "noopener" }, t("Bajar clientes (CSV)")),
      el("a", { class: "btn secondary small-btn contacts-vcf", href: "/api/customers/export.vcf", download: "clientes.vcf" }, t("Bajar como contactos del teléfono"))));
}

function dayTools(day, business, owner, resources, services, redraw) {
  const zone = business.timezone;
  const today = localDay(new Date(), zone);
  const panel = el("div", { class: "day-tool-panel" });
  const open = (node) => { panel.replaceChildren(node); node.querySelector("input, textarea, select")?.focus(); };
  // The team's note for the day.
  const note = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Nota del día para el equipo: quién cubre, una entrega..."), "aria-label": t("Nota del día") });
  const noteState = el("span", { class: "small muted" });
  api(`/api/days/notes?from=${day}&to=${day}`).then((notes) => { note.value = notes[0] ? notes[0].body : ""; }).catch(() => {});
  const saveNote = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => busyDo(saveNote, async () => {
    await api(`/api/days/${day}/note`, { body: note.value.trim() }, "PUT");
    noteState.textContent = note.value.trim() ? t("Guardada") : t("Sin nota");
  }, note.value.trim() ? t("Nota guardada") : t("Nota quitada")) }, t("Guardar nota"));
  // A message to everyone booked that day.
  const noticeForm = () => {
    const text = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Vamos 20 minutos atrasados, perdón."), "aria-label": t("Aviso para los clientes del día") });
    const send = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
      if (text.value.trim().length < 5) return toast(t("Escribí el mensaje."));
      let sent = null;
      await busyDo(send, async () => { sent = await api(`/api/days/${day}/notice`, { body: text.value.trim() }); });
      if (sent) { toast(sent.recipients === 1 ? t("Aviso enviado a 1 cliente (simulado)") : t("Aviso enviado a {0} clientes (simulado)", sent.recipients)); panel.replaceChildren(); }
    } }, t("Enviar a todos"));
    return el("div", { class: "card day-tool notice-tool" }, el("strong", {}, t("Aviso a todos los del día")), el("p", { class: "small muted" }, t("Le llega a cada cliente con turno este día. Simulado.")), text, el("div", { class: "agenda-actions" }, send));
  };
  // A while nobody can book with one professional: a meeting, a doctor's visit.
  const blockForm = () => {
    const who = el("select", { "aria-label": t("Profesional") }, resources.filter((r) => r.is_active).map((r) => el("option", { value: String(r.id) }, r.name)));
    const from = el("input", { type: "time", value: "13:00", "aria-label": t("Desde") });
    const to = el("input", { type: "time", value: "14:00", "aria-label": t("Hasta") });
    const reason = el("input", { maxlength: 120, placeholder: t("Almuerzo, trámite..."), "aria-label": t("Motivo") });
    const save = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
      if (!from.value || !to.value || from.value >= to.value) return toast(t("Cada horario tiene que empezar antes de terminar."));
      if (await busyDo(save, () => api(`/api/resources/${who.value}/time-off`, { starts_at: zonedInstant(day, from.value, zone), ends_at: zonedInstant(day, to.value, zone), reason: reason.value.trim() }), t("Rato bloqueado"))) panel.replaceChildren();
    } }, t("Bloquear"));
    return el("div", { class: "card day-tool block-tool" }, el("strong", {}, t("Bloquear un rato")),
      el("div", { class: "grid-3" }, el("label", {}, t("Profesional"), who), el("label", {}, t("Desde"), from), el("label", {}, t("Hasta"), to)),
      el("label", {}, t("Motivo"), reason), el("div", { class: "agenda-actions" }, save));
  };
  // The day's free times of one service, as a message to share on WhatsApp or Instagram.
  const freeForm = () => {
    const online = services.filter((s) => s.is_active && s.online);
    const which = el("select", { "aria-label": t("Servicio") }, online.map((s) => el("option", { value: String(s.id) }, s.name)));
    const preview = el("p", { class: "small pre free-preview" });
    let text = "";
    const load = async () => {
      const service = online.find((s) => String(s.id) === which.value);
      if (!service) return;
      const result = await api(`/api/public/businesses/${encodeURIComponent(business.slug)}/availability?service_id=${service.id}&day=${day}`);
      const times = [...new Set(result.slots.map((slot) => clock(slot.starts_at, zone)))];
      const when = day === today ? t("Hoy") : capital(longDay(day));
      text = times.length
        ? t("{0} me quedan lugares para {1}: {2}. Reservá en {3}", when, service.name, times.slice(0, 12).join(", "), `${location.origin}/${business.slug}/reservar/${service.id}`)
        : "";
      preview.textContent = text || t("No quedan horarios libres para ese servicio este día.");
      shareButton.disabled = !text;
    };
    which.addEventListener("change", () => load().catch(failed));
    const shareButton = el("button", { class: "btn small-btn", type: "button", disabled: true, onclick: () => share(business.name, text) }, t("Compartir"));
    load().catch(() => {});
    return el("div", { class: "card day-tool free-tool" }, el("strong", {}, t("Compartir los horarios libres")),
      online.length ? el("label", {}, t("Servicio"), which) : el("p", { class: "small muted" }, t("No hay servicios online.")),
      preview, el("div", { class: "agenda-actions" }, shareButton));
  };
  // Tomorrow's customers who haven't said they're coming, with a WhatsApp message each.
  const confirmList = async () => {
    const tomorrow = shiftDay(day, 1);
    const from = new Date(`${shiftDay(tomorrow, -1)}T00:00:00Z`).toISOString();
    const to = new Date(`${shiftDay(tomorrow, 2)}T00:00:00Z`).toISOString();
    const all = await api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
    const waiting = all.filter((b) => localDay(new Date(b.starts_at), zone) === tomorrow && ACTIVE.includes(b.status) && !b.attendance_confirmed_at)
      .sort((a, b) => a.starts_at.localeCompare(b.starts_at));
    const rows = waiting.map((b) => {
      const digits = (b.customer.phone || "").replace(/\D/g, "");
      const text = t("Hola {0}, te esperamos mañana a las {1} para {2} en {3}. ¿Confirmás?", b.customer.full_name.split(" ")[0], clock(b.starts_at, zone), b.service.name, business.name);
      return el("li", { class: "card cash-item confirm-item" },
        el("strong", {}, clock(b.starts_at, zone)),
        el("span", {}, `${b.customer.full_name} · ${b.service.name}`),
        el("span"),
        digits.length >= 8 ? el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Pedir confirmación")) : el("span"));
    });
    open(el("div", { class: "card day-tool confirm-tool" }, el("strong", {}, t("Los de mañana sin confirmar")),
      rows.length ? el("ul", { class: "cash-list" }, rows) : el("p", { class: "small muted" }, t("Todos los de mañana ya confirmaron, o no hay turnos."))));
  };
  // Cancelling the whole day: every customer hears it and the day closes.
  const cancelForm = () => {
    const reason = el("input", { maxlength: 200, placeholder: t("Corte de luz, enfermedad..."), "aria-label": t("Motivo") });
    const close = el("input", { type: "checkbox" });
    close.checked = true;
    const go = el("button", { class: "btn danger small-btn", type: "button", onclick: async () => {
      if (!window.confirm(t("¿Cancelar todos los turnos del {0}? A cada cliente le llega el aviso (simulado).", longDay(day)))) return;
      let done = null;
      await busyDo(go, async () => { done = await api(`/api/days/${day}/cancel`, { reason: reason.value.trim(), close: close.checked }); });
      if (!done) return;
      toast(done.cancelled === 1 ? t("1 turno cancelado") : t("{0} turnos cancelados", done.cancelled));
      panel.replaceChildren();
      redraw();
    } }, t("Cancelar el día"));
    return el("div", { class: "card day-tool cancel-tool" }, el("strong", {}, t("Cancelar todo el día")),
      el("p", { class: "small muted" }, t("Cancela cada turno activo, avisa a los clientes y marca las señas pagadas para devolver.")),
      el("label", {}, t("Motivo (lo ven los clientes)"), reason),
      el("label", { class: "check small" }, close, t(" Cerrar el día para que nadie reserve")),
      el("div", { class: "agenda-actions" }, go));
  };
  // When someone can't come: their bookings that day go to another who's free.
  const active = resources.filter((r) => r.is_active);
  const reassignForm = () => {
    const from = el("select", { "aria-label": t("De") }, active.map((r) => el("option", { value: String(r.id) }, r.name)));
    const to = el("select", { "aria-label": t("A") }, active.map((r) => el("option", { value: String(r.id) }, r.name)));
    to.value = String(active[1].id);
    const notify = el("input", { type: "checkbox" });
    notify.checked = true;
    const move = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
      if (from.value === to.value) return toast(t("Elegí dos profesionales distintos."));
      let done = null;
      await busyDo(move, async () => { done = await api(`/api/days/${day}/reassign`, { from_resource_id: Number(from.value), to_resource_id: Number(to.value), notify: notify.checked }); });
      if (!done) return;
      toast(done.kept ? t("Pasé {0} turnos; {1} quedaron porque el otro está ocupado o no hace ese servicio.", done.moved, done.kept) : t("Pasé {0} turnos.", done.moved));
      panel.replaceChildren();
      redraw();
    } }, t("Pasar los turnos"));
    return el("div", { class: "card day-tool reassign-tool" }, el("strong", {}, t("Pasar los turnos a otro profesional")),
      el("p", { class: "small muted" }, t("Pasa cada turno del día que el otro pueda tomar: que haga el servicio y esté libre a esa hora.")),
      el("div", { class: "grid-3" }, el("label", {}, t("De"), from), el("label", {}, t("A"), to)),
      el("label", { class: "check small" }, notify, t(" Avisar a los clientes (simulado)")),
      el("div", { class: "agenda-actions" }, move));
  };
  const tool = (label, action, cls = "") => el("button", { class: `btn secondary small-btn ${cls}`, type: "button", onclick: action }, label);
  return el("section", { class: "day-tools no-print adv-block" },
    el("div", { class: "day-note" }, note, el("div", { class: "agenda-actions" }, saveNote, noteState)),
    el("div", { class: "agenda-actions tool-row" },
      tool(t("Avisar a todos"), () => open(noticeForm()), "notice-open"),
      tool(t("Bloquear un rato"), () => open(blockForm()), "block-open"),
      tool(t("Horarios libres"), () => open(freeForm()), "free-open"),
      day === today && tool(t("Confirmar los de mañana"), () => confirmList().catch(failed), "confirm-open"),
      day <= today && tool(t("Marcar atendidos los que ya pasaron"), async (event) => {
        let done = null;
        await busyDo(event.currentTarget, async () => { done = await api(`/api/days/${day}/complete-past`, {}); });
        if (!done) return;
        toast(done.completed ? t("Marqué {0} turnos como atendidos", done.completed) : t("No quedaban turnos confirmados que ya pasaran"));
        redraw();
      }, "complete-past"),
      active.length > 1 && day >= today && tool(t("Pasar a otro profesional"), () => open(reassignForm()), "reassign-open"),
      el("a", { class: "btn secondary small-btn month-open", href: `/panel/mes?mes=${day.slice(0, 7)}` }, t("Ver el mes")),
      owner && day >= today && tool(t("Cancelar el día"), () => open(cancelForm()), "cancel-open")),
    panel);
}

async function newSinceBanner(business, goDay) {
  const key = `turnos.seen.${business.id}`;
  const last = Number(localStorage.getItem(key)) || 0;
  localStorage.setItem(key, String(Date.now()));
  if (!last) return null;
  const from = new Date(Date.now() - 86400_000).toISOString();
  const to = new Date(Date.now() + 61 * 86400_000).toISOString();
  const all = await api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
  const fresh = all.filter((b) => b.source === "online" && ACTIVE.includes(b.status) && new Date(b.created_at).getTime() > last)
    .sort((a, b) => a.starts_at.localeCompare(b.starts_at));
  if (fresh.length === 0) return null;
  const zone = business.timezone;
  return el("section", { class: "card new-since no-print" },
    el("strong", {}, fresh.length === 1 ? t("1 turno online nuevo desde tu última visita") : t("{0} turnos online nuevos desde tu última visita", fresh.length)),
    el("ul", { class: "new-since-list" }, fresh.slice(0, 6).map((b) => el("li", {},
      el("button", { class: "link", type: "button", onclick: () => goDay(localDay(new Date(b.starts_at), zone)) },
        `${capital(dayLabel(localDay(new Date(b.starts_at), zone)))} ${clock(b.starts_at, zone)} · ${b.customer.full_name} · ${b.service.name}`)))));
}

function agendaColumns(bookings, resources, card) {
  const used = resources.filter((r) => r.is_active || bookings.some((b) => b.resource.id === r.id));
  return el("div", { class: "agenda-columns", style: `--cols: ${Math.max(1, used.length)}` }, used.map((r) => {
    const own = bookings.filter((b) => b.resource.id === r.id);
    return el("div", { class: "agenda-column", "data-resource": r.id, style: safeColor(r.color) ? `--pro: ${r.color}` : null },
      el("h3", { class: `category${safeColor(r.color) ? " pro-colored" : ""}` }, `${r.name} · ${own.filter((b) => !["cancelled", "expired"].includes(b.status)).length}`,
        el("small", { class: "pro-hours" }, ` · ${hoursText(own.filter((b) => !["cancelled", "expired"].includes(b.status)).reduce((sum, b) => sum + (new Date(b.ends_at) - new Date(b.starts_at)) / 60000, 0))}`)),
      ...(own.length ? own.map(card) : [el("p", { class: "small muted" }, t("Sin turnos."))]));
  }));
}

function cashCountBlock(day, cur) {
  const box = el("section", { class: "card settings-block no-print cash-count" }, el("h3", {}, t("Arqueo de caja")));
  const units = (minor) => (minor / 100).toFixed(2).replace(/\.00$/, "");
  const draw = (count) => {
    const opening = el("input", { type: "number", min: 0, step: "1", inputmode: "decimal", value: units(count.opening_minor), "aria-label": t("Cambio al abrir") });
    const counted = el("input", { type: "number", min: 0, step: "1", inputmode: "decimal", value: count.counted_minor === null ? "" : units(count.counted_minor), "aria-label": t("Efectivo contado") });
    const note = el("input", { maxlength: 200, value: count.note, placeholder: t("Detalle (opcional)"), "aria-label": t("Nota del arqueo") });
    const expected = el("strong", { class: "expected" });
    const refresh = () => {
      const open = Math.round(Number(opening.value || 0) * 100);
      expected.textContent = money(open + count.cash_in_minor - count.cash_out_minor, cur);
    };
    opening.addEventListener("input", refresh);
    refresh();
    const diff = count.difference_minor;
    const result = diff === null ? null : el("p", { class: `notice small count-result ${diff === 0 ? "ok" : "warn"}` },
      diff === 0 ? t("La caja cierra justa.") : diff > 0 ? t("Sobran {0}.", money(diff, cur)) : t("Faltan {0}.", money(-diff, cur)));
    const save = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
      const open = Math.round(Number(opening.value || 0) * 100);
      const got = Math.round(Number(counted.value) * 100);
      if (counted.value === "" || !Number.isFinite(got) || got < 0 || !Number.isFinite(open) || open < 0) return toast(t("Revisá el monto."));
      let saved = null;
      await busyDo(save, async () => { saved = await api(`/api/cash/count?day=${day}`, { opening_minor: open, counted_minor: got, note: note.value.trim() }, "PUT"); }, t("Caja cerrada"));
      if (saved) draw(saved);
    } }, count.counted_minor === null ? t("Cerrar la caja") : t("Contar de nuevo"));
    box.replaceChildren(el("h3", {}, t("Arqueo de caja")),
      el("p", { class: "small muted" }, t("Entró en efectivo {0} con propinas y salió {1} en gastos.", money(count.cash_in_minor, cur), money(count.cash_out_minor, cur))),
      el("div", { class: "grid-3" },
        el("label", {}, t("Cambio al abrir"), opening),
        el("label", {}, t("Debería haber"), expected),
        el("label", {}, t("Efectivo contado"), counted)),
      el("label", {}, t("Nota"), note),
      result,
      el("div", { class: "agenda-actions" }, save));
  };
  api(`/api/cash/count?day=${day}`).then(draw).catch(() => box.remove());
  return box;
}

function quickRepliesBlock(business, owner) {
  const items = [...(business.quick_replies || [])];
  const list = el("div", { class: "quick-replies" });
  const draw = () => {
    list.replaceChildren(...items.map((text, index) => {
      if (!owner) return el("p", { class: "card small pre quick-reply" }, text);
      const area = el("textarea", { rows: 2, maxlength: 300, "aria-label": t("Respuesta rápida {0}", index + 1) });
      area.value = text;
      area.addEventListener("input", () => { items[index] = area.value; });
      return el("div", { class: "quick-reply-row" }, area,
        el("button", { class: "link", type: "button", onclick: () => { items.splice(index, 1); draw(); } }, t("Quitar")));
    }));
  };
  draw();
  const add = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => {
    if (items.length >= 10) return toast(t("Hasta 10 respuestas."));
    items.push("");
    draw();
    list.querySelector(".quick-reply-row:last-child textarea")?.focus();
  } }, t("Agregar respuesta"));
  const save = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const clean = items.map((text) => text.trim()).filter(Boolean);
    const ok = await busyDo(save, async () => { business.quick_replies = (await api("/api/business", { quick_replies: clean }, "PATCH")).quick_replies; }, t("Respuestas guardadas"));
    if (ok !== false) { items.splice(0, items.length, ...business.quick_replies); draw(); }
  } }, t("Guardar respuestas"));
  return el("section", { class: "card settings-block quick-block no-print" },
    el("h3", {}, t("Respuestas rápidas")),
    el("p", { class: "small muted" }, t("Mensajes que mandás seguido, listos en el botón de WhatsApp de cada turno. {nombre}, {dia} y {hora} se completan solos.")),
    items.length === 0 && !owner ? el("p", { class: "small muted" }, t("Todavía no hay respuestas rápidas.")) : list,
    owner && el("div", { class: "agenda-actions" }, add, save));
}

// The week by day and hour: how many bookings started then, the busiest cells darker.
function hourGrid(cells) {
  if (cells.length < 2) return null;
  const hours = [...new Set(cells.map((c) => c.hour))].sort((a, b) => a - b);
  const top = Math.max(...cells.map((c) => c.bookings));
  const count = (weekday, hour) => (cells.find((c) => c.weekday === weekday && c.hour === hour) || { bookings: 0 }).bookings;
  return el("section", { class: "card table-card hour-grid" },
    el("h3", {}, t("Por día y hora")),
    el("table", {},
      el("thead", {}, el("tr", {}, el("th", {}, ""), hours.map((h) => el("th", {}, `${h}`)))),
      el("tbody", {}, [0, 1, 2, 3, 4, 5, 6].map((d) => el("tr", {}, el("th", {}, weekdayNames([d])),
        hours.map((h) => {
          const n = count(d, h);
          return el("td", { class: n ? "heat" : "", style: n ? `--heat: ${(0.15 + 0.85 * n / top).toFixed(2)}` : null, title: n ? t("{0} turnos", n) : null }, n ? String(n) : "");
        }))))));
}

function whatsappMenu(booking, zone, quick, hello) {
  const digits = booking.customer.phone.replace(/\D/g, "");
  if (digits.length < 8) return null;
  const link = (text, label) => el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, label);
  if (!quick || quick.length === 0) return link(hello, "WhatsApp");
  const fill = (text) => text
    .replaceAll("{nombre}", booking.customer.full_name.split(" ")[0])
    .replaceAll("{dia}", longDay(localDay(new Date(booking.starts_at), zone)))
    .replaceAll("{hora}", clock(booking.starts_at, zone));
  return el("details", { class: "quick-menu" },
    el("summary", { class: "btn secondary small-btn" }, "WhatsApp"),
    el("div", { class: "quick-list card" },
      link(hello, t("Mensaje del turno")),
      ...quick.map((text) => link(fill(text), fill(text).slice(0, 60) + (text.length > 60 ? "…" : "")))));
}

function duplicatesBlock(business, owner, redraw) {
  const box = el("section", { class: "card settings-block duplicates no-print", hidden: true });
  api("/api/customers/duplicates").then((pairs) => {
    if (pairs.length === 0) return;
    box.hidden = false;
    box.replaceChildren(el("h3", {}, pairs.length === 1 ? t("1 cliente parece repetido") : t("{0} clientes parecen repetidos", pairs.length)),
      el("ul", { class: "cash-list" }, pairs.map((p) => el("li", { class: "card cash-item duplicate-item" },
        el("strong", {}, p.keep_name),
        el("span", {}, t("y {0} · {1}", p.other_name, p.reason === "phone" ? t("mismo teléfono") : t("mismo nombre"))),
        el("span"),
        owner ? el("button", { class: "btn secondary small-btn merge-btn", type: "button", onclick: async (event) => {
          if (!window.confirm(t("¿Juntar a {0} con {1}? Sus turnos, notas y etiquetas pasan a {1}.", p.other_name, p.keep_name))) return;
          const ok = await busyDo(event.currentTarget, () => api(`/api/customers/${p.other_id}/merge`, { into_id: p.keep_id }), t("Clientes juntados"));
          if (ok !== false) redraw();
        } }, t("Juntar")) : el("span")))));
  }).catch(() => {});
  return box;
}

async function panelMonthPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const today = localDay(new Date(), zone);
  const asked = new URLSearchParams(location.search).get("mes");
  const month = /^\d{4}-\d{2}$/.test(asked || "") ? asked : today.slice(0, 7);
  const first = `${month}-01`;
  const next = new Date(`${first}T12:00:00Z`);
  next.setUTCMonth(next.getUTCMonth() + 1);
  const nextFirst = next.toISOString().slice(0, 10);
  const prev = new Date(`${first}T12:00:00Z`);
  prev.setUTCMonth(prev.getUTCMonth() - 1);
  const [all, notes] = await Promise.all([
    api(`/api/bookings?from=${encodeURIComponent(zonedInstant(first, "00:00", zone))}&to=${encodeURIComponent(zonedInstant(nextFirst, "00:00", zone))}`),
    api(`/api/days/notes?from=${first}&to=${shiftDay(nextFirst, -1)}`).catch(() => []),
  ]);
  const counts = {};
  all.filter((b) => !["cancelled", "expired"].includes(b.status)).forEach((b) => {
    const d = localDay(new Date(b.starts_at), zone);
    counts[d] = (counts[d] || 0) + 1;
  });
  const noted = new Set(notes.map((n) => n.day));
  const most = Math.max(1, ...Object.values(counts));
  const lead = (new Date(`${first}T12:00:00Z`).getUTCDay() + 6) % 7;
  const cells = [];
  for (let i = 0; i < lead; i++) cells.push(el("span", { class: "month-cell blank", "aria-hidden": "true" }));
  for (let d = first; d < nextFirst; d = shiftDay(d, 1)) {
    const n = counts[d] || 0;
    cells.push(el("a", {
      class: `month-cell${d === today ? " today" : ""}${noted.has(d) ? " has-note" : ""} level-${n === 0 ? 0 : Math.ceil((n / most) * 3)}`,
      href: `/panel?dia=${d}`,
      "aria-label": t("{0}: {1} turnos", longDay(d), n),
    }, el("strong", {}, String(Number(d.slice(8)))), el("span", { class: "count" }, n ? String(n) : "")));
  }
  const name = new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", month: "long", year: "numeric" }).format(new Date(`${first}T12:00:00Z`));
  const total = Object.values(counts).reduce((a, b) => a + b, 0);
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("agenda", owner),
    el("div", { class: "day-nav no-print" },
      el("a", { class: "btn secondary small-btn", href: `/panel/mes?mes=${prev.toISOString().slice(0, 7)}`, "aria-label": t("Mes anterior") }, "‹"),
      el("a", { class: "btn secondary small-btn", href: "/panel/mes" }, t("Este mes")),
      el("a", { class: "btn secondary small-btn", href: `/panel/mes?mes=${nextFirst.slice(0, 7)}`, "aria-label": t("Mes siguiente") }, "›"),
      el("a", { class: "btn secondary small-btn", href: "/panel" }, t("Ver el día"))),
    el("h2", { class: "agenda-day" }, capital(name)),
    el("p", { class: "small muted" }, total === 1 ? t("1 turno en el mes") : t("{0} turnos en el mes", total)),
    el("div", { class: "month-grid", role: "grid", "aria-label": capital(name) },
      [0, 1, 2, 3, 4, 5, 6].map((d) => el("span", { class: "month-head" }, new Date(Date.UTC(2024, 0, 1 + d, 12)).toLocaleDateString(LOCALE, { weekday: "short", timeZone: "UTC" }))),
      cells),
  );
  document.body.classList.add("wide");
}

async function priceListPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${t("Precios")} · ${business.name}`;
  show(
    el("section", { class: "price-list" },
      el("h1", {}, business.name),
      el("p", { class: "muted" }, t("Lista de precios")),
      groupByCategory(business.services).map(([key, items]) => el("div", { class: "price-group" },
        key && el("h2", {}, key),
        el("ul", {}, items.map((s) => el("li", { class: "price-row" },
          el("span", { class: "name" }, s.name, el("small", { class: "muted" }, ` · ${s.duration_minutes} min`)),
          el("span", { class: "dots", "aria-hidden": "true" }),
          el("strong", {}, priceLabel(s, business.currency))))))),
      el("p", { class: "small muted" }, t("Reservá en {0}", `${location.origin}/${slug}`)),
      el("div", { class: "agenda-actions no-print" },
        el("a", { class: "btn", href: `/${slug}` }, t("Reservar")),
        el("button", { class: "btn secondary", type: "button", onclick: () => share(t("Precios de {0}", business.name), `${location.origin}/${slug}/precios`) }, t("Compartir")),
        el("button", { class: "btn secondary", type: "button", onclick: () => window.print() }, t("Imprimir")))),
  );
}

function sourceBlock(report) {
  const online = report.online_bookings || 0;
  const panel = report.panel_bookings || 0;
  const total = online + panel;
  if (total === 0) return null;
  const share = Math.round((online / total) * 100);
  return el("div", { class: "card source-block" },
    el("div", { class: "row between" }, el("strong", {}, t("De dónde vienen los turnos")), el("span", {}, t("{0}% online", share))),
    el("div", { class: "bar", role: "img", "aria-label": t("{0} online y {1} desde el panel", online, panel) }, el("span", { style: `width: ${share}%` })),
    el("p", { class: "small muted" }, t("{0} online y {1} desde el panel", online, panel)));
}

function statusFilter(bookings, current, pick) {
  const groups = Object.keys(STATUS_GROUPS).filter((key) => bookings.some((b) => STATUS_GROUPS[key].includes(b.status)));
  if (groups.length < 2) return [];
  const chip = (key, label, count) => el("button", {
    type: "button", class: `chip${current === key ? " on" : ""}`, "aria-pressed": String(current === key),
    onclick: () => pick(current === key ? null : key),
  }, count === null ? label : `${label} · ${count}`);
  return [chip(null, t("Todos"), null), ...groups.map((key) => chip(key, t(STATUS_GROUP_LABELS[key]), bookings.filter((b) => STATUS_GROUPS[key].includes(b.status)).length))];
}

function visitTag(booking) {
  if (booking.visits_before === null || booking.visits_before === undefined || ["cancelled", "expired"].includes(booking.status)) return null;
  return booking.visits_before === 0
    ? el("span", { class: "tag accent visit-tag" }, t("Primera vez"))
    : el("span", { class: "tag visit-tag" }, t("Visita {0}", booking.visits_before + 1));
}

function birthdayTag(booking, zone) {
  const c = booking.customer;
  if (!c.birth_month || !c.birth_day) return null;
  const day = localDay(new Date(booking.starts_at), zone);
  return Number(day.slice(5, 7)) === c.birth_month && Number(day.slice(8)) === c.birth_day
    ? el("span", { class: "tag ok birthday-tag" }, t("Cumple años"))
    : null;
}

function weekdayBars(counts) {
  if (!counts || counts.reduce((a, b) => a + b, 0) === 0) return null;
  const most = Math.max(...counts);
  return el("div", { class: "card weekday-bars" },
    el("strong", {}, t("Turnos por día de la semana")),
    el("div", { class: "bars" }, counts.map((n, d) => el("div", { class: "bar-col", title: String(n) },
      el("span", { class: "bar-fill", style: `height: ${Math.round((n / most) * 100)}%` }),
      el("span", { class: "small" }, String(n)),
      el("span", { class: "small muted" }, new Date(Date.UTC(2024, 0, 1 + d, 12)).toLocaleDateString(LOCALE, { weekday: "short", timeZone: "UTC" }))))));
}

function reportTable(title, rows) {
  if (!rows || rows.length === 0) return null;
  return [el("h2", {}, title), el("div", { class: "card table-card" }, el("table", {}, el("tbody", {}, rows.map((cells) => el("tr", {}, cells.map((c) => el("td", {}, c)))))))];
}

function leadText(hours) {
  if (hours < 24) return t("{0} h", Math.round(hours));
  const days = Math.round(hours / 24);
  return days === 1 ? t("1 día") : t("{0} días", days);
}

function yearBlock(year, cur) {
  const box = el("section", { class: "card year-block" }, el("h2", {}, t("El año {0}", year)));
  api(`/api/reports/year?year=${year}`).then((data) => {
    const most = Math.max(1, ...data.months.map((m) => Math.max(m.revenue_minor, m.expenses_minor)));
    const name = (iso) => new Intl.DateTimeFormat(LOCALE, { timeZone: "UTC", month: "short" }).format(new Date(`${iso}T12:00:00Z`));
    const total = data.months.reduce((sum, m) => sum + m.revenue_minor, 0);
    box.replaceChildren(
      el("div", { class: "row between" }, el("h2", {}, t("El año {0}", year)), el("strong", {}, money(total, cur))),
      el("div", { class: "year-bars" }, data.months.map((m) => el("a", {
        class: "year-col", href: `/panel/reportes?mes=${m.month.slice(0, 7)}`,
        title: `${money(m.revenue_minor, cur)} · ${t("{0} turnos", m.bookings)} · ${t("{0} clientes nuevos", m.new_customers || 0)}`,
      },
        el("span", { class: "bars-pair" },
          el("span", { class: "bar-fill in", style: `height: ${Math.round((m.revenue_minor / most) * 100)}%` }),
          el("span", { class: "bar-fill out", style: `height: ${Math.round((m.expenses_minor / most) * 100)}%` })),
        el("span", { class: "small muted" }, name(m.month))))),
      el("p", { class: "small muted" }, t("Verde: lo que entró por turnos atendidos. Gris: gastos.")),
      el("p", { class: "small year-new" }, t("Clientes nuevos en el año: {0}", data.months.reduce((sum, m) => sum + (m.new_customers || 0), 0))),
      el("div", { class: "day-nav no-print" },
        el("a", { class: "btn secondary small-btn", href: `/panel/reportes?mes=${year - 1}-12` }, t("Año anterior")),
        el("a", { class: "btn secondary small-btn", href: `/panel/reportes?mes=${year + 1}-01` }, t("Año siguiente"))));
  }).catch(() => box.remove());
  return box;
}

/** Gift cards with balance that run out in the next 30 days. */
function giftsExpiringBlock(business) {
  const box = el("section", { class: "card settings-block gifts-expiring-block", hidden: true });
  api("/api/gift-cards").then((cards) => {
    const today = localDay(new Date(), business.timezone);
    const limit = shiftDay(today, 30);
    const soon = cards.filter((c) => c.is_active && c.balance_minor > 0 && c.expires_at && c.expires_at >= today && c.expires_at <= limit)
      .sort((a, b) => a.expires_at.localeCompare(b.expires_at));
    if (!soon.length) return;
    box.hidden = false;
    box.replaceChildren(el("h3", {}, t("Gift cards por vencer")),
      el("p", { class: "small muted" }, t("Tienen saldo y vencen en los próximos 30 días.")),
      el("ul", { class: "cash-list" }, soon.map((c) => el("li", { class: "card cash-item" },
        el("strong", {}, c.code), el("span", {}, [c.recipient, t("vence el {0}", longDay(c.expires_at))].filter(Boolean).join(" · ")),
        el("span", { class: "price" }, money(c.balance_minor, business.currency))))));
  }).catch(() => {});
  return box;
}

function expiringBlock(business) {
  const box = el("section", { class: "card settings-block expiring-block", hidden: true });
  api("/api/packages/expiring?days=14").then((items) => {
    if (!items.length) return;
    box.hidden = false;
    box.replaceChildren(el("h3", {}, t("Bonos por vencer")),
      el("p", { class: "small muted" }, t("Les quedan sesiones y vencen en las próximas dos semanas.")),
      el("ul", { class: "cash-list" }, items.map((p) => {
        const digits = p.customer_phone.replace(/\D/g, "");
        const until = longDay(localDay(new Date(p.expires_at), business.timezone));
        const text = t("Hola {0}, te quedan {1} sesiones de {2} y vencen el {3}. ¿Reservamos?", p.customer_name.split(" ")[0], p.sessions_left, p.package_name, until);
        return el("li", { class: "card cash-item" },
          el("strong", {}, p.customer_name),
          el("span", {}, t("{0} · {1} sesiones · vence el {2}", p.package_name, p.sessions_left, until)),
          el("span"),
          digits.length >= 8 ? el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Avisar")) : el("span"));
      })));
  }).catch(() => {});
  return box;
}

async function panelCustomerPage(id) {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const zone = business.timezone;
  const c = await api(`/api/customers/${id}`);
  const cur = business.currency;
  const stat = (value, label) => el("div", { class: "stat" }, el("strong", {}, value), el("span", {}, label));
  const now = Date.now();
  const upcoming = c.history.filter((b) => new Date(b.starts_at).getTime() > now && ACTIVE.includes(b.status)).reverse();
  const past = c.history.filter((b) => !upcoming.includes(b));
  const row = (b) => el("li", { class: "card cash-item history-item" },
    el("strong", {}, `${capital(dayLabel(localDay(new Date(b.starts_at), zone)))} ${clock(b.starts_at, zone)}`),
    el("span", {}, `${b.service.name} · ${b.resource.name}`),
    el("span", { class: "status", "data-status": b.status }, t(STATUS[b.status] || b.status)),
    (b.labels || []).length > 0 && el("span", { class: "small" }, b.labels.map((label) => `# ${label}`).join(" ")),
    b.staff_note && el("span", { class: "small muted pre history-note" }, b.staff_note),
    el("a", { class: "btn secondary small-btn", href: `/panel?dia=${localDay(new Date(b.starts_at), zone)}` }, t("Ver el día")));
  const digits = c.phone.replace(/\D/g, "");
  const editBox = el("div");
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("clientes", owner),
    el("p", { class: "no-print" }, el("a", { href: "/panel/clientes" }, t("‹ Todos los clientes"))),
    el("section", { class: "card customer-head" },
      el("div", { class: "row" }, el("span", { class: "avatar", "aria-hidden": "true" }, initials(c.full_name)),
        el("div", {}, el("h2", {}, c.full_name), el("p", { class: "small muted" }, [c.phone, c.email, c.birthday && t("cumple el {0}", `${Number(c.birthday.slice(3))}/${Number(c.birthday.slice(0, 2))}`)].filter(Boolean).join(" · ")))),
      c.alert && el("p", { class: "notice warn small" }, c.alert),
      c.deletion_requested_at && el("p", { class: "notice warn small deletion-asked" }, t("Pidió que borren sus datos."), " ",
        owner && el("button", { class: "btn danger-btn small-btn", type: "button", onclick: (event) => eraseCustomer(event.currentTarget, c) }, t("Borrar sus datos"))),
      c.notes && el("p", { class: "small pre" }, c.notes),
      el("div", { class: "tags" },
        c.blocked && el("span", { class: "tag warn" }, t("Bloqueado")),
        c.trusted && el("span", { class: "tag ok" }, t("Sin seña")),
        c.reward_ready && el("span", { class: "tag accent" }, t("Tiene premio")),
        c.no_messages && el("span", { class: "tag warn" }, t("Sin mensajes")),
        c.insurance && el("span", { class: "tag" }, c.insurance),
        c.document && el("span", { class: "tag" }, t("DNI: {0}", c.document)),
        c.emergency_contact && el("span", { class: "tag warn" }, t("Emergencia: {0}", c.emergency_contact)),
        c.preferred_name && el("span", { class: "tag" }, t("Le dicen {0}", c.preferred_name)),
        c.address && el("span", { class: "tag address-tag" }, c.address),
        c.company && el("span", { class: "tag company-tag" }, c.company),
        c.last_resource_name && el("span", { class: "tag last-pro-tag" }, t("La última vez la atendió {0}", c.last_resource_name)),
        c.due_back_on && el("span", { class: `tag ${c.due_back_on <= localDay(new Date(), business.timezone) ? "warn" : ""} due-back-tag` }, t("Le toca volver el {0}", longDay(c.due_back_on))),
        c.favorite_service_name && el("span", { class: "tag favorite-tag" }, t("Suele venir por {0}", c.favorite_service_name)),
        c.completed > 1 && c.spent_minor > 0 && el("span", { class: "tag average-tag" }, t("Gasta en promedio {0}", money(Math.round(c.spent_minor / c.completed), business.currency))),
        c.blocked && c.blocked_reason && el("span", { class: "tag warn" }, t("Bloqueado: {0}", c.blocked_reason)),
        c.contact_preference && el("span", { class: "tag" }, t("Prefiere {0}", c.contact_preference === "llamada" ? t("llamada") : c.contact_preference === "email" ? "email" : c.contact_preference === "sms" ? "SMS" : "WhatsApp")),
        c.next_booking_at && el("span", { class: "tag accent" }, t("Próximo turno: {0}", longWhen(c.next_booking_at, business.timezone))),
        c.credit_minor > 0 && el("span", { class: "tag ok credit-tag" }, t("Saldo a favor: {0}", money(c.credit_minor, business.currency))),
        c.referrals > 0 && el("span", { class: "tag ok" }, c.referrals === 1 ? t("Trajo 1 cliente") : t("Trajo {0} clientes", c.referrals)),
        c.referred_by_name && el("span", { class: "tag" }, t("Lo invitó {0}", c.referred_by_name)),
        c.usual_weekday !== null && c.usual_weekday !== undefined && el("span", { class: "tag usual-tag" }, t("Suele venir los {0} a las {1}", weekdayNames([c.usual_weekday]), `${c.usual_hour}:00`)),
        c.first_visit && el("span", { class: "tag ok client-since" }, t("Cliente desde {0}", longDay(localDay(new Date(c.first_visit), business.timezone)))),
        ...c.tags.map((tag) => el("span", { class: "tag" }, tag))),
      el("div", { class: "agenda-actions no-print" },
        el("a", { class: "btn secondary small-btn", href: `tel:${c.phone.replace(/[^\d+]/g, "")}` }, t("Llamar")),
        digits.length >= 8 && el("a", { class: "btn secondary small-btn", href: `https://wa.me/${digits}`, target: "_blank", rel: "noopener" }, "WhatsApp"),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: () => { if (!editBox.firstChild) editBox.append(customerEditor(c, () => route())); } }, t("Editar")),
        el("button", { class: "btn secondary small-btn print-customer", type: "button", onclick: () => window.print() }, t("Imprimir ficha")),
        el("button", { class: "btn secondary small-btn add-credit", type: "button", onclick: async (event) => {
          const typed = window.prompt(t("¿Cuánto sumás al saldo a favor? Negativo para descontar."), "");
          if (typed === null || !typed.trim()) return;
          const amount = Math.round(Number(typed.replace(",", ".")) * 100);
          if (!Number.isFinite(amount) || amount === 0) return toast(t("Revisá el monto."));
          const reason = window.prompt(t("Motivo (queda en las notas, opcional):"), "") || "";
          if (await busyDo(event.currentTarget, () => api(`/api/customers/${c.id}/credit`, { amount_minor: amount, reason: reason.trim() }), t("Saldo actualizado"))) route();
        } }, t("Saldo a favor"))),
      editBox),
    el("div", { class: "agenda-summary report" },
      stat(String(c.completed), t("vino")),
      stat(String(c.no_shows), t("faltó")),
      stat(String(c.cancelled), t("canceló")),
      stat(money(c.spent_minor, cur), t("gastó")),
      c.completed > 0 && stat(money(Math.round(c.spent_minor / c.completed), cur), t("ticket promedio")),
      business.loyalty_visits > 0 && stat(`${c.loyalty_stamps}/${business.loyalty_visits}`, t("tarjeta"))),
    customerHabits(c),
    customerFieldsBlock(c, business),
    customerClubBlock(c, business.currency, business.timezone),
    el("h2", {}, t("Próximos turnos")),
    upcoming.length ? el("ul", { class: "cash-list" }, upcoming.map(row)) : el("p", { class: "small muted" }, t("No tiene turnos por venir.")),
    el("h2", {}, t("Historial")),
    past.length ? el("ul", { class: "cash-list" }, past.map(row)) : el("p", { class: "small muted" }, t("Todavía no tiene historial.")),
    customerMessages(c.id, zone),
  );
  document.body.classList.add("wide");
}

async function giftCardPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${t("Gift card")} · ${business.name}`;
  const code = el("input", { maxlength: 30, autocapitalize: "characters", autocomplete: "off", spellcheck: "false", "aria-label": t("Código de la gift card") });
  const result = el("div", { "aria-live": "polite" });
  const check = el("button", { class: "btn", type: "submit" }, t("Ver saldo"));
  const form = el("form", { class: "card gift-check", onsubmit: async (event) => {
    event.preventDefault();
    if (code.value.trim().length < 4) return toast(t("Escribí el código."));
    check.classList.add("busy");
    try {
      const card = await api(`${businessUrl(slug)}/gift-cards/check`, { code: code.value.trim() });
      result.replaceChildren(el("div", { class: `notice ${card.usable ? "ok" : "warn"}` },
        el("strong", {}, t("Saldo: {0}", money(card.balance_minor, card.currency))),
        card.recipient && el("p", { class: "small" }, t("Para {0}", card.recipient)),
        card.message && el("p", { class: "gift-message" }, `“${card.message}”`),
        el("p", { class: "small" }, card.usable
          ? (card.expires_at ? t("Vale hasta el {0}. Usala al reservar.", longDay(card.expires_at)) : t("Usala al reservar."))
          : t("Esta gift card ya no se puede usar."))));
    } catch (error) {
      result.replaceChildren(el("p", { class: "notice warn small" }, error instanceof ApiError && error.status === 404 ? t("No encontramos una gift card con ese código.") : message(error)));
    } finally {
      check.classList.remove("busy");
    }
  } }, el("label", {}, t("Código de la gift card"), code), check);
  show(
    el("h1", {}, business.name),
    el("p", { class: "muted" }, t("Consultá cuánto le queda a tu gift card.")),
    form,
    result,
    el("p", {}, el("a", { href: `/${slug}` }, t("Reservar un turno"))),
  );
}

function customerHabits(c) {
  const came = c.history.filter((b) => b.status === "completed");
  if (came.length === 0) return null;
  const most = (key) => {
    const counts = new Map();
    came.forEach((b) => counts.set(key(b), (counts.get(key(b)) || 0) + 1));
    return [...counts.entries()].sort((a, b) => b[1] - a[1])[0][0];
  };
  const days = came.map((b) => new Date(b.starts_at).getTime()).sort((a, b) => a - b);
  const gaps = days.slice(1).map((at, i) => (at - days[i]) / 86400_000);
  const every = gaps.length ? Math.round(gaps.reduce((a, b) => a + b, 0) / gaps.length) : null;
  return el("p", { class: "card small habits" },
    [t("Suele pedir {0}", most((b) => b.service.name)), t("con {0}", most((b) => b.resource.name)), every && t("viene cada {0} días más o menos", every)].filter(Boolean).join(" · "));
}

function saveCsv(name, rows) {
  const cell = (value) => {
    const text = String(value ?? "");
    // A leading = + - @ would run as a formula in a spreadsheet.
    const safe = /^[=+\-@]/.test(text) ? `'${text}` : text;
    return /[",\n;]/.test(safe) ? `"${safe.replace(/"/g, '""')}"` : safe;
  };
  const blob = new Blob(["\uFEFF" + rows.map((row) => row.map(cell).join(",")).join("\n")], { type: "text/csv;charset=utf-8" });
  const link = el("a", { href: URL.createObjectURL(blob), download: name });
  document.body.append(link);
  link.click();
  setTimeout(() => { URL.revokeObjectURL(link.href); link.remove(); }, 1000);
}

function downloadReport(report, month) {
  const rows = [
    [t("Dato"), t("Valor")],
    [t("Turnos"), report.bookings],
    [t("Atendidos"), report.completed],
    [t("Faltas"), report.no_shows],
    [t("Cancelados"), report.cancelled],
    [t("Ingresos"), (report.revenue_minor / 100).toFixed(2)],
    [t("Señas"), (report.deposits_minor / 100).toFixed(2)],
    [t("Clientes nuevos"), report.new_customers],
    [t("Online"), report.online_bookings ?? ""],
    [t("Desde el panel"), report.panel_bookings ?? ""],
    [t("Ticket promedio"), report.average_ticket_minor === null || report.average_ticket_minor === undefined ? "" : (report.average_ticket_minor / 100).toFixed(2)],
    [t("Descuentos"), ((report.discounts_minor || 0) / 100).toFixed(2)],
    [t("Primeras visitas"), ((report.first_visit_revenue_minor || 0) / 100).toFixed(2)],
    [t("Clientes que vuelven"), ((report.returning_revenue_minor || 0) / 100).toFixed(2)],
    [t("Vinieron invitados"), report.referrals || 0],
    [t("Cancelaron los clientes"), report.cancelled_by_customer || 0],
    [t("Canceló el negocio"), report.cancelled_by_business || 0],
    [],
    [t("Servicio"), t("Turnos"), t("Atendidos"), t("Cancelados"), t("Ingresos"), t("No vinieron")],
    ...report.services.map((s) => [s.name, s.bookings, s.completed, s.cancelled || 0, (s.revenue_minor / 100).toFixed(2), s.no_shows || 0]),
    [],
    [t("Medio de pago"), t("Cobros"), t("Monto"), t("Propinas")],
    ...(report.methods || []).map((m) => [capital(t(METHODS[m.method] || m.method)), m.count, (m.amount_minor / 100).toFixed(2), (m.tip_minor / 100).toFixed(2)]),
    [],
    [t("Obra social"), t("Clientes")],
    ...(report.insurances || []).map((r) => [r.reason, r.count]),
    [],
    [t("Día"), t("Turnos"), t("Ingresos")],
    ...(report.days || []).map((d) => [d.day, d.bookings, (d.revenue_minor / 100).toFixed(2)]),
  ];
  saveCsv(`reporte-${month}.csv`, rows);
}

function downloadCustomers(customers, business) {
  saveCsv("clientes.csv", [
    [t("Nombre"), t("Teléfono"), t("Email"), t("Turnos"), t("Vino"), t("Faltó"), t("Gastó"), t("Última visita"), t("Etiquetas")],
    ...customers.map((c) => [c.full_name, c.phone, c.email || "", c.bookings, c.completed, c.no_shows, (c.spent_minor / 100).toFixed(2),
      c.last_visit ? localDay(new Date(c.last_visit), business.timezone) : "", c.tags.join(" ")]),
  ]);
}

async function panelAccountPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner, me } = session;
  const current = el("input", { type: "password", autocomplete: "current-password", required: true, "aria-label": t("Contraseña actual") });
  const fresh = el("input", { type: "password", autocomplete: "new-password", required: true, minlength: 10, "aria-label": t("Contraseña nueva") });
  const again = el("input", { type: "password", autocomplete: "new-password", required: true, "aria-label": t("Repetí la contraseña nueva") });
  const change = el("button", { class: "btn small-btn", type: "submit" }, t("Cambiar la contraseña"));
  const form = el("form", { class: "card settings-block password-form", onsubmit: async (event) => {
    event.preventDefault();
    if (fresh.value.length < 10) return toast(t("La contraseña nueva tiene que tener 10 caracteres o más."));
    if (fresh.value !== again.value) return toast(t("Las contraseñas nuevas no coinciden."));
    const ok = await busyDo(change, () => api("/api/auth/password", { current_password: current.value, new_password: fresh.value }), t("Contraseña cambiada. Cerramos tus otras sesiones."));
    if (ok) { form.reset(); drawSessions(); }
  } },
    el("h2", {}, t("Contraseña")),
    el("label", {}, t("Contraseña actual"), current),
    el("label", {}, t("Contraseña nueva"), fresh),
    el("label", {}, t("Repetí la contraseña nueva"), again),
    el("div", { class: "agenda-actions" }, change));
  const sessions = el("ul", { class: "cash-list sessions" });
  const closeOthers = el("button", { class: "btn secondary small-btn close-others", type: "button", onclick: async () => {
    let done = null;
    await busyDo(closeOthers, async () => { done = await api("/api/auth/sessions/close-others", {}); });
    if (done) { toast(done.closed === 1 ? t("Cerré 1 sesión") : t("Cerré {0} sesiones", done.closed)); drawSessions(); }
  } }, t("Cerrar las otras sesiones"));
  const drawSessions = async () => {
    const list = await api("/api/auth/sessions");
    sessions.replaceChildren(...list.map((s) => el("li", { class: "card cash-item session-item" },
      el("strong", {}, s.current ? t("Esta sesión") : deviceName(s.device)),
      el("span", { class: "small muted" }, t("Desde el {0}", `${longDay(localDay(new Date(s.created_at), business.timezone))} ${clock(s.created_at, business.timezone)}`)),
      el("span"), el("span"))));
    closeOthers.disabled = list.filter((s) => !s.current).length === 0;
  };
  show(
    el("div", { class: "panel-head" }, el("h1", {}, business.name)),
    panelTabs("", owner),
    el("h2", {}, t("Mi cuenta")),
    el("p", { class: "small muted" }, `${me.full_name} · ${me.email}`),
    form,
    el("section", { class: "card settings-block" },
      el("h2", {}, t("Dónde está abierta tu cuenta")),
      sessions,
      el("div", { class: "agenda-actions" }, closeOthers)),
  );
  await drawSessions();
}

function deviceName(agent) {
  if (!agent) return t("Otro dispositivo");
  const os = /Android/.test(agent) ? "Android" : /iPhone|iPad/.test(agent) ? "iPhone" : /Windows/.test(agent) ? "Windows" : /Mac OS/.test(agent) ? "Mac" : /Linux/.test(agent) ? "Linux" : "";
  const app = /okhttp|Turnos/i.test(agent) ? t("App de Turnos") : /Edg\//.test(agent) ? "Edge" : /Chrome\//.test(agent) ? "Chrome" : /Firefox\//.test(agent) ? "Firefox" : /Safari\//.test(agent) ? "Safari" : "";
  return [app, os].filter(Boolean).join(" · ") || agent.slice(0, 40);
}

async function reviewsPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${t("Reseñas")} · ${business.name}`;
  const list = el("div", { class: "review-list" });
  const more = el("button", { class: "btn secondary", type: "button", hidden: true });
  let next = 0;
  const view = { sort: "newest", stars: "" };
  const load = async () => {
    const page = await api(`${businessUrl(slug)}/reviews?offset=${next}&sort=${view.sort}${view.stars ? `&stars=${view.stars}` : ""}`);
    list.append(...page.reviews.map((review) => el("div", { class: "card review" },
      el("div", { class: "avatar sm", "aria-hidden": "true" }, initials(review.first_name)),
      el("div", { class: "body" },
        el("div", { class: "who" }, el("span", {}, review.first_name), stars(review.rating), review.pinned && el("span", { class: "tag ok pinned-tag" }, t("Destacada"))),
        el("div", { class: "small muted" }, capital(longDay(localDay(new Date(review.created_at), business.timezone)))),
        review.comment && el("div", { class: "small" }, review.comment),
        review.reply && el("div", { class: "small reply" }, el("strong", {}, t("Respuesta de {0}:", business.name)), " ", review.reply)))));
    next = page.next_offset;
    more.hidden = next === null;
    return page;
  };
  more.textContent = t("Ver más");
  more.addEventListener("click", () => load().catch(failed));
  const first = await load();
  const again = () => { next = 0; list.replaceChildren(); load().catch(failed); };
  const order = el("select", { class: "review-sort", "aria-label": t("Ordenar"), onchange: (event) => { view.sort = event.target.value; again(); } },
    [["newest", t("Más recientes")], ["best", t("Mejores primero")], ["worst", t("Más bajas primero")]].map(([value, label]) => el("option", { value }, label)));
  const only = el("select", { class: "review-stars", "aria-label": t("Estrellas"), onchange: (event) => { view.stars = event.target.value; again(); } },
    [["", t("Todas las estrellas")], ...[5, 4, 3, 2, 1].map((n) => [String(n), "★".repeat(n)])].map(([value, label]) => el("option", { value }, label)));
  show(
    el("a", { class: "back", href: `/${slug}` }, `← ${business.name}`),
    el("h1", {}, t("Reseñas")),
    first.rating_count > 3 && el("div", { class: "filters review-tools" }, order, only),
    first.rating_average !== null && el("p", { class: "rating" }, stars(first.rating_average), el("strong", {}, first.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })), t("({0} reseñas)", first.rating_count)),
    first.rating_count === 0 ? el("p", { class: "muted" }, t("Todavía no hay reseñas.")) : list,
    more,
  );
}

async function privacyPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${t("Privacidad")} · ${business.name}`;
  show(
    el("a", { class: "back", href: `/${slug}` }, `← ${business.name}`),
    el("h1", {}, t("Cómo usamos tus datos")),
    business.privacy_policy
      ? el("div", { class: "card privacy-text" }, business.privacy_policy.split(/\n+/).filter(Boolean).map((line) => el("p", {}, line)))
      : el("p", { class: "muted" }, t("{0} no escribió todavía su política de privacidad.", business.name)),
  );
}

function bulkPriceBlock(services, cur) {
  const categories = [...new Set(services.map((s) => s.category).filter(Boolean))];
  const percent = el("input", { type: "number", min: -90, max: 500, step: "0.5", value: "10", "aria-label": t("Porcentaje") });
  const which = el("select", { "aria-label": t("Qué servicios") },
    el("option", { value: "" }, t("Todos los servicios")),
    categories.map((c) => el("option", { value: c }, c)));
  const rounding = el("select", { "aria-label": t("Redondear") },
    [[1, t("Sin redondear")], [10, money(1000, cur)], [100, money(10000, cur)], [500, money(50000, cur)], [1000, money(100000, cur)]].map(([value, label]) => el("option", { value: String(value) }, value === 1 ? label : t("A {0}", label))));
  rounding.value = "100";
  const own = el("input", { type: "checkbox" });
  own.checked = true;
  const preview = el("p", { class: "small muted bulk-preview" });
  const draw = () => {
    const p = Number(percent.value);
    const step = Number(rounding.value) * 100;
    const list = services.filter((s) => !which.value || s.category === which.value).filter((s) => s.price_minor > 0);
    if (!Number.isFinite(p) || !list.length) { preview.textContent = ""; return; }
    const sample = list[0];
    const next = Math.max(0, Math.floor((sample.price_minor * (100 + p)) / 100 / step + 0.5) * step);
    preview.textContent = t("{0} servicios. Por ejemplo {1}: de {2} a {3}.", list.length, sample.name, money(sample.price_minor, cur), money(next, cur));
  };
  [percent, which, rounding].forEach((input) => input.addEventListener("input", draw));
  draw();
  const apply = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const p = Number(percent.value);
    if (!Number.isFinite(p) || p < -90 || p > 500 || p === 0) return toast(t("Revisá el porcentaje."));
    if (!window.confirm(t("¿Cambiar los precios {0}%? Los turnos ya reservados no cambian.", p > 0 ? `+${p}` : p))) return;
    const done = await busyDo(apply, () => api("/api/services/prices", { percent: p, category: which.value, round_to: Number(rounding.value), include_professionals: own.checked }), t("Precios cambiados"));
    if (done) route();
  } }, t("Cambiar precios"));
  return el("details", { class: "card settings-block bulk-price" },
    el("summary", {}, el("strong", {}, t("Subir o bajar precios"))),
    el("p", { class: "small muted" }, t("Todos de una vez, por porcentaje. Con menos de 0 bajan.")),
    el("div", { class: "grid-2" }, el("label", {}, t("Porcentaje"), percent), el("label", {}, t("Qué servicios"), which)),
    el("div", { class: "grid-2" }, el("label", {}, t("Redondear"), rounding), el("label", { class: "check small" }, own, t(" También el precio de cada profesional"))),
    preview,
    el("div", { class: "agenda-actions" }, apply));
}

function unpaidBlock(cur, zone) {
  const box = el("section", { class: "card settings-block unpaid-block", hidden: true });
  api("/api/bookings/unpaid").then((items) => {
    if (!items.length) return;
    const total = items.reduce((sum, item) => sum + item.due_minor, 0);
    box.hidden = false;
    box.replaceChildren(
      el("div", { class: "row between" }, el("h3", {}, t("Por cobrar")), el("strong", {}, money(total, cur))),
      el("p", { class: "small muted" }, t("Turnos atendidos que quedaron sin pagar del todo, de los últimos 6 meses.")),
      el("ul", { class: "cash-list" }, items.map((item) => el("li", { class: "card cash-item" },
        el("strong", {}, capital(dayLabel(localDay(new Date(item.starts_at), zone)))),
        el("span", {}, el("a", { href: `/panel/clientes/${item.customer_id}` }, item.customer_name), ` · ${item.service_name}`),
        el("span", { class: "price" }, money(item.due_minor, cur))))));
  }).catch(() => box.remove());
  return box;
}

async function doorPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${t("Llegué")} · ${business.name}`;
  if (!business.door_check_in) {
    show(el("h1", {}, business.name), el("p", { class: "muted" }, t("Este negocio no usa el aviso de llegada en la puerta.")));
    return;
  }
  const phone = el("input", { type: "tel", inputmode: "tel", autocomplete: "off", maxlength: 30, placeholder: "11 5555 0000", "aria-label": t("Tu teléfono o el código del turno") });
  const answer = el("div", { class: "door-answer", "aria-live": "polite" });
  const honey = el("input", { type: "text", name: "website", tabindex: "-1", autocomplete: "off" });
  let clearing = null;
  // Six letters and digits are a booking's code; anything else is read as a phone.
  const isCode = (text) => /^[A-Za-z0-9]{6}$/.test(text) && /[A-Za-z]/.test(text);
  const send = async (value, button) => {
    if (button) button.classList.add("busy");
    try {
      const done = await api(`${businessUrl(slug)}/check-in`, { ...(isCode(value) ? { code: value.toUpperCase() } : { phone: value }), ...(honey.value ? { website: honey.value } : {}) });
      answer.replaceChildren(el("p", { class: "door-ok" }, t("¡Hola {0}! Ya avisamos que llegaste.", done.first_name)),
        el("p", { class: "small muted" }, t("{0} con {1}, a las {2}.", done.service_name, done.resource_name, clock(done.starts_at, business.timezone))));
    } catch (error) {
      answer.replaceChildren(el("p", { class: "door-bad" }, error instanceof ApiError && error.status === 404
        ? t("No encontramos un turno para ahora con ese dato. Avisale a alguien del equipo.")
        : message(error)));
    } finally {
      if (button) button.classList.remove("busy");
      phone.value = "";
      // The screen stays at the door: the answer clears for the next person.
      clearTimeout(clearing);
      clearing = setTimeout(() => answer.replaceChildren(), 12_000);
    }
  };
  const form = el("form", { class: "card door-form", onsubmit: (event) => {
    event.preventDefault();
    const value = phone.value.trim();
    if (!isCode(value) && value.replace(/\D/g, "").length < 6) return toast(t("Falta tu teléfono o el código"));
    send(value, form.querySelector("button"));
  } },
    el("label", {}, t("Escribí el teléfono con el que reservaste o el código del turno"), phone),
    el("label", { class: "trap", "aria-hidden": "true" }, "Website", honey),
    el("button", { class: "btn", type: "submit" }, t("Avisar que llegué")));
  show(el("h1", {}, business.name), el("p", { class: "muted" }, t("¿Tenés turno? Avisá que llegaste.")), form, answer);
  // Scanning the QR on the booking page opens this page with its code.
  const scanned = new URLSearchParams(location.search).get("codigo");
  if (scanned && isCode(scanned)) {
    history.replaceState(null, "", location.pathname);
    send(scanned, null);
  }
}

function chargeBox(booking, redraw) {
  const due = booking.rest_due_minor || 0;
  if (due <= 0 || !["confirmed", "completed"].includes(booking.status)) return null;
  const cur = booking.currency;
  const units = (minor) => (minor / 100).toFixed(2).replace(/\.00$/, "");
  const amount = el("input", { type: "number", min: 0, step: "1", inputmode: "decimal", value: units(due), "aria-label": t("Monto") });
  const tip = el("input", { type: "number", min: 0, step: "1", inputmode: "decimal", value: "0", "aria-label": t("Propina") });
  const others = PANEL_RESOURCES.filter((r) => r.is_active && r.id !== booking.resource.id);
  const tipShare = others.length ? el("select", { class: "tip-share", "aria-label": t("Compartir la propina con") }, el("option", { value: "" }, t("Toda para {0}", booking.resource.name)), others.map((r) => el("option", { value: String(r.id) }, t("Mitad para {0}", r.name)))) : null;
  const how = el("select", { "aria-label": t("Medio de pago") }, ["cash", "transfer", "card", "other"].map((m) => el("option", { value: m }, capital(t(METHODS[m])))));
  const tips = (FREQUENT.tips || []).map((percent) => el("button", { class: "chip", type: "button", onclick: () => {
    const base = Math.round(Number(amount.value) * 100) || 0;
    tip.value = units(Math.round((base * percent) / 100));
  } }, `${percent}%`));
  // A second method for part of it: half cash, half transfer.
  const split = el("input", { type: "checkbox" });
  const amount2 = el("input", { type: "number", min: 0, step: "1", inputmode: "decimal", value: "0", "aria-label": t("Monto con el segundo medio") });
  const how2 = el("select", { "aria-label": t("Segundo medio de pago") }, ["transfer", "cash", "card", "other"].map((m) => el("option", { value: m }, capital(t(METHODS[m])))));
  const second = el("div", { class: "grid-2 second-method", hidden: true }, el("label", {}, t("Con el segundo medio"), amount2), el("label", {}, t("Segundo medio"), how2));
  split.addEventListener("change", () => {
    second.hidden = !split.checked;
    if (split.checked) {
      const total = Math.round(Number(amount.value) * 100) || 0;
      amount2.value = units(Math.floor(total / 2));
      amount.value = units(total - Math.floor(total / 2));
    }
  });
  const take = el("button", { class: "btn small-btn", type: "button", onclick: async () => {
    const amountMinor = Math.round(Number(amount.value) * 100);
    const tipMinor = Math.round(Number(tip.value || 0) * 100);
    const secondMinor = split.checked ? Math.round(Number(amount2.value) * 100) : 0;
    if (!Number.isFinite(amountMinor) || !Number.isFinite(tipMinor) || !Number.isFinite(secondMinor) || amountMinor < 0 || tipMinor < 0 || secondMinor < 0 || amountMinor + tipMinor + secondMinor === 0) return toast(t("Revisá el monto."));
    const done = await busyDo(take, async () => {
      if (amountMinor + tipMinor > 0) await api(`/api/bookings/${booking.id}/counter-payments`, { method: how.value, amount_minor: amountMinor, tip_minor: tipMinor, ...(tipShare && tipShare.value && tipMinor > 0 ? { tip_split_resource_id: Number(tipShare.value) } : {}) });
      if (secondMinor > 0) await api(`/api/bookings/${booking.id}/counter-payments`, { method: how2.value, amount_minor: secondMinor, tip_minor: 0 });
    }, t("Cobrado {0}", money(amountMinor + tipMinor + secondMinor, cur)));
    if (done) await redraw();
  } }, t("Cobrar"));
  return el("details", { class: "charge-box no-print" },
    el("summary", {}, t("Cobrar {0}", money(due, cur))),
    el("div", { class: "grid-2" }, el("label", {}, t("Monto"), amount), el("label", {}, t("Medio de pago"), how)),
    el("label", { class: "check small" }, split, t(" Paga con dos medios")),
    second,
    el("label", {}, t("Propina"), tip),
    tipShare && el("label", {}, t("Compartir la propina con"), tipShare),
    tips.length > 0 && el("div", { class: "chips tip-chips" }, tips),
    el("div", { class: "agenda-actions" }, take));
}

function hoursText(minutes) {
  const h = Math.floor(minutes / 60);
  const m = Math.round(minutes % 60);
  if (h === 0) return t("{0} min", m);
  return m ? t("{0} h {1} min", h, m) : t("{0} h", h);
}

async function panelScreenPage() {
  const session = await panelSession();
  if (!session) return;
  const { business } = session;
  const zone = business.timezone;
  document.title = `${t("Pantalla")} · ${business.name}`;
  const board = el("div", { class: "screen-board", "aria-live": "polite" });
  const clockLine = el("p", { class: "screen-clock" });
  const lineBox = el("div", { class: "screen-line", "aria-live": "polite" });
  const draw = async () => {
    if (business.queue_enabled) {
      api("/api/queue").then((entries) => {
        const called = entries.filter((e) => e.status === "called");
        const waiting = entries.filter((e) => e.status === "waiting");
        lineBox.replaceChildren(...(entries.length ? [el("h2", {}, t("Fila")),
          ...called.map((e) => el("div", { class: "card screen-row on" }, el("strong", { class: "screen-time" }, t("N° {0}", e.number)), el("span", { class: "screen-name" }, e.name.split(" ")[0]), el("span", { class: "screen-state" }, t("Pasá")))),
          ...waiting.slice(0, 6).map((e, i) => el("div", { class: "card screen-row" }, el("strong", { class: "screen-time" }, t("N° {0}", e.number)), el("span", { class: "screen-name" }, e.name.split(" ")[0]), el("span", { class: "screen-state" }, i === 0 ? t("Sigue") : "")))] : []));
      }).catch(() => {});
    }
    const today = localDay(new Date(), zone);
    const from = zonedInstant(today, "00:00", zone);
    const to = zonedInstant(shiftDay(today, 1), "00:00", zone);
    const all = await api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
    const now = Date.now();
    // What's on now and what comes next: the confirmed ones that haven't ended.
    const left = all.filter((b) => b.status === "confirmed" && new Date(b.ends_at).getTime() > now);
    clockLine.textContent = clock(new Date().toISOString(), zone);
    // First names only: the screen faces the waiting room.
    const first = (b) => (b.attendee_name || b.customer.full_name).split(" ")[0];
    board.replaceChildren(...(left.length ? left.slice(0, 8).map((b) => {
      const on = new Date(b.starts_at).getTime() <= now;
      return el("div", { class: `card screen-row${on ? " on" : ""}${b.arrived_at ? " here" : ""}` },
        el("strong", { class: "screen-time" }, clock(b.starts_at, zone)),
        el("span", { class: "screen-name" }, first(b)),
        el("span", { class: "screen-pro" }, b.resource.name),
        el("span", { class: "screen-state" }, on ? t("Ahora") : b.arrived_at ? t("Llegó") : ""));
    }) : [el("p", { class: "muted screen-empty" }, t("No quedan turnos por hoy."))]));
  };
  await draw();
  const timer = setInterval(() => { if (location.pathname === "/panel/pantalla") draw().catch(() => {}); else clearInterval(timer); }, 30_000);
  show(el("div", { class: "row between screen-head" }, el("h1", {}, business.name), clockLine), board, lineBox,
    el("p", { class: "small muted no-print" }, t("Se actualiza sola cada 30 segundos. Muestra solo el nombre de pila."), " ", el("a", { href: "/panel" }, t("Volver al panel"))));
  document.body.classList.add("wide", "screen-mode");
}

function safePhoto(url) {
  return typeof url === "string" && /^https:\/\/\S+$/.test(url);
}

function safeVideo(url) {
  return safePhoto(url);
}

function rememberOrigin(slug) {
  const params = new URLSearchParams(location.search);
  const origin = (params.get("origen") || "").toLowerCase().replace(/[^a-z0-9_-]/g, "").slice(0, 40);
  if (origin) sessionStorage.setItem(`turnos.origin.${slug}`, origin);
  const code = (params.get("codigo") || "").slice(0, 30);
  if (code) sessionStorage.setItem(`turnos.code.${slug}`, code);
}

function linkOrigin(slug) {
  const here = (new URLSearchParams(location.search).get("origen") || "").toLowerCase().replace(/[^a-z0-9_-]/g, "").slice(0, 40);
  return here || sessionStorage.getItem(`turnos.origin.${slug}`) || "";
}

function customerMessages(customerId, zone) {
  const box = el("section", { class: "customer-messages", hidden: true });
  api(`/api/notifications?customer_id=${customerId}`).then((list) => {
    if (!list.length) return;
    box.hidden = false;
    box.replaceChildren(el("h2", {}, t("Mensajes (simulados)")),
      el("ul", { class: "cash-list" }, list.slice(0, 30).map((m) => el("li", { class: "card cash-item message-item" },
        el("strong", {}, `${capital(dayLabel(localDay(new Date(m.send_at), zone)))} ${clock(m.send_at, zone)}`),
        el("span", { class: "small" }, m.body),
        el("span", { class: "tag" }, t(STATUSES[m.status] || m.status))))));
  }).catch(() => box.remove());
  return box;
}

function calendarFeedBlock(resources) {
  const list = el("ul", { class: "plain small feed-list" }, el("li", { class: "muted" }, t("Cargando…")));
  const copy = async (url) => {
    try {
      await navigator.clipboard.writeText(url);
      toast(t("Link copiado"));
    } catch {
      prompt(t("Copiá el link:"), url);
    }
  };
  const draw = (url) => list.replaceChildren(
    el("li", {}, el("button", { class: "btn secondary small-btn feed-all", type: "button", onclick: () => copy(url) }, t("Copiar el de todo el equipo"))),
    ...resources.filter((r) => r.is_active).map((r) => el("li", {}, el("button", { class: "btn secondary small-btn feed-pro", type: "button", "data-resource": r.id, onclick: () => copy(`${url}?profesional=${r.id}`) }, t("Copiar el de {0}", r.name)))));
  api("/api/business/calendar").then(({ url }) => draw(url)).catch((error) => list.replaceChildren(el("li", {}, message(error))));
  return el("section", { class: "card settings-block calendar-feed no-print" },
    el("h2", {}, t("Calendario en el teléfono")),
    el("p", { class: "small muted" }, t("Pegá el link en Google Calendar, Apple o Outlook (Agregar calendario desde URL) y los turnos aparecen solos. Cada profesional puede tener el suyo.")),
    list,
    el("button", { class: "linkbtn small", type: "button", onclick: async () => {
      if (!confirm(t("¿Cambiar el link? El anterior deja de funcionar en todos los teléfonos."))) return;
      try {
        draw((await api("/api/business/calendar/rotate", {})).url);
        toast(t("Link nuevo listo"));
      } catch (error) {
        toast(message(error));
      }
    } }, t("Cambiar el link")));
}

function dayBars(days, currency) {
  if (!days || days.length < 2 || days.length > 62 || days.every((d) => d.bookings === 0)) return null;
  const most = Math.max(1, ...days.map((d) => d.revenue_minor));
  return el("div", { class: "card day-bars" },
    el("strong", {}, t("Día por día")),
    el("div", { class: "bars" }, days.map((d) => el("div", { class: "bar-col", title: `${longDay(d.day)}: ${t("{0} turnos", d.bookings)}, ${money(d.revenue_minor, currency)}` },
      el("span", { class: "bar-fill", style: `height: ${Math.round((d.revenue_minor / most) * 100)}%` }),
      el("span", { class: "small muted" }, String(Number(d.day.slice(8))))))));
}

function todosBlock(resources) {
  const list = el("ul", { class: "plain todo-list" });
  const box = el("details", { class: "card todos no-print" }, el("summary", {}, t("Pendientes del equipo")), list);
  const text = el("input", { maxlength: 200, placeholder: t("Por ejemplo: pedir shampoo"), "aria-label": t("Pendiente nuevo") });
  const who = el("select", { "aria-label": t("Para quién") }, el("option", { value: "" }, t("Para cualquiera")),
    (resources || []).filter((r) => r.is_active).map((r) => el("option", { value: String(r.id) }, r.name)));
  const due = el("input", { type: "date", "aria-label": t("Para cuándo") });
  const names = new Map((resources || []).map((r) => [r.id, r.name]));
  const draw = async () => {
    const todos = await api("/api/todos");
    const open = todos.filter((item) => !item.done_at).length;
    box.querySelector("summary").textContent = open ? t("Pendientes del equipo ({0})", open) : t("Pendientes del equipo");
    list.replaceChildren(...todos.map((item) => {
      const done = el("input", { type: "checkbox", checked: Boolean(item.done_at), "aria-label": item.text, onchange: async () => {
        try { await api(`/api/todos/${item.id}`, { done: done.checked }, "PATCH"); await draw(); } catch (error) { toast(message(error)); }
      } });
      return el("li", { class: `todo-item${item.done_at ? " done" : ""}` },
        el("label", { class: "check" }, done, ` ${item.text}`),
        item.resource_id && el("span", { class: "tag" }, names.get(item.resource_id) || ""),
        item.due_on && el("span", { class: "tag warn" }, longDay(item.due_on)),
        el("button", { class: "linkbtn small", type: "button", "aria-label": t("Quitar"), onclick: async () => {
          try { await api(`/api/todos/${item.id}`, undefined, "DELETE"); await draw(); } catch (error) { toast(message(error)); }
        } }, "✕"));
    }), el("li", { class: "todo-add" },
      el("form", { class: "row", onsubmit: async (event) => {
        event.preventDefault();
        if (!text.value.trim()) return;
        try {
          await api("/api/todos", { text: text.value.trim(), ...(who.value ? { resource_id: Number(who.value) } : {}), ...(due.value ? { due_on: due.value } : {}) });
          text.value = ""; due.value = "";
          await draw();
        } catch (error) {
          toast(message(error));
        }
      } }, text, who, due, el("button", { class: "btn small-btn", type: "submit" }, t("Agregar")))));
  };
  draw().catch(() => {});
  return box;
}

// Pages

function homePage() {
  const slug = field(t("Link o nombre del negocio"), { placeholder: "peluqueria-dona-rosa", autocomplete: "off", autocapitalize: "off", spellcheck: "false" });
  const token = field(t("O el link de tu turno"), { placeholder: "…/turno/…", autocomplete: "off", autocapitalize: "off", spellcheck: "false" });
  const openBusiness = () => {
    const value = slug.input.value.trim().replace(/\/+$/, "").split("/").pop().toLowerCase();
    if (/^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$/.test(value)) go(`/${value}`);
    else toast(t("Ese link no parece de un negocio."));
  };
  const openBooking = () => {
    const text = token.input.value.trim();
    const value = text.includes("/turno/") ? text.split("/turno/")[1].split(/[?#/]/)[0] : text;
    if (/^[A-Za-z0-9_-]{16,}$/.test(value)) go(`/turno/${value}`);
    else toast(t("Ese link no parece de un turno."));
  };
  slug.input.addEventListener("keydown", (event) => { if (event.key === "Enter") openBusiness(); });
  token.input.addEventListener("keydown", (event) => { if (event.key === "Enter") openBooking(); });
  const saved = savedTokens().length;
  show(
    el("div", { class: "home-hero" },
      el("div", { class: "mark", "aria-hidden": "true" }),
      el("h1", {}, t("Reservá tu turno")),
      el("p", { class: "muted" }, t("Pegá el link que te pasó el negocio, o el de un turno que ya reservaste."))),
    el("div", { class: "card" },
      slug.node,
      el("button", { class: "btn", onclick: openBusiness }, t("Ver negocio"))),
    el("div", { class: "divider" }, t("o")),
    el("div", { class: "card" },
      token.node,
      el("button", { class: "btn secondary", onclick: openBooking }, t("Ver mi turno"))),
    recentCard(),
    el("p", { class: "center explore-link" }, el("a", { class: "btn secondary", href: "/explorar" }, t("Buscar negocios cerca"))),
    installCard(),
    saved > 0 && el("p", { class: "small", style: "text-align: center; margin-top: 18px" },
      el("a", { href: "/mis-turnos" }, saved === 1 ? t("Tenés 1 turno guardado en este navegador") : t("Tenés {0} turnos guardados en este navegador", saved))),
    el("p", { class: "small muted center owner-link" }, t("¿Tenés un negocio? "), el("a", { href: "/negocios" }, t("Mirá qué hace Turnos")), " · ", el("a", { href: "/panel" }, t("Entrá al panel"))),
  );
}

/** The businesses opened lately, one tap away; they can be taken off the list. */
function recentCard() {
  const list = recentBusinesses();
  if (list.length === 0) return null;
  const card = el("section", { class: "card recent", "aria-label": t("Negocios recientes") },
    el("div", { class: "row between" },
      el("h2", { class: "section-title" }, t("Negocios recientes")),
      el("button", { class: "link small", onclick: () => { localStorage.removeItem(RECENT); card.remove(); } }, t("Borrar"))),
    el("div", { class: "recent-list" }, list.map((item) =>
      el("a", { class: "recent-item", href: `/${item.slug}` },
        el("span", { class: "avatar sm", style: safeColor(item.color) ? `background: ${safeColor(item.color)}` : null, "aria-hidden": "true" }, initials(item.name)),
        el("span", {}, item.name)))));
  return card;
}

async function myBookingsPage() {
  const tokens = savedTokens();
  const empty = (text) => el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "🗓️"), el("p", {}, text),
    el("a", { class: "btn secondary", href: "/" }, t("Reservar un turno")));
  if (!tokens.length) {
    show(el("h1", {}, t("Mis turnos")), empty(t("Los turnos que reserves desde este navegador van a aparecer acá.")));
    return;
  }
  const found = (await Promise.all(tokens.map(async (token) => {
    try {
      return { token, booking: await api(`/api/public/bookings/${encodeURIComponent(token)}`) };
    } catch {
      return null;
    }
  }))).filter(Boolean);
  const now = Date.now();
  const upcoming = found.filter(({ booking }) => ACTIVE.includes(booking.status) && new Date(booking.ends_at || booking.starts_at).getTime() > now)
    .sort((a, b) => new Date(a.booking.starts_at) - new Date(b.booking.starts_at));
  const past = found.filter((item) => !upcoming.includes(item))
    .sort((a, b) => new Date(b.booking.starts_at) - new Date(a.booking.starts_at));
  const card = ({ token, booking }) => {
    const at = new Date(booking.starts_at);
    // In the business's clock: that's where the customer goes.
    const timeZone = booking.timezone || undefined;
    return el("a", { class: "card booking-card", href: `/turno/${token}` },
      el("span", { class: "datebox", "aria-hidden": "true" },
        el("span", { class: "d" }, at.toLocaleDateString(LOCALE, { day: "numeric", timeZone })),
        el("span", { class: "m" }, at.toLocaleDateString(LOCALE, { month: "short", timeZone }).replace(".", ""))),
      el("span", { class: "body" },
        el("strong", {}, `${booking.service_name} · ${booking.business_name}`),
        el("span", { class: "small muted", style: "display: block" }, at.toLocaleString(LOCALE, { weekday: "short", hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone })),
        el("span", { class: "row", style: "margin-top: 6px" },
          el("span", { class: "status", "data-status": booking.status }, t(STATUS[booking.status] || booking.status)),
          upcoming.some((item) => item.token === token) && el("span", { class: "countdown" }, fromNow(booking.starts_at)))));
  };
  const list = el("div", {});
  const tabs = el("div", { class: "tabs", role: "tablist" });
  const pick = (which) => {
    tabs.querySelectorAll("button").forEach((b) => b.setAttribute("aria-selected", String(b.dataset.tab === which)));
    const items = which === "next" ? upcoming : past;
    list.replaceChildren(items.length ? el("div", {}, items.map(card))
      : empty(which === "next" ? t("No tenés turnos próximos.") : t("Todavía no tenés turnos pasados.")));
  };
  [["next", t("Próximos ({0})", upcoming.length)], ["past", t("Pasados ({0})", past.length)]].forEach(([key, label]) =>
    tabs.append(el("button", { type: "button", role: "tab", "data-tab": key, onclick: () => pick(key) }, label)));
  pick(upcoming.length || !past.length ? "next" : "past");
  show(el("h1", {}, t("Mis turnos")), tabs, list, installCard());
}

/** The customer's last booking here, from this browser: the same again in one tap. */
function againCard(slug, business) {
  const box = el("div", { class: "again-box" });
  Promise.all(savedTokens().slice(0, 10).map((token) => keptApi(`/api/public/bookings/${encodeURIComponent(token)}`).catch(() => null)))
    .then((found) => {
      const last = found.filter((b) => b && b.business_slug === slug && business.services.some((x) => x.id === b.service_id))
        .sort((a, b) => new Date(b.starts_at) - new Date(a.starts_at))[0];
      if (!last) return;
      const service = business.services.find((x) => x.id === last.service_id);
      const withPro = service.resources.some((r) => r.id === last.resource_id) && !business.hide_resource_choice;
      box.replaceChildren(el("a", { class: "card again-card", href: `/${slug}/reservar/${service.id}${withPro ? `?con=${last.resource_id}` : ""}` },
        el("span", { class: "small muted" }, t("Lo último que reservaste")),
        el("strong", {}, withPro ? t("{0} con {1}", service.name, last.resource_name) : service.name),
        el("span", { class: "small" }, t("Reservar de nuevo"))));
    });
  return box;
}

async function businessPage(slug) {
  rememberOrigin(slug);
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.title = `${business.name} · Turnos`;
  const action = (href, iconName, label, extra = {}) => el("a", { class: "action", href, ...extra }, icon(iconName), label);
  const actions = el("div", { class: "actions no-print" },
    business.whatsapp && action(`https://wa.me/${business.whatsapp.replace(/\D/g, "")}`, "chat", "WhatsApp", { target: "_blank", rel: "noopener" }),
    business.phone && action(`tel:${business.phone.replace(/[^\d+]/g, "")}`, "phone", t("Llamar")),
    business.instagram && action(`https://instagram.com/${encodeURIComponent(business.instagram.replace(/^@/, ""))}`, "camera", "Instagram", { target: "_blank", rel: "noopener" }),
    business.tiktok && action(`https://www.tiktok.com/@${encodeURIComponent(business.tiktok)}`, "share", "TikTok", { target: "_blank", rel: "noopener" }),
    business.facebook && action(`https://www.facebook.com/${encodeURIComponent(business.facebook)}`, "share", "Facebook", { target: "_blank", rel: "noopener" }),
    business.website && /^https:\/\//.test(business.website) && action(business.website, "share", t("Sitio web"), { target: "_blank", rel: "noopener" }),
    business.address && action(mapsUrl(business.address), "pin", t("Mapa"), { target: "_blank", rel: "noopener" }),
    !EMBED && el("button", { type: "button", class: "action", onclick: () => share(business.name, `${location.origin}/${slug}`) }, icon("share"), t("Compartir")),
    !EMBED && action(`/${slug}/afiche`, "qr", t("Afiche con QR")),
    !EMBED && business.services.length > 0 && action(`/${slug}/precios`, "tag", t("Precios")),
    !EMBED && action(`/${slug}/gift-card`, "check", t("Saldo de gift card")),
    !EMBED && business.queue_enabled && action(`/${slug}/fila`, "clock", t("Anotarme en la fila")),
    !EMBED && (business.gift_card_amounts || []).length > 0 && action(`/${slug}/regalar`, "tag", t("Regalar una gift card")));
  const rated = business.rating_average !== null && business.rating_average !== undefined;
  const hero = el("section", { class: "hero" },
    business.cover_url && /^https:\/\//.test(business.cover_url) && el("img", { class: "cover", src: business.cover_url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.remove() }),
    el("div", { class: "top" },
      el("div", { class: "avatar", "aria-hidden": "true" }, initials(business.name)),
      el("div", {},
        el("h1", {}, business.name),
        rated
          ? el("p", { class: "rating" }, stars(business.rating_average),
            el("strong", {}, business.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })),
            t("({0} reseñas)", business.rating_count))
          : el("p", { class: "rating" }, t("Reservá online en minutos")))),
    business.description && el("p", { class: "about" }, business.description),
    business.address && el("p", { class: "where" }, icon("pin"), business.address),
    business.address_after_booking && el("p", { class: "where small muted address-later" }, icon("pin"), t("La dirección te la pasamos cuando reservás.")),
    actions,
    business.opening_hours && business.opening_hours.length > 0 && openingHours(business.opening_hours, business.timezone),
    (business.accepted_methods || []).length > 0 && el("p", { class: "small muted pay-methods" }, t("Aceptamos: {0}", business.accepted_methods.map((m) => t(METHODS[m] || m)).join(", "))));

  // With many services, a search box; with several categories, a filter for each.
  const categories = [...new Set(business.services.map((s) => s.category).filter(Boolean))];
  const state = { query: "", category: null, shortcut: null };
  const list = el("div", { class: "service-list" });
  // A professional's own link (?con=id) shows only what they give, and books with them.
  const conId = Number(new URLSearchParams(location.search).get("con")) || null;
  const pro = conId && business.services.flatMap((s) => s.resources).find((r) => r.id === conId);
  const normalize = (value) => value.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase();
  const drawList = () => {
    const query = normalize(state.query.trim());
    const shown = business.services.filter((s) =>
      !s.unlisted
      && (!pro || s.resources.some((r) => r.id === pro.id))
      && (state.category === null || s.category === state.category)
      && (state.shortcut === null || state.shortcut.includes(s.id))
      && (!query || normalize(`${s.name} ${s.description} ${s.category} ${s.keywords || ""}`).includes(query)));
    list.replaceChildren(...(shown.length
      ? groupByCategory(shown).flatMap(([category, services]) => [
        category ? el("h3", { class: "category" }, category) : null,
        ...services.map((service) => serviceCard(slug, business, service, pro ? `?con=${pro.id}` : "")),
      ]).filter(Boolean)
      : [el("div", { class: "empty" }, el("span", { class: "icon", "aria-hidden": "true" }, "🔍"), t("No hay servicios que coincidan."))]));
  };
  const search = business.services.length > 5 && el("div", { class: "search" }, icon("search"),
    el("input", { type: "search", placeholder: t("Buscar un servicio"), "aria-label": t("Buscar un servicio"), oninput: (event) => { state.query = event.target.value; drawList(); } }));
  const filters = categories.length > 1 && el("div", { class: "filters", role: "group", "aria-label": t("Categorías") },
    [[null, t("Todos")], ...categories.map((c) => [c, c])].map(([value, label]) => el("button", {
      type: "button", "aria-pressed": String(value === null),
      onclick: (event) => {
        state.category = value;
        event.currentTarget.parentNode.querySelectorAll("button").forEach((b) => b.setAttribute("aria-pressed", String(b === event.currentTarget)));
        drawList();
      },
    }, label)));
  drawList();
  const shortcuts = shortcutChips(business, (ids) => { state.shortcut = ids; drawList(); });

  // Everyone who gives a service, once, for the team section; and the place's pictures.
  const team = [...new Map(business.services.flatMap((s) => s.resources).map((r) => [r.id, r])).values()];
  const gallery = (business.gallery || []).filter(safePhoto);
  // A link with ?cupon= keeps the code for the booking form.
  const linkCoupon = new URLSearchParams(location.search).get("cupon");
  if (linkCoupon && /^[A-Za-z0-9-]{3,30}$/.test(linkCoupon)) sessionStorage.setItem(`turnos.coupon.${slug}`, linkCoupon);
  const friend = new URLSearchParams(location.search).get("amigo");
  if (friend && /^[A-Za-z0-9]{6,8}$/.test(friend)) sessionStorage.setItem(`turnos.ref.${slug}`, friend.toUpperCase());
  // A link that works once (?link=) is kept for the booking form.
  const oneLink = new URLSearchParams(location.search).get("link");
  if (oneLink && /^[A-Za-z0-9]{6,16}$/.test(oneLink)) sessionStorage.setItem(`turnos.link.${slug}`, oneLink.toUpperCase());
  show(
    sessionStorage.getItem(`turnos.link.${slug}`) && el("p", { class: "notice ok one-link-note" }, t("Tenés un link personal para reservar una vez.")),
    business.referral_percent > 0 && sessionStorage.getItem(`turnos.ref.${slug}`) && el("p", { class: "notice ok referral-note" }, icon("tag"), " ",
      t("Te invitó un amigo: tenés {0}% de descuento en tu primer turno.", business.referral_percent)),
    business.online_paused && el("p", { class: "notice warn paused" }, pausedText(business)),
    business.announcement && el("p", { class: "notice warn announcement" }, business.announcement),
    business.last_minute_hours > 0 && business.last_minute_percent > 0 && el("p", { class: "notice ok last-minute" }, icon("clock"), " ", business.last_minute_hours === 1
      ? t("Último momento: {0}% menos en los turnos de la próxima hora.", business.last_minute_percent)
      : t("Último momento: {0}% menos en los turnos de las próximas {1} horas.", business.last_minute_percent, business.last_minute_hours)),
    ...(business.promos || []).map((promo) => el("p", { class: "notice ok promo" }, icon("tag"), " ",
      t("Promo: usá el código {0} y tenés {1} de descuento.", promo.code, promo.kind === "percent" ? `${promo.value}%` : money(promo.value, business.currency)),
      promo.valid_from && promo.valid_from > localDay(new Date(), business.timezone) ? ` ${t("Desde el {0}.", longDay(promo.valid_from))}` : "",
      promo.valid_until ? ` ${t("Hasta el {0}.", longDay(promo.valid_until))}` : "",
      " ", el("button", { class: "linkbtn", type: "button", onclick: (event) => {
        sessionStorage.setItem(`turnos.coupon.${slug}`, promo.code);
        event.target.replaceWith(el("strong", {}, t("Se aplica al reservar.")));
      } }, t("Usar")))),
    ...(business.closures || []).map((closure) => el("p", { class: "notice small closure" }, closureText(closure, business.timezone))),
    hero,
    walkInNote(Object.assign(business, { slug })),
    amenityChips(business),
    againCard(slug, business),
    business.early_percent > 0 && business.early_days > 0 && el("p", { class: "notice ok early-note" }, icon("tag"), " ",
      t("Reservando con {0} días o más de anticipación tenés {1}% de descuento.", business.early_days, business.early_percent)),
    business.requires_approval && el("p", { class: "notice small" }, t("El negocio confirma cada pedido de turno antes de que quede reservado.")),
    business.loyalty_visits > 0 && el("p", { class: "notice small" },
      (business.loyalty_reward ? t("Tarjeta de fidelidad: cada {0} visitas, {1}.", business.loyalty_visits, business.loyalty_reward) : t("Tarjeta de fidelidad: cada {0} visitas tenés un premio.", business.loyalty_visits))),
    (business.packages || []).length > 0 && el("section", { class: "card packages-block" },
      el("h3", {}, t("Bonos de sesiones")),
      el("ul", { class: "plain-list" }, business.packages.map((p) => el("li", {},
        el("strong", {}, p.name), " · ", t("{0} sesiones", p.sessions), " · ", money(p.price_minor, business.currency),
        p.service_names.length > 0 && el("span", { class: "small muted" }, ` · ${p.service_names.join(", ")}`),
        p.valid_days && el("span", { class: "small muted" }, ` · ${t("vale {0} días", p.valid_days)}`)))),
      business.sell_packages
        ? el("p", { class: "package-buy" }, business.packages.map((p) => el("a", { class: "btn secondary small-btn", href: `/${slug}/bono/${p.id}` }, t("Comprar {0}", p.name))))
        : el("p", { class: "small muted" }, t("Se compran en el local. Escribinos para pedir el tuyo."))),
    el("h2", {}, t("Servicios")),
    pro && el("p", { class: "notice small pro-link" }, t("Turnos con {0}.", pro.name), " ", el("a", { href: base(slug) }, t("Ver todos los profesionales"))),
    shortcuts, search, filters,
    business.services.length === 0
      ? el("div", { class: "empty card" }, el("span", { class: "icon", "aria-hidden": "true" }, "🗓️"), t("Este negocio todavía no tiene servicios para reservar."))
      : list,
    el("div", { class: "classes-week" }),
    el("div", { class: "open-spots" }),
    postsBlock(business),
    plansBlock(business, slug),
    !EMBED && popularTimesBlock(slug),
    el("p", { class: "small muted" }, t("Podés cancelar o cambiar tu turno hasta {0} h antes.", business.cancel_until_hours)),
    business.attended_count > 0 && el("p", { class: "small muted attended-count" }, business.attended_count === 1 ? t("Ya atendimos 1 turno.") : t("Ya atendimos {0} turnos.", business.attended_count.toLocaleString(LOCALE))),
    business.tax_percent > 0 && el("p", { class: "small muted tax-note" }, t("Precios con IVA incluido.")),
    business.first_visit_percent > 0 && el("p", { class: "small notice ok welcome-promo" }, t("Si es tu primer turno con nosotros tenés {0}% de descuento.", business.first_visit_percent)),
    business.birthday_percent > 0 && el("p", { class: "small notice ok birthday-promo" }, t("En tu mes de cumpleaños tenés {0}% de descuento en tu primer turno.", business.birthday_percent)),
    business.late_tolerance_minutes > 0 && el("p", { class: "small muted tolerance" }, t("Tolerancia: te esperamos hasta {0} minutos después de tu horario.", business.late_tolerance_minutes)),
    business.show_team !== false && team.length > 1 && el("h2", {}, t("Nuestro equipo")),
    business.show_team !== false && team.length > 1 && specialtyChips(team),
    business.show_team !== false && team.length > 1 && el("div", { class: "team-grid" }, team.map((member) => el("a", { class: "card team-member", href: `${base(slug)}?con=${member.id}`, "data-specialties": (member.specialties || []).join("|").toLowerCase() },
      safePhoto(member.photo_url) ? el("img", { class: "team-photo", src: member.photo_url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.remove() }) : el("div", { class: "avatar", "aria-hidden": "true" }, initials(member.name)),
      el("strong", {}, member.name),
      member.bio && el("span", { class: "small muted" }, member.bio),
      member.rating_count > 0 && el("span", { class: "small pro-rating" }, stars(member.rating_average), ` ${member.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })} (${member.rating_count})`),
      (member.specialties || []).length > 0 && el("span", { class: "tags specialties" }, member.specialties.map((s) => el("span", { class: "tag" }, s))),
      member.instagram && /^[A-Za-z0-9._]{1,30}$/.test(member.instagram) && el("span", { class: "small pro-instagram", role: "link", tabindex: "0", onclick: (event) => { event.preventDefault(); event.stopPropagation(); window.open(`https://instagram.com/${member.instagram}`, "_blank", "noopener"); } }, `@${member.instagram}`),
      (member.languages || []).length > 0 && el("span", { class: "small muted pro-languages" }, t("Habla {0}", member.languages.join(", "))),
      (member.portfolio || []).filter(safePhoto).length > 0 && el("span", { class: "portfolio" }, member.portfolio.filter(safePhoto).slice(0, 4).map((url) =>
        el("img", { src: url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.remove() }))),
      member.away_until && el("span", { class: "tag warn" }, t("De vacaciones hasta el {0}", longDay(member.away_until)))))),
    gallery.length > 0 && el("h2", {}, t("Fotos")),
    gallery.length > 0 && el("div", { class: "gallery" }, gallery.map((url) => el("a", { href: url, target: "_blank", rel: "noopener" },
      el("img", { src: url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.closest("a").remove() })))),
    (business.faq || []).length > 0 && el("h2", {}, t("Preguntas frecuentes")),
    (business.faq || []).length > 0 && el("div", { class: "faq" }, business.faq.map((item) =>
      el("details", { class: "card faq-item" }, el("summary", {}, item.question), el("p", { class: "pre small" }, item.answer)))),
    business.reviews.length > 0 && el("h2", {}, t("Reseñas")),
    business.reviews.map((review) => el("div", { class: "card review" },
      el("div", { class: "avatar sm", "aria-hidden": "true" }, initials(review.first_name)),
      el("div", { class: "body" },
        el("div", { class: "who" }, el("span", {}, review.first_name), stars(review.rating), review.pinned && el("span", { class: "tag ok pinned-tag" }, t("Destacada"))),
        review.comment && el("div", { class: "small" }, review.comment),
        review.reply && el("div", { class: "small reply" }, el("strong", {}, t("Respuesta de {0}:", business.name)), " ", review.reply)))),
    !EMBED && business.rating_count > business.reviews.length && el("p", {}, el("a", { class: "all-reviews", href: `/${slug}/resenas` }, t("Ver las {0} reseñas", business.rating_count))),
    !EMBED && business.privacy_policy && el("p", { class: "small privacy-link" }, el("a", { href: `/${slug}/privacidad` }, t("Cómo usamos tus datos"))),
  );
  document.body.classList.add("wide");
  rememberBusiness(business);
  countView(slug);
  fillClassesWeek(slug, business);
  fillOpenSpots(slug, business);
  // Each service's first free time, on its card, when the server says it.
  if (!business.online_paused) keptApi(`${businessUrl(slug)}/soonest`).then((list) => {
    list.forEach(({ service_id: id, starts_at: at }) => {
      const tag = app.querySelector(`.service[data-service="${id}"] .soon`);
      if (!tag || !at) return;
      tag.textContent = soonLabel(at, business.timezone);
      tag.hidden = false;
    });
  }).catch(() => {});
}

// The service's price; "desde" when it's where the price starts.
// The usual mail domains, to catch a typo like gmial.com before the booking goes out.
const MAIL_DOMAINS = ["gmail.com", "hotmail.com", "outlook.com", "yahoo.com", "yahoo.com.ar", "icloud.com", "live.com", "hotmail.com.ar"];

function editDistance(a, b) {
  const row = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    let prev = row[0];
    row[0] = i;
    for (let j = 1; j <= b.length; j++) {
      const keep = row[j];
      row[j] = Math.min(row[j] + 1, row[j - 1] + 1, prev + (a[i - 1] === b[j - 1] ? 0 : 1));
      prev = keep;
    }
  }
  return row[b.length];
}

/** The email as it was likely meant, when its domain is one letter or two off a usual one. */
function emailSuggestion(value) {
  const at = value.lastIndexOf("@");
  if (at < 1) return null;
  const domain = value.slice(at + 1).toLowerCase();
  if (!domain || MAIL_DOMAINS.includes(domain)) return null;
  const best = MAIL_DOMAINS.map((d) => [d, editDistance(domain, d)]).sort((a, b) => a[1] - b[1])[0];
  return best[1] > 0 && best[1] <= 2 ? `${value.slice(0, at)}@${best[0]}` : null;
}

/** " · en 40 min" for a time today that starts within two hours. */
function soonSuffix(iso) {
  const minutes = Math.round((new Date(iso).getTime() - Date.now()) / 60_000);
  return minutes > 0 && minutes <= 120 ? (minutes < 60 ? t(" · en {0} min", minutes) : t(" · en {0} h {1} min", Math.floor(minutes / 60), minutes % 60)) : "";
}

function priceLabel(service, currency) {
  if (service.price_hidden) return t("Consultar");
  const amount = money(service.price_minor, currency);
  return service.price_from ? t("desde {0}", amount) : amount;
}

// A map search for the business's address, to open in the maps app or the browser.
function mapsUrl(address) {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(address)}`;
}

// When the business attends, Monday to Sunday; a day with no hours reads closed.
function openingHours(ranges, timeZone) {
  const hm = (value) => value.slice(0, 5);
  const now = timeZone ? nowAt(timeZone) : { weekday: -1, time: "" };
  const today = ranges.filter((r) => r.weekday === now.weekday);
  const open = today.some((r) => hm(r.starts) <= now.time && now.time < hm(r.ends));
  return el("details", { class: "hours" },
    el("summary", {}, icon("clock"), t("Horario de atención"),
      now.weekday >= 0 && el("span", { class: open ? "open-now" : "closed-now" }, open ? t("Abierto ahora") : t("Cerrado ahora"))),
    el("ul", { class: "small" }, [0, 1, 2, 3, 4, 5, 6].map((day) => {
      const own = ranges.filter((r) => r.weekday === day);
      return el("li", { class: day === now.weekday ? "today" : null }, el("strong", {}, weekdayNames([day])),
        el("span", {}, own.length ? own.map((r) => t("{0} a {1}", hm(r.starts), hm(r.ends))).join(", ") : t("Cerrado")));
    })));
}

/** Free times for a service: day chips, then the slots of the chosen day. */
// For a group class, `seats` says for how many people to look (a number or a function).
// `extraIds` (a function) gives the extras chosen: those with minutes need a longer time.
// Weekday names in the page's language, Monday 0 (1 January 2024 was a Monday).
function weekdayNames(days) {
  return days.map((d) => new Date(Date.UTC(2024, 0, 1 + d, 12)).toLocaleDateString(LOCALE, { weekday: "long", timeZone: "UTC" })).join(", ");
}

// Services in their categories, in the order each category first appears; those without one
// come first.
function groupByCategory(services) {
  const groups = new Map([["", []]]);
  services.forEach((service) => {
    const key = service.category || "";
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(service);
  });
  return [...groups].filter(([, items]) => items.length);
}

// Some professionals charge their own price for the service.
function ownPrices(service) {
  return service.resources.some((r) => r.price_minor !== null && r.price_minor !== undefined);
}

function slotPicker(business, service, onPick, { initialDay, seats = 1, extraIds = () => [], variant = () => null } = {}) {
  const howMany = () => (typeof seats === "function" ? seats() : seats);
  const zone = business.timezone;
  // The service's own days ahead, when it has them, or the business's.
  const ahead = service.max_days_ahead ?? business.max_days_ahead;
  const days = nextDays(zone, Math.min(ahead + 1, 30));
  const today = localDay(new Date(), zone);
  // Further than the chips: any day up to the last one that can be booked.
  const lastDay = shiftDay(today, ahead);
  // A professional's own link (?con=id) starts with them chosen.
  const wanted = Number(new URLSearchParams(location.search).get("con"));
  const remembered = Number(localStorage.getItem(`turnos.pro.${business.slug}`));
  const start = business.hide_resource_choice ? null : service.resources.some((r) => r.id === wanted) ? wanted : service.resources.some((r) => r.id === remembered) ? remembered : null;
  // A link can bring the day (?dia=YYYY-MM-DD), kept only when it's one that can be booked.
  const linkDay = new URLSearchParams(location.search).get("dia");
  if (!initialDay && linkDay && days.includes(linkDay)) initialDay = linkDay;
  const state = { day: initialDay || days[0], resource: start };
  // A link can bring the time too (?hora=HH:MM), picked once if it's free: the next service
  // right after another, or someone else at the same time.
  let linkTime = /^\d{2}:\d{2}$/.test(new URLSearchParams(location.search).get("hora") || "") ? new URLSearchParams(location.search).get("hora") : null;
  // Once the customer picks a day, the picker never moves it by itself.
  let userPicked = !!initialDay;
  // How many times each day has: full days read faded, nearly full ones get a dot, and when the
  // first day is full the picker opens on the first one with room.
  const daysUrl = () => {
    const params = new URLSearchParams(query(days[0]).split("?")[1]);
    params.delete("day");
    params.set("from_day", days[0]);
    params.set("days", String(days.length));
    return `${businessUrl(business.slug)}/days?${params}`;
  };
  const markDays = (row) => keptApi(daysUrl()).then(({ days: counts }) => {
    const free = new Map(counts.map((d) => [d.date, d.free]));
    row.querySelectorAll(".chip").forEach((chip) => {
      const n = free.get(chip.dataset.day);
      chip.classList.toggle("full", n === 0);
      chip.classList.toggle("few", n > 0 && n <= 3);
      if (n === 0) chip.setAttribute("aria-label", `${longDay(chip.dataset.day)}, ${t("completo")}`);
    });
    if (!userPicked && free.get(state.day) === 0) {
      const first = days.find((d) => free.get(d) > 0);
      if (first) {
        userPicked = true;
        state.day = first;
        onPick(null);
        render();
      }
    }
  }).catch(() => {});
  const box = el("div");
  const resources = service.resources.length > 1 && !business.hide_resource_choice ? el("div", {}) : null;
  const query = (day, resource = state.resource) => {
    const params = new URLSearchParams({ service_id: service.id, day });
    if (resource !== null) params.set("resource_id", resource);
    if (howMany() > 1) params.set("seats", howMany());
    extraIds().forEach((id) => params.append("extra_ids", id));
    if (variant() !== null) params.set("variant", variant());
    return `/api/public/businesses/${encodeURIComponent(business.slug)}/availability?${params}`;
  };
  // Answers already fetched, so going back to a day is instant.
  const fetchDay = async (day) => (await keptApi(query(day))).slots;
  const forgetSlots = () => forget(`${businessUrl(business.slug)}/availability?service_id=${service.id}&`);
  // Only the latest search draws: an earlier one that answers late is dropped.
  let searches = 0;
  // The first day from `from` on with a free time; it moves there.
  const firstFree = async (button, from, pickFirst = false) => {
    // Set only once the day is known: a render already under way would take the first time and
    // then lose it when this one draws the day again.
    state.pickFirst = false;
    button.disabled = true;
    const label = button.lastChild.textContent;
    button.lastChild.textContent = t("Buscando…");
    try {
      // The server looks day by day and answers with the first one that has room.
      const params = new URLSearchParams(query(from).split("?")[1]);
      params.delete("day");
      params.set("from_day", from);
      const found = await api(`${businessUrl(business.slug)}/next-free?${params}`);
      if (found.date && found.date >= days[0] && found.date <= lastDay) {
        userPicked = true;
        kept.set(query(found.date), { at: Date.now(), value: Promise.resolve({ date: found.date, slots: found.slots }) });
        state.day = found.date;
        state.pickFirst = pickFirst;
        onPick(null);
        render();
        return;
      }
      toast(business.no_slots_message ? `${t("No hay horarios libres en los próximos días.")} ${business.no_slots_message}` : t("No hay horarios libres en los próximos días."));
    } catch (error) {
      toast(message(error));
    } finally {
      button.disabled = false;
      button.lastChild.textContent = label;
    }
  };
  async function render() {
    const search = ++searches;
    if (resources) {
      // The professional chosen, with their few words when they have them.
      const chosen = service.resources.find((r) => r.id === state.resource);
      resources.replaceChildren(...[el("label", {}, t("¿Con quién?")),
        chips([[null, t("Cualquiera")], ...service.resources.map((r) => [r.id, r.price_minor !== null && r.price_minor !== undefined ? `${r.name} · ${money(r.price_minor, business.currency)}` : r.name])], state.resource, (value) => {
          state.resource = value;
          if (value === null) localStorage.removeItem(`turnos.pro.${business.slug}`);
          else localStorage.setItem(`turnos.pro.${business.slug}`, String(value));
          onPick(null);
          render();
        }),
        chosen && safePhoto(chosen.photo_url) ? el("img", { class: "pro-photo", src: chosen.photo_url, alt: "", loading: "lazy", referrerpolicy: "no-referrer", onerror: (event) => event.currentTarget.remove() }) : null,
        chosen && chosen.bio ? el("p", { class: "small muted bio" }, chosen.bio) : null,
        chosen && (chosen.specialties || []).length ? el("p", { class: "tags specialties" }, chosen.specialties.map((s) => el("span", { class: "tag" }, s))) : null,
        chosen && chosen.away_until ? el("p", { class: "small notice away" }, t("{0} está de vacaciones hasta el {1}.", chosen.name, longDay(chosen.away_until))) : null].filter(Boolean));
    }
    const dayChips = chips(days.map((day, i) => [day, dayChipLabel(day, i, today), { "aria-label": longDay(day), "data-day": day }]), state.day,
      (value) => { userPicked = true; state.day = value; onPick(null); render(); }, "days");
    markDays(dayChips);
    const next = el("button", { type: "button", class: "linkbtn" }, icon("bolt"), el("span", {}, t("Primer horario libre")));
    next.addEventListener("click", () => firstFree(next, state.day));
    // The soonest time at all, day and time chosen in one tap.
    const soonest = el("button", { type: "button", class: "linkbtn asap" }, icon("clock"), el("span", {}, t("Lo antes posible")));
    soonest.addEventListener("click", () => firstFree(soonest, days[0], true));
    const otherDay = ahead >= 30 && el("label", { class: "other-day small" }, t("Otra fecha"),
      el("input", { type: "date", min: days[0], max: lastDay, value: days.includes(state.day) ? null : state.day, "aria-label": t("Otra fecha"), onchange: (event) => {
        const value = event.target.value;
        if (!value || value < days[0] || value > lastDay) return;
        userPicked = true;
        state.day = value;
        onPick(null);
        render();
      } }));
    const head = el("div", { class: "daybar" }, el("span", { class: "month" }, longDay(state.day)), next, soonest, otherDay);
    box.replaceChildren(head, dayChips,
      el("p", { class: "sr-only", "aria-live": "polite" }, t("Buscando horarios…")),
      el("div", { class: "sk-slots", "aria-hidden": "true" }, Array.from({ length: 8 }, () => el("span", { class: "skeleton" }))));
    const pressed = dayChips.querySelector("[aria-pressed=true]");
    if (pressed && pressed.scrollIntoView) pressed.scrollIntoView({ block: "nearest", inline: "center" });
    try {
      const slots = await fetchDay(state.day);
      if (search !== searches) return;
      if (!slots.length) {
        const later = el("button", { type: "button", class: "linkbtn" }, icon("bolt"), el("span", {}, t("Ver el próximo día con lugar")));
        later.addEventListener("click", () => firstFree(later, shiftDay(state.day, 1)));
        // The chosen professional has no room that day: say how many times anyone else has.
        let others = null;
        if (state.resource !== null) {
          const free = await keptApi(query(state.day, null)).then((found) => found.slots).catch(() => []);
          if (search !== searches) return;
          const chosen = service.resources.find((r) => r.id === state.resource);
          if (free.length > 0 && chosen) {
            others = el("button", { type: "button", class: "btn secondary any-free" },
              free.length === 1 ? t("{0} no tiene lugar. Ver 1 horario con otro profesional", chosen.name) : t("{0} no tiene lugar. Ver {1} horarios con otros profesionales", chosen.name, free.length));
            others.addEventListener("click", () => { state.resource = null; onPick(null); render(); });
          }
        }
        box.replaceChildren(head, dayChips, el("div", { class: "empty" },
          el("span", { class: "icon", "aria-hidden": "true" }, "🗓️"),
          el("p", { class: "muted" }, t("No hay horarios libres ese día.")),
          business.no_slots_message && el("p", { class: "small no-slots-message" }, business.no_slots_message),
          others,
          state.day < lastDay && later));
        onPick(null, { empty: true, day: state.day });
        return;
      }
      // With price rules, each time says what it costs.
      const label = (slot) => clock(slot.starts_at, zone)
        + soonSuffix(slot.starts_at)
        + (slot.seats_left !== null && slot.seats_left !== undefined ? (slot.seats_left === 1 ? t(" · 1 lugar") : t(" · {0} lugares", slot.seats_left)) : "")
        + ((service.has_price_rules || ownPrices(service)) && slot.price_minor !== null && slot.price_minor !== undefined ? ` · ${money(slot.price_minor, business.currency)}` : "");
      const wide = slots.some((slot) => label(slot).includes("·"));
      const buttons = [];
      const pick = (value) => {
        buttons.forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.at === value)));
        onPick({ starts_at: value, resource_id: state.resource }, { day: state.day });
      };
      const names = [t("Por la mañana"), t("Por la tarde"), t("Por la noche")];
      const parts = [0, 1, 2].map((part) => {
        const own = slots.filter((slot) => partOfDay(slot.starts_at, zone) === part);
        if (!own.length) return null;
        return el("div", { class: "part" },
          el("h4", {}, names[part], el("span", { class: "n" }, `· ${own.length}`)),
          el("div", { class: `slots${wide ? " wide" : ""}` }, own.map((slot) => {
            const b = el("button", { type: "button", class: "chip", "aria-pressed": "false", "data-at": slot.starts_at, onclick: () => pick(slot.starts_at) }, label(slot));
            buttons.push(b);
            return b;
          })));
      });
      // Morning, afternoon or night only, when the day has more than one.
      const shown = parts.filter(Boolean);
      const partsBox = el("div", { class: "parts" }, shown);
      const present = [0, 1, 2].filter((i) => parts[i]);
      const filter = present.length > 1 && chips([[null, t("Todo el día")], ...present.map((i) => [i, names[i]])], state.part ?? null, (value) => {
        state.part = value;
        parts.forEach((node, i) => { if (node) node.hidden = value !== null && value !== i; });
        filter.querySelectorAll(".chip").forEach((c, i) => c.setAttribute("aria-pressed", String((i === 0 ? null : present[i - 1]) === value)));
      }, "part-filter");
      if (state.part !== null && state.part !== undefined) parts.forEach((node, i) => { if (node) node.hidden = state.part !== i; });
      // The arrow keys move between the times, as in a list.
      partsBox.addEventListener("keydown", (event) => {
        if (!["ArrowRight", "ArrowLeft", "ArrowDown", "ArrowUp"].includes(event.key)) return;
        const all = buttons.filter((b) => !b.closest(".part").hidden);
        const at = all.indexOf(event.target);
        if (at < 0) return;
        const next = all[at + (event.key === "ArrowRight" || event.key === "ArrowDown" ? 1 : -1)];
        if (next) { event.preventDefault(); next.focus(); }
      });
      box.replaceChildren(head, dayChips, ...[filter].filter(Boolean), partsBox);
      onPick(null, { day: state.day });
      if (state.pickFirst && buttons[0]) {
        state.pickFirst = false;
        pick(buttons[0].dataset.at);
      }
      if (linkTime) {
        const asked = buttons.find((b) => clock(b.dataset.at, zone) === linkTime);
        linkTime = null;
        if (asked) pick(asked.dataset.at);
      }
      // The next day, fetched ahead: it's the one most often looked at next.
      const following = days[days.indexOf(state.day) + 1];
      if (following) fetchDay(following).catch(() => {});
    } catch (error) {
      if (search === searches) box.replaceChildren(head, dayChips, el("p", {}, message(error)));
    }
  }
  render();
  const node = el("div", {}, resources, box);
  node.refresh = () => { forgetSlots(); onPick(null); render(); };
  node.day = () => state.day;
  return node;
}

async function bookPage(slug, serviceId) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  const service = business.services.find((item) => String(item.id) === String(serviceId));
  if (!service) throw new ApiError(404, "business_not_found");
  document.title = `${service.name} · ${business.name}`;
  if (business.online_paused) return pausedPage(slug, business, service);
  if (service.request_only) return requestPage(slug, business, service);
  const kiosk = new URLSearchParams(location.search).has("kiosco");
  let picked = null;
  let emptyDay = null;
  const me = kiosk ? null : savedMe();
  const name = field(t("Nombre y apellido"), { autocomplete: "name", required: true, maxlength: 120, autocapitalize: "words", enterkeyhint: "next" });
  const phone = field(t("Teléfono"), { type: "tel", autocomplete: "tel", inputmode: "tel", required: true, maxlength: 30, enterkeyhint: "next", placeholder: "11 5555 0000" });
  const email = field(business.require_email ? t("Email") : t("Email (opcional)"), { type: "email", autocomplete: "email", inputmode: "email", maxlength: 200, autocapitalize: "off", spellcheck: "false", required: business.require_email || null });
  const note = field(service.note_required ? (service.note_hint || t("Nota para el negocio")) : (service.note_hint ? `${service.note_hint} ${t("(opcional)")}` : t("Nota para el negocio (opcional)")), { multiline: true, maxlength: 500, rows: 3, required: service.note_required || null });
  const attendee = service.asks_attendee ? field(t("¿Para quién es? (opcional)"), { maxlength: 120, placeholder: t("Si no es para vos: el nombre"), enterkeyhint: "next" }) : null;
  // A service at the customer's place needs where to go.
  const address = service.at_home ? field(t("Dirección donde te atendemos"), { autocomplete: "street-address", required: true, maxlength: 300, enterkeyhint: "next" }) : null;
  const accessNeed = field(t("¿Necesitás algo para venir? (opcional)"), { maxlength: 200, placeholder: t("Rampa, silla, un lugar tranquilo..."), autocomplete: "off" });
  // A link that works once, from the page or from its own ?link=.
  const askedLink = new URLSearchParams(location.search).get("link");
  if (askedLink && /^[A-Za-z0-9]{6,16}$/.test(askedLink)) sessionStorage.setItem(`turnos.link.${slug}`, askedLink.toUpperCase());
  const linkCode = sessionStorage.getItem(`turnos.link.${slug}`) || "";
  // The business may ask a birthday (for a greeting) and how they heard of it, both optional.
  // A private page asks its code; a link can bring it as ?codigo=.
  const accessCode = business.needs_code ? field(t("Código para reservar"), { maxlength: 30, autocapitalize: "characters", autocomplete: "off", required: true }) : null;
  if (accessCode) accessCode.input.value = new URLSearchParams(location.search).get("codigo") || sessionStorage.getItem(`turnos.code.${slug}`) || "";
  const insurance = business.ask_insurance ? field(t("Obra social o prepaga y número (opcional)"), { maxlength: 120, autocomplete: "off" }) : null;
  const wantsInvoice = business.ask_invoice ? el("input", { type: "checkbox" }) : null;
  const taxId = business.ask_invoice ? field(t("CUIT para la factura"), { maxlength: 20, inputmode: "numeric", autocomplete: "off", placeholder: "20-12345678-3" }) : null;
  if (taxId) {
    taxId.node.hidden = true;
    wantsInvoice.addEventListener("change", () => { taxId.node.hidden = !wantsInvoice.checked; });
  }
  const emergency = business.ask_emergency ? field(t("Contacto de emergencia (nombre y teléfono, opcional)"), { maxlength: 160, autocomplete: "off" }) : null;
  const documentNo = business.ask_document ? field(t("DNI o documento"), { maxlength: 20, inputmode: "numeric", autocomplete: "off", required: true, pattern: "[A-Za-z0-9. \\-]{1,20}" }) : null;
  const birthday = business.ask_birthday ? el("input", { type: "date", class: "birthday-input", "aria-label": t("Tu cumpleaños (opcional)") }) : null;
  const heard = business.ask_heard_from ? el("select", { class: "heard-select", "aria-label": t("¿Cómo nos conociste? (opcional)") },
    [["", t("Elegí una opción")], ["instagram", "Instagram"], ["google", "Google"], ["friend", t("Me lo recomendaron")], ["walked_by", t("Pasé por la puerta")], ["other", t("Otro")]].map(([value, label]) => el("option", { value }, label))) : null;
  if (me) {
    name.input.value = me.full_name;
    phone.input.value = me.phone || "";
    email.input.value = me.email || "";
  } else {
    // A link from the business can bring the details: ?nombre=&tel=&email=.
    const filled = new URLSearchParams(location.search);
    if (filled.get("nombre")) name.input.value = filled.get("nombre").slice(0, 120);
    if (filled.get("tel")) phone.input.value = filled.get("tel").slice(0, 30);
    if (filled.get("email")) email.input.value = filled.get("email").slice(0, 200);
  }
  // The saved details are the customer's own: booking for someone else starts empty.
  const forOther = me && el("button", { type: "button", class: "linkbtn for-other" }, t("Es para otra persona"));
  if (forOther) forOther.addEventListener("click", () => {
    [name, phone, email].forEach((f) => { f.input.value = ""; });
    remember.checked = false;
    forOther.remove();
    name.input.focus();
    update();
  });
  // One word only: the business finds people by their full name.
  const surnameHint = el("p", { class: "field-hint surname-hint", hidden: true }, t("Si podés, agregá tu apellido: así el negocio te encuentra más fácil."));
  name.node.append(surnameHint);
  name.input.addEventListener("blur", () => {
    const words = name.input.value.trim().split(/\s+/).filter(Boolean);
    surnameHint.hidden = words.length !== 1;
  });
  // A phone with too few digits says so when the customer leaves the field.
  const phoneError = el("p", { class: "field-error", hidden: true, id: "phone-error" }, t("Revisá el teléfono: tiene pocos números."));
  phone.node.append(phoneError);
  phone.input.setAttribute("aria-describedby", "phone-error");
  const checkPhone = (strict) => {
    const digits = phone.input.value.replace(/\D/g, "").length;
    const bad = digits > 0 && digits < 6 && strict;
    phone.input.setAttribute("aria-invalid", String(bad));
    phoneError.hidden = !bad;
  };
  phone.input.addEventListener("blur", () => checkPhone(true));
  phone.input.addEventListener("input", () => { if (!phoneError.hidden) checkPhone(true); });
  const emailError = el("p", { class: "field-error", hidden: true }, t("Revisá el email."));
  const emailFix = el("button", { type: "button", class: "linkbtn email-fix", hidden: true });
  email.node.append(emailError, emailFix);
  email.input.addEventListener("blur", () => {
    const value = email.input.value.trim();
    const bad = value !== "" && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
    email.input.setAttribute("aria-invalid", String(bad));
    emailError.hidden = !bad;
    const meant = bad ? null : emailSuggestion(value);
    emailFix.hidden = !meant;
    if (meant) emailFix.textContent = t("¿Quisiste decir {0}?", meant);
    emailFix.onclick = () => { email.input.value = meant; emailFix.hidden = true; update(); };
  });
  const questions = service.questions.map((question) =>
    field(question.required ? `${question.label} *` : question.label, { maxlength: 500, required: question.required }));
  // The customer's own bookings here from this browser, to say when they already have one that day.
  let mine = [];
  Promise.all(savedTokens().slice(0, 10).map((token) => keptApi(`/api/public/bookings/${encodeURIComponent(token)}`).catch(() => null)))
    .then((found) => {
      mine = found.filter((b) => b && b.business_slug === slug && ACTIVE.includes(b.status) && new Date(b.starts_at).getTime() > Date.now());
      update();
    });
  const sameDay = el("p", { class: "notice small same-day", hidden: true });
  const coupon = field(t("Cupón de descuento"), { autocomplete: "off", maxlength: 30, autocapitalize: "characters" });
  const gift = field(t("Código de gift card"), { autocomplete: "off", maxlength: 30, autocapitalize: "characters" });
  const usePackage = el("input", { type: "checkbox" });
  // Where the business allows it, the customer can pay the whole price now.
  const payAll = el("input", { type: "checkbox" });
  const canPayAll = business.allow_full_payment;
  const summary = el("p", { class: "small", hidden: true });
  const codes = () => ({
    ...(coupon.input.value.trim() ? { coupon_code: coupon.input.value.trim() } : {}),
    ...(gift.input.value.trim() ? { gift_card_code: gift.input.value.trim() } : {}),
  });
  // A group class can be booked for several people; the price is per person.
  const isClass = service.capacity > 1;
  const seatsBox = el("select", { "aria-label": t("Personas") },
    Array.from({ length: Math.min(service.capacity, service.max_seats > 0 ? service.max_seats : 10, 10) }, (_, i) => el("option", { value: String(i + 1) }, i === 0 ? t("1 persona") : t("{0} personas", i + 1))));
  const seats = () => (isClass ? Number(seatsBox.value) : 1);
  const total = el("p", { class: "small", hidden: true, "aria-live": "polite" });
  const apply = el("button", { class: "btn secondary", type: "button" }, t("Aplicar"));
  // Extras the customer can add: each adds to the price and maybe to the time.
  const addOns = (service.extras || []).map((extra) => ({
    extra,
    box: el("input", { type: "checkbox", value: String(extra.id) }),
  }));
  const extraIds = () => addOns.filter((item) => item.box.checked).map((item) => item.extra.id);
  // The service's versions (one to choose), the price the customer picks and the zone.
  const variants = service.variants || [];
  let variantAt = variants.length ? 0 : null;
  const variantRow = el("div", { class: "variants" });
  const drawVariants = () => variantRow.replaceChildren(chips(variants.map((v, i) => [i, `${v.name}${v.price_minor ? ` · +${money(v.price_minor, business.currency)}` : ""}${v.minutes ? ` · +${v.minutes} min` : ""}`]), variantAt, (value) => {
    variantAt = value;
    drawVariants();
    picker.refresh();
    refreshQuote();
  }));
  if (variants.length) drawVariants();
  const options = service.price_options || [];
  let optionAt = options.length ? Math.min(...options) : null;
  const optionRow = el("div", { class: "price-options" });
  const drawOptions = () => optionRow.replaceChildren(chips(options.map((amount) => [amount, money(amount, business.currency)]), optionAt, (value) => {
    optionAt = value;
    drawOptions();
    refreshQuote();
  }));
  if (options.length) drawOptions();
  const zones = service.at_home ? (business.zones || []) : [];
  const zoneBox = zones.length > 0 && el("select", { class: "zone-select", "aria-label": t("Zona") },
    el("option", { value: "" }, t("Elegí tu zona")),
    zones.map((z) => el("option", { value: z.name }, z.surcharge_minor ? `${z.name} (+${money(z.surcharge_minor, business.currency)})` : z.name)));
  if (zoneBox) zoneBox.addEventListener("change", () => refreshQuote());
  const consent = service.consent_text ? el("input", { type: "checkbox", class: "consent-box" }) : null;
  // Products to pick up at the visit, paid there.
  const picks = (business.products || []).map((product) => ({
    product,
    box: el("select", { class: "product-qty", "aria-label": product.name }, [0, 1, 2, 3, 4, 5].map((n) => el("option", { value: String(n) }, n === 0 ? t("No") : String(n)))),
  }));
  const chosenProducts = () => picks.filter((p) => Number(p.box.value) > 0).map((p) => ({ id: p.product.id, quantity: Number(p.box.value) }));
  // The same time every week, for a service without a deposit.
  const repeatBox = service.weekly_repeat_max > 0 && service.deposit_minor === 0 && !kiosk && el("select", { class: "repeat-weeks", "aria-label": t("Repetir cada semana") },
    Array.from({ length: service.weekly_repeat_max + 1 }, (_, n) => el("option", { value: String(n) }, n === 0 ? t("Solo esta vez") : n === 1 ? t("Y la semana siguiente") : t("Y las {0} semanas siguientes", n))));
  const attendeePhone = attendee ? field(t("Teléfono de esa persona (opcional, le llega el recordatorio)"), { type: "tel", maxlength: 40, autocomplete: "off" }) : null;
  const openBox = business.open_matches ? el("input", { type: "checkbox", class: "open-box" }) : null;
  const openSpots = business.open_matches ? el("select", { class: "open-spots-n", "aria-label": t("¿Cuántos faltan?") }, [1, 2, 3, 4, 5].map((n) => el("option", { value: String(n) }, n === 1 ? t("Falta 1") : t("Faltan {0}", n)))) : null;
  const openNote = business.open_matches ? field(t("Nota para quien se sume (opcional)"), { maxlength: 200, placeholder: t("Por ejemplo: nivel intermedio") }) : null;
  const photoInput = service.ask_photo ? el("input", { type: "file", accept: "image/jpeg,image/png,image/webp", class: "photo-input" }) : null;
  const readPhoto = (file) => new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).split(",")[1]);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
  // What the bar at the bottom says the booking costs: the base price until a quote arrives.
  let priceNow = null;
  // Only the latest quote draws: one that answers late is dropped.
  let quotes = 0;
  const refreshQuote = async () => {
    const asked = ++quotes;
    const given = codes();
    const lastMinute = picked && business.last_minute_hours > 0 && new Date(picked.starts_at).getTime() - Date.now() <= business.last_minute_hours * 3600_000;
    const early = picked && business.early_percent > 0 && new Date(picked.starts_at).getTime() - Date.now() >= business.early_days * 86_400_000;
    const timed = (service.has_price_rules || ownPrices(service) || lastMinute || early) && picked;
    const chosen = variantAt !== null || (optionAt !== null && optionAt > service.price_minor) || (zoneBox && zoneBox.value);
    if (!given.coupon_code && !given.gift_card_code && seats() === 1 && !extraIds().length && !timed && !payAll.checked && !chosen) {
      summary.hidden = true;
      total.hidden = true;
      priceNow = null;
      update();
      return;
    }
    try {
      const quote = await api(`/api/public/businesses/${encodeURIComponent(slug)}/quote`, {
        service_id: service.id,
        seats: seats(),
        ...given,
        ...(extraIds().length ? { extra_ids: extraIds() } : {}),
        ...(picked ? { starts_at: picked.starts_at } : {}),
        ...(picked && picked.resource_id !== null && picked.resource_id !== undefined ? { resource_id: picked.resource_id } : {}),
        ...(payAll.checked ? { pay_in_full: true } : {}),
        ...(variantAt !== null ? { variant: variantAt } : {}),
        ...(optionAt !== null ? { price_option: optionAt } : {}),
        ...(zoneBox && zoneBox.value ? { zone: zoneBox.value } : {}),
      });
      if (asked !== quotes) return;
      priceNow = quote;
      update();
      if (!given.coupon_code && !given.gift_card_code) {
        total.textContent = t("Total {0}", money(quote.price_minor, business.currency)) + (seats() > 1 ? t(" para {0} personas", seats()) : "")
          + (quote.rule_name ? ` (${quote.rule_name})` : "")
          + (quote.last_minute ? t(" (último momento, {0}% menos)", business.last_minute_percent) : "")
          + (quote.extra_minutes ? ` · ${service.duration_minutes + quote.extra_minutes} min` : "")
          + (quote.deposit_minor ? (payAll.checked ? t(" · pagás ahora {0}", money(quote.deposit_minor, business.currency)) : t(" · seña {0}", money(quote.deposit_minor, business.currency))) : "");
        total.hidden = false;
        summary.hidden = true;
        return;
      }
      total.hidden = true;
      const cur = business.currency;
      const lines = [t("Precio {0}", money(quote.price_minor, cur))];
      if (quote.discount_minor) lines.push(t("descuento {0}", money(quote.discount_minor, cur)));
      if (quote.deposit_minor) lines.push(t("seña {0}", money(quote.deposit_minor, cur)));
      if (quote.gift_card_minor) lines.push(t("la gift card paga {0}", money(quote.gift_card_minor, cur)));
      lines.push(quote.to_pay_minor ? t("pagás ahora {0}", money(quote.to_pay_minor, cur)) : t("no pagás nada ahora"));
      summary.textContent = lines.join(" · ");
      summary.hidden = false;
    } catch (error) {
      if (asked !== quotes) return;
      summary.hidden = true;
      toast(message(error));
    }
  };
  apply.addEventListener("click", refreshQuote);
  payAll.addEventListener("change", refreshQuote);
  // A coupon that came in the link (?cupon=, here or on the business's page) is ready to use.
  const linkCoupon = new URLSearchParams(location.search).get("cupon") || sessionStorage.getItem(`turnos.coupon.${slug}`) || "";
  const friendCode = business.referral_percent > 0 ? (new URLSearchParams(location.search).get("amigo") || sessionStorage.getItem(`turnos.ref.${slug}`) || "").toUpperCase().slice(0, 8) : "";
  if (/^[A-Za-z0-9-]{3,30}$/.test(linkCoupon)) coupon.input.value = linkCoupon.toUpperCase();
  const extras = el("details", { class: "extras", open: Boolean(coupon.input.value) },
    el("summary", {}, t("¿Tenés un cupón, gift card o bono?")),
    coupon.node, gift.node,
    el("label", { class: "check" }, usePackage, t(" Usar una sesión de mi bono")),
    apply, summary);
  const submit = el("button", { class: "btn", type: "submit", disabled: true }, t("Reservar"));
  const waitlist = el("button", { class: "btn secondary", type: "button", hidden: true }, t("Avisame si se libera un horario"));
  const waitWhen = el("select", { class: "wait-when", hidden: true, "aria-label": t("¿Cuándo preferís?") }, [["", t("A cualquier hora")], ["morning", t("A la mañana")], ["afternoon", t("A la tarde")]].map(([value, label]) => el("option", { value }, label)));
  const promos = el("input", { type: "checkbox" });
  const remember = el("input", { type: "checkbox", checked: me ? true : null });
  const policy = el("input", { type: "checkbox", id: "accept-policy" });
  const honey = el("input", { type: "text", name: "website", tabindex: "-1", autocomplete: "off" });
  const customer = () => ({
    full_name: name.input.value.trim(),
    phone: phone.input.value.trim(),
    ...(email.input.value.trim() ? { email: email.input.value.trim() } : {}),
    ...(promos.checked ? { accepts_marketing: true } : {}),
    ...(birthday && birthday.value ? { birth_month: Number(birthday.value.slice(5, 7)), birth_day: Number(birthday.value.slice(8, 10)) } : {}),
  });
  const ready = () => customer().full_name && customer().phone.replace(/\D/g, "").length >= 6;
  const answered = () => service.questions.every((q, i) => !q.required || questions[i].input.value.trim());
  // The bar at the bottom: the time chosen and what's still missing, or what it costs.
  const barTitle = el("strong", {}, t("Elegí un horario"));
  const barLine = el("span", {}, `${service.name} · ${priceLabel(service, business.currency)}`);
  // What the booking will be, read once more before confirming.
  const recap = el("div", { class: "card recap", hidden: true, "aria-live": "polite" });
  const minutes = () => (priceNow && priceNow.extra_minutes ? service.duration_minutes + priceNow.extra_minutes
    : service.duration_minutes + addOns.filter((a) => a.box.checked).reduce((n, a) => n + (a.extra.minutes || 0), 0)
      + (variantAt !== null ? variants[variantAt].minutes || 0 : 0));
  const endsAt = () => new Date(new Date(picked.starts_at).getTime() + minutes() * 60_000).toISOString();
  const steps = el("ol", { class: "steps", "aria-label": t("Pasos") },
    [t("Horario"), t("Tus datos"), t("Confirmar")].map((label) => el("li", {}, label)));
  const update = () => {
    const missing = !picked ? t("Elegí un horario")
      : !customer().full_name ? t("Falta tu nombre")
        : customer().phone.replace(/\D/g, "").length < 6 ? t("Falta tu teléfono")
          : !answered() ? t("Faltan las preguntas del negocio")
            : business.require_email && !email.input.value.trim() ? t("Falta tu email")
              : address && !address.input.value.trim() ? t("Falta la dirección")
                : accessCode && !accessCode.input.value.trim() ? t("Falta el código para reservar")
                : service.note_required && !note.input.value.trim() ? t("Falta la nota")
                : zoneBox && !zoneBox.value ? t("Falta tu zona")
                : consent && !consent.checked ? t("Falta aceptar el consentimiento")
                : business.booking_policy && !policy.checked ? t("Falta aceptar la política") : null;
    submit.disabled = missing !== null;
    waitlist.hidden = !emptyDay;
    waitWhen.hidden = !emptyDay;
    waitlist.disabled = !ready();
    barTitle.textContent = picked
      ? `${dayLabel(picker.day())} · ${service.hide_duration ? clock(picked.starts_at, business.timezone) : t("{0} a {1}", clock(picked.starts_at, business.timezone), clock(endsAt(), business.timezone))}`
      : t("Elegí un horario");
    const already = picked ? mine.filter((b) => localDay(new Date(b.starts_at), business.timezone) === picker.day()) : [];
    sameDay.hidden = !already.length;
    if (already.length) sameDay.textContent = t("Ya tenés un turno ese día: {0} a las {1}.", already[0].service_name || already[0].service?.name || service.name, clock(already[0].starts_at, business.timezone));
    recap.hidden = !picked;
    if (picked) {
      const who = picked.resource_id !== null && picked.resource_id !== undefined ? service.resources.find((r) => r.id === picked.resource_id) : null;
      const priceText = service.price_hidden ? t("Precio a consultar") : priceNow ? money(priceNow.price_minor, business.currency) : priceLabel(service, business.currency);
      const payNow = priceNow ? (priceNow.to_pay_minor ?? priceNow.deposit_minor) : service.deposit_minor * seats();
      recap.replaceChildren(
        el("strong", {}, t("Tu turno")),
        el("p", {}, `${service.name}${seats() > 1 ? ` · ${t("{0} personas", seats())}` : ""}${who ? ` · ${t("con {0}", who.name)}` : ""}`),
        el("p", {}, `${capital(longDay(picker.day()))} · ${service.hide_duration ? clock(picked.starts_at, business.timezone) : t("{0} a {1}", clock(picked.starts_at, business.timezone), clock(endsAt(), business.timezone))}`),
        el("p", {}, `${priceText}${payNow > 0 ? ` · ${t("pagás ahora {0}", money(payNow, business.currency))}` : ""}`),
        (() => {
          const total = priceNow ? priceNow.price_minor - (priceNow.discount_minor || 0) : service.price_minor * seats();
          const rest = total - payNow - (priceNow && priceNow.gift_card_minor ? priceNow.gift_card_minor : 0);
          return payNow > 0 && rest > 0 && !service.price_from ? el("p", { class: "small recap-rest" }, t("En el local: {0}", money(rest, business.currency))) : null;
        })(),
        (() => {
          const hours = service.cancel_until_hours ?? business.cancel_until_hours;
          if (hours === null || hours === undefined) return null;
          const until = new Date(new Date(picked.starts_at).getTime() - hours * 3_600_000).toISOString();
          return new Date(until).getTime() > Date.now()
            ? el("p", { class: "small muted recap-cancel" }, t("Podés cancelarlo o cambiarlo hasta el {0} a las {1}.", longDay(localDay(new Date(until), business.timezone)), clock(until, business.timezone)))
            : el("p", { class: "small muted recap-cancel" }, t("Ya no se puede cancelar online: falta poco para el turno."));
        })(),
        customer().full_name && el("p", { class: "small muted" }, [customer().full_name, customer().phone].filter(Boolean).join(" · ")));
    }
    const price = service.price_hidden ? t("Precio a consultar") : priceNow ? money(priceNow.price_minor, business.currency) : priceLabel(service, business.currency);
    const pay = priceNow ? (priceNow.to_pay_minor ?? priceNow.deposit_minor) : service.deposit_minor * seats();
    barLine.textContent = missing && picked ? missing
      : business.requires_approval || service.requires_approval ? `${price} · ${t("lo confirma el negocio")}`
        : pay > 0 ? `${price} · ${t("pagás ahora {0}", money(pay, business.currency))}` : `${price} · ${t("sin seña")}`;
    const done = [!!picked, !!picked && ready() && answered(), false];
    steps.querySelectorAll("li").forEach((li, i) => {
      li.className = done[i] ? "done" : (i === 0 || done[i - 1]) && !done[i] ? "current" : "";
    });
  };
  const picker = slotPicker(business, service, (slot, info = {}) => {
    const first = slot && !picked;
    picked = slot;
    emptyDay = info.empty ? info.day : null;
    update();
    // A time picked on a phone: the details come next, so they come into view.
    if (first && window.innerWidth < 900 && !ready()) {
      const next = form.querySelector(".section");
      if (next && next.scrollIntoView) setTimeout(() => next.scrollIntoView({ behavior: "smooth", block: "start" }), 150);
    }
    if ((service.has_price_rules || ownPrices(service) || business.last_minute_hours > 0 || business.early_percent > 0 || variantAt !== null) && slot) refreshQuote();
  }, { seats, extraIds, variant: () => variantAt });
  addOns.forEach(({ box }) => box.addEventListener("change", () => {
    picker.refresh();
    refreshQuote();
  }));
  seatsBox.addEventListener("change", () => {
    picker.refresh();
    refreshQuote();
  });
  waitlist.addEventListener("click", async () => {
    waitlist.classList.add("busy");
    try {
      await api(`/api/public/businesses/${encodeURIComponent(slug)}/waitlist`, { service_id: service.id, day: emptyDay, customer: customer(), part_of_day: waitWhen.value });
      toast(t("Listo, te avisamos si se libera un horario de {0} el {1}.", service.name, dayLabel(emptyDay)));
    } catch (error) {
      toast(message(error));
    } finally {
      waitlist.classList.remove("busy");
    }
  });
  let sending = false;
  const form = el("form", {
    novalidate: true,
    onsubmit: async (event) => {
      event.preventDefault();
      // One booking per press: a second press while the first is on its way does nothing.
      if (!picked || sending) return;
      sending = true;
      submit.disabled = true;
      submit.classList.add("busy");
      try {
        const created = await api(`/api/public/businesses/${encodeURIComponent(slug)}/bookings`, {
          service_id: service.id,
          starts_at: picked.starts_at,
          ...(picked.resource_id !== null && picked.resource_id !== undefined ? { resource_id: picked.resource_id } : {}),
          customer: customer(),
          note: note.input.value.trim(),
          answers: questions.map((q) => q.input.value.trim()),
          ...(seats() > 1 ? { seats: seats() } : {}),
          ...(extraIds().length ? { extra_ids: extraIds() } : {}),
          ...(payAll.checked && !usePackage.checked ? { pay_in_full: true } : {}),
          ...codes(),
          ...(usePackage.checked ? { use_package: true } : {}),
          ...(business.booking_policy ? { accept_policy: policy.checked } : {}),
          ...(address ? { address: address.input.value.trim() } : {}),
          ...(attendee && attendee.input.value.trim() ? { attendee_name: attendee.input.value.trim() } : {}),
          ...(accessCode ? { access_code: accessCode.input.value.trim() } : {}),
          ...(insurance && insurance.input.value.trim() ? { insurance: insurance.input.value.trim() } : {}),
          ...(documentNo ? { document: documentNo.input.value.trim() } : {}),
          ...(emergency && emergency.input.value.trim() ? { emergency_contact: emergency.input.value.trim() } : {}),
          ...(friendCode ? { referral_code: friendCode } : {}),
          ...(wantsInvoice && wantsInvoice.checked && /^[0-9-]{8,20}$/.test(taxId.input.value.trim()) ? { invoice_tax_id: taxId.input.value.trim() } : {}),
          ...(linkOrigin(slug) ? { ref: linkOrigin(slug) } : {}),
          ...(heard && heard.value ? { heard_from: heard.value } : {}),
          ...(honey.value ? { website: honey.value } : {}),
          ...(variantAt !== null ? { variant: variantAt } : {}),
          ...(optionAt !== null ? { price_option: optionAt } : {}),
          ...(zoneBox && zoneBox.value ? { zone: zoneBox.value } : {}),
          ...(consent ? { accept_consent: consent.checked } : {}),
          ...(chosenProducts().length ? { products: chosenProducts() } : {}),
          ...(repeatBox && Number(repeatBox.value) > 0 ? { repeat_weeks: Number(repeatBox.value) } : {}),
          ...(attendeePhone && attendeePhone.input.value.trim() && attendee.input.value.trim() ? { attendee_phone: attendeePhone.input.value.trim() } : {}),
          ...(openBox && openBox.checked ? { open_spots: Number(openSpots.value), open_note: openNote.input.value.trim() } : {}),
          ...(accessNeed.input.value.trim() ? { access_need: accessNeed.input.value.trim() } : {}),
          ...(linkCode ? { link_code: linkCode } : {}),
        });
        if (linkCode) sessionStorage.removeItem(`turnos.link.${slug}`);
        if (photoInput && photoInput.files[0]) {
          try {
            await api(`/api/public/bookings/${encodeURIComponent(created.manage_token)}/photos`, { kind: "reference", content_type: photoInput.files[0].type, data: await readPhoto(photoInput.files[0]) });
          } catch (error) {
            toast(message(error));
          }
        }
        if (created.repeated && created.repeated.length) sessionStorage.setItem(`turnos.repeated.${created.manage_token}`, JSON.stringify({ repeated: created.repeated, skipped: created.skipped }));
        if (kiosk) {
          window.removeEventListener("beforeunload", leaving);
          return kioskDone(slug, business, created);
        }
        saveToken(created.manage_token);
        window.removeEventListener("beforeunload", leaving);
        forget(`${businessUrl(slug)}/availability`);
        saveMe(remember.checked ? customer() : null);
        if (EMBED) embedDone(created, business);
        else if (created.checkout_url) location.assign(created.checkout_url);
        else go(`/turno/${created.manage_token}?nuevo=1`);
      } catch (error) {
        toast(message(error));
        submit.classList.remove("busy");
        update();
      } finally {
        sending = false;
      }
    },
    oninput: update,
    onchange: update,
  },
    el("section", { class: "section" },
      el("h2", { class: "section-title" }, el("span", { class: "num", "aria-hidden": "true" }, "2"), t("Tus datos")),
      el("div", { class: "grid-2" }, name.node, phone.node),
      forOther,
      accessCode && accessCode.node,
      business.require_email && email.node, address && address.node, documentNo && documentNo.node,
      // What's optional waits folded, so the booking needs only a name and a phone.
      el("details", { class: "optional-data", open: Boolean((!business.require_email && email.input.value) || null) },
        el("summary", {}, t("Agregar email, nota u otros datos (opcional)")),
        !business.require_email && email.node, attendee && attendee.node, attendeePhone && attendeePhone.node, insurance && insurance.node,
        wantsInvoice && el("label", { class: "check small" }, wantsInvoice, t(" Necesito factura")), taxId && taxId.node, emergency && emergency.node,
        !service.note_required && note.node),
      service.note_required && note.node,
      zoneBox && el("label", {}, t("Zona"), zoneBox),
      photoInput && el("label", { class: "photo-field" }, t("Foto de referencia (opcional)"), photoInput, el("small", { class: "field-hint block" }, t("Una imagen de hasta 2 MB."))),
      questions.map((q) => q.node),
      birthday && el("label", { class: "birthday-field" }, t("Tu cumpleaños (opcional)"), birthday, el("small", { class: "field-hint block" }, t("Solo el día y el mes, para saludarte."))),
      heard && el("label", {}, t("¿Cómo nos conociste? (opcional)"), heard),
      el("label", { class: "check small" }, promos, t(" Quiero recibir novedades y promociones de {0}", business.name))),
    el("section", { class: "section" },
      el("h2", { class: "section-title" }, el("span", { class: "num", "aria-hidden": "true" }, "3"), t("Confirmar")),
      recap,
      sameDay,
      repeatBox && el("label", {}, t("Repetir cada semana"), repeatBox, el("small", { class: "field-hint block" }, t("Mismo día y hora. Si alguna semana no hay lugar, te avisamos cuál."))),
      picks.length > 0 && el("details", { class: "products-pick" }, el("summary", {}, t("¿Querés que te guardemos un producto? Lo pagás en el local")),
        el("div", { class: "stack" }, picks.map(({ product, box }) => el("label", { class: "option" }, `${product.name} · ${money(product.price_minor, business.currency)} `, box)))),
      openBox && el("div", { class: "open-match" }, el("label", { class: "check" }, openBox, t(" Buscamos gente para sumarse")), openSpots, openNote.node),
      consent && el("div", { class: "notice small consent" }, el("strong", {}, t("Consentimiento")), el("p", { class: "pre" }, service.consent_text),
        el("label", { class: "check" }, consent, t(" Leí y acepto"))),
      canPayAll && el("label", { class: "check" }, payAll, business.full_payment_discount_percent > 0 ? t(" Pagar el total ahora ({0}% menos)", business.full_payment_discount_percent) : t(" Pagar el total ahora")),
      extras,
      business.booking_policy && el("div", { class: "notice small" },
        el("strong", {}, t("Política de {0}", business.name)),
        el("p", { class: "pre" }, business.booking_policy),
        el("label", { class: "check" }, policy, t(" Leí y acepto la política del negocio"))),
      business.requires_approval || service.requires_approval
        ? el("p", { class: "small muted" }, t("El negocio tiene que aceptar tu pedido. Te avisamos cuando lo haga."))
        : service.deposit_minor > 0 && el("p", { class: "small muted" }, t("Para confirmar el turno pagás una seña de {0}. Te guardamos el horario mientras pagás.", money(service.deposit_minor, business.currency))),
      waitWhen,
      waitlist,
      // A field people never see: bots fill everything, so anything in it marks one.
      el("label", { class: "trap", "aria-hidden": "true" }, "Website", honey),
      // Last of the form's boxes, after the ones the customer fills in.
      !kiosk && el("label", { class: "check small" }, remember, el("span", {}, t(" Recordar mis datos en este navegador"),
        el("small", { class: "field-hint block" }, t("Así la próxima vez no los escribís de nuevo.")))),
      accessNeed.node),
    el("div", { class: "bookbar" }, el("div", { class: "bookbar-inner" }, el("div", { class: "info", "aria-live": "polite" }, barTitle, barLine), submit)));
  update();
  // Typed details and a time picked: leaving the page asks first.
  const leaving = (event) => {
    if (picked && name.input.value.trim() && !sending) {
      event.preventDefault();
      event.returnValue = "";
    }
  };
  window.addEventListener("beforeunload", leaving);
  const offline = el("p", { class: "notice warn offline-note", hidden: navigator.onLine !== false }, t("Sin conexión: revisá internet antes de reservar."));
  window.addEventListener("offline", () => { offline.hidden = false; });
  window.addEventListener("online", () => { offline.hidden = true; });
  show(
    offline,
    el("a", { class: "back", href: base(slug) }, `← ${business.name}`),
    el("h1", {}, service.name),
    (() => {
      const others = business.services.filter((x) => !x.unlisted && x.id !== service.id);
      if (!others.length || EMBED) return null;
      const pickOther = el("select", { class: "switch-service", "aria-label": t("Cambiar de servicio") },
        el("option", { value: "" }, t("Cambiar de servicio…")), others.map((x) => el("option", { value: String(x.id) }, x.name)));
      pickOther.addEventListener("change", () => { if (pickOther.value) go(`/${slug}/reservar/${pickOther.value}?dia=${picker.day()}`); });
      return pickOther;
    })(),
    el("p", { class: "meta" }, `${service.hide_duration ? "" : `${service.duration_minutes} min · `}${priceLabel(service, business.currency)}${isClass ? t(" por persona") : ""}`),
    safeVideo(service.video_url) && el("a", { class: "linkbtn video-link", href: service.video_url, target: "_blank", rel: "noopener noreferrer" }, icon("play"), " ", t("Ver el video")),
    !EMBED && el("button", { class: "btn secondary small-btn share-service no-print", type: "button", onclick: () => share(`${service.name} · ${business.name}`, `${location.origin}/${slug}/reservar/${service.id}`) }, t("Compartir este servicio")),
    !EMBED && business.whatsapp && el("a", { class: "btn secondary small-btn ask-whatsapp no-print", target: "_blank", rel: "noopener",
      href: `https://wa.me/${business.whatsapp.replace(/\D/g, "")}?text=${encodeURIComponent(t("Hola, quería consultar por {0}.", service.name))}` }, t("Consultar por WhatsApp")),
    service.description && el("p", { class: "small muted" }, service.description),
    (service.includes || []).length > 0 && el("ul", { class: "includes-list small" }, service.includes.map((item) => el("li", {}, icon("check"), " ", item))),
    service.deposit_non_refundable && service.deposit_minor > 0 && el("p", { class: "small notice warn kept-deposit" }, t("La seña de este servicio no se devuelve si cancelás.")),
    service.cancel_until_hours !== null && service.cancel_until_hours !== undefined &&
      el("p", { class: "small muted cancel-rule" }, t("Este servicio se cancela o cambia hasta {0} h antes.", service.cancel_until_hours)),
    steps,
    zoneNote(business.timezone),
    service.prepare_text && el("p", { class: "notice small prepare-note" }, t("Para tu turno: {0}", service.prepare_text)),
    service.members_only && el("p", { class: "notice warn small plan-only-note" }, t("Solo para clientes con membresía.")),
    feePolicyNote(business),
    linkCode && el("p", { class: "notice ok small one-link-note" }, t("Reservás con tu link personal: sirve para un solo turno.")),
    !EMBED && el("div", { class: "book-helpers" },
      nextFreeBlock(slug, service, business.timezone, (iso) => go(`${base(slug)}/reservar/${service.id}?dia=${localDay(new Date(iso), business.timezone)}`)),
      weekGridBlock(slug, service, business.timezone, localDay(new Date(), business.timezone), (iso) => go(`${base(slug)}/reservar/${service.id}?dia=${localDay(new Date(iso), business.timezone)}`))),
    service.customer_note && el("p", { class: "notice small customer-note" }, t("Antes de venir: {0}", service.customer_note)),
    service.online_meeting && el("p", { class: "notice small meeting-note" }, t("Es por videollamada: el link te llega con la reserva.")),
    service.at_home && el("p", { class: "notice small home-note" }, t("Vamos a tu domicilio: escribí la dirección en tus datos.")),
    service.returning_only && el("p", { class: "small muted returning-note" }, t("Solo para clientes que ya vinieron.")),
    variants.length > 0 && el("section", { class: "section" }, el("h2", {}, t("Elegí la opción")), variantRow),
    options.length > 0 && el("section", { class: "section" }, el("h2", {}, t("¿Cuánto querés pagar?")),
      el("p", { class: "small muted" }, t("Elegí el precio que te quede bien. Todos reservan lo mismo.")), optionRow),
    (isClass || addOns.length > 0) && el("section", { class: "section" },
      isClass && el("h2", {}, t("¿Cuántas personas?")),
      isClass && seatsBox,
      isClass && service.group_discount_percent > 0 && el("p", { class: "small notice ok group-discount" }, t("De a 2 o más, {0}% menos por persona.", service.group_discount_percent)),
      addOns.length > 0 && el("h2", {}, t("¿Querés agregar algo?")),
      addOns.length > 0 && el("div", { class: "stack" }, addOns.map(({ extra, box }) =>
        el("label", { class: "option" }, box,
          ` ${extra.name} · +${money(extra.price_minor, business.currency)}${extra.minutes ? ` · +${extra.minutes} min` : ""}`))),
      total),
    // On a computer, when and who go side by side.
    el("div", { class: "book-cols" },
      el("section", { class: "section when" },
        el("h2", { class: "section-title" }, el("span", { class: "num", "aria-hidden": "true" }, "1"), t("¿Cuándo?")),
        service.has_price_rules && el("p", { class: "small muted" }, t("El precio cambia según el horario.")),
        service.weekdays && service.weekdays.length > 0 && el("p", { class: "small muted" }, t("Se reserva online: {0}.", weekdayNames(service.weekdays))),
        !isClass && addOns.length === 0 && total,
        picker),
      form),
  );
  document.body.classList.add("has-bar", "wide");
  if (coupon.input.value) refreshQuote();
}

async function bookingPage(token) {
  const booking = await api(`/api/public/bookings/${encodeURIComponent(token)}`);
  const business = await keptApi(businessUrl(booking.business_slug), 60_000);
  applyBrand(business.brand_color);
  saveToken(token);
  const zone = business.timezone;
  const fresh = new URLSearchParams(location.search).has("nuevo");
  const reload = () => bookingPage(token).catch(failed);
  const act = (path, body) => async (event) => {
    const button = event && event.currentTarget;
    if (button) button.classList.add("busy");
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/${path}`, body);
      forget(`${businessUrl(booking.business_slug)}/availability`);
      await reload();
    } catch (error) {
      toast(message(error));
    } finally {
      if (button) button.classList.remove("busy");
    }
  };
  const active = ACTIVE.includes(booking.status);
  const upcoming = active && new Date(booking.starts_at).getTime() > Date.now();
  const cur = booking.currency;
  const row = (text) => el("div", {}, el("span", {}, text));
  const parts = [
    fresh && active && el("div", { class: "success" },
      el("div", { class: "check-mark", "aria-hidden": "true" }, icon("check")),
      el("p", { class: "muted" }, booking.status === "pending_approval" ? t("¡Pedido enviado!") : t("¡Turno reservado!")),
      business.success_message && el("p", { class: "success-message" }, business.success_message),
      !EMBED && el("a", { class: "btn secondary small-btn book-another", href: `/${booking.business_slug}?dia=${localDay(new Date(booking.starts_at), zone)}` }, t("Reservar otro turno en {0}", booking.business_name)),
      !EMBED && afterBookingLinks(booking, business),
      !EMBED && business.whatsapp && el("a", { class: "btn secondary small-btn tell-business", target: "_blank", rel: "noopener",
        href: `https://wa.me/${business.whatsapp.replace(/\D/g, "")}?text=${encodeURIComponent(t("Hola, reservé {0} para el {1}.", booking.service_name, longWhen(booking.starts_at, zone)) + (booking.code ? ` ${t("Código {0}.", booking.code)}` : ""))}` },
        t("Avisar por WhatsApp"))),
    el("h1", {}, booking.business_name),
    el("div", { class: "card ticket" },
      el("div", { class: "row", style: "justify-content: space-between" },
        el("span", { class: "status", "data-status": booking.status }, t(STATUS[booking.status] || booking.status)),
        upcoming && el("span", { class: "countdown" }, icon("clock"), fromNow(booking.starts_at))),
      el("div", { class: "when-big" }, longWhen(booking.starts_at, zone)),
      el("strong", {}, booking.service_name),
      el("div", { class: "small muted" }, `${booking.resource_name} · ${booking.customer_name}` + (booking.seats > 1 ? t(" · {0} personas", booking.seats) : "")),
      booking.code && el("div", { class: "small" }, t("Código del turno: "), el("span", { class: "booking-code" }, booking.code), " ",
        el("button", { type: "button", class: "linkbtn copy-code", onclick: async (event) => {
          try { await navigator.clipboard.writeText(booking.code); toast(t("Código copiado")); } catch { toast(booking.code); }
          event.currentTarget.blur();
        } }, t("Copiar"))),
      el("div", { class: "rows small" },
        row(t("Precio {0}", money(booking.price_minor, cur))),
        booking.deposit_minor > 0 && row(t("Seña {0}", money(booking.deposit_minor, cur)) + (booking.deposit_paid ? t(" · pagada") : "")),
        (booking.extras || []).length > 0 && row(t("Con {0}", booking.extras.map((extra) => extra.name).join(", "))),
        booking.discount_minor > 0 && row(t("Descuento {0}", money(booking.discount_minor, cur))),
        booking.credit_minor > 0 && row(t("Pagado con saldo a favor {0}", money(booking.credit_minor, cur))),
        booking.gift_card_minor > 0 && row(t("Pagado con gift card {0}", money(booking.gift_card_minor, cur))),
        booking.paid_with_package && row(t("Usaste una sesión de tu bono")),
        booking.paid_with_package && booking.package_sessions_left !== null && booking.package_sessions_left !== undefined && row(
          booking.package_sessions_left === 1 ? t("Te queda 1 sesión en el bono") : t("Te quedan {0} sesiones en el bono", booking.package_sessions_left)),
        booking.zone && row(t("Zona: {0}", booking.zone)),
        (booking.products || []).length > 0 && row(t("Te guardamos: {0} (se paga en el local)", booking.products.map((p) => `${p.quantity} × ${p.name}`).join(", "))),
        booking.online_tip_minor > 0 && row(t("Dejaste {0} de propina. ¡Gracias!", money(booking.online_tip_minor, cur))),
        active && booking.visit_number > 1 && row(t("Es tu visita número {0}", booking.visit_number)),
        booking.loyalty_visits > 0 && row(
          booking.loyalty_stamps >= booking.loyalty_visits
            ? t("¡Completaste tu tarjeta de fidelidad!") + (booking.loyalty_reward ? t(" Tu premio: {0}.", booking.loyalty_reward) : "")
            : t("Tarjeta de fidelidad: {0} de {1} visitas", booking.loyalty_stamps, booking.loyalty_visits)),
        booking.refund_due && row(t("El negocio te tiene que devolver la seña.")))),
  ];
  if (booking.status === "pending_deposit" && !booking.deposit_paid) {
    if (booking.hold_expires_at) {
      // The minutes left to pay, counting down while the page is open.
      const left = el("strong", { class: "hold-left" });
      const tick = () => {
        const minutes = Math.max(0, Math.ceil((new Date(booking.hold_expires_at).getTime() - Date.now()) / 60_000));
        left.textContent = minutes === 1 ? t(" (queda 1 minuto)") : t(" (quedan {0} minutos)", minutes);
        if (minutes > 0 && left.isConnected !== false) setTimeout(tick, 30_000);
      };
      tick();
      parts.push(el("p", { class: "notice warn small hold-note" }, t("Te guardamos el horario hasta las {0}.", clock(booking.hold_expires_at, zone)), left));
    }
    if (booking.proposed_starts_at) {
      parts.push(el("div", { class: "card proposal" },
        el("p", {}, el("strong", {}, t("El negocio te propone otro horario:")), " ", longWhen(booking.proposed_starts_at, zone)),
        el("div", { class: "btn-row" },
          el("button", { class: "btn", onclick: act("proposal", { accept: true }) }, t("Me sirve")),
          el("button", { class: "btn secondary", onclick: act("proposal", { accept: false }) }, t("Prefiero el mío")))));
    }
    if (booking.transfer_info) {
      parts.push(el("p", { class: "notice small transfer-info pre" }, el("strong", {}, t("Para pagar por transferencia: ")), booking.transfer_info));
      parts.push(photoSender(token, "transfer", booking.transfer_sent ? t("Ya mandaste el comprobante. Podés mandar otro.") : t("¿Ya transferiste? Mandá el comprobante"), reload));
    }
    parts.push(el("button", {
      class: "btn",
      onclick: async (event) => {
        event.currentTarget.classList.add("busy");
        try {
          const url = booking.checkout_url || (await api(`/api/public/bookings/${encodeURIComponent(token)}/pay`, {})).checkout_url;
          if (url) location.assign(url);
        } catch (error) {
          toast(message(error));
        }
      },
    }, booking.checkout_url ? t("Pagar la seña") : t("Intentar el pago de nuevo")));
  }
  if (booking.can_pay_rest) {
    parts.push(el("p", { class: "small" }, t("Falta pagar {0}.", money(booking.rest_due_minor, cur))));
    parts.push(el("button", {
      class: "btn secondary",
      onclick: async () => {
        try {
          const url = booking.rest_checkout_url || (await api(`/api/public/bookings/${encodeURIComponent(token)}/pay-rest`, {})).rest_checkout_url;
          if (url) location.assign(url);
        } catch (error) {
          toast(message(error));
        }
      },
    }, t("Pagar el resto online")));
  }
  if (booking.status === "pending_approval") parts.push(el("p", { class: "notice small" }, t("Te avisamos cuando el negocio acepte tu pedido.")));
  if (business.late_tolerance_minutes > 0 && active) parts.push(el("p", { class: "small muted tolerance" }, t("Tolerancia: te esperamos hasta {0} minutos después de tu horario.", business.late_tolerance_minutes)));
  if (booking.arrive_early_minutes && active) parts.push(el("p", { class: "notice small arrive-early" }, t("Te pedimos llegar {0} minutos antes.", booking.arrive_early_minutes)));
  if (booking.customer_note && active) parts.push(el("p", { class: "notice small customer-note" }, t("Antes de venir: {0}", booking.customer_note)));
  if (booking.meeting_url && /^https:\/\//.test(booking.meeting_url)) parts.push(el("p", { class: "notice meeting-link" }, t("Es por videollamada. "), el("a", { href: booking.meeting_url, target: "_blank", rel: "noopener" }, t("Entrar a la videollamada"))));
  if (booking.customer_public_note) parts.push(el("p", { class: "notice small customer-public-note" }, booking.customer_public_note));
  if (booking.customer_address) parts.push(el("p", { class: "small muted" }, t("Te atendemos en: {0}", booking.customer_address)));
  else if (booking.business_address && ["confirmed", "pending_deposit", "pending_approval", "completed"].includes(booking.status)) parts.push(el("p", { class: "small business-address" }, icon("pin"), " ", el("a", { href: mapsUrl(booking.business_address), target: "_blank", rel: "noopener" }, booking.business_address)));
  // Running late: from two hours before until it ends, a tap tells the team.
  const startMs = new Date(booking.starts_at).getTime();
  if (booking.status === "confirmed" && Date.now() >= startMs - 2 * 3600_000 && Date.now() <= new Date(booking.ends_at).getTime() && !booking.arrived_at) {
    parts.push(el("div", { class: "late-box" },
      el("p", { class: "small" }, booking.late_minutes ? t("Avisaste que llegás {0} min tarde. ¿Cambió?", booking.late_minutes) : t("¿Llegás tarde? Avisale al negocio:")),
      el("div", { class: "chips" }, [5, 10, 15, 30].map((m) => el("button", { class: "chip", type: "button", onclick: act("late", { minutes: m }) }, t("{0} min", m))))));
  }
  if (booking.can_change) {
    const noteBox = el("textarea", { rows: 2, maxlength: 500, "aria-label": t("Nota para el negocio") });
    noteBox.value = booking.note || "";
    parts.push(el("details", { class: "note-edit" },
      el("summary", {}, booking.note ? t("Cambiar la nota para el negocio") : t("Agregar una nota para el negocio")),
      noteBox,
      el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => act("note", { note: noteBox.value.trim() })(event) }, t("Guardar nota"))));
  }
  if (active && booking.moves_left !== null && booking.moves_left !== undefined) parts.push(el("p", { class: "small muted moves-left" }, booking.moves_left > 0 ? t("Te quedan {0} cambios de horario.", booking.moves_left) : t("Ya no se puede cambiar de horario, solo cancelar.")));
  if (booking.status === "cancelled" && booking.cancel_reason) parts.push(el("p", { class: "small muted" }, t("Motivo: {0}", booking.cancel_reason)));
  if (booking.status === "confirmed") {
    // From half an hour before until it ends, the customer can tell the team they're there.
    const start = new Date(booking.starts_at).getTime();
    const canArrive = Date.now() >= start - 30 * 60_000 && Date.now() <= new Date(booking.ends_at).getTime();
    if (booking.arrived_at) {
      parts.push(el("p", { class: "notice arrived" }, t("Avisaste que llegaste. Ya te llaman.")));
    } else if (canArrive) {
      parts.push(el("button", { class: "btn primary arrive", onclick: act("arrive", {}) }, t("Ya llegué")));
    } else {
      parts.push(booking.attendance_confirmed_at
        ? el("p", { class: "notice" }, t("Confirmaste que venís. ¡Te esperamos!"))
        : el("button", { class: "btn", onclick: act("attend", {}) }, t("Confirmar que voy")));
    }
  }
  if (booking.status === "completed") parts.push(reviewBox(token, booking.review_rating, reload, booking.google_review_url));
  if (booking.status === "completed" && booking.online_tip_minor === 0) parts.push(tipBox(token, booking, business, reload));
  if (upcoming && booking.suggested_service_id) {
    const dayOf = localDay(new Date(booking.starts_at), zone);
    parts.push(el("div", { class: "card suggestion" },
      el("p", {}, t("¿Querés sumar {0}?", booking.suggested_service_name)),
      el("a", { class: "btn secondary small-btn", href: `${base(booking.business_slug)}/reservar/${booking.suggested_service_id}?dia=${dayOf}` }, t("Reservar {0}", booking.suggested_service_name))));
  }
  if (upcoming) {
    parts.push(el("label", { class: "check small earlier-box" },
      el("input", { type: "checkbox", checked: Boolean(booking.waiting_earlier), onchange: act("earlier", {}) }),
      t(" Avisame si se libera un horario antes")));
    if (business.open_matches) parts.push(openSpotsBox(token, booking, act));
    if (booking.price_minor > 0) parts.push(splitBox(booking, business));
    if (booking.photos < 3) parts.push(photoSender(token, "reference", t("Mandar una foto de referencia"), reload));
  }
  if (active) {
    parts.push(calendarLinks(token, booking, business));
    // To send to whoever comes along or picks them up: the business's page, not the private link.
    if (booking.referral_code && booking.referral_percent > 0) {
      const invite = `${location.origin}/${booking.business_slug}?amigo=${booking.referral_code}`;
      parts.push(el("div", { class: "notice ok referral-share" },
        el("p", {}, t("Invitá a un amigo: con tu código {0} tiene {1}% de descuento en su primer turno.", booking.referral_code, booking.referral_percent)),
        el("button", { class: "linkbtn", type: "button", onclick: () => share(t("Turnos en {0}", booking.business_name), invite) }, icon("share"), el("span", {}, t("Compartir mi link")))));
    }
    parts.push(el("button", { class: "linkbtn copy-booking", type: "button", onclick: async (event) => {
      const lines = [booking.business_name, `${booking.service_name} · ${booking.resource_name}`, longWhen(booking.starts_at, zone), booking.code && t("Código: {0}", booking.code)].filter(Boolean);
      try {
        await navigator.clipboard.writeText(lines.join("\n"));
        toast(t("Datos copiados"));
      } catch {
        event.currentTarget.replaceWith(el("pre", { class: "small" }, lines.join("\n")));
      }
    } }, icon("check"), el("span", {}, t("Copiar los datos del turno"))));
    if (business.whatsapp && booking.code) {
      const text = t("Hola, tengo el turno {0} ({1}, {2}).", booking.code, booking.service_name, longWhen(booking.starts_at, zone));
      parts.push(el("a", { class: "linkbtn whatsapp-business", href: `https://wa.me/${business.whatsapp.replace(/\D/g, "")}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" },
        icon("chat"), el("span", {}, t("Escribirle al negocio por WhatsApp"))));
    }
    parts.push(el("button", { class: "linkbtn share-booking", type: "button", onclick: () => share(
      t("{0} en {1}, {2}", booking.service_name, booking.business_name, longWhen(booking.starts_at, zone)),
      `${location.origin}/${booking.business_slug}`,
    ) }, icon("share"), el("span", {}, t("Compartir día y lugar"))));
    // At a business with a screen at the door: a QR to scan on arriving.
    if (business.door_check_in && booking.status === "confirmed" && booking.code) {
      parts.push(el("details", { class: "booking-qr" },
        el("summary", {}, t("QR para avisar que llegaste")),
        el("img", { src: `/api/public/bookings/${encodeURIComponent(token)}/qr.svg`, alt: t("QR del turno {0}", booking.code), width: 180, height: 180 }),
        el("p", { class: "small muted" }, t("Mostralo o escanealo en la entrada."))));
    }
    if (business.address) {
      parts.push(el("p", { class: "small where" }, business.address, " · ",
        el("a", { class: "directions", href: mapsUrl(business.address), target: "_blank", rel: "noopener" }, t("Cómo llegar"))));
    }
  }
  if (booking.can_change) {
    const reasons = business.cancel_reasons || [];
    const reasonPick = reasons.length ? el("select", { class: "cancel-reason", "aria-label": t("Motivo si cancelás (opcional)") },
      el("option", { value: "" }, t("Motivo si cancelás (opcional)")),
      reasons.map((r) => el("option", { value: r }, r)),
      el("option", { value: "__other" }, t("Otro motivo"))) : null;
    parts.push(
      el("p", { class: "small muted" }, t("Podés cambiarlo o cancelarlo hasta el {0}.", when(booking.change_until, zone))),
      reasonPick,
      el("div", { class: "btn-row" },
        booking.moves_left !== 0 && el("button", { class: "btn secondary", onclick: () => movePage(token, booking, business) }, t("Cambiar día u hora")),
        el("button", {
          class: "btn danger",
          onclick: (event) => {
            const warning = !booking.deposit_paid ? ""
              : booking.refund_if_cancelled ? t(" El negocio te devuelve la seña.") : t(" Ya pasó el plazo de devolución: la seña no se devuelve.");
            // First tap: offer moving it, right there; the second one cancels.
            const cancelButton = event.currentTarget;
            if (booking.moves_left !== 0 && !cancelButton.dataset.offered) {
              cancelButton.dataset.offered = "1";
              cancelButton.textContent = t("Cancelar igual");
              cancelButton.closest(".btn-row").before(el("p", { class: "notice small offer-move" }, t("¿Preferís cambiarlo de día u hora en vez de cancelarlo?"), " ",
                el("button", { class: "linkbtn", type: "button", onclick: () => movePage(token, booking, business) }, t("Cambiar día u hora"))));
              return;
            }
            if (!confirm(t("¿Cancelar tu turno de {0}?", booking.service_name) + warning)) return;
            const picked = reasonPick && reasonPick.value && reasonPick.value !== "__other" ? reasonPick.value : null;
            const reason = (picked || prompt(business.cancel_reason_required ? t("Contale al negocio por qué cancelás.") : t("Si querés, contale al negocio por qué cancelás.")) || "").trim().slice(0, 200);
            if (business.cancel_reason_required && !reason) return toast(t("El negocio pide el motivo para cancelar."));
            act("cancel", reason ? { reason } : {})(event);
          },
        }, t("Cancelar turno"))),
    );
  }
  // Done or cancelled: the same service again, one tap away.
  if (["completed", "cancelled", "expired"].includes(booking.status) && business.services.some((item) => item.id === booking.service_id)) {
    parts.push(el("a", { class: "btn rebook", href: `/${booking.business_slug}/reservar/${booking.service_id}` }, t("Reservar de nuevo")));
    // The same weekday as this one, the next time it comes, opens on that day.
    const sameWeekday = new Date(`${localDay(new Date(booking.starts_at), zone)}T12:00:00Z`).getUTCDay();
    let next = localDay(new Date(), zone);
    for (let i = 1; i <= 7; i++) {
      next = shiftDay(localDay(new Date(), zone), i);
      if (new Date(`${next}T12:00:00Z`).getUTCDay() === sameWeekday) break;
    }
    parts.push(el("a", { class: "btn secondary rebook-same-day", href: `/${booking.business_slug}/reservar/${booking.service_id}?dia=${next}` },
      t("Reservar el {0}", longDay(next))));
  }
  // Their other upcoming bookings at the same place, so one link shows them all.
  const others = el("div", { class: "others-box", hidden: true });
  parts.push(others);
  api(`/api/public/bookings/${encodeURIComponent(token)}/others`).then((list) => {
    if (!list.length) return;
    others.append(el("h2", { class: "section-title" }, t("Tus otros turnos acá")),
      el("ul", { class: "other-bookings small" }, list.map((item) => el("li", {},
        el("strong", {}, longWhen(item.starts_at, zone)), ` · ${item.service_name} · ${item.resource_name} · `,
        el("span", { class: "booking-code" }, item.code)))),
      el("p", { class: "small muted" }, t("Para cambiarlos, usá el link que te llegó con cada uno.")));
    others.hidden = false;
  }).catch(() => {});
  parts.push(...myBookingClub(booking, token, act));
  parts.push(el("label", { class: "check small messages-off" },
    el("input", { type: "checkbox", checked: Boolean(booking.messages_off), onchange: (event) => act("messages", { off: event.currentTarget.checked })() }),
    t(" No quiero recibir mensajes de {0} (recordatorios ni promociones)", booking.business_name)));
  parts.push(booking.deletion_requested
    ? el("p", { class: "small muted forget-asked" }, t("Pediste que borren tus datos. El negocio lo va a hacer."))
    : el("button", { class: "linkbtn small forget-me", type: "button", onclick: (event) => {
      if (!confirm(t("¿Pedirle a {0} que borre tus datos? Tus turnos que vienen no se cancelan solos.", booking.business_name))) return;
      act("forget", {})(event);
    } }, t("Pedir que borren mis datos")));
  parts.push(
    el("button", { class: "btn secondary", onclick: reload }, t("Actualizar")),
    el("p", { class: "row small", style: "justify-content: space-between; margin-top: 16px" },
      el("a", { href: `/turno/${token}/comprobante` }, t("Ver comprobante")),
      el("a", { href: `/${booking.business_slug}` }, t("Ver {0}", booking.business_name))),
    el("p", { class: "small muted" }, t("Guardá este link: con él ves, cambiás o cancelás tu turno.")),
  );
  const repeated = JSON.parse(sessionStorage.getItem(`turnos.repeated.${token}`) || "null");
  if (fresh && repeated) {
    parts.splice(1, 0, el("p", { class: "notice ok repeated-note" },
      t("También quedaron reservados: {0}.", repeated.repeated.map((at) => when(at, zone)).join(", ")),
      repeated.skipped.length ? ` ${t("No había lugar: {0}.", repeated.skipped.map((at) => when(at, zone)).join(", "))}` : ""));
    sessionStorage.removeItem(`turnos.repeated.${token}`);
  }
  show(...parts);
  if (fresh) history.replaceState(null, "", location.pathname);
}

function reviewBox(token, given, done, googleUrl = "") {
  if (given) {
    const google = given >= 4 && safePhoto(googleUrl);
    return el("div", { class: "notice review-done" }, el("p", {}, t("Tu reseña: "), stars(given), t(". ¡Gracias!")),
      google && el("a", { class: "btn secondary google-review", href: googleUrl, target: "_blank", rel: "noopener" }, t("Dejala también en Google")));
  }
  let rating = 0;
  const comment = field(t("Comentario (opcional)"), { multiline: true, maxlength: 500 });
  const liked = new Set();
  const praise = el("div", { class: "row praise" }, Object.entries(PRAISE).map(([key, label]) => el("button", { type: "button", class: "chip", "aria-pressed": "false", onclick: (event) => {
    if (liked.has(key)) liked.delete(key); else liked.add(key);
    event.currentTarget.setAttribute("aria-pressed", String(liked.has(key)));
  } }, t(label))));
  const send = el("button", { class: "btn", disabled: true }, t("Enviar reseña"));
  const row = el("div");
  const renderChips = () => row.replaceChildren(chips([1, 2, 3, 4, 5].map((n) => [n, "★".repeat(n)]), rating, (value) => {
    rating = value;
    send.disabled = false;
    renderChips();
  }));
  renderChips();
  send.addEventListener("click", async () => {
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/review`, { rating, comment: comment.input.value.trim(), praise: [...liked] });
      await done();
    } catch (error) {
      toast(message(error));
    }
  });
  return el("div", { class: "card" }, el("h2", {}, t("¿Cómo te fue?")), row, el("p", { class: "small muted" }, t("¿Qué te gustó más? (opcional)")), praise, comment.node, send);
}

/** In the widget the booking pages can't be framed: show the result with links that open a tab. */
function embedDone(created, business) {
  const manage = `${location.origin}/turno/${created.manage_token}`;
  show(
    el("h1", {}, t("¡Listo!")),
    el("div", { class: "card" },
      el("strong", {}, created.service_name),
      el("div", {}, when(created.starts_at, business.timezone)),
      el("p", {}, el("span", { class: "status", "data-status": created.status }, t(STATUS[created.status] || created.status)))),
    created.checkout_url
      ? el("a", { class: "btn", href: created.checkout_url, target: "_blank", rel: "noopener" }, t("Pagar la seña"))
      : null,
    el("a", { class: "btn secondary", href: manage, target: "_blank", rel: "noopener" }, t("Ver mi turno")),
    el("p", { class: "small muted" }, t("Guardá el link de tu turno: con él lo ves, cambiás o cancelás.")),
  );
}

function calendarLinks(token, booking, business) {
  const fmt = (iso) => new Date(iso).toISOString().replace(/[-:]/g, "").replace(/\.\d{3}/, "");
  const google = new URL("https://calendar.google.com/calendar/render");
  google.searchParams.set("action", "TEMPLATE");
  google.searchParams.set("text", t("{0} en {1}", booking.service_name, booking.business_name));
  google.searchParams.set("dates", `${fmt(booking.starts_at)}/${fmt(booking.ends_at)}`);
  if (business.address) google.searchParams.set("location", business.address);
  return el("div", { class: "row" },
    el("a", { class: "chip", href: `/api/public/bookings/${encodeURIComponent(token)}/calendar.ics`, download: "turno.ics", target: "_self" }, icon("calendar"), t("Agregar a mi calendario")),
    el("a", { class: "chip", href: google.toString(), target: "_blank", rel: "noopener" }, "Google Calendar"));
}

/** The receipt's own lines come in Spanish; the service and extras are the business's names. */
function lineLabel(label) {
  if (label.startsWith("Cupón ")) return t("Cupón {0}", label.slice("Cupón ".length));
  return t(label);
}

/** The booking's receipt, ready to print or save as PDF from the browser. */
async function receiptPage(token) {
  const r = await api(`/api/public/bookings/${encodeURIComponent(token)}/receipt`);
  const cur = r.currency;
  const row = (label, amount, strong) => el("tr", {},
    el("td", {}, label), el("td", { class: strong ? "num strong" : "num" }, money(amount, cur)));
  show(
    el("p", { class: "no-print" }, el("a", { href: `/turno/${token}` }, t("← Volver al turno"))),
    el("div", { class: "card receipt" },
      el("h1", {}, r.business_name),
      (r.business_address || r.business_phone) && el("p", { class: "small muted" }, [r.business_address, r.business_phone].filter(Boolean).join(" · ")),
      r.business_tax_id && el("p", { class: "small muted tax-id" }, t("CUIT o número fiscal: {0}", r.business_tax_id)),
      el("h2", {}, t("Comprobante {0}", r.number)),
      r.code && el("p", { class: "small" }, t("Código del turno: "), el("span", { class: "booking-code" }, r.code)),
      el("p", { class: "small" }, `${r.customer_name} · ${r.customer_phone}`),
      el("p", {}, t("{0} con {1}", r.service_name, r.resource_name), el("br"), when(r.starts_at, r.timezone)
        + (r.seats > 1 ? t(" · {0} personas", r.seats) : "")),
      el("p", {}, el("span", { class: "status", "data-status": r.status }, t(STATUS[r.status] || r.status))),
      el("table", { class: "lines" },
        el("tbody", {},
          r.lines.map((line) => row(lineLabel(line.label), line.amount_minor)),
          row(t("Total"), r.price_minor, true),
          r.tax_minor > 0 && row(t("Incluye IVA {0}%", String(r.tax_percent).replace(".", ",")), r.tax_minor),
          r.paid_online_minor > 0 && row(t("Pagado online"), -r.paid_online_minor),
          r.gift_card_minor > 0 && row(t("Pagado con gift card"), -r.gift_card_minor),
          r.paid_here_minor > 0 && row(t("Pagado en el local"), -r.paid_here_minor),
          !r.paid_with_package && row(t("A pagar en el local"), r.due_minor, true))),
      r.paid_with_package && el("p", { class: "small" }, t("Pagado con una sesión de tu bono.")),
      r.tips_minor > 0 && el("p", { class: "small" }, t("Propina: {0}. ¡Gracias!", money(r.tips_minor, cur))),
      r.refund_due && el("p", { class: "small" }, t("El negocio te tiene que devolver lo que pagaste.")),
      r.payments.length > 0 && el("p", { class: "small muted" }, r.payments.map((p) => t("Pago del {0}: {1}", when(p.paid_at, r.timezone), money(p.amount_minor, cur)) + (METHODS[p.provider] ? ` (${t(METHODS[p.provider])})` : "")).join(" · ")),
      el("p", { class: "small muted" }, t("Emitido el {0}. No es una factura.", when(r.issued_at, r.timezone)))),
    el("button", { class: "btn no-print", onclick: () => window.print() }, t("Imprimir o guardar en PDF")),
  );
}

async function posterPage(slug) {
  const business = await api(`/api/public/businesses/${encodeURIComponent(slug)}`);
  const url = `${location.origin}/${slug}`;
  show(el("div", { class: "poster" },
    el("h1", {}, business.name),
    el("p", {}, t("Reservá tu turno escaneando el código")),
    el("img", { src: `/api/public/businesses/${encodeURIComponent(slug)}/qr.svg`, alt: t("Código QR de {0}", url) }),
    el("p", { class: "url" }, url),
    el("button", { class: "btn no-print", onclick: () => window.print() }, t("Imprimir")),
    el("p", { class: "small muted no-print" }, t("Para tu web, el turnero se puede poner con este código:")),
    el("pre", { class: "small no-print", style: undefined }, `<iframe src="${location.origin}/embed/${slug}" width="100%" height="720" style="border:0"></iframe>`),
  ));
}

function movePage(token, booking, business) {
  const service = business.services.find((item) => item.id === booking.service_id);
  if (!service) {
    toast(t("Este servicio ya no se puede reservar online. Escribile al negocio."));
    return;
  }
  let picked = null;
  const save = el("button", { class: "btn", disabled: true }, t("Pasar el turno a este horario"));
  save.addEventListener("click", async () => {
    if (!picked || save.classList.contains("busy")) return;
    save.classList.add("busy");
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/move`, {
        starts_at: picked.starts_at,
        ...(picked.resource_id !== null && picked.resource_id !== undefined ? { resource_id: picked.resource_id } : {}),
      });
      forget(`${businessUrl(business.slug)}/availability`);
      toast(t("Listo, cambiamos tu turno."));
      bookingPage(token).catch(failed);
    } catch (error) {
      toast(message(error));
      save.classList.remove("busy");
    }
  });
  show(
    el("button", { type: "button", class: "back linkbtn", onclick: () => bookingPage(token).catch(failed) }, `← ${t("Volver")}`),
    el("h1", {}, t("Cambiar turno")),
    el("p", { class: "muted" }, t("{0} · ahora: {1}", booking.service_name, when(booking.starts_at, business.timezone))),
    el("section", { class: "section" }, slotPicker(business, service, (slot) => { picked = slot; save.disabled = !slot; }, { seats: booking.seats || 1 })),
    save,
    el("button", { class: "btn secondary", onclick: () => bookingPage(token).catch(failed) }, t("Volver")),
  );
}

/** Where to send the customer after paying: only back into this site. */
function safeReturn(raw) {
  try {
    const url = new URL(raw, location.origin);
    return url.origin === location.origin ? url.pathname + url.search : "/";
  } catch {
    return "/";
  }
}

async function payPage(reference) {
  const back = safeReturn(new URLSearchParams(location.search).get("volver") || "/");
  const payment = await api(`/api/payments/mock/${encodeURIComponent(reference)}`);
  const pay = (approved) => async () => {
    try {
      await api(`/api/payments/mock/${encodeURIComponent(reference)}`, { approved });
      if (approved) toast("Pago aprobado (simulado).");
      go(back);
    } catch (error) {
      toast(message(error));
    }
  };
  show(
    el("h1", {}, payment.rest ? t("Pagar el resto") : payment.paid_in_full ? t("Pagar el turno") : t("Pagar la seña")),
    el("p", { class: "notice small" }, t("Pago de prueba: no se cobra nada. Cuando el negocio conecte Mercado Pago, acá vas a ver su página de pago.")),
    el("div", { class: "card" },
      el("strong", {}, payment.business_name),
      el("div", {}, payment.service_name),
      el("div", { class: "small" }, money(payment.amount_minor, payment.currency))),
    payment.status === "pending"
      ? [el("button", { class: "btn", onclick: pay(true) }, t("Aprobar pago de prueba")),
        el("button", { class: "btn secondary", onclick: pay(false) }, t("Rechazar pago de prueba"))]
      : [el("p", {}, payment.status === "approved" ? t("Este pago ya está aprobado.") : t("Este pago fue rechazado.")),
        el("button", { class: "btn", onclick: () => go(back) }, t("Volver al turno"))],
  );
}

// What the place offers, from a fixed list, with words for each.
const AMENITIES = {
  wifi: "Wi-Fi", parking: "Estacionamiento", accessible: "Acceso para silla de ruedas", air: "Aire acondicionado",
  card: "Pago con tarjeta", pets: "Se aceptan mascotas", kids: "Apto para chicos", coffee: "Café o algo para tomar",
  shower: "Duchas", lockers: "Lockers",
};

function amenityChips(business) {
  const list = (business.amenities || []).filter((key) => AMENITIES[key]);
  return list.length > 0 && el("p", { class: "tags amenities" }, list.map((key) => el("span", { class: "tag" }, t(AMENITIES[key]))));
}

/** The business's shortcuts ("Me quiero cortar"): each shows only its services. */
function shortcutChips(business, onPick) {
  const items = (business.shortcuts || []).filter((item) => item.label && item.service_ids.length);
  if (!items.length) return null;
  const row = el("div", { class: "filters shortcuts", role: "group", "aria-label": t("¿Qué necesitás?") });
  const draw = (picked) => row.replaceChildren(el("span", { class: "small muted" }, t("¿Qué necesitás?")),
    ...items.map((item, index) => el("button", { type: "button", "aria-pressed": String(picked === index), onclick: () => {
      const again = picked === index;
      draw(again ? null : index);
      onPick(again ? null : item.service_ids);
    } }, item.label)));
  draw(null);
  return row;
}

function postsBlock(business) {
  const posts = business.posts || [];
  if (!posts.length) return null;
  return el("section", { class: "posts" }, el("h2", {}, t("Novedades")),
    posts.slice(0, 5).map((post) => el("article", { class: "card post" },
      el("p", { class: "small muted" }, longDay(post.date)),
      el("h3", {}, post.title),
      post.body && el("p", { class: "pre small" }, post.body))));
}

/** The page opened: counted once per visit to compare views with bookings. */
function countView(slug) {
  const key = `turnos.view.${slug}`;
  if (EMBED || sessionStorage.getItem(key)) return;
  sessionStorage.setItem(key, "1");
  fetch(`${businessUrl(slug)}/view`, { method: "POST" }).catch(() => {});
}

/** The week's group classes with places left, each a link to book that time. */
async function fillClassesWeek(slug, business) {
  if (!business.services.some((s) => s.capacity > 1)) return;
  let list = [];
  try {
    list = await keptApi(`${businessUrl(slug)}/classes?days=7`);
  } catch {
    return;
  }
  const box = app.querySelector(".classes-week");
  if (!box || !list.length) return;
  const byDay = new Map();
  for (const item of list) {
    const day = localDay(new Date(item.starts_at), business.timezone);
    if (!byDay.has(day)) byDay.set(day, []);
    byDay.get(day).push(item);
  }
  box.replaceChildren(el("h2", {}, t("Clases de la semana")),
    ...[...byDay].map(([day, items]) => el("div", { class: "card class-day" }, el("h3", {}, longDay(day)),
      el("ul", { class: "plain-list" }, items.map((item) => {
        const hour = clock(item.starts_at, business.timezone);
        return el("li", {}, el("a", { href: `${base(slug)}/reservar/${item.service_id}?dia=${day}&hora=${hour}&con=${item.resource_id}` },
          el("strong", {}, hour), ` ${item.service_name}`, item.resource_name ? ` · ${item.resource_name}` : "",
          " · ", item.seats_left === 1 ? t("queda 1 lugar") : t("quedan {0} lugares", item.seats_left)));
      })))));
}

/** Bookings whose customer looks for people to join, to ask the business for a place. */
async function fillOpenSpots(slug, business) {
  if (!business.open_matches) return;
  let list = [];
  try {
    list = await api(`${businessUrl(slug)}/open-spots`);
  } catch {
    return;
  }
  const box = app.querySelector(".open-spots");
  if (!box || !list.length) return;
  const phone = (business.whatsapp || "").replace(/\D/g, "");
  box.replaceChildren(el("h2", {}, t("Buscan gente para sumarse")),
    el("ul", { class: "plain-list card" }, list.map((item) => el("li", {},
      el("strong", {}, when(item.starts_at, business.timezone)), ` ${item.service_name}`,
      " · ", item.spots === 1 ? t("falta 1") : t("faltan {0}", item.spots),
      item.note && el("span", { class: "small muted" }, ` · ${item.note}`),
      phone && el("a", { class: "linkbtn", href: `https://wa.me/${phone}?text=${encodeURIComponent(t("Hola, quiero sumarme al turno {0} ({1}).", item.code, when(item.starts_at, business.timezone)))}`, target: "_blank", rel: "noopener" },
        " ", t("Quiero sumarme"))))));
}

/** /{slug}/regalar: buy a gift card (simulated payment) and get its code. */
async function giftBuyPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  const amounts = business.gift_card_amounts || [];
  if (!amounts.length) return show(el("h1", {}, business.name), el("p", { class: "notice" }, t("Este negocio no vende gift cards online.")));
  let amount = amounts[0];
  const amountRow = el("div");
  const drawAmounts = () => amountRow.replaceChildren(chips(amounts.map((a) => [a, money(a, business.currency)]), amount, (value) => { amount = value; drawAmounts(); }));
  drawAmounts();
  const me = savedMe() || {};
  const name = field(t("Tu nombre"), { value: me.full_name || "", autocomplete: "name", maxlength: 120 });
  const phone = field(t("Tu teléfono"), { value: me.phone || "", type: "tel", autocomplete: "tel" });
  const to = field(t("Para quién es (opcional)"), { maxlength: 120 });
  const note = field(t("Mensaje (opcional)"), { multiline: true, maxlength: 300 });
  const result = el("div");
  const buy = el("button", { class: "btn" }, t("Pagar y recibir el código"));
  buy.addEventListener("click", async () => {
    if (!name.input.value.trim() || !phone.input.value.trim()) return toast(t("Completá tu nombre y teléfono."));
    buy.disabled = true;
    try {
      const card = await api(`${businessUrl(slug)}/gift-cards`, {
        amount_minor: amount, recipient: to.input.value.trim(), message: note.input.value.trim(),
        buyer: { full_name: name.input.value.trim(), phone: phone.input.value.trim() },
      });
      const text = t("Te regalo una gift card de {0} en {1}. Código: {2}", money(card.amount_minor, business.currency), business.name, card.code);
      result.replaceChildren(el("div", { class: "card notice ok gift-bought" },
        el("p", {}, t("¡Listo! Pagaste {0} (pago simulado).", money(card.amount_minor, business.currency))),
        el("p", { class: "code-big" }, card.code),
        card.expires_at && el("p", { class: "small muted" }, t("Vale hasta el {0}.", longDay(card.expires_at.slice(0, 10)))),
        el("a", { class: "btn secondary", href: `https://wa.me/?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, t("Mandarla por WhatsApp"))));
      buy.hidden = true;
    } catch (error) {
      toast(message(error));
      buy.disabled = false;
    }
  });
  show(el("p", {}, el("a", { href: base(slug) }, `← ${business.name}`)), el("h1", {}, t("Regalá una gift card")),
    el("div", { class: "card" }, el("p", { class: "small muted" }, t("Elegí el monto. El código paga la seña o el turno en {0}.", business.name)),
      amountRow, name.node, phone.node, to.node, note.node, buy, el("p", { class: "small muted" }, t("El pago es simulado por ahora: no se cobra nada."))),
    result);
}

/** /{slug}/bono/{id}: buy a session package (simulated payment) with your phone. */
async function packageBuyPage(slug, id) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  const pack = (business.packages || []).find((p) => p.id === Number(id));
  if (!pack || !business.sell_packages) return show(el("h1", {}, business.name), el("p", { class: "notice" }, t("Ese bono no se vende online.")));
  const me = savedMe() || {};
  const name = field(t("Tu nombre"), { value: me.full_name || "", autocomplete: "name", maxlength: 120 });
  const phone = field(t("Tu teléfono"), { value: me.phone || "", type: "tel", autocomplete: "tel" });
  const result = el("div");
  const buy = el("button", { class: "btn" }, t("Pagar {0}", money(pack.price_minor, business.currency)));
  buy.addEventListener("click", async () => {
    if (!name.input.value.trim() || !phone.input.value.trim()) return toast(t("Completá tu nombre y teléfono."));
    buy.disabled = true;
    try {
      const owned = await api(`${businessUrl(slug)}/packages/${pack.id}/buy`, { buyer: { full_name: name.input.value.trim(), phone: phone.input.value.trim() } });
      saveMe({ ...savedMe(), full_name: name.input.value.trim(), phone: phone.input.value.trim() });
      result.replaceChildren(el("div", { class: "card notice ok" },
        el("p", {}, t("¡Listo! Tenés {0} sesiones de {1} (pago simulado).", owned.sessions_left, owned.name)),
        el("p", { class: "small muted" }, t("Al reservar con este teléfono, elegí usar tu bono. Vence el {0}.", longDay(owned.expires_at.slice(0, 10)))),
        el("a", { class: "btn secondary", href: base(slug) }, t("Reservar ahora"))));
      buy.hidden = true;
    } catch (error) {
      toast(message(error));
      buy.disabled = false;
    }
  });
  show(el("p", {}, el("a", { href: base(slug) }, `← ${business.name}`)), el("h1", {}, pack.name),
    el("div", { class: "card" }, el("p", {}, t("{0} sesiones", pack.sessions), pack.valid_days ? ` · ${t("vale {0} días", pack.valid_days)}` : "", pack.service_names.length ? ` · ${pack.service_names.join(", ")}` : ""),
      name.node, phone.node, buy, el("p", { class: "small muted" }, t("El pago es simulado por ahora: no se cobra nada."))), result);
}

/** /{slug}/fila: join the walk-in line; /fila/{token} shows the place in it. */
async function queueJoinPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  if (!business.queue_enabled) return show(el("h1", {}, business.name), el("p", { class: "notice" }, t("Este negocio no tiene fila online.")));
  const me = savedMe() || {};
  const name = field(t("Tu nombre"), { value: me.full_name || "", autocomplete: "name", maxlength: 120 });
  const phone = field(t("Tu teléfono, para avisarte (opcional)"), { value: me.phone || "", type: "tel", autocomplete: "tel" });
  const preferential = el("input", { type: "checkbox", class: "preferential-box" });
  const trap = el("input", { class: "trap", tabindex: "-1", autocomplete: "off", "aria-hidden": "true" });
  const join = el("button", { class: "btn" }, t("Anotarme"));
  join.addEventListener("click", async () => {
    if (!name.input.value.trim()) return toast(t("Escribí tu nombre."));
    join.disabled = true;
    try {
      const joined = await api(`${businessUrl(slug)}/queue`, { name: name.input.value.trim(), phone: phone.input.value.trim(), preferential: preferential.checked, website: trap.value });
      localStorage.setItem(`turnos.queue.${slug}`, joined.token);
      go(`/fila/${joined.token}`);
    } catch (error) {
      toast(message(error));
      join.disabled = false;
    }
  });
  const kept = localStorage.getItem(`turnos.queue.${slug}`);
  show(el("p", {}, el("a", { href: base(slug) }, `← ${business.name}`)), el("h1", {}, t("Fila de {0}", business.name)),
    kept && el("p", { class: "notice" }, el("a", { href: `/fila/${kept}` }, t("Ver mi lugar en la fila"))),
    el("div", { class: "card" }, el("p", { class: "small muted" }, t("Sin turno: anotate y te avisamos cuando te toque.")), name.node, phone.node,
      el("label", { class: "check small" }, preferential, t(" Atención preferente (mayores, embarazadas, personas con discapacidad)")), trap, join),
    walkInNote(Object.assign(business, { slug })));
}

async function queuePlacePage(token) {
  const draw = async () => {
    let place;
    try {
      place = await api(`/api/public/queue/${encodeURIComponent(token)}`);
    } catch (error) {
      return show(el("h1", {}, t("Fila")), el("p", { class: "notice warn" }, message(error)));
    }
    const status = place.status === "waiting"
      ? (place.ahead === 0 ? t("¡Sos el próximo!") : place.ahead === 1 ? t("Hay 1 persona antes que vos.") : t("Hay {0} personas antes que vos.", place.ahead))
      : place.status === "called" ? t("¡Te toca! Acercate.") : place.status === "done" ? t("Ya te atendieron. ¡Gracias!") : t("Saliste de la fila.");
    const leave = place.status === "waiting" && el("button", { class: "btn secondary", onclick: async () => {
      await api(`/api/public/queue/${encodeURIComponent(token)}/leave`, {});
      draw();
    } }, t("Salir de la fila"));
    show(el("h1", {}, place.business_name), el("div", { class: `card queue-place ${place.status}` },
      el("p", {}, t("Hola {0}.", place.name)),
      place.number > 0 && el("p", { class: "queue-number-big" }, t("Tu número: {0}", place.number)),
      el("p", { class: "code-big" }, status),
      place.status === "waiting" && place.wait_minutes > 0 && el("p", { class: "small wait-estimate" }, t("Espera aproximada: {0} min", place.wait_minutes)),
      place.preferential && el("p", { class: "small muted" }, t("Atención preferente")), leave,
      el("p", { class: "small muted" }, t("Esta página se actualiza sola."))));
    if (place.status === "waiting" || place.status === "called") queuePlacePage.timer = setTimeout(draw, 20_000);
  };
  clearTimeout(queuePlacePage.timer);
  await draw();
}

/** /presupuesto/{code}: a quote the business sent, with a button to book. */
async function quotePage(code) {
  let quote;
  try {
    quote = await api(`/api/public/quotes/${encodeURIComponent(code)}`);
  } catch (error) {
    return show(el("h1", {}, t("Presupuesto")), el("p", { class: "notice warn" }, message(error)));
  }
  const past = quote.valid_until && quote.valid_until < new Date().toISOString().slice(0, 10);
  const first = quote.items.find((item) => item.service_id);
  show(el("h1", {}, t("Presupuesto de {0}", quote.business_name)),
    el("div", { class: "card quote" },
      el("p", {}, t("Para {0}", quote.customer_name)),
      el("table", { class: "table" }, el("tbody", {},
        quote.items.map((item) => el("tr", {}, el("td", {}, item.name), el("td", { class: "num" }, money(item.price_minor, quote.currency)))),
        el("tr", { class: "total" }, el("th", {}, t("Total")), el("th", { class: "num" }, money(quote.total_minor, quote.currency))))),
      quote.note && el("p", { class: "pre small" }, quote.note),
      quote.valid_until && el("p", { class: past ? "notice warn small" : "small muted" }, past ? t("Venció el {0}.", longDay(quote.valid_until)) : t("Vale hasta el {0}.", longDay(quote.valid_until))),
      el("p", {}, el("a", { class: "btn", href: first ? `/${quote.business_slug}/reservar/${first.service_id}` : `/${quote.business_slug}` }, t("Reservar turno")),
        " ", el("button", { class: "btn secondary no-print", type: "button", onclick: () => window.print() }, t("Imprimir o guardar en PDF")))));
}

/** /explorar: businesses that chose to be listed, by name, kind or city. */
async function explorePage() {
  const q = field(t("Buscar"), { placeholder: t("Nombre o servicio") });
  const kind = field(t("Rubro"), { placeholder: t("Peluquería, consultorio...") });
  const city = field(t("Ciudad"), {});
  const list = el("div", { class: "explore-list" });
  const load = async () => {
    const params = new URLSearchParams({ q: q.input.value.trim(), kind: kind.input.value.trim(), city: city.input.value.trim() });
    let found = [];
    try {
      found = await api(`/api/public/explore?${params}`);
    } catch (error) {
      return list.replaceChildren(el("p", { class: "notice warn" }, message(error)));
    }
    list.replaceChildren(...(found.length ? found.map((b) => el("a", { class: "card business-row", href: `/${b.slug}`, style: safeColor(b.brand_color) ? `--brand: ${b.brand_color}` : null },
      el("div", { class: "avatar", "aria-hidden": "true" }, initials(b.name)),
      el("div", {}, el("strong", {}, b.name), el("p", { class: "small muted" }, [b.kind, b.city].filter(Boolean).join(" · ")), b.description && el("p", { class: "small" }, b.description))))
      : [el("p", { class: "empty" }, t("No encontramos negocios con esa búsqueda."))]));
  };
  let timer;
  [q, kind, city].forEach((f) => f.input.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(load, 300); }));
  show(el("h1", {}, t("Explorar negocios")), el("p", { class: "muted" }, t("Negocios que reservan con Turnos y eligieron aparecer acá.")),
    el("div", { class: "card filters-card" }, q.node, kind.node, city.node), list);
  await load();
}

/** /{slug}/kiosco: a tablet at the counter where walk-ins book; it forgets them after each. */
async function kioskPage(slug) {
  const business = await keptApi(businessUrl(slug), 60_000);
  applyBrand(business.brand_color);
  document.body.classList.add("kiosk");
  sessionStorage.setItem("turnos.kiosk", slug);
  show(el("h1", {}, business.name), el("p", { class: "muted big-text" }, t("Elegí qué te querés hacer y reservá acá mismo.")),
    el("div", { class: "kiosk-grid" }, business.services.filter((s) => !s.unlisted).map((service) => el("a", { class: "card kiosk-service", href: `${base(slug)}/reservar/${service.id}?kiosco=1` },
      el("strong", {}, service.name), el("span", {}, priceLabel(service, business.currency)), !service.hide_duration && el("span", { class: "small muted" }, `${service.duration_minutes} min`)))),
    business.queue_enabled && el("p", {}, el("a", { class: "btn secondary", href: `/${slug}/fila` }, t("O anotate en la fila"))));
}

/** Text size and contrast for the booking web, kept in this browser. */
function applyReading() {
  document.documentElement.classList.toggle("text-large", localStorage.getItem("turnos.text") === "large");
  document.documentElement.classList.toggle("high-contrast", localStorage.getItem("turnos.contrast") === "high");
}

function readingButtons() {
  const size = el("button", { type: "button", class: "linkbtn reading-size", "aria-pressed": String(localStorage.getItem("turnos.text") === "large"), onclick: () => {
    localStorage.setItem("turnos.text", localStorage.getItem("turnos.text") === "large" ? "" : "large");
    applyReading();
    size.setAttribute("aria-pressed", String(localStorage.getItem("turnos.text") === "large"));
  } }, t("Texto grande"));
  const contrast = el("button", { type: "button", class: "linkbtn reading-contrast", "aria-pressed": String(localStorage.getItem("turnos.contrast") === "high"), onclick: () => {
    localStorage.setItem("turnos.contrast", localStorage.getItem("turnos.contrast") === "high" ? "" : "high");
    applyReading();
    contrast.setAttribute("aria-pressed", String(localStorage.getItem("turnos.contrast") === "high"));
  } }, t("Alto contraste"));
  return el("span", { class: "reading" }, size, contrast);
}

/** A service the business books itself: the customer asks for a day and part of the day. */
async function requestPage(slug, business, service) {
  const me = savedMe() || {};
  const today = localDay(new Date(), business.timezone);
  const day = el("input", { type: "date", min: today, max: shiftDay(today, business.max_days_ahead || 60), value: today, class: "request-day", "aria-label": t("Día") });
  let part = "";
  const partRow = el("div");
  const drawParts = () => partRow.replaceChildren(chips([["", t("Cuando sea")], ["morning", t("A la mañana")], ["afternoon", t("A la tarde")], ["evening", t("A la noche")]], part, (value) => { part = value; drawParts(); }));
  drawParts();
  const name = field(t("Nombre y apellido"), { autocomplete: "name", maxlength: 120, value: me ? me.full_name : "" });
  const phone = field(t("Teléfono"), { type: "tel", autocomplete: "tel", maxlength: 30, value: me ? me.phone || "" : "" });
  const note = field(t("Contanos qué necesitás (opcional)"), { multiline: true, maxlength: 300 });
  const trap = el("input", { class: "trap", tabindex: "-1", autocomplete: "off", "aria-hidden": "true" });
  const send = el("button", { class: "btn" }, t("Pedir turno"));
  const done = el("div");
  send.addEventListener("click", async () => {
    if (!name.input.value.trim() || phone.input.value.replace(/\D/g, "").length < 6) return toast(t("Completá tu nombre y teléfono."));
    send.disabled = true;
    try {
      await api(`${businessUrl(slug)}/requests`, {
        service_id: service.id, day: day.value, part_of_day: part, note: note.input.value.trim(), website: trap.value,
        customer: { full_name: name.input.value.trim(), phone: phone.input.value.trim() },
      });
      done.replaceChildren(el("p", { class: "notice ok" }, t("¡Listo! {0} te escribe para darte el horario del {1}.", business.name, longDay(day.value))));
      send.hidden = true;
    } catch (error) {
      toast(message(error));
      send.disabled = false;
    }
  });
  show(el("a", { class: "back", href: base(slug) }, `← ${business.name}`), el("h1", {}, service.name),
    el("p", { class: "meta" }, `${service.hide_duration ? "" : `${service.duration_minutes} min · `}${priceLabel(service, business.currency)}`),
    service.description && el("p", { class: "small muted" }, service.description),
    el("div", { class: "card" }, el("p", { class: "small muted" }, t("Este servicio no se reserva con horario: elegí el día y el negocio te confirma la hora.")),
      el("label", {}, t("Día"), day), el("label", {}, t("¿En qué momento?"), partRow), name.node, phone.node, note.node, trap, send), done);
}

/** In kiosk mode: the booking's code, then the tablet goes back to the start for the next. */
function kioskDone(slug, business, created) {
  show(el("h1", {}, t("¡Listo, {0}!", created.customer_name.split(" ")[0])),
    el("div", { class: "card kiosk-done" },
      el("p", { class: "big-text" }, `${created.service_name} · ${when(created.starts_at, business.timezone)}`),
      created.code && el("p", {}, t("Tu código: "), el("strong", { class: "code-big" }, created.code)),
      created.checkout_url && el("p", { class: "notice warn" }, t("Falta pagar la seña: pedile el link al mostrador.")),
      el("p", { class: "small muted" }, t("En unos segundos vuelve al inicio para la próxima persona."))));
  setTimeout(() => go(`/${slug}/kiosco`), 9000);
}

// What a review can say the customer liked most.
const PRAISE = { puntual: "Puntualidad", atencion: "La atención", limpieza: "La limpieza", resultado: "El resultado", precio: "El precio", ambiente: "El ambiente" };

/** Right after booking: the next service at the time this one ends, someone else at the same
 * time, and back to the business's own website. */
function afterBookingLinks(booking, business) {
  const zone = business.timezone;
  const day = localDay(new Date(booking.starts_at), zone);
  const end = clock(booking.ends_at, zone);
  const others = business.services.filter((s) => !s.unlisted && s.id !== booking.service_id && !s.request_only);
  const next = others.length > 0 && el("select", { class: "next-service", "aria-label": t("Sumar otro servicio a continuación") },
    el("option", { value: "" }, t("Sumar otro servicio a las {0}…", end)),
    others.map((s) => el("option", { value: String(s.id) }, s.name)));
  if (next) next.addEventListener("change", () => {
    if (next.value) go(`/${booking.business_slug}/reservar/${next.value}?dia=${day}&hora=${end}&con=${booking.resource_id}`);
  });
  const same = el("a", { class: "btn secondary small-btn same-time", href: `/${booking.business_slug}/reservar/${booking.service_id}?dia=${day}&hora=${clock(booking.starts_at, zone)}` },
    t("Reservar otro a la misma hora (venimos varios)"));
  const site = business.website && /^https:\/\//.test(business.website) && el("a", { class: "btn secondary small-btn back-site", href: business.website, rel: "noopener" }, t("Volver a la web de {0}", booking.business_name));
  return el("div", { class: "after-booking" }, next, same, site);
}

/** Send a picture: a reference for the service, or the bank transfer of the deposit. */
function photoSender(token, kind, label, done) {
  const input = el("input", { type: "file", accept: "image/jpeg,image/png,image/webp", class: "sr-only" });
  const button = el("button", { type: "button", class: `btn secondary small-btn photo-${kind}`, onclick: () => input.click() }, label);
  input.addEventListener("change", async () => {
    const file = input.files[0];
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) return toast(t("La imagen pesa más de 2 MB."));
    button.classList.add("busy");
    try {
      const data = await new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result).split(",")[1]);
        reader.onerror = reject;
        reader.readAsDataURL(file);
      });
      await api(`/api/public/bookings/${encodeURIComponent(token)}/photos`, { kind, content_type: file.type, data });
      toast(t("Foto enviada."));
      await done();
    } catch (error) {
      toast(message(error));
    } finally {
      button.classList.remove("busy");
    }
  });
  return el("div", { class: "photo-send" }, button, input);
}

/** After the visit: a tip, with amounts from the business's tip percents or round ones. */
function tipBox(token, booking, business, done) {
  const percents = (business.tip_percents || []).length ? business.tip_percents : [10, 15, 20];
  const amounts = percents.map((p) => Math.max(100, Math.round((booking.price_minor * p) / 10000) * 100));
  const row = el("div", { class: "row" }, amounts.map((amount, i) => el("button", { type: "button", class: "chip", onclick: async (event) => {
    event.currentTarget.classList.add("busy");
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/tip`, { amount_minor: amount });
      await done();
    } catch (error) {
      toast(message(error));
    }
  } }, `${percents[i]}% · ${money(amount, booking.currency)}`)));
  return el("div", { class: "card tip-box" }, el("h2", {}, t("¿Querés dejar una propina?")),
    el("p", { class: "small muted" }, t("Le llega a {0}. El pago es simulado por ahora.", booking.resource_name)), row);
}

/** Looking for people to join this booking: how many and a note, listed on the page. */
function openSpotsBox(token, booking, act) {
  const spots = el("select", { "aria-label": t("¿Cuántos faltan?") }, [0, 1, 2, 3, 4, 5].map((n) => el("option", { value: String(n), selected: n === booking.open_spots }, n === 0 ? t("No buscamos a nadie") : n === 1 ? t("Falta 1") : t("Faltan {0}", n))));
  const note = el("input", { maxlength: 200, value: booking.open_note || "", placeholder: t("Nota (opcional)"), "aria-label": t("Nota") });
  return el("details", { class: "open-spots-edit", open: booking.open_spots > 0 || null },
    el("summary", {}, booking.open_spots > 0 ? t("Buscando {0} para sumarse", booking.open_spots) : t("¿Te falta gente? Publicalo en la página")),
    spots, note, el("button", { type: "button", class: "btn secondary small-btn", onclick: (event) => act("open-spots", { spots: Number(spots.value), note: note.value.trim() })(event) }, t("Guardar")));
}

/** How much each person pays when they split it, ready to send. */
function splitBox(booking, business) {
  const people = el("select", { "aria-label": t("¿Entre cuántos?") }, [2, 3, 4, 5, 6, 8, 10].map((n) => el("option", { value: String(n) }, String(n))));
  const out = el("p", { class: "small split-each" });
  const total = booking.price_minor;
  const draw = () => {
    const n = Number(people.value);
    out.textContent = t("Cada uno pone {0}.", money(Math.ceil(total / n / 100) * 100, booking.currency));
  };
  people.addEventListener("change", draw);
  draw();
  const send = el("button", { type: "button", class: "linkbtn", onclick: () => {
    const n = Number(people.value);
    const text = t("{0} en {1}, {2}: son {3} en total, {4} cada uno.", booking.service_name, booking.business_name, longWhen(booking.starts_at, business.timezone),
      money(total, booking.currency), money(Math.ceil(total / n / 100) * 100, booking.currency)) + (booking.transfer_info ? ` ${booking.transfer_info}` : "");
    location.assign(`https://wa.me/?text=${encodeURIComponent(text)}`);
  } }, icon("share"), el("span", {}, t("Mandarlo al grupo")));
  return el("details", { class: "split-box" }, el("summary", {}, t("Dividir entre amigos")), el("label", {}, t("¿Entre cuántos?"), people), out, send);
}

/** More settings: how times are offered, the team, the line and discounts. */
function agendaRulesBlock(business, saved) {
  const check = (value) => el("input", { type: "checkbox", checked: value || null });
  const compact = check(business.compact_slots);
  const balance = check(business.balance_team);
  const busyLook = el("input", { type: "number", min: 0, max: 60, step: "5", value: String(business.look_busy_percent || 0), "aria-label": t("Parecer ocupado (%)") });
  const sameDay = check(business.same_day_alert);
  const idle = el("input", { type: "number", min: 0, max: 480, step: "5", value: String(business.idle_logout_minutes || 0), "aria-label": t("Cerrar la sesión sin uso (minutos)") });
  const credit = check(business.refund_as_credit);
  const earlyOff = el("input", { type: "number", min: 0, max: 50, step: "1", value: String(business.early_percent || 0), "aria-label": t("Descuento por anticipación (%)") });
  const earlyDays = el("input", { type: "number", min: 0, max: 365, step: "1", value: String(business.early_days || 0), "aria-label": t("Con cuántos días de anticipación") });
  const queue = check(business.queue_enabled);
  const matches = check(business.open_matches);
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(save, async () => {
    saved(await api("/api/business", {
      compact_slots: compact.checked, balance_team: balance.checked,
      look_busy_percent: Math.max(0, Math.min(60, Math.round(Number(busyLook.value) || 0))),
      same_day_alert: sameDay.checked, idle_logout_minutes: Math.max(0, Math.min(480, Math.round(Number(idle.value) || 0))),
      refund_as_credit: credit.checked, early_percent: Math.max(0, Math.min(50, Math.round(Number(earlyOff.value) || 0))),
      early_days: Math.max(0, Math.min(365, Math.round(Number(earlyDays.value) || 0))),
      queue_enabled: queue.checked, open_matches: matches.checked,
    }, "PATCH"));
  }, t("Guardado")) }, t("Guardar"));
  return el("section", { class: "card settings-block agenda-rules-block" },
    el("h2", {}, t("Horarios, equipo y descuentos")),
    el("label", { class: "check small" }, compact, t(" Horarios pegados: online solo los que quedan justo antes o después de otro turno, sin huecos chicos")),
    el("label", { class: "check small" }, balance, t(" Equipo parejo: si eligen \"cualquiera\", va al que tiene menos turnos ese día")),
    el("label", {}, t("Parecer ocupado (%)"), busyLook, el("small", { class: "field-hint block" }, t("Esconde online ese porcentaje de horarios libres, siempre los mismos. 0 muestra todos."))),
    el("div", { class: "grid-2" }, el("label", {}, t("Descuento por anticipación (%)"), earlyOff), el("label", {}, t("Con cuántos días de anticipación"), earlyDays)),
    el("small", { class: "field-hint block" }, t("Por ejemplo 10% para quien reserva con 7 días o más.")),
    el("label", { class: "check small" }, credit, t(" Si el cliente cancela a tiempo, la seña queda como saldo a favor en vez de devolverla")),
    el("label", { class: "check small" }, sameDay, t(" Avisarme por WhatsApp cuando reservan para hoy (simulado)")),
    el("label", { class: "check small" }, queue, t(" Fila sin turno: los que llegan se anotan desde /{0}/fila", business.slug)),
    el("label", { class: "check small" }, matches, t(" Buscar gente: los clientes pueden publicar que les falta gente en su turno (por ejemplo, un partido)")),
    el("label", {}, t("Cerrar la sesión del panel web sin uso (minutos)"), idle, el("small", { class: "field-hint block" }, t("Para una computadora compartida. 0 no la cierra."))),
    el("div", { class: "agenda-actions" }, save));
}

/** What the page shows beyond the services: amenities, shortcuts, news, zones, gift cards. */
function pageExtrasBlock(business, saved) {
  const amenityBoxes = Object.entries(AMENITIES).map(([key, label]) => [key, el("input", { type: "checkbox", checked: (business.amenities || []).includes(key) || null }), label]);
  const shortcuts = el("textarea", { rows: 3, maxlength: 600, placeholder: t("Uno por línea: texto; servicios separados por coma. Por ejemplo: Me quiero cortar; Corte, Corte y barba"), "aria-label": t("Atajos") });
  const services = business.services_list || [];
  shortcuts.value = (business.shortcuts || []).map((item) => `${item.label}; ${item.service_ids.map((id) => (services.find((x) => x.id === id) || {}).name || id).join(", ")}`).join("\n");
  const posts = el("textarea", { rows: 4, maxlength: 3000, placeholder: t("Una por línea: fecha; título; texto. Por ejemplo: 2027-01-10; Llegó el verano; Abrimos los sábados"), "aria-label": t("Novedades") });
  posts.value = (business.posts || []).map((p) => `${p.date}; ${p.title}; ${p.body || ""}`).join("\n");
  const zones = el("textarea", { rows: 3, maxlength: 1500, placeholder: t("Una por línea: zona; recargo. Por ejemplo: Palermo; 0"), "aria-label": t("Zonas a domicilio") });
  zones.value = (business.zones || []).map((z) => `${z.name}; ${(z.surcharge_minor || 0) / 100}`).join("\n");
  const giftAmounts = el("input", { maxlength: 80, value: (business.gift_card_amounts || []).map((m) => m / 100).join(", "), placeholder: "10000, 20000", "aria-label": t("Gift cards para vender online") });
  const sellPacks = el("input", { type: "checkbox", checked: business.sell_packages || null });
  const listed = el("input", { type: "checkbox", checked: business.listed || null });
  const kind = el("input", { maxlength: 60, value: business.kind || "", placeholder: t("Peluquería, consultorio, cancha..."), "aria-label": t("Rubro") });
  const city = el("input", { maxlength: 60, value: business.city || "", placeholder: t("Ciudad o barrio"), "aria-label": t("Ciudad") });
  const fields = el("input", { maxlength: 300, value: (business.customer_fields || []).join(", "), placeholder: t("Talle, tipo de piel, mascota"), "aria-label": t("Datos propios de cada cliente") });
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const shortList = [];
    for (const line of shortcuts.value.split("\n").map((x) => x.trim()).filter(Boolean)) {
      const [label, names = ""] = line.split(";").map((x) => x.trim());
      const ids = names.split(",").map((n) => n.trim().toLowerCase()).filter(Boolean)
        .map((n) => (services.find((x) => x.name.toLowerCase() === n || String(x.id) === n) || {}).id).filter(Boolean);
      if (!label || !ids.length) return toast(t("Revisá los atajos: cada uno lleva un texto y servicios que existan."));
      shortList.push({ label: label.slice(0, 80), service_ids: [...new Set(ids)] });
    }
    const postList = [];
    for (const line of posts.value.split("\n").map((x) => x.trim()).filter(Boolean)) {
      const [date, title, ...rest] = line.split(";").map((x) => x.trim());
      if (!/^\d{4}-\d{2}-\d{2}$/.test(date || "") || !title) return toast(t("Revisá las novedades: fecha como 2027-01-10 y un título."));
      postList.push({ date, title: title.slice(0, 80), body: rest.join("; ").slice(0, 600) });
    }
    const zoneList = [];
    for (const line of zones.value.split("\n").map((x) => x.trim()).filter(Boolean)) {
      const [name, extra = "0"] = line.split(";").map((x) => x.trim());
      const surcharge = Math.round(Number(extra) * 100);
      if (!name || !Number.isFinite(surcharge) || surcharge < 0) return toast(t("Revisá las zonas."));
      zoneList.push({ name: name.slice(0, 80), surcharge_minor: surcharge });
    }
    const amounts = giftAmounts.value.split(/[,\s]+/).filter(Boolean).map((x) => Math.round(Number(x) * 100));
    if (amounts.some((x) => !Number.isFinite(x) || x < 100) || amounts.length > 6) return toast(t("Hasta 6 montos de gift card."));
    busyDo(save, async () => {
      saved(await api("/api/business", {
        amenities: amenityBoxes.filter(([, box]) => box.checked).map(([key]) => key),
        shortcuts: shortList.slice(0, 6), posts: postList.slice(0, 10), zones: zoneList.slice(0, 30),
        gift_card_amounts: amounts, sell_packages: sellPacks.checked, listed: listed.checked,
        kind: kind.value.trim(), city: city.value.trim(),
        customer_fields: [...new Set(fields.value.split(",").map((x) => x.trim().slice(0, 30)).filter(Boolean))].slice(0, 10),
      }, "PATCH"));
    }, t("Guardado"));
  } }, t("Guardar"));
  return el("section", { class: "card settings-block page-extras-block" },
    el("h2", {}, t("Más de tu página")),
    el("fieldset", {}, el("legend", { class: "small" }, t("Comodidades del lugar")),
      el("div", { class: "grid-2" }, amenityBoxes.map(([, box, label]) => el("label", { class: "check small" }, box, ` ${t(label)}`)))),
    el("label", {}, t("Atajos arriba de la página"), shortcuts, el("small", { class: "field-hint block" }, t("Botones como \"Me quiero cortar\" que muestran solo esos servicios. Hasta 6."))),
    el("label", {}, t("Novedades"), posts, el("small", { class: "field-hint block" }, t("Se ven en tu página, la más nueva primero. Hasta 10."))),
    el("label", {}, t("Zonas a domicilio"), zones, el("small", { class: "field-hint block" }, t("Para servicios a domicilio: el cliente elige su zona y se suma el recargo."))),
    el("label", {}, t("Gift cards para vender online (montos)"), giftAmounts, el("small", { class: "field-hint block" }, t("Los clientes las compran en tu página (pago simulado por ahora). Vacío no vende."))),
    el("label", { class: "check small" }, sellPacks, t(" Vender los bonos de sesiones en la página (pago simulado)")),
    el("label", {}, t("Datos propios de cada cliente"), fields, el("small", { class: "field-hint block" }, t("Campos que querés anotar en cada ficha, separados por coma. Hasta 10."))),
    el("label", { class: "check small" }, listed, t(" Aparecer en /explorar, el buscador de negocios de Turnos")),
    el("div", { class: "grid-2" }, el("label", {}, t("Rubro"), kind), el("label", {}, t("Ciudad"), city)),
    el("div", { class: "agenda-actions" }, save));
}

/** Easter Sunday of a year (Gregorian computus), as YYYY-MM-DD. */
function easterDay(year) {
  const a = year % 19;
  const b = Math.floor(year / 100);
  const c = year % 100;
  const d = Math.floor(b / 4);
  const e = b % 4;
  const f = Math.floor((b + 8) / 25);
  const g = Math.floor((b - f + 1) / 3);
  const h = (19 * a + b - d - g + 15) % 30;
  const i = Math.floor(c / 4);
  const k = c % 4;
  const l = (32 + 2 * e + 2 * i - h - k) % 7;
  const m = Math.floor((a + 11 * h + 22 * l) / 451);
  const month = Math.floor((h + l - 7 * m + 114) / 31);
  const day = ((h + l - 7 * m + 114) % 31) + 1;
  return `${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
}

/** Argentina's national holidays that never move (ley 27.399), with Carnival and Good Friday
 * worked out from Easter. The ones that move and the bridge days change each year by decree. */
function argentinaFixedHolidays(year) {
  const easter = easterDay(year);
  return [
    [`${year}-01-01`, "Año nuevo"],
    [shiftDay(easter, -48), "Carnaval"],
    [shiftDay(easter, -47), "Carnaval"],
    [`${year}-03-24`, "Día de la Memoria"],
    [`${year}-04-02`, "Malvinas"],
    [shiftDay(easter, -2), "Viernes Santo"],
    [`${year}-05-01`, "Día del Trabajador"],
    [`${year}-05-25`, "Revolución de Mayo"],
    [`${year}-06-20`, "Día de la Bandera"],
    [`${year}-07-09`, "Día de la Independencia"],
    [`${year}-12-08`, "Inmaculada Concepción"],
    [`${year}-12-25`, "Navidad"],
  ].sort(([a], [b]) => a.localeCompare(b));
}

function holidaysBlock(business) {
  const today = localDay(new Date(), business.timezone);
  const year = Number(today.slice(0, 4));
  const pick = el("select", { "aria-label": t("Año") }, [year, year + 1].map((y) => el("option", { value: String(y) }, String(y))));
  const list = el("ul", { class: "plain-list small holiday-list" });
  const boxes = [];
  const draw = () => {
    boxes.length = 0;
    list.replaceChildren(...argentinaFixedHolidays(Number(pick.value)).filter(([day]) => day >= today).map(([day, name]) => {
      const box = el("input", { type: "checkbox", checked: true, value: day, "data-name": name });
      boxes.push(box);
      return el("li", {}, el("label", { class: "check" }, box, ` ${capital(longDay(day))} · ${t(name)}`));
    }));
  };
  pick.addEventListener("change", draw);
  draw();
  const add = el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(add, async () => {
    const zone = business.timezone;
    for (const box of boxes.filter((b) => b.checked)) {
      await api("/api/business/closures", { starts_at: zonedInstant(box.value, "00:00", zone), ends_at: zonedInstant(shiftDay(box.value, 1), "00:00", zone), reason: t(box.dataset.name) });
    }
  }, t("Feriados cargados como días cerrados")) }, t("Cerrar esos días"));
  return el("section", { class: "card settings-block holidays-block" },
    el("h2", {}, t("Feriados de Argentina")),
    el("p", { class: "small muted" }, t("Los feriados fijos, con Carnaval y Viernes Santo según la Pascua. Los trasladables y los puentes cambian cada año por decreto: cargalos a mano en Días cerrados.")),
    el("label", {}, t("Año"), pick), list, el("div", { class: "agenda-actions" }, add));
}

/** Signs the web panel out after that many minutes without a key or a click. */
function idleLogout(minutes) {
  clearTimeout(idleLogout.timer);
  if (!minutes || idleLogout.minutes === minutes) {
    idleLogout.minutes = minutes;
    if (!minutes) return;
  }
  idleLogout.minutes = minutes;
  const restart = () => {
    clearTimeout(idleLogout.timer);
    idleLogout.timer = setTimeout(async () => {
      if (!location.pathname.startsWith("/panel")) return;
      try { await api("/api/auth/logout", {}); } catch { /* already out */ }
      toast(t("Cerramos la sesión por no usarla."));
      panelLogin();
    }, minutes * 60_000);
  };
  if (!idleLogout.bound) {
    ["pointerdown", "keydown", "scroll"].forEach((name) => document.addEventListener(name, () => idleLogout.minutes && restart(), { passive: true }));
    idleLogout.bound = true;
  }
  restart();
}

const STAFF_KINDS = { new_booking: "Turno nuevo", same_day: "Reservaron para hoy", tomorrow: "Agenda de mañana", new_device: "Dispositivo nuevo", arrived: "Llegó su cliente", queue_called: "Llamado de la fila" };

/** The messages to the team and the business (simulated), newest first. */
function staffMessagesBlock(business) {
  const list = el("ul", { class: "plain-list staff-messages" });
  api("/api/staff-messages").then((messages) => {
    list.replaceChildren(...(messages.length ? messages.slice(0, 30).map((m) => el("li", { class: "card message-item" },
      el("div", { class: "row between" }, el("strong", {}, t(STAFF_KINDS[m.kind] || m.kind)), el("span", { class: "small muted" }, `${capital(dayLabel(localDay(new Date(m.created_at), business.timezone)))} ${clock(m.created_at, business.timezone)}`)),
      el("div", { class: "small muted" }, m.to), el("p", { class: "small pre" }, m.body)))
      : [el("li", { class: "small muted" }, t("Todavía no hay mensajes al equipo."))]));
  }).catch(() => {});
  return el("details", { class: "card settings-block staff-block" }, el("summary", {}, t("Mensajes al equipo y al negocio")),
    el("p", { class: "small muted" }, t("Avisos de turnos nuevos, la agenda de mañana, la fila y entradas desde un dispositivo nuevo. También simulados.")), list);
}

/** /panel/fila: who's waiting without a booking, to call them in order. */
/** /panel/presupuestos: quotes with their link to send. */
async function panelQuotesPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const services = await api("/api/services");
  const cur = business.currency;
  const list = el("div", { class: "quote-list" });
  const draw = async () => {
    const quotes = await api("/api/quotes");
    list.replaceChildren(...(quotes.length ? quotes.map((q) => {
      const url = `${location.origin}/presupuesto/${q.code}`;
      const text = t("Hola {0}, te paso el presupuesto de {1}: {2}", q.customer_name.split(" ")[0], business.name, url);
      return el("article", { class: "card quote-item" },
        el("div", { class: "row between" }, el("strong", {}, q.customer_name), el("span", {}, money(q.total_minor, cur))),
        el("p", { class: "small muted" }, q.items.map((item) => item.name).join(", ")),
        el("div", { class: "agenda-actions" },
          el("button", { class: "btn secondary small-btn", type: "button", onclick: () => share(t("Presupuesto"), url) }, t("Copiar link")),
          q.phone && el("a", { class: "btn secondary small-btn", href: `https://wa.me/${q.phone.replace(/\D/g, "")}?text=${encodeURIComponent(text)}`, target: "_blank", rel: "noopener" }, "WhatsApp"),
          el("button", { class: "btn secondary small-btn", type: "button", onclick: async (event) => {
            if (!confirm(t("¿Borrar el presupuesto de {0}?", q.customer_name))) return;
            if (await busyDo(event.currentTarget, () => api(`/api/quotes/${q.id}`, undefined, "DELETE"), t("Borrado"))) draw();
          } }, t("Borrar"))));
    }) : [el("p", { class: "small muted" }, t("Todavía no hiciste presupuestos."))]));
  };
  const name = el("input", { maxlength: 120, placeholder: t("Nombre del cliente"), "aria-label": t("Nombre del cliente") });
  const phone = el("input", { type: "tel", maxlength: 40, placeholder: t("Teléfono (opcional)"), "aria-label": t("Teléfono") });
  const picks = services.filter((x) => x.is_active).map((x) => ({ service: x, box: el("input", { type: "checkbox" }), price: el("input", { type: "number", min: 0, step: "1", value: String(x.price_minor / 100), "aria-label": t("Precio de {0}", x.name) }) }));
  const extraLine = el("input", { maxlength: 200, placeholder: t("Otro ítem; precio (opcional)"), "aria-label": t("Otro ítem") });
  const note = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Nota (opcional)"), "aria-label": t("Nota") });
  const until = el("input", { type: "date", "aria-label": t("Vale hasta") });
  const create = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const items = picks.filter((p) => p.box.checked).map((p) => ({ service_id: p.service.id, name: p.service.name, price_minor: Math.max(0, Math.round(Number(p.price.value) * 100) || 0) }));
    if (extraLine.value.trim()) {
      const [itemName, itemPrice = "0"] = extraLine.value.split(";").map((x) => x.trim());
      items.push({ service_id: null, name: itemName.slice(0, 80), price_minor: Math.max(0, Math.round(Number(itemPrice) * 100) || 0) });
    }
    if (!name.value.trim() || !items.length) return toast(t("Poné el nombre y al menos un ítem."));
    busyDo(create, async () => {
      await api("/api/quotes", { customer_name: name.value.trim(), phone: phone.value.trim(), items, note: note.value.trim(), valid_until: until.value || null });
      name.value = ""; phone.value = ""; extraLine.value = ""; note.value = "";
      picks.forEach((p) => { p.box.checked = false; });
      await draw();
    }, t("Presupuesto creado"));
  } }, t("Crear presupuesto"));
  show(el("div", { class: "panel-head" }, el("h1", {}, t("Presupuestos"))), panelTabs("presupuestos", owner),
    el("section", { class: "card settings-block" }, el("h2", {}, t("Nuevo presupuesto")),
      el("div", { class: "grid-2" }, name, phone),
      el("div", { class: "stack" }, picks.map((p) => el("label", { class: "option" }, p.box, ` ${p.service.name} `, p.price))),
      extraLine, note, el("label", {}, t("Vale hasta (opcional)"), until), el("div", { class: "agenda-actions" }, create)),
    list);
  await draw();
}

/** /panel/fichaje: start and end the shift; the owner sees everyone's hours of the month. */
async function panelClockPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner, me } = session;
  const zone = business.timezone;
  const month = new URLSearchParams(location.search).get("mes") || localDay(new Date(), zone).slice(0, 7);
  const data = await api(`/api/team/clock?month=${month}`);
  const mine = data.people.find((p) => p.user_id === me.id);
  const hours = (minutes) => t("{0} h {1} min", Math.floor(minutes / 60), minutes % 60);
  const toggle = el("button", { class: `btn ${mine && mine.working ? "danger" : ""}`, type: "button", onclick: () => busyDo(toggle, async () => {
    await api("/api/team/clock", {});
    await panelClockPage();
  }) }, mine && mine.working ? t("Terminar mi turno") : t("Empezar mi turno"));
  const names = Object.fromEntries(data.people.map((p) => [p.user_id, p.full_name]));
  const printSheet = el("button", { class: "btn secondary small-btn no-print", type: "button", onclick: () => window.print() }, t("Imprimir"));
  show(el("div", { class: "panel-head" }, el("h1", {}, t("Fichaje"))), panelTabs("fichaje", owner),
    el("section", { class: "card settings-block" }, el("p", {}, mine && mine.working ? t("Estás trabajando desde hace un rato.") : t("No estás en turno.")), toggle),
    el("section", { class: "card settings-block" }, el("h2", {}, t("Horas de {0}", month)),
      el("table", { class: "table" }, el("tbody", {}, data.people.map((p) => el("tr", {}, el("td", {}, p.full_name, p.working ? ` · ${t("trabajando")}` : ""), el("td", { class: "num" }, hours(p.minutes)))))),
      el("details", {}, el("summary", {}, t("Cada entrada y salida")),
        el("ul", { class: "plain-list small" }, data.entries.map((e) => el("li", {}, `${names[e.user_id] || ""}: ${capital(dayLabel(localDay(new Date(e.in_at), zone)))} ${clock(e.in_at, zone)} → ${e.out_at ? clock(e.out_at, zone) : t("sigue")}`)))),
      printSheet));
}

/** Ctrl+K (or ⌘K) in the panel: find a customer, a booking by its code or a section. */
function panelSearch() {
  if (panelSearch.bound) return;
  panelSearch.bound = true;
  document.addEventListener("keydown", (event) => {
    if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== "k" || !location.pathname.startsWith("/panel")) return;
    event.preventDefault();
    openPanelSearch();
  });
}

const PANEL_SECTIONS = [["/panel", "Agenda"], ["/panel/clientes", "Clientes"], ["/panel/caja", "Caja"], ["/panel/servicios", "Servicios"], ["/panel/productos", "Productos"],
  ["/panel/espera", "Espera"], ["/panel/equipo", "Equipo"], ["/panel/fila", "Fila"], ["/panel/membresias", "Membresías"], ["/panel/presupuestos", "Presupuestos"], ["/panel/fichaje", "Fichaje"], ["/panel/mensajes", "Mensajes"],
  ["/panel/resenas", "Reseñas"], ["/panel/promos", "Promos"], ["/panel/reportes", "Reportes"], ["/panel/negocio", "Negocio"], ["/panel/mes", "Mes"], ["/panel/cuenta", "Mi cuenta"]];

function openPanelSearch() {
  if (document.querySelector(".panel-search")) return;
  const input = el("input", { type: "search", placeholder: t("Buscar clientes, turnos o secciones"), "aria-label": t("Buscar en el panel") });
  const results = el("ul", { class: "plain-list search-results" });
  const close = () => box.remove();
  const box = el("div", { class: "panel-search", role: "dialog", "aria-modal": "true", onclick: (event) => { if (event.target === box) close(); } },
    el("div", { class: "card" }, input, results, el("p", { class: "small muted" }, t("Enter abre el primero · Esc cierra"))));
  let asked = 0;
  const find = async () => {
    const query = input.value.trim();
    const mine = ++asked;
    const lower = query.toLowerCase();
    const sections = PANEL_SECTIONS.filter(([, label]) => !lower || t(label).toLowerCase().includes(lower)).slice(0, 5).map(([href, label]) => [href, t(label), t("Sección")]);
    let found = [];
    if (query.length >= 2) {
      try {
        const zone = (panelSearch.zone || "America/Argentina/Buenos_Aires");
        const bookings = await api(`/api/bookings/search?q=${encodeURIComponent(query)}`);
        found = bookings.slice(0, 4).map((b) => [`/panel?dia=${localDay(new Date(b.starts_at), zone)}`, `${b.customer.full_name} · ${b.service.name}`, `${longDay(localDay(new Date(b.starts_at), zone))} ${clock(b.starts_at, zone)}`]);
      } catch { /* nothing */ }
      try {
        const customers = await api(`/api/customers?search=${encodeURIComponent(query)}`);
        found = found.concat(customers.slice(0, 6).map((c) => [`/panel/clientes/${c.id}`, c.full_name, c.phone]));
      } catch { /* nothing */ }
    }
    if (mine !== asked) return;
    results.replaceChildren(...[...found, ...sections].map(([href, label, hint]) => el("li", {}, el("a", { href, onclick: close }, el("strong", {}, label), hint && el("span", { class: "small muted" }, ` · ${hint}`)))));
  };
  input.addEventListener("input", find);
  input.addEventListener("keydown", (event) => {
    if (event.key === "Escape") close();
    if (event.key === "Enter") results.querySelector("a")?.click();
  });
  document.body.append(box);
  input.focus();
  find();
}

/** The new lines and buttons of an agenda card: products, zone, timing, photos, notes. */
function agendaExtras(booking, zone, redraw) {
  const cur = booking.currency;
  const now = Date.now();
  const lines = [];
  if (booking.zone) lines.push(el("span", { class: "tag zone-tag" }, t("Zona: {0}", booking.zone)));
  if ((booking.products || []).length) lines.push(el("span", { class: "tag accent products-tag" }, t("Retira: {0}", booking.products.map((p) => `${p.quantity || 1} × ${p.name}`).join(", "))));
  if (booking.open_spots) lines.push(el("span", { class: "tag open-tag" }, t("Busca {0} más", booking.open_spots)));
  if (booking.attendee_phone) lines.push(el("span", { class: "tag" }, t("Tel. de quien viene: {0}", booking.attendee_phone)));
  if (booking.online_tip_minor) lines.push(el("span", { class: "tag ok" }, t("Propina online {0}", money(booking.online_tip_minor, cur))));
  if (booking.consent_at) lines.push(el("span", { class: "tag" }, t("Aceptó el consentimiento")));
  lines.push(...clubTags(booking));
  if (booking.arrived_at && booking.status === "confirmed" && !booking.started_at) {
    const waited = Math.max(0, Math.round((now - new Date(booking.arrived_at).getTime()) / 60000));
    lines.push(el("span", { class: `tag ${waited >= 15 ? "warn" : ""} waiting-tag` }, t("Espera hace {0} min", waited)));
  }
  if (booking.started_at && !booking.finished_at) {
    const left = Math.round((new Date(booking.ends_at).getTime() - now) / 60000);
    lines.push(el("span", { class: `tag ${left < 0 ? "warn" : "accent"} left-tag` }, left >= 0 ? t("Quedan {0} min", left) : t("Pasado {0} min", -left)));
  }
  if (booking.started_at && booking.finished_at) {
    const real = Math.round((new Date(booking.finished_at) - new Date(booking.started_at)) / 60000);
    lines.push(el("span", { class: "tag real-tag" }, t("Duró {0} min", real)));
  }
  const post = (path, done) => async (event) => { if (await busyDo(event.currentTarget, () => api(path, {}), done)) await redraw(); };
  const live = booking.status === "confirmed";
  const photosBox = el("div", { class: "booking-photos", hidden: true });
  const notesBox = el("div", { class: "previous-notes small", hidden: true });
  const buttons = [
    live && !booking.started_at && el("button", { class: "btn secondary small-btn call-in", type: "button", onclick: post(`/api/bookings/${booking.id}/call`, t("Le avisamos que pase (simulado)")) }, t("Llamar")),
    live && !booking.started_at && el("button", { class: "btn secondary small-btn start-visit", type: "button", onclick: post(`/api/bookings/${booking.id}/start`, t("Empezó")) }, t("Empezar")),
    live && booking.started_at && !booking.finished_at && el("button", { class: "btn small-btn finish-visit", type: "button", onclick: post(`/api/bookings/${booking.id}/finish`, t("Terminado")) }, t("Terminar")),
    booking.source === "online" && el("button", { class: "btn secondary small-btn see-photos", type: "button", onclick: async (event) => {
      if (!photosBox.hidden) { photosBox.hidden = true; return; }
      await busyDo(event.currentTarget, async () => {
        const photos = await api(`/api/bookings/${booking.id}/photos`);
        photosBox.replaceChildren(...(photos.length ? photos.map((p) => el("a", { href: `/api/photos/${p.id}`, target: "_blank", rel: "noopener" },
          el("img", { src: `/api/photos/${p.id}`, alt: p.kind === "transfer" ? t("Comprobante") : t("Foto de referencia"), loading: "lazy" }))) : [el("span", { class: "muted" }, t("Sin fotos."))]));
        photosBox.hidden = false;
      });
    } }, t("Fotos")),
    el("button", { class: "btn secondary small-btn previous-notes-btn", type: "button", onclick: async (event) => {
      if (!notesBox.hidden) { notesBox.hidden = true; return; }
      await busyDo(event.currentTarget, async () => {
        const detail = await api(`/api/customers/${booking.customer.id}`);
        const before = detail.history.filter((b) => b.id !== booking.id && b.starts_at < booking.starts_at && (b.staff_note || b.note)).slice(0, 5);
        notesBox.replaceChildren(...(before.length ? before.map((b) => el("p", {}, el("strong", {}, `${capital(longDay(localDay(new Date(b.starts_at), zone)))} · ${b.service.name}: `), [b.staff_note, b.note].filter(Boolean).join(" · "))) : [el("span", { class: "muted" }, t("No hay notas de visitas anteriores."))]));
        notesBox.hidden = false;
      });
    } }, t("Notas anteriores")),
    (booking.rest_due_minor || 0) > 0 && booking.customer.phone && el("a", { class: "btn secondary small-btn pay-whatsapp", target: "_blank", rel: "noopener",
      href: `https://wa.me/${booking.customer.phone.replace(/\D/g, "")}?text=${encodeURIComponent(payText(booking, zone))}` }, t("Pedir el pago")),
    ...clubButtons(booking, zone, redraw),
  ].filter(Boolean);
  return [lines.length > 0 && el("div", { class: "tags agenda-extra-tags" }, lines), el("div", { class: "agenda-actions no-print agenda-extra-actions" }, buttons), photosBox, notesBox];
}

/** A WhatsApp text that asks for what's left, with the transfer details when the business has them. */
function payText(booking, zone) {
  const info = (PANEL_BUSINESS && PANEL_BUSINESS.transfer_info) || "";
  return [t("Hola {0}, quedó pendiente {1} de tu turno de {2} del {3}.", booking.customer.full_name.split(" ")[0], money(booking.rest_due_minor, booking.currency), booking.service.name, longDay(localDay(new Date(booking.starts_at), zone))),
    info && t("Podés transferir a: {0}", info)].filter(Boolean).join("\n");
}

function paymentState(booking) {
  if (["cancelled", "expired", "rejected"].includes(booking.status)) return "";
  if (booking.paid_in_full || (booking.price_minor > 0 && (booking.rest_due_minor || 0) <= 0)) return "pay-paid";
  if (booking.deposit_paid) return "pay-deposit";
  return booking.price_minor > 0 ? "pay-due" : "";
}

/** Free stretches of the day between bookings of each professional, from 15 minutes. */
function dayGaps(bookings, zone) {
  const byPro = {};
  bookings.filter((b) => ACTIVE.includes(b.status) || b.status === "completed").forEach((b) => { (byPro[b.resource.name] ||= []).push(b); });
  const gaps = [];
  Object.entries(byPro).forEach(([name, list]) => {
    list.sort((a, b) => a.starts_at.localeCompare(b.starts_at));
    for (let i = 1; i < list.length; i += 1) {
      const minutes = Math.round((new Date(list[i].starts_at) - new Date(list[i - 1].ends_at)) / 60000);
      if (minutes >= 15) gaps.push(`${name}: ${clock(list[i - 1].ends_at, zone)}–${clock(list[i].starts_at, zone)} (${hoursText(minutes)})`);
    }
  });
  return gaps;
}

/** Day-level tools of the new batch: gaps, the route, asking tomorrow's to confirm, bulk changes. */
function dayExtrasBar(bookings, day, zone, redraw, select) {
  const gaps = dayGaps(bookings, zone);
  const homes = bookings.filter((b) => b.customer_address && ACTIVE.includes(b.status)).sort((a, b) => a.starts_at.localeCompare(b.starts_at));
  const route = homes.length >= 2 ? `https://www.google.com/maps/dir/${homes.map((b) => encodeURIComponent(b.customer_address)).join("/")}` : null;
  const pickups = bookings.filter((b) => (b.products || []).length && ACTIVE.includes(b.status));
  const ask = el("button", { class: "btn secondary small-btn ask-confirm", type: "button", onclick: (event) => busyDo(event.currentTarget, async () => {
    const sent = await api("/api/bookings/ask-confirm", { day });
    toast(t("Pedimos confirmar a {0} (simulado)", sent.sent));
  }) }, t("Pedir que confirmen"));
  const tomorrow = el("button", { class: "btn secondary small-btn team-tomorrow", type: "button", onclick: (event) => busyDo(event.currentTarget, async () => {
    const sent = await api("/api/team/tomorrow", {});
    toast(t("Mandamos la agenda de mañana a {0} del equipo (simulado)", sent.sent));
  }) }, t("Agenda de mañana al equipo"));
  return el("div", { class: "day-extras no-print" },
    gaps.length > 0 && el("details", { class: "card gaps-box" }, el("summary", {}, t("{0} huecos libres", gaps.length)), el("ul", { class: "plain-list small" }, gaps.map((g) => el("li", {}, g)))),
    pickups.length > 0 && el("details", { class: "card pickups-box" }, el("summary", {}, t("{0} retiran productos", pickups.length)),
      el("ul", { class: "plain-list small" }, pickups.map((b) => el("li", {}, `${clock(b.starts_at, zone)} ${b.customer.full_name}: ${b.products.map((p) => `${p.quantity || 1} × ${p.name}`).join(", ")}`)))),
    el("div", { class: "agenda-actions" },
      route && el("a", { class: "btn secondary small-btn day-route", href: route, target: "_blank", rel: "noopener" }, t("Ruta del día ({0})", homes.length)),
      ask, tomorrow, select));
}

/** Pick several bookings of the day and mark them attended or cancelled at once. */
function bulkSelect(list, redraw) {
  const toggle = el("button", { class: "btn secondary small-btn bulk-toggle", type: "button", "aria-pressed": "false", onclick: () => {
    const on = !list.classList.contains("selecting");
    list.classList.toggle("selecting", on);
    toggle.setAttribute("aria-pressed", String(on));
    bar.hidden = !on;
    list.querySelectorAll(".agenda-card").forEach((card) => {
      card.querySelector(".bulk-pick")?.remove();
      if (on) card.prepend(el("input", { type: "checkbox", class: "bulk-pick", "aria-label": t("Elegir") }));
    });
  } }, t("Elegir varios"));
  const act = (status, label) => el("button", { class: `btn small-btn ${status === "cancelled" ? "danger-btn" : ""}`, type: "button", onclick: async (event) => {
    const ids = [...list.querySelectorAll(".agenda-card")].filter((card) => card.querySelector(".bulk-pick")?.checked).map((card) => Number(card.dataset.booking));
    if (!ids.length) return toast(t("Elegí al menos un turno."));
    if (!confirm(t("¿{0} {1} turnos?", label, ids.length))) return;
    await busyDo(event.currentTarget, async () => {
      let done = 0;
      for (const id of ids) {
        try { await api(`/api/bookings/${id}/status`, { status }); done += 1; } catch { /* not allowed from its state */ }
      }
      toast(t("{0} de {1} cambiados", done, ids.length));
    });
    list.classList.remove("selecting");
    bar.hidden = true;
    toggle.setAttribute("aria-pressed", "false");
    await redraw();
  } }, label);
  const bar = el("div", { class: "bulk-bar agenda-actions", hidden: true }, act("completed", t("Marcar atendidos")), act("cancelled", t("Cancelar")));
  return el("span", { class: "bulk" }, toggle, bar);
}

/** Many services at once from a spreadsheet saved as CSV. */
function servicesCsvBlock() {
  const file = el("input", { type: "file", accept: ".csv,text/csv", "aria-label": t("Archivo CSV") });
  const go = el("button", { class: "btn small-btn", type: "button", onclick: () => {
    const picked = file.files && file.files[0];
    if (!picked) return toast(t("Elegí el archivo."));
    if (picked.size > 200_000) return toast(t("El archivo es muy grande."));
    busyDo(go, async () => {
      const done = await api("/api/services/import", { csv: await picked.text() });
      toast(t("{0} servicios nuevos, {1} filas salteadas", done.created, done.skipped));
      route();
    });
  } }, t("Importar"));
  return el("details", { class: "card settings-block csv-import" },
    el("summary", {}, t("Importar servicios desde un CSV")),
    el("p", { class: "small muted" }, t("Columnas: nombre, duración (minutos), precio y, si querés, categoría y descripción. Los nombres que ya existen se saltean. Quedan sin profesional: asignalo para que se reserven online.")),
    file, el("div", { class: "agenda-actions" }, go));
}

/** The report's new block: how far ahead they book, page visits, zones, the team by service. */
function reportExtrasBlock(report, month) {
  const x = report.extras;
  if (!x) return null;
  const cur = report.currency;
  const hours = x.booked_at_hours || [];
  const top = Math.max(1, ...hours);
  const weekdays = x.cancels_by_weekday || [];
  const conv = x.page_views > 0 ? Math.round((x.online_bookings / x.page_views) * 100) : null;
  const stat = (value, label, extra) => el("div", { class: "stat" }, el("strong", {}, value), el("span", {}, label), extra && el("small", {}, extra));
  return el("section", { class: "report-extras" },
    el("h2", {}, t("Más del mes")),
    el("div", { class: "agenda-summary report" },
      x.lead_days_average !== null && x.lead_days_average !== undefined && stat(t("{0} días", x.lead_days_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })), t("de anticipación al reservar online")),
      stat(String(x.upcoming_bookings), t("turnos en los próximos 30 días"), money(x.upcoming_minor, cur)),
      stat(String(x.page_views), t("visitas a tu página"), conv === null ? null : t("{0}% terminó reservando", conv)),
      x.first_timers > 0 && stat(String(x.first_timers), t("vinieron por primera vez"), t("{0} volvieron en 60 días", x.back_within_60)),
      stat(String(x.one_timers), t("vinieron una sola vez"), t("hace más de 60 días, de todo el historial")),
      x.moved > 0 && stat(String(x.moved), t("turnos cambiados de horario")),
      (x.waitlist_asked > 0) && stat(String(x.waitlist_asked), t("pidieron lista de espera"), t("{0} recibieron aviso", x.waitlist_notified)),
      (x.online_gift_cards > 0) && stat(String(x.online_gift_cards), t("gift cards vendidas online"), money(x.online_gift_cards_minor, cur)),
      (x.online_packages > 0) && stat(String(x.online_packages), t("bonos vendidos online")),
      (x.online_tips_minor > 0) && stat(money(x.online_tips_minor, cur), t("de propinas online"))),
    el("h3", {}, t("Con cuánta anticipación reservan")),
    el("div", { class: "card table-card" }, el("table", {}, el("tbody", {},
      [t("El mismo día"), t("1 a 2 días"), t("3 a 7 días"), t("Más de 7 días")].map((label, i) => el("tr", {}, el("td", {}, label), el("td", { class: "num" }, String((x.lead_buckets || [])[i] || 0))))))),
    hours.some((v) => v > 0) && el("h3", {}, t("A qué hora reservan online")),
    hours.some((v) => v > 0) && el("div", { class: "card hour-bars", role: "img", "aria-label": t("Reservas por hora del día") },
      hours.map((v, h) => el("span", { class: "bar-col", title: `${h}:00 · ${v}` }, el("span", { class: "bar-fill", style: `height: ${Math.round((v / top) * 100)}%` }), el("small", {}, h % 3 === 0 ? String(h) : "")))),
    weekdays.some((v) => v > 0) && reportTable(t("Cancelaciones por día de la semana"), weekdays.map((v, d) => [weekdayNames([d]), String(v)])),
    reportTable(t("Por zona"), (x.zones || []).map((z) => [z.name, t("{0} turnos", z.bookings), money(z.revenue_minor, cur)])),
    reportTable(t("Lo que más destacan en las reseñas"), (x.praise || []).map((p) => [t(PRAISE[p.reason] || p.reason), String(p.count)])),
    reportTable(t("Duración real contra la pensada"), (x.overruns || []).map((o) => [o.name, t("{0} visitas", o.visits), o.average_minutes >= 0 ? t("{0} min más", Math.round(o.average_minutes)) : t("{0} min menos", Math.round(-o.average_minutes))])),
    (x.unbooked_services || []).length > 0 && el("p", { class: "small notice" }, t("Nadie reservó en el mes: {0}", x.unbooked_services.join(", "))),
    reportTeamServices(report, month));
}

/** Each professional's services, and a sheet to print as their settlement of the month. */
function reportTeamServices(report, month) {
  const cur = report.currency;
  const team = (report.resources || []).filter((r) => (r.services || []).length);
  if (!team.length) return null;
  return [el("h3", {}, t("Cada profesional por servicio")),
    ...team.map((r) => el("details", { class: "card settlement", "data-resource": r.resource_id },
      el("summary", {}, `${r.name} · ${money(r.revenue_minor, cur)}`),
      el("table", { class: "table" }, el("tbody", {},
        r.services.map((s) => el("tr", {}, el("td", {}, s.name), el("td", { class: "num" }, String(s.bookings)), el("td", { class: "num" }, money(s.revenue_minor, cur)))),
        el("tr", { class: "total" }, el("td", {}, t("Comisión")), el("td"), el("td", { class: "num" }, money(r.commission_minor || 0, cur))),
        el("tr", { class: "total" }, el("td", {}, t("Propinas")), el("td"), el("td", { class: "num" }, money(r.tips_minor || 0, cur))))),
      el("button", { class: "btn secondary small-btn no-print", type: "button", onclick: (event) => printSettlement(event.currentTarget.closest(".settlement"), r.name, month) }, t("Imprimir liquidación"))))];
}

function printSettlement(node, name, month) {
  document.body.classList.add("print-one");
  node.classList.add("print-this");
  node.open = true;
  const title = el("h1", { class: "print-title" }, t("Liquidación de {0} · {1}", name, month));
  node.prepend(title);
  const done = () => { document.body.classList.remove("print-one"); node.classList.remove("print-this"); title.remove(); window.removeEventListener("afterprint", done); };
  window.addEventListener("afterprint", done);
  window.print();
}

/** Owner tools on the customers page: who asked to be erased, anniversaries, old records. */
function customersCareBlock(all, owner) {
  const asked = all.filter((c) => c.deletion_requested_at);
  const box = el("div", { class: "customers-care" });
  if (owner && asked.length) {
    box.append(el("section", { class: "card settings-block deletion-block" },
      el("h3", {}, t("Pidieron borrar sus datos")),
      el("ul", { class: "cash-list" }, asked.map((c) => el("li", { class: "card cash-item" },
        el("strong", {}, c.full_name), el("span", {}, c.phone), el("span"),
        el("button", { class: "btn danger-btn small-btn", type: "button", onclick: (event) => eraseCustomer(event.currentTarget, c) }, t("Borrar sus datos")))))));
  }
  const anniversaries = el("section", { class: "card settings-block anniversaries-block", hidden: true });
  api("/api/anniversaries").then((people) => {
    if (!people.length) return;
    anniversaries.hidden = false;
    const send = owner && el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(send, async () => {
      const done = await api("/api/anniversaries/send", {});
      toast(t("Saludo mandado a {0} (simulado)", done.sent));
    }) }, t("Mandarles un saludo"));
    anniversaries.replaceChildren(el("h3", {}, t("Cumplen años como clientes esta semana")),
      el("ul", { class: "plain-list small" }, people.map((p) => el("li", {}, el("a", { href: `/panel/clientes/${p.customer_id}` }, p.full_name), ` · ${t("desde {0}", p.first_visit.slice(0, 4))}`, !p.accepts_marketing ? ` · ${t("no acepta promos")}` : ""))),
      el("p", { class: "small muted" }, t("El saludo va solo a quienes aceptan promociones.")), send && el("div", { class: "agenda-actions" }, send));
  }).catch(() => {});
  box.append(anniversaries);
  if (owner) {
    const months = el("select", { "aria-label": t("Sin venir hace") }, [12, 24, 36, 60].map((m) => el("option", { value: m }, t("{0} meses", m))));
    const erase = el("button", { class: "btn secondary small-btn", type: "button", onclick: () => {
      if (!confirm(t("¿Borrar los datos de los clientes sin turnos hace más de {0} meses? No se puede deshacer.", months.value))) return;
      busyDo(erase, async () => {
        const done = await api("/api/customers/erase-inactive", { months: Number(months.value) });
        toast(t("{0} clientes borrados", done.sent));
        route();
      });
    } }, t("Borrar"));
    box.append(el("details", { class: "card settings-block erase-inactive" },
      el("summary", {}, t("Borrar clientes que no vienen hace mucho")),
      el("p", { class: "small muted" }, t("Para no guardar datos de más. Se borran nombre, teléfono, email y notas; los turnos quedan en los reportes sin nombre.")),
      el("div", { class: "row" }, months, erase)));
  }
  return box;
}

async function eraseCustomer(button, c) {
  if (!confirm(t("¿Borrar los datos de {0}? No se puede deshacer.", c.full_name))) return;
  const done = await busyDo(button, () => api(`/api/customers/${c.id}/erase`, {}), t("Datos borrados"));
  if (done) route();
}

/** The business's own fields on a customer's record, editable in place. */
function customerFieldsBlock(c, business) {
  const names = business.customer_fields || [];
  if (!names.length) return null;
  const inputs = names.map((name) => [name, el("input", { maxlength: 200, value: (c.fields || {})[name] || "", "aria-label": name })]);
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(save, () => api(`/api/customers/${c.id}`, {
    fields: Object.fromEntries(inputs.map(([name, input]) => [name, input.value.trim()])),
  }, "PATCH"), t("Guardado")) }, t("Guardar"));
  return el("section", { class: "card settings-block customer-fields" },
    el("h3", {}, t("Datos de la ficha")),
    el("div", { class: "grid-2" }, inputs.map(([name, input]) => el("label", {}, name, input))),
    el("div", { class: "agenda-actions no-print" }, save));
}

// Round 54: the walk-in line's rules, memberships, fees owed, supplies, a customer's formulas
// and files, links that work once, the new reports and the customer's link.

let CLUB_FLAGS = { members: [], debts: {} };
let PANEL_RESOURCES = [];
let PANEL_SERVICES = [];

async function loadClubFlags() {
  try { CLUB_FLAGS = await api("/api/club/flags"); } catch { CLUB_FLAGS = { members: [], debts: {} }; }
}

const WEEKDAY_KEYS = [0, 1, 2, 3, 4, 5, 6];

/** Settings of the line, the fees and the owner's summaries. */
function queueSettingsBlock(business, saved) {
  const num = (value, max, label, step = "1") => el("input", { type: "number", min: 0, max, step, value: String(value || 0), "aria-label": label });
  const money2 = (minor, label) => el("input", { type: "number", min: 0, step: "1", value: String((minor || 0) / 100), "aria-label": label });
  const qMax = num(business.queue_max, 500, t("Máximo de personas en la fila"));
  const qUntil = el("input", { type: "time", value: business.queue_until || "", "aria-label": t("Se anotan hasta las") });
  const qTol = num(business.queue_tolerance_minutes, 60, t("Tolerancia al llamarlo (minutos)"));
  const qEach = el("input", { type: "number", min: 1, max: 240, step: "1", value: String(business.queue_minutes_each || 20), "aria-label": t("Minutos por persona") });
  const walkDays = WEEKDAY_KEYS.map((d) => [d, el("input", { type: "checkbox", checked: (business.walk_in_weekdays || []).includes(d) || null })]);
  const lateHours = num(business.late_cancel_hours, 168, t("Cancelar tarde: menos de (horas)"));
  const lateFee = money2(business.late_cancel_fee_minor, t("Cargo por cancelar tarde"));
  const noShowFee = money2(business.no_show_fee_minor, t("Cargo por no venir"));
  const staffPart = num(business.fee_staff_percent, 100, t("Parte del cargo para el profesional (%)"));
  const daily = el("input", { type: "checkbox", checked: business.daily_summary || null });
  const weekly = el("input", { type: "checkbox", checked: business.weekly_summary || null });
  const autoFixed = el("input", { type: "checkbox", checked: business.auto_fixed_expenses || null });
  const minor = (input) => Math.max(0, Math.round((Number(input.value) || 0) * 100));
  const int = (input, max) => Math.max(0, Math.min(max, Math.round(Number(input.value) || 0)));
  const save = el("button", { class: "btn small-btn", type: "button", onclick: () => busyDo(save, async () => {
    saved(await api("/api/business", {
      queue_max: int(qMax, 500), queue_until: qUntil.value || "", queue_tolerance_minutes: int(qTol, 60),
      queue_minutes_each: Math.max(1, int(qEach, 240)),
      walk_in_weekdays: walkDays.filter(([, box]) => box.checked).map(([d]) => d),
      late_cancel_hours: int(lateHours, 168), late_cancel_fee_minor: minor(lateFee), no_show_fee_minor: minor(noShowFee),
      fee_staff_percent: int(staffPart, 100), daily_summary: daily.checked, weekly_summary: weekly.checked, auto_fixed_expenses: autoFixed.checked,
    }, "PATCH"));
  }, t("Guardado")) }, t("Guardar"));
  return el("section", { class: "card settings-block queue-settings-block" },
    el("h2", {}, t("Fila, cargos y resúmenes")),
    el("h3", { class: "small" }, t("Fila sin turno")),
    el("div", { class: "grid-2" }, el("label", {}, t("Máximo de personas en la fila"), qMax), el("label", {}, t("Se anotan hasta las"), qUntil)),
    el("div", { class: "grid-2" }, el("label", {}, t("Tolerancia al llamarlo (minutos)"), qTol), el("label", {}, t("Minutos por persona"), qEach)),
    el("small", { class: "field-hint block" }, t("Con tolerancia, quien no aparece en ese tiempo después de llamarlo sale de la fila. Los minutos por persona calculan la espera.")),
    el("fieldset", { class: "walk-days" }, el("legend", { class: "small" }, t("Días solo por orden de llegada (sin turnos online)")),
      el("div", { class: "row" }, walkDays.map(([d, box]) => el("label", { class: "check small" }, box, ` ${weekdayNames([d])}`)))),
    el("h3", { class: "small" }, t("Cargos (simulados, quedan como deuda del cliente)")),
    el("div", { class: "grid-2" }, el("label", {}, t("Cancelar tarde: menos de (horas)"), lateHours), el("label", {}, t("Cargo por cancelar tarde"), lateFee)),
    el("div", { class: "grid-2" }, el("label", {}, t("Cargo por no venir"), noShowFee), el("label", {}, t("Parte del cargo para el profesional (%)"), staffPart)),
    el("small", { class: "field-hint block" }, t("No se cobra ninguna tarjeta: el cargo queda anotado y se paga en el local. 0 no cobra.")),
    el("h3", { class: "small" }, t("Resúmenes y gastos")),
    el("label", { class: "check small" }, daily, t(" Resumen de ayer a mi WhatsApp cada día (simulado)")),
    el("label", { class: "check small" }, weekly, t(" Resumen de la semana los lunes (simulado)")),
    el("label", { class: "check small" }, autoFixed, t(" Copiar solos los gastos fijos del mes anterior")),
    el("div", { class: "agenda-actions" }, save));
}

/** /panel/fila: today's line with the team's tools. */
async function panelQueuePage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const list = el("ol", { class: "queue-list" });
  const freeBox = el("p", { class: "small muted free-now" });
  const reportBox = el("div", { class: "queue-report" });
  const run = (path, done) => (event) => busyDo(event.currentTarget, () => api(path, {}), done).then(draw);
  const draw = async () => {
    const [entries, free] = await Promise.all([api("/api/queue"), api("/api/queue/free-now").catch(() => [])]);
    freeBox.textContent = free.length ? t("Libres ahora: {0}", free.map((f) => f.next_at ? t("{0} (hasta las {1})", f.name, clock(f.next_at, business.timezone)) : f.name).join(", ")) : t("Nadie libre ahora.");
    const waiting = entries.filter((e) => e.status === "waiting");
    list.replaceChildren(...(entries.length ? entries.map((entry, i) => el("li", { class: `card queue-item ${entry.status}${entry.preferential ? " preferential" : ""}` },
      el("div", { class: "row between" },
        el("strong", {}, `${i + 1}. ${entry.name}`),
        el("span", { class: "tag queue-number" }, t("N° {0}", entry.number || i + 1))),
      el("div", { class: "tags" },
        entry.preferential && el("span", { class: "tag accent" }, t("Atención preferente")),
        el("span", { class: "small muted" }, t("Llegó {0}", clock(entry.created_at, business.timezone))),
        entry.called_at && el("span", { class: "tag ok" }, t("Llamado {0}", clock(entry.called_at, business.timezone)))),
      entry.phone && el("p", { class: "small muted" }, entry.phone),
      el("div", { class: "agenda-actions" },
        entry.status === "waiting" && el("button", { class: "btn small-btn", type: "button", onclick: run(`/api/queue/${entry.id}/call`, t("Le avisamos (simulado)")) }, t("Llamar")),
        entry.status === "waiting" && waiting.indexOf(entry) > 0 && el("button", { class: "btn secondary small-btn queue-up", type: "button", "aria-label": t("Subir a {0}", entry.name), onclick: run(`/api/queue/${entry.id}/up`) }, "↑"),
        entry.status === "waiting" && waiting.indexOf(entry) < waiting.length - 1 && el("button", { class: "btn secondary small-btn queue-down", type: "button", "aria-label": t("Bajar a {0}", entry.name), onclick: run(`/api/queue/${entry.id}/down`) }, "↓"),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: run(`/api/queue/${entry.id}/done`) }, t("Atendido")),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: run(`/api/queue/${entry.id}/left`) }, t("Se fue")))))
      : [el("li", { class: "small muted" }, business.queue_enabled ? t("No hay nadie esperando.") : t("La fila está apagada. Prendela en Negocio."))]));
  };
  const addName = el("input", { maxlength: 120, placeholder: t("Nombre"), "aria-label": t("Nombre de quien llegó") });
  const addPhone = el("input", { type: "tel", maxlength: 40, placeholder: t("Teléfono (opcional)"), "aria-label": t("Teléfono") });
  const addPref = el("input", { type: "checkbox" });
  const add = el("button", { class: "btn secondary small-btn queue-add", type: "button", onclick: () => {
    if (!addName.value.trim()) return toast(t("Escribí el nombre."));
    busyDo(add, () => api("/api/queue", { name: addName.value.trim(), phone: addPhone.value.trim(), preferential: addPref.checked }), t("Anotado")).then(() => {
      addName.value = ""; addPhone.value = ""; addPref.checked = false; draw();
    });
  } }, t("Anotar"));
  const next = el("button", { class: "btn small-btn queue-next", type: "button", onclick: run("/api/queue-tools/next", t("Llamamos al siguiente (simulado)")) }, t("Llamar al siguiente (S)"));
  const closed = business.queue_closed_on === localDay(new Date(), business.timezone);
  const toggle = el("button", { class: "btn secondary small-btn queue-close", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/queue-tools/${closed ? "open" : "close"}`, {}), closed ? t("La fila abrió") : t("La fila cerró por hoy")).then(() => route()) }, closed ? t("Abrir la fila") : t("Cerrar la fila por hoy"));
  const report = el("details", { class: "card queue-report-box" }, el("summary", {}, t("Cómo anduvo la fila (30 días)")), reportBox);
  report.addEventListener("toggle", async () => {
    if (!report.open || reportBox.firstChild) return;
    const r = await api("/api/queue/report");
    reportBox.replaceChildren(el("div", { class: "stats" },
      el("div", { class: "stat" }, el("strong", {}, String(r.joined)), el("span", {}, t("se anotaron"))),
      el("div", { class: "stat" }, el("strong", {}, String(r.attended)), el("span", {}, t("atendidos"))),
      el("div", { class: "stat" }, el("strong", {}, String(r.left)), el("span", {}, t("se fueron"))),
      el("div", { class: "stat" }, el("strong", {}, r.average_wait_minutes === null ? "–" : t("{0} min", Math.round(r.average_wait_minutes))), el("span", {}, t("espera promedio")))));
  });
  show(el("div", { class: "panel-head" }, el("h1", {}, t("Fila"))), panelTabs("fila", owner),
    el("p", { class: "small muted" }, t("Los que llegan sin turno se anotan en {0}/{1}/fila. Esta lista se actualiza sola.", location.host, business.slug)),
    closed && el("p", { class: "notice warn" }, t("La fila está cerrada por hoy: nadie más se puede anotar.")),
    el("div", { class: "agenda-actions" }, next, toggle, el("a", { class: "btn secondary small-btn", href: `/${business.slug}/fila`, target: "_blank" }, t("Abrir la página de la fila"))),
    freeBox,
    el("div", { class: "card queue-add-box" }, el("strong", {}, t("Anotar a alguien sin celular")), el("div", { class: "grid-2" }, addName, addPhone),
      el("label", { class: "check small" }, addPref, t(" Atención preferente (mayores, embarazadas, discapacidad)")), add),
    list, report,
    el("p", { class: "small muted keys" }, t("Atajo: S llama al siguiente.")));
  await draw();
  panelKeys = (event) => {
    if (!document.body.contains(list)) return;
    if ((event.target.closest && event.target.closest("input, textarea, select")) || event.metaKey || event.ctrlKey || event.altKey) return;
    if (event.key.toLowerCase() === "s") { next.click(); event.preventDefault(); }
  };
  clearInterval(panelQueuePage.timer);
  panelQueuePage.timer = setInterval(() => { if (location.pathname === "/panel/fila") draw().catch(() => {}); else clearInterval(panelQueuePage.timer); }, 20_000);
}

/** /panel/membresias: plans, members, fees owed and links that work once. */
async function panelClubPage() {
  const session = await panelSession();
  if (!session) return;
  const { business, owner } = session;
  const cur = business.currency;
  const plansBox = el("div", { class: "stack plans-list" });
  const membersBox = el("div", { class: "stack members-list" });
  const chargesBox = el("div", { class: "stack charges-list" });
  const linksBox = el("div", { class: "stack links-list" });
  const incomeBox = el("div", { class: "small income-list" });
  const methodSelect = () => el("select", { "aria-label": t("Medio de pago") }, ["cash", "transfer", "card", "other"].map((m) => el("option", { value: m }, capital(t(METHODS[m])))));
  let plans = [];
  const drawPlans = async () => {
    plans = await api("/api/plans");
    plansBox.replaceChildren(...(plans.length ? plans.map((p) => el("div", { class: `card plan-row${p.is_active ? "" : " off"}` },
      el("div", { class: "row between" }, el("strong", {}, p.name), el("span", {}, t("{0} por mes", money(p.price_minor, cur)))),
      el("p", { class: "small muted" }, [p.discount_percent ? t("{0}% menos en cada turno", p.discount_percent) : "", p.included_per_month ? t("{0} turnos incluidos por mes", p.included_per_month) : "", p.online ? t("Se vende en la página") : ""].filter(Boolean).join(" · ")),
      owner && el("div", { class: "agenda-actions" },
        el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/plans/${p.id}`, { online: !p.online }, "PATCH")).then(drawPlans) }, p.online ? t("Sacar de la página") : t("Vender en la página")),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/plans/${p.id}`, { is_active: !p.is_active }, "PATCH")).then(drawPlans) }, p.is_active ? t("Pausar el plan") : t("Activar el plan")))))
      : [el("p", { class: "small muted" }, t("Todavía no hay planes."))]));
  };
  const drawMembers = async () => {
    const members = await api("/api/memberships");
    membersBox.replaceChildren(...(members.length ? members.map((m) => el("div", { class: `card member-row${m.paused ? " off" : ""}` },
      el("div", { class: "row between" }, el("strong", {}, m.customer_name), el("span", { class: "tag" }, m.plan_name)),
      el("p", { class: "small muted" }, m.paused ? t("Pausada") : t("Se renueva el {0}", longDay(m.renews_on)), m.included_left ? ` · ${t("Le quedan {0} turnos incluidos", m.included_left)}` : ""),
      el("div", { class: "agenda-actions" },
        el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/memberships/${m.id}/${m.paused ? "resume" : "pause"}`, {})).then(drawMembers) }, m.paused ? t("Reanudar") : t("Pausar")),
        el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => {
          if (!confirm(t("¿Terminar la membresía de {0}?", m.customer_name))) return;
          busyDo(event.currentTarget, () => api(`/api/memberships/${m.id}/end`, {})).then(drawMembers);
        } }, t("Terminar")))))
      : [el("p", { class: "small muted" }, t("Nadie tiene membresía todavía."))]));
  };
  const drawCharges = async () => {
    const charges = await api("/api/charges");
    chargesBox.replaceChildren(...(charges.length ? charges.map((c) => {
      const how = methodSelect();
      return el("div", { class: "card charge-row" },
        el("div", { class: "row between" }, el("strong", {}, c.customer_name), el("span", { class: "tag warn" }, money(c.amount_minor, cur))),
        el("p", { class: "small muted" }, c.kind === "late_cancel" ? t("Canceló tarde") : t("No vino"), ` · ${longDay(localDay(new Date(c.created_at), business.timezone))}`, c.staff_minor ? ` · ${t("{0} para el profesional", money(c.staff_minor, cur))}` : ""),
        el("div", { class: "agenda-actions" }, how,
          el("button", { class: "btn small-btn charge-pay", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/charges/${c.id}/pay`, { method: how.value }), t("Cobrado")).then(() => { drawCharges(); drawIncome(); }) }, t("Cobrar")),
          owner && el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/charges/${c.id}/waive`, {}), t("Perdonado")).then(drawCharges) }, t("Perdonar"))));
    }) : [el("p", { class: "small muted" }, t("Nadie debe cargos."))]));
  };
  const drawLinks = async () => {
    const links = await api("/api/links");
    linksBox.replaceChildren(...links.map((l) => {
      const url = `${location.origin}/${business.slug}${l.service_id ? `/reservar/${l.service_id}` : ""}?link=${l.code}`;
      return el("div", { class: `card link-row${l.used_at ? " off" : ""}` },
        el("div", { class: "row between" }, el("strong", {}, l.label || l.code), el("span", { class: `tag${l.used_at ? "" : " ok"}` }, l.used_at ? t("Usado") : t("Sin usar"))),
        !l.used_at && el("p", { class: "small" }, el("code", {}, url)),
        el("div", { class: "agenda-actions" },
          !l.used_at && el("button", { class: "btn secondary small-btn", type: "button", onclick: () => share(l.label || business.name, url) }, t("Compartir")),
          el("button", { class: "btn secondary small-btn", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/links/${l.id}`, undefined, "DELETE")).then(drawLinks) }, t("Borrar"))));
    }));
  };
  const drawIncome = async () => {
    const rows = await api("/api/other-income");
    incomeBox.replaceChildren(...(rows.length ? rows.map((r) => el("p", {}, `${clock(r.created_at, business.timezone)} · ${r.kind === "charge" ? t("Cargo") : t("Membresía")} · ${money(r.amount_minor, cur)} · ${capital(t(METHODS[r.method]))}${r.note ? ` · ${r.note}` : ""}`))
      : [el("p", { class: "muted" }, t("Hoy no hubo cobros de cargos ni membresías."))]));
  };
  const pName = el("input", { maxlength: 80, placeholder: t("Plan mensual"), "aria-label": t("Nombre del plan") });
  const pPrice = el("input", { type: "number", min: 0, step: "1", "aria-label": t("Precio por mes") });
  const pOff = el("input", { type: "number", min: 0, max: 100, step: "1", value: "0", "aria-label": t("Descuento en cada turno (%)") });
  const pIncluded = el("input", { type: "number", min: 0, max: 60, step: "1", value: "0", "aria-label": t("Turnos incluidos por mes") });
  const pOnline = el("input", { type: "checkbox" });
  const pDesc = el("input", { maxlength: 300, placeholder: t("Qué incluye (opcional)"), "aria-label": t("Descripción del plan") });
  const addPlan = el("button", { class: "btn small-btn plan-add", type: "button", onclick: () => {
    if (!pName.value.trim() || !(Number(pPrice.value) >= 0)) return toast(t("Poné un nombre y un precio."));
    busyDo(addPlan, () => api("/api/plans", { name: pName.value.trim(), description: pDesc.value.trim(), price_minor: Math.round(Number(pPrice.value) * 100), discount_percent: Math.max(0, Math.min(100, Math.round(Number(pOff.value) || 0))), included_per_month: Math.max(0, Math.min(60, Math.round(Number(pIncluded.value) || 0))), online: pOnline.checked }), t("Plan creado")).then(() => {
      pName.value = ""; pPrice.value = ""; drawPlans();
    });
  } }, t("Crear plan"));
  const giveSearch = el("input", { type: "search", placeholder: t("Buscar cliente"), "aria-label": t("Buscar cliente para la membresía") });
  const giveWho = el("select", { "aria-label": t("Cliente") });
  const givePlan = el("select", { "aria-label": t("Plan") });
  const giveHow = el("select", { "aria-label": t("Cómo pagó el primer mes") }, [["", t("Sin registrar el pago")], ...["cash", "transfer", "card", "other"].map((m) => [m, capital(t(METHODS[m]))])].map(([v, l]) => el("option", { value: v }, l)));
  giveSearch.addEventListener("input", async () => {
    if (giveSearch.value.trim().length < 2) return;
    const found = await api(`/api/customers?search=${encodeURIComponent(giveSearch.value.trim())}`);
    giveWho.replaceChildren(...found.slice(0, 20).map((c) => el("option", { value: String(c.id) }, `${c.full_name} · ${c.phone}`)));
  });
  const give = el("button", { class: "btn small-btn give-membership", type: "button", onclick: () => {
    if (!giveWho.value || !givePlan.value) return toast(t("Elegí cliente y plan."));
    busyDo(give, () => api("/api/memberships", { customer_id: Number(giveWho.value), plan_id: Number(givePlan.value), ...(giveHow.value ? { method: giveHow.value } : {}) }), t("Membresía creada")).then(() => { drawMembers(); drawIncome(); });
  } }, t("Dar membresía"));
  const linkLabel = el("input", { maxlength: 80, placeholder: t("Para quién (opcional)"), "aria-label": t("Para quién es el link") });
  const linkService = el("select", { "aria-label": t("Servicio del link") }, el("option", { value: "" }, t("Cualquier servicio")), (await api("/api/services")).filter((s) => s.is_active).map((s) => el("option", { value: String(s.id) }, s.name)));
  const addLink = el("button", { class: "btn small-btn link-add", type: "button", onclick: () => busyDo(addLink, () => api("/api/links", { label: linkLabel.value.trim(), ...(linkService.value ? { service_id: Number(linkService.value) } : {}) }), t("Link creado")).then(() => { linkLabel.value = ""; drawLinks(); }) }, t("Crear link de un solo uso"));
  await drawPlans();
  givePlan.replaceChildren(...plans.filter((p) => p.is_active).map((p) => el("option", { value: String(p.id) }, p.name)));
  show(el("div", { class: "panel-head" }, el("h1", {}, t("Membresías y cargos"))), panelTabs("membresias", owner),
    el("section", { class: "section" }, el("h2", {}, t("Planes")), plansBox,
      owner && el("details", { class: "card" }, el("summary", {}, t("Nuevo plan")),
        el("div", { class: "grid-2" }, el("label", {}, t("Nombre del plan"), pName), el("label", {}, t("Precio por mes"), pPrice)),
        el("div", { class: "grid-2" }, el("label", {}, t("Descuento en cada turno (%)"), pOff), el("label", {}, t("Turnos incluidos por mes"), pIncluded)),
        el("label", {}, t("Descripción del plan"), pDesc),
        el("label", { class: "check small" }, pOnline, t(" Venderlo en la página (pago simulado)")), addPlan)),
    el("section", { class: "section" }, el("h2", {}, t("Miembros")),
      el("details", { class: "card" }, el("summary", {}, t("Dar una membresía en el local")), giveSearch, el("div", { class: "grid-2" }, giveWho, givePlan), giveHow, give),
      membersBox),
    el("section", { class: "section" }, el("h2", {}, t("Cargos que deben")), chargesBox),
    el("section", { class: "section" }, el("h2", {}, t("Cobros de hoy fuera de turnos")), incomeBox),
    el("section", { class: "section" }, el("h2", {}, t("Links de un solo uso")),
      el("p", { class: "small muted" }, t("Un link para una persona: reserva una vez y deja de andar.")),
      el("div", { class: "card" }, el("div", { class: "grid-2" }, linkLabel, linkService), addLink), linksBox));
  await Promise.all([drawMembers(), drawCharges(), drawLinks(), drawIncome()]);
}

/** Marks on an agenda card: member, debt, on the way, access need, late past the tolerance. */
function clubTags(booking) {
  const tags = [];
  const cur = booking.currency;
  if (CLUB_FLAGS.members.includes(booking.customer.id)) tags.push(el("span", { class: "tag accent member-tag" }, t("Miembro")));
  const debt = CLUB_FLAGS.debts[booking.customer.id];
  if (debt) tags.push(el("span", { class: "tag warn debt-tag" }, t("Debe {0}", money(debt, cur))));
  if (booking.on_the_way_at && booking.status === "confirmed" && !booking.arrived_at) tags.push(el("span", { class: "tag ok way-tag" }, t("En camino")));
  if (booking.access_need) tags.push(el("span", { class: "tag access-tag" }, t("Necesita: {0}", booking.access_need)));
  const tolerance = (PANEL_BUSINESS && PANEL_BUSINESS.late_tolerance_minutes) || 0;
  if (tolerance > 0 && booking.status === "confirmed" && !booking.arrived_at && !booking.started_at
    && Date.now() > new Date(booking.starts_at).getTime() + tolerance * 60000) tags.push(el("span", { class: "tag warn tolerance-tag" }, t("Pasó la tolerancia")));
  return tags;
}

/** Buttons on an agenda card: the next visit after it's done, and a note from the template. */
function clubButtons(booking, zone, redraw) {
  const service = PANEL_SERVICES.find((s) => s.id === booking.service.id);
  const out = [];
  if (booking.status === "completed" || booking.finished_at) {
    const days = (service && service.rebook_days) || 28;
    const suggested = shiftDay(localDay(new Date(booking.starts_at), zone), days);
    out.push(el("a", { class: "btn secondary small-btn next-visit", href: `/panel?dia=${suggested}` }, t("Próximo turno ({0})", longDay(suggested))));
  }
  if (service && service.team_note_template && !booking.staff_note) {
    out.push(el("button", { class: "btn secondary small-btn note-template", type: "button", onclick: async (event) => {
      const text = window.prompt(t("Nota del equipo"), service.team_note_template);
      if (text === null) return;
      if (await busyDo(event.currentTarget, () => api(`/api/bookings/${booking.id}/staff-note`, { note: text.trim().slice(0, 1000) }, "PUT"), t("Nota guardada"))) await redraw();
    } }, t("Nota con plantilla")));
  }
  return out;
}

/** Day tools of round 54: a board by state, three days, finding a time, closing the rest of the day. */
function clubDayBar(bookings, day, zone, resources, services, redraw) {
  const box = el("div", { class: "club-view" });
  const card = (b) => el("div", { class: "card mini-card" }, el("strong", {}, `${clock(b.starts_at, zone)} ${b.customer.full_name}`), el("span", { class: "small muted" }, `${b.service.name} · ${b.resource.name}`));
  const kanban = el("button", { class: "btn secondary small-btn kanban-open", type: "button", onclick: () => {
    if (box.dataset.kind === "kanban") { box.replaceChildren(); box.dataset.kind = ""; return; }
    box.dataset.kind = "kanban";
    const columns = [
      [t("Por llegar"), bookings.filter((b) => ACTIVE.includes(b.status) && !b.arrived_at && !b.started_at)],
      [t("Llegaron"), bookings.filter((b) => b.status === "confirmed" && b.arrived_at && !b.started_at)],
      [t("En curso"), bookings.filter((b) => b.started_at && !b.finished_at && b.status === "confirmed")],
      [t("Terminados"), bookings.filter((b) => b.status === "completed" || b.finished_at)],
    ];
    box.replaceChildren(el("div", { class: "kanban" }, columns.map(([title, items]) => el("div", { class: "kanban-col" }, el("h3", {}, `${title} (${items.length})`), items.map(card)))));
  } }, t("Tablero"));
  const three = el("button", { class: "btn secondary small-btn three-days-open", type: "button", onclick: async (event) => {
    if (box.dataset.kind === "three") { box.replaceChildren(); box.dataset.kind = ""; return; }
    await busyDo(event.currentTarget, async () => {
      box.dataset.kind = "three";
      const days = [day, shiftDay(day, 1), shiftDay(day, 2)];
      const from = zonedInstant(day, "00:00", zone);
      const to = zonedInstant(shiftDay(day, 3), "00:00", zone);
      const all = await api(`/api/bookings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
      box.replaceChildren(el("div", { class: "kanban three-days" }, days.map((d) => {
        const items = all.filter((b) => localDay(new Date(b.starts_at), zone) === d && !["cancelled", "expired"].includes(b.status)).sort((a, b) => a.starts_at.localeCompare(b.starts_at));
        return el("div", { class: "kanban-col" }, el("h3", {}, el("a", { href: `/panel?dia=${d}` }, capital(longDay(d)))), items.length ? items.map(card) : el("p", { class: "small muted" }, t("Sin turnos")));
      })));
    });
  } }, t("3 días"));
  const svc = el("select", { "aria-label": t("Servicio") }, services.filter((s) => s.is_active).map((s) => el("option", { value: String(s.id) }, s.name)));
  const pro = el("select", { "aria-label": t("Profesional") }, el("option", { value: "" }, t("Cualquiera")), resources.filter((r) => r.is_active).map((r) => el("option", { value: String(r.id) }, r.name)));
  const findOut = el("ul", { class: "plain-list small found-slots" });
  const find = el("button", { class: "btn secondary small-btn find-slots", type: "button", onclick: () => busyDo(find, async () => {
    const slots = await api(`/api/club/find-slots?service_id=${svc.value}${pro.value ? `&resource_id=${pro.value}` : ""}&count=5`);
    findOut.replaceChildren(...(slots.length ? slots.map((s) => el("li", {}, el("a", { href: `/panel?dia=${localDay(new Date(s.starts_at), zone)}` }, `${capital(longDay(localDay(new Date(s.starts_at), zone)))} ${clock(s.starts_at, zone)}`), ` · ${s.resource_name}`)) : [el("li", { class: "muted" }, t("No hay lugar en los próximos 60 días."))]));
  }) }, t("Buscar"));
  const closeRest = PANEL_OWNER && day === localDay(new Date(), zone) && el("button", { class: "btn secondary small-btn close-rest", type: "button", onclick: async (event) => {
    const reason = window.prompt(t("¿Por qué cerrás el resto del día? Lo reciben los clientes que faltan."), "");
    if (reason === null) return;
    if (await busyDo(event.currentTarget, async () => {
      const sent = await api("/api/club/close-rest", { reason: reason.trim().slice(0, 200) });
      toast(t("Cerrado. Cancelamos {0} turnos y les avisamos (simulado).", sent.sent));
    })) await redraw();
  } }, t("Cerrar el resto del día"));
  const notifyPro = el("select", { "aria-label": t("Profesional") }, resources.filter((r) => r.is_active).map((r) => el("option", { value: String(r.id) }, r.name)));
  const notifyText = el("input", { maxlength: 500, placeholder: t("Vamos con 20 minutos de demora"), "aria-label": t("Mensaje") });
  const notify = el("button", { class: "btn secondary small-btn notify-pro", type: "button", onclick: () => {
    if (!notifyText.value.trim()) return toast(t("Escribí el mensaje."));
    busyDo(notify, async () => {
      const sent = await api("/api/club/notify-resource", { resource_id: Number(notifyPro.value), body: notifyText.value.trim() });
      toast(t("Avisamos a {0} clientes (simulado)", sent.sent));
    });
  } }, t("Avisar"));
  return el("div", { class: "club-day no-print" },
    el("div", { class: "agenda-actions" }, kanban, three, closeRest),
    el("details", { class: "card find-box" }, el("summary", {}, t("Buscar lugar")), el("div", { class: "grid-2" }, svc, pro), find, findOut),
    resources.length > 0 && el("details", { class: "card notify-box" }, el("summary", {}, t("Avisar a los clientes de un profesional")), notifyPro, notifyText, notify),
    box);
}

/** On a customer's card: membership, what they owe, formulas, files and a follow-up. */
function customerClubBlock(c, cur, zone) {
  const box = el("section", { class: "card customer-club" }, el("p", { class: "small muted" }, t("Cargando…")));
  const draw = async () => {
    const club = await api(`/api/customers/${c.id}/club`);
    const formula = el("textarea", { rows: 2, maxlength: 500, placeholder: t("Por ejemplo: 7.1 + 20 vol, 35 min"), "aria-label": t("Fórmula o receta") });
    const addFormula = el("button", { class: "btn secondary small-btn formula-add", type: "button", onclick: () => {
      if (!formula.value.trim()) return toast(t("Escribí la fórmula."));
      busyDo(addFormula, () => api(`/api/customers/${c.id}/formulas`, { text: formula.value.trim() }), t("Guardada")).then(draw);
    } }, t("Guardar fórmula"));
    const fileInput = el("input", { type: "file", accept: "image/jpeg,image/png,image/webp,application/pdf", "aria-label": t("Subir archivo") });
    fileInput.addEventListener("change", async () => {
      const file = fileInput.files[0];
      if (!file) return;
      if (file.size > 2 * 1024 * 1024) return toast(t("El archivo tiene que pesar menos de 2 MB."));
      const data = await new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result).split(",")[1] || "");
        reader.onerror = reject;
        reader.readAsDataURL(file);
      });
      try {
        await api(`/api/customers/${c.id}/files`, { name: file.name.slice(0, 120), content_type: file.type, data });
        toast(t("Archivo guardado"));
        draw();
      } catch (error) { toast(message(error)); }
    });
    const followDay = el("input", { type: "date", value: shiftDay(localDay(new Date(), zone), 30), "aria-label": t("Día del seguimiento") });
    const followText = el("input", { maxlength: 150, value: t("Llamar a {0}", c.full_name), "aria-label": t("Qué hacer") });
    const follow = el("button", { class: "btn secondary small-btn follow-add", type: "button", onclick: () => busyDo(follow, () => api("/api/todos", { text: followText.value.trim().slice(0, 200) || t("Llamar a {0}", c.full_name), due_on: followDay.value || null, customer_id: c.id }), t("Lo vas a ver en la agenda ese día")) }, t("Agendar seguimiento"));
    box.replaceChildren(
      el("h2", {}, t("Membresía, cargos y ficha")),
      club.membership ? el("p", { class: "notice ok small" }, t("Plan {0}: se renueva el {1}.", club.membership.plan_name, longDay(club.membership.renews_on)), club.membership.included_left ? ` ${t("Le quedan {0} turnos incluidos.", club.membership.included_left)}` : "", club.membership.paused ? ` ${t("Está pausada.")}` : "")
        : el("p", { class: "small muted" }, t("Sin membresía. "), el("a", { href: "/panel/membresias" }, t("Dar una"))),
      club.debt_minor > 0 ? el("p", { class: "notice warn small debt-note" }, t("Debe {0} en cargos. ", money(club.debt_minor, cur)), el("a", { href: "/panel/membresias" }, t("Cobrar")))
        : club.charges.length > 0 && el("p", { class: "small muted" }, t("No debe cargos.")),
      el("h3", { class: "small" }, t("Fórmulas")),
      club.formulas.length ? el("ul", { class: "plain-list small formulas" }, club.formulas.map((f) => el("li", {}, el("strong", {}, `${longDay(localDay(new Date(f.created_at), zone))}: `), f.text, " ",
        el("button", { class: "linkbtn small", type: "button", onclick: (event) => busyDo(event.currentTarget, () => api(`/api/formulas/${f.id}`, undefined, "DELETE")).then(draw) }, t("Borrar"))))) : el("p", { class: "small muted" }, t("Sin fórmulas.")),
      formula, addFormula,
      el("h3", { class: "small" }, t("Fotos y archivos")),
      club.files.length > 0 && el("div", { class: "customer-files" }, club.files.map((f) => el("div", { class: "file-chip" },
        f.content_type.startsWith("image/") ? el("a", { href: `/api/customer-files/${f.id}`, target: "_blank", rel: "noopener" }, el("img", { src: `/api/customer-files/${f.id}`, alt: f.name, loading: "lazy" }))
          : el("a", { href: `/api/customer-files/${f.id}`, target: "_blank", rel: "noopener" }, `📄 ${f.name}`),
        el("button", { class: "linkbtn small", type: "button", onclick: (event) => { if (confirm(t("¿Borrar {0}?", f.name))) busyDo(event.currentTarget, () => api(`/api/customer-files/${f.id}`, undefined, "DELETE")).then(draw); } }, t("Borrar"))))),
      el("label", { class: "small" }, t("Subir foto (antes y después) o PDF, hasta 2 MB"), fileInput),
      el("h3", { class: "small" }, t("Seguimiento")),
      el("div", { class: "grid-2" }, followDay, followText), follow);
  };
  draw().catch(() => box.replaceChildren());
  return box;
}

/** Supplies a service uses each time, for the stock and its cost. */
function suppliesEditor(service, cur) {
  const box = el("details", { class: "card supplies-box" }, el("summary", {}, t("Insumos que usa")));
  box.addEventListener("toggle", async () => {
    if (!box.open || box.dataset.ready) return;
    box.dataset.ready = "1";
    const [products, current] = await Promise.all([api("/api/products"), api(`/api/services/${service.id}/supplies`)]);
    const rows = products.filter((p) => p.is_active).map((p) => {
      const found = current.find((s) => s.product_id === p.id);
      const qty = el("input", { type: "number", min: 0, max: 1000, step: "1", value: String(found ? found.quantity : 0), "aria-label": t("Cantidad de {0}", p.name) });
      return { p, qty, node: el("label", { class: "row between small" }, `${p.name}${p.cost_minor ? ` (${money(p.cost_minor, cur)})` : ""}`, qty) };
    });
    const total = el("p", { class: "small muted" });
    const sum = () => { total.textContent = t("Costo de insumos por turno: {0}", money(rows.reduce((s, r) => s + r.p.cost_minor * (Number(r.qty.value) || 0), 0), cur)); };
    rows.forEach((r) => r.qty.addEventListener("input", sum));
    sum();
    const save = el("button", { class: "btn small-btn supplies-save", type: "button", onclick: () => busyDo(save, () => api(`/api/services/${service.id}/supplies`, { items: rows.filter((r) => Number(r.qty.value) > 0).map((r) => ({ product_id: r.p.id, quantity: Math.round(Number(r.qty.value)) })) }, "PUT"), t("Insumos guardados")) }, t("Guardar insumos"));
    box.append(...(rows.length ? [el("p", { class: "small muted" }, t("Al marcar el turno como atendido se descuentan del stock.")), ...rows.map((r) => r.node), total, save] : [el("p", { class: "small muted" }, t("Cargá productos en Productos para usarlos como insumos."))]));
  });
  return box;
}

/** Products running out, with how many to buy and an order by WhatsApp. */
function shoppingListBlock() {
  const box = el("details", { class: "card shopping-list" }, el("summary", {}, t("Lista de compras")));
  box.addEventListener("toggle", async () => {
    if (!box.open || box.dataset.ready) return;
    box.dataset.ready = "1";
    const rows = await api("/api/products/shopping-list");
    if (!rows.length) return box.append(el("p", { class: "small muted" }, t("No falta nada por ahora.")));
    const bySupplier = {};
    rows.forEach((r) => { (bySupplier[r.supplier || t("Sin proveedor")] ||= []).push(r); });
    box.append(...Object.entries(bySupplier).map(([supplier, items]) => {
      const phone = (items.find((i) => i.supplier_phone) || {}).supplier_phone || "";
      const text = [t("Hola, quería hacer un pedido:"), ...items.map((i) => `- ${i.suggested} × ${i.name}`)].join("\n");
      return el("div", { class: "shopping-group" }, el("h3", { class: "small" }, supplier),
        el("ul", { class: "plain-list small" }, items.map((i) => el("li", {}, t("{0}: quedan {1}, comprar {2}", i.name, i.stock, i.suggested)))),
        phone.replace(/\D/g, "").length >= 8 && el("a", { class: "btn secondary small-btn order-whatsapp", target: "_blank", rel: "noopener", href: `https://wa.me/${phone.replace(/\D/g, "")}?text=${encodeURIComponent(text)}` }, t("Pedir por WhatsApp")));
    }));
  });
  return box;
}

/** Reports of round 54, each loaded when opened. */
function clubReportsBlock(cur, month) {
  const lazy = (title, load) => {
    const body = el("div");
    const box = el("details", { class: "card lazy-report" }, el("summary", {}, title), body);
    box.addEventListener("toggle", async () => {
      if (!box.open || body.dataset.ready) return;
      body.dataset.ready = "1";
      try { body.replaceChildren(...[].concat(await load()).filter(Boolean)); } catch (error) { body.replaceChildren(el("p", { class: "small muted" }, message(error))); }
    });
    return box;
  };
  const table = (rows) => el("table", {}, el("tbody", {}, rows.map((cells) => el("tr", {}, cells.map((c) => el("td", {}, c))))));
  const q = month ? `?month=${month}-01` : "";
  const pct = (x) => `${Math.round(x * 100)}%`;
  return el("section", { class: "section club-reports" }, el("h2", {}, t("Más números")),
    lazy(t("El mes: punto de equilibrio y proyección"), async () => {
      const o = await api(`/api/reports/outlook${q}`);
      return [table([[t("Ingresó"), money(o.earned_minor, cur)], [t("Reservado para lo que queda"), money(o.booked_ahead_minor, cur)], [t("Proyección del mes"), money(o.projected_minor, cur)],
        [t("Gastos"), money(o.expenses_minor, cur)], [t("De esos, fijos"), money(o.fixed_expenses_minor, cur)], [t("Miembros activos"), `${o.members} · ${money(o.members_monthly_minor, cur)} ${t("por mes")}`]]),
        o.to_break_even_minor > 0 ? el("p", { class: "notice warn small" }, t("Faltan {0} para cubrir los gastos del mes.", money(o.to_break_even_minor, cur))) : el("p", { class: "notice ok small" }, t("Los gastos del mes ya están cubiertos."))];
    }),
    lazy(t("Clientes en riesgo"), async () => {
      const r = await api("/api/reports/at-risk");
      if (!r.customers.length) return el("p", { class: "small muted" }, t("Nadie atrasado por ahora."));
      return [el("p", { class: "small" }, t("{0} clientes atrasados; en cada visita dejan {1} en total.", r.customers.length, money(r.revenue_at_risk_minor, cur))),
        table(r.customers.slice(0, 30).map((c) => [el("a", { href: `/panel/clientes/${c.customer_id}` }, c.name), t("hace {0} días", c.days_since), t("suele venir cada {0}", c.usual_days), money(c.average_minor, cur)])),
        el("button", { class: "btn secondary small-btn at-risk-csv", type: "button", onclick: () => saveCsv("clientes-en-riesgo.csv", [[t("Nombre"), t("Teléfono"), t("Última visita"), t("Días"), t("Suele venir cada"), t("Visitas"), t("Promedio")], ...r.customers.map((c) => [c.name, c.phone, c.last_visit, c.days_since, c.usual_days, c.visits, (c.average_minor / 100).toFixed(2)])]) }, t("Bajar la lista"))];
    }),
    lazy(t("Horas libres de las próximas 2 semanas"), async () => {
      const rows = await api("/api/reports/free-hours");
      return table(rows.map((r) => [capital(weekdayNames([r.weekday])), t("{0} h libres", r.free_hours), t("{0} h reservadas", r.booked_hours)]));
    }),
    lazy(t("Faltas por servicio y por hora"), async () => {
      const [bySvc, byHour] = await Promise.all([api("/api/reports/no-shows"), api("/api/reports/no-shows?by=hour")]);
      return [el("h3", { class: "small" }, t("Por servicio")), table(bySvc.map((r) => [r.label, `${r.missed}/${r.total}`, pct(r.rate)])),
        el("h3", { class: "small" }, t("Por hora")), table(byHour.map((r) => [r.label, `${r.missed}/${r.total}`, pct(r.rate)]))];
    }),
    lazy(t("Facturación por hora del día"), async () => {
      const rows = await api("/api/reports/by-hour");
      const top = Math.max(1, ...rows.map((r) => r.amount_minor));
      return el("div", { class: "hour-bars" }, rows.map((r) => el("div", { class: "hour-bar" }, el("span", {}, `${String(r.hour).padStart(2, "0")}:00`),
        el("span", { class: "bar", style: `width:${Math.round((r.amount_minor / top) * 100)}%` }), el("span", { class: "small" }, money(r.amount_minor, cur)))));
    }),
    lazy(t("Servicios para revisar (poca demanda)"), async () => {
      const rows = await api("/api/reports/low-demand");
      return table(rows.map((r) => [r.name, t("{0} turnos en 60 días", r.count)]));
    }),
    lazy(t("Margen por servicio (insumos)"), async () => {
      const rows = await api("/api/reports/margins");
      return table(rows.map((r) => [r.name, money(r.price_minor, cur), t("insumos {0}", money(r.supplies_minor, cur)), t("queda {0}", money(r.margin_minor, cur))]));
    }),
    lazy(t("Insumos usados en el mes"), async () => {
      const rows = await api(`/api/reports/supplies-used${q}`);
      return rows.length ? table(rows.map((r) => [r.name, t("{0} unidades", r.count), money(r.amount_minor, cur)])) : el("p", { class: "small muted" }, t("Sin insumos usados."));
    }),
    lazy(t("Equipo: horas, pago por hora y alquiler"), async () => {
      const rows = await api(`/api/reports/team-pay${q}`);
      return table(rows.map((r) => [r.name, t("{0} h", r.hours_worked), t("pago {0}", money(r.hourly_pay_minor, cur)), t("alquiler {0}", money(r.chair_rent_minor, cur)), t("facturó {0}", money(r.revenue_minor, cur)), r.revenue_per_hour_minor === null ? "–" : t("{0} por hora", money(r.revenue_per_hour_minor, cur)), r.fees_minor ? t("cargos {0}", money(r.fees_minor, cur)) : ""]));
    }),
    lazy(t("Cargos por cancelar tarde y no venir"), async () => {
      const r = await api(`/api/charges/report${q}`);
      return [table([[t("Generados"), `${r.count} · ${money(r.generated_minor, cur)}`], [t("Cobrados"), money(r.paid_minor, cur)], [t("Pendientes"), money(r.pending_minor, cur)], [t("Perdonados"), money(r.waived_minor, cur)]]),
        r.staff.length > 0 && table(r.staff.map((s) => [s.name, money(s.amount_minor, cur)]))];
    }));
}

/** On the cash page: debts and memberships paid, and tips with the shared ones split. */
function cashClubBlock(day, cur, zone) {
  const box = el("section", { class: "card cash-club" }, el("p", { class: "small muted" }, t("Cargando…")));
  Promise.all([api(`/api/other-income?day=${day}`), api(`/api/cash/tips-split?day=${day}`)]).then(([income, tips]) => {
    box.replaceChildren(el("h2", {}, t("Otros cobros y propinas")),
      income.length ? el("ul", { class: "plain-list small" }, income.map((r) => el("li", {}, `${clock(r.created_at, zone)} · ${r.kind === "charge" ? t("Cargo") : t("Membresía")} · ${money(r.amount_minor, cur)} · ${capital(t(METHODS[r.method]))}`))) : el("p", { class: "small muted" }, t("Sin cobros de cargos ni membresías.")),
      tips.length > 0 && el("p", { class: "small" }, t("Propinas: {0}", tips.map((x) => `${x.name} ${money(x.amount_minor, cur)}`).join(" · "))));
  }).catch(() => box.replaceChildren());
  return box;
}

/** The page's membership plans, to join from it (simulated payment). */
function plansBlock(business, slug) {
  if (!business.has_plans) return null;
  const box = el("section", { class: "section plans-block" }, el("h2", {}, t("Membresías")));
  api(`${businessUrl(slug)}/plans`).then((plans) => {
    const me = savedMe() || {};
    box.append(...plans.map((p) => {
      const name = field(t("Nombre y apellido"), { value: me.full_name || "", autocomplete: "name", maxlength: 120 });
      const phone = field(t("Teléfono"), { value: me.phone || "", type: "tel", autocomplete: "tel" });
      const join = el("button", { class: "btn small-btn plan-join", type: "button", onclick: () => {
        if (!name.input.value.trim() || !phone.input.value.trim()) return toast(t("Completá tu nombre y teléfono."));
        busyDo(join, async () => {
          const done = await api(`${businessUrl(slug)}/plans/${p.id}/join`, { customer: { full_name: name.input.value.trim(), phone: phone.input.value.trim() } });
          form.replaceChildren(el("p", { class: "notice ok" }, t("¡Listo! Ya sos parte de {0}. Se renueva el {1}. Pago simulado: no se cobró nada.", done.plan_name, longDay(done.renews_on))));
        });
      } }, t("Sumarme"));
      const form = el("details", {}, el("summary", { class: "btn secondary small-btn" }, t("Sumarme a {0}", p.name)), name.node, phone.node, join);
      return el("div", { class: "card plan-card" }, el("div", { class: "row between" }, el("strong", {}, p.name), el("span", {}, t("{0} por mes", money(p.price_minor, p.currency)))),
        p.description && el("p", { class: "small muted" }, p.description),
        el("p", { class: "small" }, [p.discount_percent ? t("{0}% menos en cada turno", p.discount_percent) : "", p.included_per_month ? t("{0} turnos incluidos por mes", p.included_per_month) : ""].filter(Boolean).join(" · ")), form);
    }));
  }).catch(() => box.remove());
  return box;
}

/** The weekdays the business only takes walk-ins, and the busiest hours. */
function walkInNote(business) {
  const days = business.walk_in_weekdays || [];
  if (!days.length) return null;
  const today = (new Date().getDay() + 6) % 7;
  return el("p", { class: `notice small walk-in-note${days.includes(today) ? " warn" : ""}` },
    days.includes(today) ? t("Hoy atendemos solo por orden de llegada.") : t("Por orden de llegada, sin turnos online: {0}.", weekdayNames(days)),
    business.queue_enabled ? [" ", el("a", { href: `/${business.slug}/fila` }, t("Anotarme en la fila"))] : "");
}

function popularTimesBlock(slug) {
  const box = el("details", { class: "card popular-times" }, el("summary", {}, t("Horarios más pedidos")));
  box.addEventListener("toggle", async () => {
    if (!box.open || box.dataset.ready) return;
    box.dataset.ready = "1";
    const rows = await api(`${businessUrl(slug)}/popular-times`);
    box.append(rows.length ? el("ul", { class: "plain-list small" }, rows.map((r) => el("li", {}, `${capital(weekdayNames([r.weekday]))}: ${r.hours.map((h) => `${String(h).padStart(2, "0")}:00`).join(", ")}`)))
      : el("p", { class: "small muted" }, t("Todavía no hay datos.")), el("p", { class: "small muted" }, t("Si podés, elegí otro horario: vas a esperar menos.")));
  });
  return box;
}

/** On the booking page: each professional's soonest time and the week at a glance. */
function nextFreeBlock(slug, service, zone, onDay) {
  const box = el("details", { class: "card next-free" }, el("summary", {}, t("Lo antes posible con cada profesional")));
  box.addEventListener("toggle", async () => {
    if (!box.open || box.dataset.ready) return;
    box.dataset.ready = "1";
    const rows = await api(`${businessUrl(slug)}/soonest-by-pro?service_id=${service.id}`);
    box.append(el("ul", { class: "plain-list small" }, rows.map((r) => el("li", {}, el("strong", {}, `${r.name}: `),
      r.starts_at ? el("button", { class: "linkbtn", type: "button", onclick: () => onDay(r.starts_at) }, longWhen(r.starts_at, zone)) : t("sin lugar en 2 semanas")))));
  });
  return box;
}

function weekGridBlock(slug, service, zone, startDay, onDay) {
  const box = el("details", { class: "card week-grid-box" }, el("summary", {}, t("Ver la semana")));
  box.addEventListener("toggle", async () => {
    if (!box.open || box.dataset.ready) return;
    box.dataset.ready = "1";
    const days = Array.from({ length: 7 }, (_, i) => shiftDay(startDay, i));
    const results = await Promise.all(days.map((d) => api(`${businessUrl(slug)}/availability?service_id=${service.id}&day=${d}`).catch(() => ({ slots: [] }))));
    box.append(el("div", { class: "week-grid" }, days.map((d, i) => {
      const slots = (results[i].slots || []);
      return el("div", { class: "week-col" }, el("strong", { class: "small" }, capital(longDay(d))),
        slots.length ? slots.slice(0, 8).map((s) => el("button", { class: "chip small", type: "button", onclick: () => onDay(s.starts_at) }, clock(s.starts_at, zone))) : el("span", { class: "small muted" }, t("Sin lugar")),
        slots.length > 8 && el("span", { class: "small muted" }, t("y {0} más", slots.length - 8)));
    })));
  });
  return box;
}

function feePolicyNote(business) {
  const parts = [];
  if (business.late_cancel_fee_minor > 0 && business.late_cancel_hours > 0) parts.push(t("Si cancelás con menos de {0} h, hay un cargo de {1}.", business.late_cancel_hours, money(business.late_cancel_fee_minor, business.currency)));
  if (business.no_show_fee_minor > 0) parts.push(t("Si no venís, hay un cargo de {0}.", money(business.no_show_fee_minor, business.currency)));
  return parts.length ? el("p", { class: "small notice warn fee-policy" }, parts.join(" ")) : null;
}

/** On the customer's booking page: what they owe, their plan, on the way, how to reach them, their data. */
function myBookingClub(booking, token, act) {
  const cur = booking.currency;
  const parts = [];
  if (booking.prepare_text) parts.push(el("p", { class: "notice small prepare-note" }, t("Para tu turno: {0}", booking.prepare_text)));
  if (booking.membership_name) parts.push(el("p", { class: "notice ok small member-note" }, t("Tenés el plan {0}.", booking.membership_name), booking.included_left ? ` ${t("Te quedan {0} turnos incluidos este mes.", booking.included_left)}` : ""));
  if (booking.debt_minor > 0) parts.push(el("p", { class: "notice warn small debt-note" }, t("Tenés {0} de cargos pendientes con {1}. Se pagan en el local.", money(booking.debt_minor, cur), booking.business_name)));
  if (booking.cancel_fee_minor > 0) parts.push(el("p", { class: "small notice warn cancel-fee" }, t("Si cancelás ahora, hay un cargo de {0}.", money(booking.cancel_fee_minor, cur))));
  if (booking.access_need) parts.push(el("p", { class: "small muted" }, t("Avisaste que necesitás: {0}", booking.access_need)));
  if (booking.status === "confirmed" && !booking.arrived_at) {
    parts.push(booking.on_the_way_at
      ? el("p", { class: "small notice ok way-note" }, t("Le avisaste al negocio que estás en camino."))
      : el("button", { class: "btn secondary small-btn on-the-way", type: "button", onclick: act("on-the-way", {}) }, t("Estoy en camino")));
  }
  const reach = el("select", { class: "contact-pick", "aria-label": t("Cómo preferís que te escriban") },
    [["", t("Como le quede cómodo al negocio")], ["whatsapp", "WhatsApp"], ["llamada", t("Llamada")], ["email", "Email"], ["sms", "SMS"]].map(([v, l]) => el("option", { value: v, selected: (booking.contact_preference || "") === v || null }, l)));
  reach.addEventListener("change", (event) => act("contact", { contact_preference: reach.value })(event));
  parts.push(el("label", { class: "small contact-choice" }, t("Cómo preferís que te escriban"), reach));
  parts.push(el("button", { class: "linkbtn small my-data", type: "button", onclick: async (event) => {
    await busyDo(event.currentTarget, async () => {
      const data = await api(`/api/public/bookings/${encodeURIComponent(token)}/my-data`);
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
      const link = el("a", { href: URL.createObjectURL(blob), download: "mis-datos.json" });
      document.body.append(link);
      link.click();
      setTimeout(() => { URL.revokeObjectURL(link.href); link.remove(); }, 1000);
    });
  } }, t("Bajar mis datos")));
  return parts;
}

const SLUG = "[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])";

// While a page loads, a thin bar at the top, and soft shapes if it takes a moment.
async function route() {
  document.body.classList.add("busy");
  // Each business page sets its own color again; the rest are Turnos's.
  applyBrand(null);
  const slow = setTimeout(() => app.replaceChildren(skeleton()), 250);
  try {
    await routeTo();
  } finally {
    clearTimeout(slow);
    document.body.classList.remove("busy");
  }
}

async function routeTo() {
  const path = decodeURIComponent(location.pathname).replace(/\/+$/, "") || "/";
  let match;
  try {
    if (path === "/") return homePage();
    if (path === "/mis-turnos") return await myBookingsPage();
    if (path === "/panel") return await panelPage();
    if (path === "/panel/clientes") return await panelCustomersPage();
    if (path === "/panel/reportes") return await panelReportsPage();
    if (path === "/panel/negocio") return await panelBusinessPage();
    if (path === "/panel/caja") return await panelCashPage();
    if (path === "/panel/espera") return await panelWaitlistPage();
    if (path === "/panel/equipo") return await panelTeamPage();
    if (path === "/panel/mensajes") return await panelMessagesPage();
    if (path === "/panel/resenas") return await panelReviewsPage();
    if (path === "/panel/productos") return await panelProductsPage();
    if (path === "/panel/servicios") return await panelServicesPage();
    if (path === "/panel/promos") return await panelPromosPage();
    if (path === "/panel/actividad") return await panelActivityPage();
    if (path === "/panel/mes") return await panelMonthPage();
    if (path === "/panel/cuenta") return await panelAccountPage();
    if (path === "/panel/pantalla") return await panelScreenPage();
    if (path === "/panel/fila") return await panelQueuePage();
    if (path === "/panel/membresias") return await panelClubPage();
    if (path === "/panel/presupuestos") return await panelQuotesPage();
    if (path === "/panel/fichaje") return await panelClockPage();
    if ((match = path.match(/^\/panel\/clientes\/(\d+)$/))) return await panelCustomerPage(Number(match[1]));
    if (path === "/negocios") return businessesPage();
    if ((match = path.match(/^\/turno\/([A-Za-z0-9_-]+)$/))) return await bookingPage(match[1]);
    if ((match = path.match(/^\/turno\/([A-Za-z0-9_-]+)\/comprobante$/))) return await receiptPage(match[1]);
    if ((match = path.match(/^\/pagar\/([A-Za-z0-9_-]+)$/))) return await payPage(match[1]);
    if ((match = path.match(new RegExp(`^(?:/embed)?/(${SLUG})/reservar/(\\d+)$`)))) return await bookPage(match[1], match[2]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/afiche$`)))) return await posterPage(match[1]);
    if (path === "/explorar") return await explorePage();
    if ((match = path.match(/^\/fila\/([A-Za-z0-9_-]+)$/))) return await queuePlacePage(match[1]);
    if ((match = path.match(/^\/presupuesto\/([A-Za-z0-9]+)$/))) return await quotePage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/fila$`)))) return await queueJoinPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/kiosco$`)))) return await kioskPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/regalar$`)))) return await giftBuyPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/bono/(\\d+)$`)))) return await packageBuyPage(match[1], match[2]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/precios$`)))) return await priceListPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/gift-card$`)))) return await giftCardPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/resenas$`)))) return await reviewsPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/privacidad$`)))) return await privacyPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/llegue$`)))) return await doorPage(match[1]);
    if ((match = path.match(new RegExp(`^/embed/(${SLUG})$`)))) return await businessPage(match[1]);
    if ((match = path.match(new RegExp(`^/(${SLUG})$`)))) return await businessPage(match[1]);
    show(el("h1", {}, t("No encontramos esta página")), el("p", {}, el("a", { href: "/" }, t("Ir al inicio"))));
  } catch (error) {
    failed(error);
  }
}

document.addEventListener("click", (event) => {
  const link = event.target.closest("a[href^='/']");
  if (link && !event.metaKey && !event.ctrlKey && !link.target) {
    event.preventDefault();
    go(link.getAttribute("href"));
  }
});
window.addEventListener("popstate", route);

// Installable, and it opens without a connection: the service worker keeps the page and the
// last bookings seen. Not inside other sites' pages.
let installPrompt = null;
if (!EMBED && "serviceWorker" in navigator) {
  navigator.serviceWorker.register("/sw.js").catch(() => { /* no service worker here */ });
}
window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  installPrompt = event;
  document.body.classList.add("can-install");
});
window.addEventListener("appinstalled", () => {
  installPrompt = null;
  document.body.classList.remove("can-install");
});
/** A card that installs the web as an app, shown only where the browser offers it. */
function installCard() {
  return el("div", { class: "card install" },
    el("div", { class: "row", style: "justify-content: space-between; flex-wrap: nowrap" },
      el("div", {}, el("strong", { class: "block" }, t("Tené tus turnos a mano")), el("span", { class: "small muted" }, t("Instalá Turnos en tu teléfono: abre al toque, también sin conexión."))),
      el("button", {
        type: "button", class: "btn", style: "width: auto; margin: 0",
        onclick: async () => {
          if (!installPrompt) return;
          installPrompt.prompt();
          await installPrompt.userChoice.catch(() => null);
          installPrompt = null;
          document.body.classList.remove("can-install");
        },
      }, t("Instalar"))));
}
const offline = () => {
  document.body.classList.toggle("offline", !navigator.onLine);
  if (!navigator.onLine) toast(t("Sin conexión: te mostramos lo último que guardaste."));
};
window.addEventListener("offline", offline);
window.addEventListener("online", () => { document.body.classList.remove("offline"); toast(t("Volvió la conexión.")); });

setUpHeader();
panelSearch();
route();
