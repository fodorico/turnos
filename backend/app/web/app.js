// The customers' booking web: find a business, book, pay the (simulated) deposit and manage the
// booking with its private link. Plain browser JavaScript against /api/public; no account needed.
// Everything a business or customer typed is shown with textContent, never as HTML.

const app = document.getElementById("app");
const toastBox = document.getElementById("toast");
const STORE = "turnos.bookings";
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
  },
};

function t(text, ...args) {
  const table = TRANSLATIONS[LANG];
  const shown = (table && table[text]) || text;
  return shown.replace(/\{(\d)\}/g, (_, index) => String(args[Number(index)]));
}

const ERRORS = {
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
  too_many_bookings: "Ya tenés el máximo de turnos que este negocio toma por persona. Esperá a que pase uno o escribile directamente.",
  day_full: "Ese día ya no quedan lugares para este servicio. Probá otro día.",
  day_not_offered: "Este servicio no se ofrece ese día. Probá otro.",
  new_customers_only: "Este servicio es solo para la primera visita. Elegí otro servicio.",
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

// How a payment was made, for the receipt.
const METHODS = { mock: "online", cash: "efectivo", transfer: "transferencia", card: "tarjeta", other: "otro medio" };

class ApiError extends Error {
  constructor(status, code) {
    super(code || `HTTP ${status}`);
    this.status = status;
    this.code = code;
  }
}

async function api(path, body) {
  const options = body === undefined
    ? {}
    : { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) };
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

function savedTheme() {
  try { return localStorage.getItem(THEME_KEY) || "auto"; } catch { return "auto"; }
}

/** The header's language and theme pickers, and its texts in the chosen language. */
function setUpHeader() {
  applyTheme(savedTheme());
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
  });
  header.append(el("div", { class: "prefs" }, language, theme));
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

function chips(items, selected, onPick) {
  return el("div", { class: "row" }, items.map(([value, label]) =>
    el("button", { type: "button", class: "chip", "aria-pressed": String(value === selected), onclick: () => onPick(value) }, label)));
}

function field(label, attrs) {
  const input = el(attrs.multiline ? "textarea" : "input", { ...attrs, multiline: undefined });
  return { node: el("label", {}, label, input), input };
}

function failed(error) {
  show(el("p", {}, message(error)), el("button", { class: "btn secondary", onclick: route }, t("Reintentar")));
}

// Pages

function homePage() {
  const slug = field(t("Link o nombre del negocio"), { placeholder: "peluqueria-dona-rosa", autocomplete: "off" });
  const token = field(t("O el link de tu turno"), { placeholder: "…/turno/…", autocomplete: "off" });
  show(
    el("h1", {}, t("Reservá tu turno")),
    el("p", { class: "muted" }, t("Pegá el link que te pasó el negocio, o el de un turno que ya reservaste.")),
    slug.node,
    el("button", {
      class: "btn",
      onclick: () => {
        const value = slug.input.value.trim().replace(/\/+$/, "").split("/").pop().toLowerCase();
        if (/^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$/.test(value)) go(`/${value}`);
        else toast("Ese link no parece de un negocio.");
      },
    }, t("Ver negocio")),
    token.node,
    el("button", {
      class: "btn secondary",
      onclick: () => {
        const text = token.input.value.trim();
        const value = text.includes("/turno/") ? text.split("/turno/")[1].split(/[?#/]/)[0] : text;
        if (/^[A-Za-z0-9_-]{16,}$/.test(value)) go(`/turno/${value}`);
        else toast("Ese link no parece de un turno.");
      },
    }, t("Ver mi turno")),
  );
}

async function myBookingsPage() {
  const tokens = savedTokens();
  if (!tokens.length) {
    show(el("h1", {}, t("Mis turnos")), el("p", { class: "muted" }, t("Los turnos que reserves desde este navegador van a aparecer acá.")));
    return;
  }
  const cards = await Promise.all(tokens.map(async (token) => {
    try {
      const booking = await api(`/api/public/bookings/${encodeURIComponent(token)}`);
      return el("button", { class: "card", onclick: () => go(`/turno/${token}`) },
        el("strong", {}, `${booking.service_name} · ${booking.business_name}`),
        el("div", { class: "small" }, new Date(booking.starts_at).toLocaleString(LOCALE, { dateStyle: "short", timeStyle: "short" })),
        el("span", { class: "status" }, t(STATUS[booking.status] || booking.status)));
    } catch {
      return null;
    }
  }));
  show(el("h1", {}, t("Mis turnos")), cards.filter(Boolean));
}

async function businessPage(slug) {
  const business = await api(`/api/public/businesses/${encodeURIComponent(slug)}`);
  document.title = `${business.name} · Turnos`;
  const contact = el("div", { class: "row" },
    business.whatsapp && el("a", { class: "chip", href: `https://wa.me/${business.whatsapp.replace(/\D/g, "")}`, target: "_blank", rel: "noopener" }, "WhatsApp"),
    business.phone && el("a", { class: "chip", href: `tel:${business.phone.replace(/[^\d+]/g, "")}` }, t("Llamar")),
    business.instagram && el("a", { class: "chip", href: `https://instagram.com/${encodeURIComponent(business.instagram.replace(/^@/, ""))}`, target: "_blank", rel: "noopener" }, "Instagram"));
  show(
    el("h1", {}, business.name),
    business.announcement && el("p", { class: "notice announcement" }, business.announcement),
    business.description && el("p", {}, business.description),
    business.address && el("p", { class: "muted" }, business.address,
      " · ", el("a", { href: mapsUrl(business.address), target: "_blank", rel: "noopener" }, t("Ver en el mapa"))),
    contact,
    business.opening_hours && business.opening_hours.length > 0 && openingHours(business.opening_hours),
    !EMBED && el("div", { class: "row no-print" },
      el("button", { type: "button", class: "chip", onclick: () => share(business.name, `${location.origin}/${slug}`) }, t("Compartir")),
      el("a", { class: "chip", href: `/${slug}/afiche` }, t("Afiche con QR"))),
    business.rating_average !== null && business.rating_average !== undefined &&
      el("p", {}, stars(business.rating_average), ` ${business.rating_average.toLocaleString(LOCALE, { maximumFractionDigits: 1 })} ${t("({0} reseñas)", business.rating_count)}`),
    business.requires_approval && el("p", { class: "notice small" }, t("El negocio confirma cada pedido de turno antes de que quede reservado.")),
    business.loyalty_visits > 0 && el("p", { class: "notice small" },
      (business.loyalty_reward ? t("Tarjeta de fidelidad: cada {0} visitas, {1}.", business.loyalty_visits, business.loyalty_reward) : t("Tarjeta de fidelidad: cada {0} visitas tenés un premio.", business.loyalty_visits))),
    el("h2", {}, t("Servicios")),
    business.services.length === 0 && el("p", { class: "muted" }, t("Este negocio todavía no tiene servicios para reservar.")),
    groupByCategory(business.services).map(([category, services]) => [
      category && el("h3", { class: "category" }, category),
      ...services.map((service) => el("button", { class: "card", onclick: () => go(`${base(slug)}/reservar/${service.id}`) },
      el("strong", {}, service.name),
      service.description && el("div", { class: "small muted" }, service.description),
      service.capacity > 1 && el("div", { class: "small" }, t("Clase grupal, hasta {0} personas", service.capacity)),
      service.new_customers_only && el("div", { class: "small" }, t("Solo para la primera visita")),
      el("div", { class: "small" }, `${service.duration_minutes} min · ${priceLabel(service, business.currency)}${service.capacity > 1 ? t(" por persona") : ""}`
        + (service.deposit_minor > 0 ? t(" · seña {0}", money(service.deposit_minor, business.currency)) : t(" · sin seña"))))),
    ]).flat(),
    el("p", { class: "small muted" }, t("Podés cancelar o cambiar tu turno hasta {0} h antes.", business.cancel_until_hours)),
    business.reviews.length > 0 && el("h2", {}, t("Reseñas")),
    business.reviews.map((review) => el("div", { class: "card" },
      el("div", {}, stars(review.rating), ` ${review.first_name}`),
      review.comment && el("div", { class: "small" }, review.comment),
      review.reply && el("div", { class: "small reply" }, el("strong", {}, t("Respuesta de {0}:", business.name)), " ", review.reply))),
  );
}

// The service's price; "desde" when it's where the price starts.
function priceLabel(service, currency) {
  const amount = money(service.price_minor, currency);
  return service.price_from ? t("desde {0}", amount) : amount;
}

// A map search for the business's address, to open in the maps app or the browser.
function mapsUrl(address) {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(address)}`;
}

// When the business attends, Monday to Sunday; a day with no hours reads closed.
function openingHours(ranges) {
  const hm = (value) => value.slice(0, 5);
  return el("details", { class: "hours" },
    el("summary", {}, t("Horario de atención")),
    el("ul", { class: "small" }, [0, 1, 2, 3, 4, 5, 6].map((day) => {
      const own = ranges.filter((r) => r.weekday === day);
      return el("li", {}, el("strong", {}, weekdayNames([day])), ": ",
        own.length ? own.map((r) => t("{0} a {1}", hm(r.starts), hm(r.ends))).join(", ") : t("Cerrado"));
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

function slotPicker(business, service, onPick, { initialDay, seats = 1, extraIds = () => [] } = {}) {
  const howMany = () => (typeof seats === "function" ? seats() : seats);
  const zone = business.timezone;
  // The service's own days ahead, when it has them, or the business's.
  const ahead = service.max_days_ahead ?? business.max_days_ahead;
  const days = nextDays(zone, Math.min(ahead + 1, 30));
  const state = { day: initialDay || days[0], resource: null };
  const box = el("div");
  const resources = service.resources.length > 1
    ? el("div", {}) : null;
  // Only the latest search draws: an earlier one that answers late is dropped.
  let searches = 0;
  async function render() {
    const search = ++searches;
    if (resources) {
      // The professional chosen, with their few words when they have them.
      const chosen = service.resources.find((r) => r.id === state.resource);
      resources.replaceChildren(...[el("label", {}, t("¿Con quién?")),
        chips([[null, t("Cualquiera")], ...service.resources.map((r) => [r.id, r.price_minor !== null && r.price_minor !== undefined ? `${r.name} · ${money(r.price_minor, business.currency)}` : r.name])], state.resource, (value) => { state.resource = value; onPick(null); render(); }),
        chosen && chosen.bio ? el("p", { class: "small muted bio" }, chosen.bio) : null].filter(Boolean));
    }
    const dayChips = chips(days.map((day) => [day, dayLabel(day)]), state.day, (value) => { state.day = value; onPick(null); render(); });
    box.replaceChildren(dayChips, el("p", { class: "muted small" }, t("Buscando horarios…")));
    const query = new URLSearchParams({ service_id: service.id, day: state.day });
    if (state.resource !== null) query.set("resource_id", state.resource);
    if (howMany() > 1) query.set("seats", howMany());
    extraIds().forEach((id) => query.append("extra_ids", id));
    try {
      const { slots } = await api(`/api/public/businesses/${encodeURIComponent(business.slug)}/availability?${query}`);
      if (search !== searches) return;
      if (!slots.length) {
        box.replaceChildren(dayChips, el("p", { class: "muted" }, t("No hay horarios libres ese día.")));
        onPick(null, { empty: true, day: state.day });
        return;
      }
      let selected = null;
      // With price rules, each time says what it costs.
      const label = (slot) => clock(slot.starts_at, zone)
        + (slot.seats_left !== null && slot.seats_left !== undefined ? (slot.seats_left === 1 ? t(" · 1 lugar") : t(" · {0} lugares", slot.seats_left)) : "")
        + ((service.has_price_rules || ownPrices(service)) && slot.price_minor !== null && slot.price_minor !== undefined ? ` · ${money(slot.price_minor, business.currency)}` : "");
      const slotRow = () => chips(slots.map((slot) => [slot.starts_at, label(slot)]), selected, (value) => {
        selected = value;
        box.lastChild.replaceWith(slotRow());
        onPick({ starts_at: value, resource_id: state.resource }, { day: state.day });
      });
      box.replaceChildren(dayChips, slotRow());
      onPick(null, { day: state.day });
    } catch (error) {
      if (search === searches) box.replaceChildren(dayChips, el("p", {}, message(error)));
    }
  }
  render();
  const node = el("div", {}, resources, box);
  node.refresh = () => { onPick(null); render(); };
  return node;
}

async function bookPage(slug, serviceId) {
  const business = await api(`/api/public/businesses/${encodeURIComponent(slug)}`);
  const service = business.services.find((item) => String(item.id) === String(serviceId));
  if (!service) throw new ApiError(404, "business_not_found");
  let picked = null;
  let emptyDay = null;
  const name = field(t("Nombre y apellido"), { autocomplete: "name", required: true });
  const phone = field(t("Teléfono"), { type: "tel", autocomplete: "tel", inputmode: "tel", required: true });
  const email = field(t("Email (opcional)"), { type: "email", autocomplete: "email" });
  const note = field(t("Nota para el negocio (opcional)"), { multiline: true, maxlength: 500 });
  const questions = service.questions.map((question) =>
    field(question.required ? `${question.label} *` : question.label, { maxlength: 500, required: question.required }));
  const coupon = field(t("Cupón de descuento"), { autocomplete: "off", maxlength: 30 });
  const gift = field(t("Código de gift card"), { autocomplete: "off", maxlength: 30 });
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
    Array.from({ length: Math.min(service.capacity, 10) }, (_, i) => el("option", { value: String(i + 1) }, i === 0 ? t("1 persona") : t("{0} personas", i + 1))));
  const seats = () => (isClass ? Number(seatsBox.value) : 1);
  const total = el("p", { class: "small", hidden: true, "aria-live": "polite" });
  const apply = el("button", { class: "btn secondary", type: "button" }, t("Aplicar"));
  // Extras the customer can add: each adds to the price and maybe to the time.
  const addOns = (service.extras || []).map((extra) => ({
    extra,
    box: el("input", { type: "checkbox", value: String(extra.id) }),
  }));
  const extraIds = () => addOns.filter((item) => item.box.checked).map((item) => item.extra.id);
  // Only the latest quote draws: one that answers late is dropped.
  let quotes = 0;
  const refreshQuote = async () => {
    const asked = ++quotes;
    const given = codes();
    const timed = (service.has_price_rules || ownPrices(service)) && picked;
    if (!given.coupon_code && !given.gift_card_code && seats() === 1 && !extraIds().length && !timed && !payAll.checked) {
      summary.hidden = true;
      total.hidden = true;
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
      });
      if (asked !== quotes) return;
      if (!given.coupon_code && !given.gift_card_code) {
        total.textContent = t("Total {0}", money(quote.price_minor, business.currency)) + (seats() > 1 ? t(" para {0} personas", seats()) : "")
          + (quote.rule_name ? ` (${quote.rule_name})` : "")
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
  const extras = el("details", { class: "extras" },
    el("summary", {}, t("¿Tenés un cupón, gift card o bono?")),
    coupon.node, gift.node,
    el("label", { class: "check" }, usePackage, t(" Usar una sesión de mi bono")),
    apply, summary);
  const submit = el("button", { class: "btn", type: "submit", disabled: true }, t("Reservar"));
  const waitlist = el("button", { class: "btn secondary", type: "button", hidden: true }, t("Avisame si se libera un horario"));
  const promos = el("input", { type: "checkbox" });
  const policy = el("input", { type: "checkbox", id: "accept-policy" });
  const customer = () => ({
    full_name: name.input.value.trim(),
    phone: phone.input.value.trim(),
    ...(email.input.value.trim() ? { email: email.input.value.trim() } : {}),
    ...(promos.checked ? { accepts_marketing: true } : {}),
  });
  const ready = () => customer().full_name && customer().phone.replace(/\D/g, "").length >= 6;
  const answered = () => service.questions.every((q, i) => !q.required || questions[i].input.value.trim());
  const update = () => {
    submit.disabled = !(picked && ready() && answered() && (!business.booking_policy || policy.checked));
    waitlist.hidden = !emptyDay;
    waitlist.disabled = !ready();
  };
  const picker = slotPicker(business, service, (slot, info = {}) => {
    picked = slot;
    emptyDay = info.empty ? info.day : null;
    update();
    if ((service.has_price_rules || ownPrices(service)) && slot) refreshQuote();
  }, { seats, extraIds });
  addOns.forEach(({ box }) => box.addEventListener("change", () => {
    picker.refresh();
    refreshQuote();
  }));
  seatsBox.addEventListener("change", () => {
    picker.refresh();
    refreshQuote();
  });
  waitlist.addEventListener("click", async () => {
    try {
      await api(`/api/public/businesses/${encodeURIComponent(slug)}/waitlist`, { service_id: service.id, day: emptyDay, customer: customer() });
      toast(t("Listo, te avisamos si se libera un horario de {0} el {1}.", service.name, dayLabel(emptyDay)));
    } catch (error) {
      toast(message(error));
    }
  });
  const form = el("form", {
    onsubmit: async (event) => {
      event.preventDefault();
      if (!picked) return;
      submit.disabled = true;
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
        });
        saveToken(created.manage_token);
        if (EMBED) embedDone(created, business);
        else if (created.checkout_url) location.assign(created.checkout_url);
        else go(`/turno/${created.manage_token}`);
      } catch (error) {
        toast(message(error));
        update();
      }
    },
    oninput: update,
  },
    el("h2", {}, t("Tus datos")),
    name.node, phone.node, email.node, note.node,
    questions.map((q) => q.node),
    el("label", { class: "check small" }, promos, t(" Quiero recibir novedades y promociones de {0}", business.name)),
    canPayAll && el("label", { class: "check" }, payAll, t(" Pagar el total ahora")),
    extras,
    business.booking_policy && el("div", { class: "notice small" },
      el("strong", {}, t("Política de {0}", business.name)),
      el("p", { class: "pre" }, business.booking_policy),
      el("label", { class: "check" }, policy, t(" Leí y acepto la política del negocio"))),
    business.requires_approval
      ? el("p", { class: "small muted" }, t("El negocio tiene que aceptar tu pedido. Te avisamos cuando lo haga."))
      : service.deposit_minor > 0 && el("p", { class: "small muted" }, t("Para confirmar el turno pagás una seña de {0}. Te guardamos el horario mientras pagás.", money(service.deposit_minor, business.currency))),
    submit, waitlist);
  show(
    el("p", {}, el("a", { href: base(slug) }, `← ${business.name}`)),
    el("h1", {}, service.name),
    el("p", { class: "muted" }, `${service.duration_minutes} min · ${priceLabel(service, business.currency)}${isClass ? t(" por persona") : ""}`),
    service.cancel_until_hours !== null && service.cancel_until_hours !== undefined &&
      el("p", { class: "small muted cancel-rule" }, t("Este servicio se cancela o cambia hasta {0} h antes.", service.cancel_until_hours)),
    isClass && el("h2", {}, t("¿Cuántas personas?")),
    isClass && seatsBox,
    addOns.length > 0 && el("h2", {}, t("¿Querés agregar algo?")),
    addOns.length > 0 && el("div", { class: "stack" }, addOns.map(({ extra, box }) =>
      el("label", { class: "check" }, box,
        ` ${extra.name} · +${money(extra.price_minor, business.currency)}${extra.minutes ? ` · +${extra.minutes} min` : ""}`))),
    total,
    service.has_price_rules && el("p", { class: "small muted" }, t("El precio cambia según el horario.")),
    service.customer_note && el("p", { class: "notice small customer-note" }, t("Antes de venir: {0}", service.customer_note)),
    service.weekdays && service.weekdays.length > 0 && el("p", { class: "small muted" }, t("Se reserva online: {0}.", weekdayNames(service.weekdays))),
    el("h2", {}, t("¿Cuándo?")),
    picker,
    form,
  );
}

async function bookingPage(token) {
  const booking = await api(`/api/public/bookings/${encodeURIComponent(token)}`);
  const business = await api(`/api/public/businesses/${encodeURIComponent(booking.business_slug)}`);
  saveToken(token);
  const zone = business.timezone;
  const reload = () => bookingPage(token).catch(failed);
  const act = (path, body) => async () => {
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/${path}`, body);
      await reload();
    } catch (error) {
      toast(message(error));
    }
  };
  const parts = [
    el("h1", {}, booking.business_name),
    el("div", { class: "card" },
      el("strong", {}, booking.service_name),
      el("div", {}, `${when(booking.starts_at, zone)} · ${booking.resource_name}`),
      el("div", { class: "small muted" }, booking.customer_name + (booking.seats > 1 ? t(" · {0} personas", booking.seats) : "")),
      el("p", {}, el("span", { class: "status", "data-status": booking.status }, t(STATUS[booking.status] || booking.status))),
      booking.deposit_minor > 0 && el("div", { class: "small" },
        t("Seña {0}", money(booking.deposit_minor, booking.currency)) + (booking.deposit_paid ? t(" · pagada") : "")),
      (booking.extras || []).length > 0 && el("div", { class: "small" },
        t("Con {0}", booking.extras.map((extra) => extra.name).join(", "))),
      el("div", { class: "small" }, t("Precio {0}", money(booking.price_minor, booking.currency))),
      booking.discount_minor > 0 && el("div", { class: "small" }, t("Descuento {0}", money(booking.discount_minor, booking.currency))),
      booking.gift_card_minor > 0 && el("div", { class: "small" }, t("Pagado con gift card {0}", money(booking.gift_card_minor, booking.currency))),
      booking.paid_with_package && el("div", { class: "small" }, t("Usaste una sesión de tu bono")),
      booking.loyalty_visits > 0 && el("div", { class: "small" },
        booking.loyalty_stamps >= booking.loyalty_visits
          ? t("¡Completaste tu tarjeta de fidelidad!") + (booking.loyalty_reward ? t(" Tu premio: {0}.", booking.loyalty_reward) : "")
          : t("Tarjeta de fidelidad: {0} de {1} visitas", booking.loyalty_stamps, booking.loyalty_visits)),
      booking.refund_due && el("div", { class: "small" }, t("El negocio te tiene que devolver la seña.")),
    ),
  ];
  if (booking.status === "pending_deposit" && !booking.deposit_paid) {
    if (booking.hold_expires_at) parts.push(el("p", { class: "small" }, t("Te guardamos el horario hasta las {0}.", clock(booking.hold_expires_at, zone))));
    parts.push(el("button", {
      class: "btn",
      onclick: async () => {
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
    parts.push(el("p", { class: "small" }, t("Falta pagar {0}.", money(booking.rest_due_minor, booking.currency))));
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
  if (booking.customer_note && ["confirmed", "pending_deposit", "pending_approval"].includes(booking.status)) parts.push(el("p", { class: "notice small customer-note" }, t("Antes de venir: {0}", booking.customer_note)));
  if (booking.status === "cancelled" && booking.cancel_reason) parts.push(el("p", { class: "small muted" }, t("Motivo: {0}", booking.cancel_reason)));
  if (booking.status === "confirmed") {
    parts.push(booking.attendance_confirmed_at
      ? el("p", { class: "notice" }, t("Confirmaste que venís. ¡Te esperamos!"))
      : el("button", { class: "btn", onclick: act("attend", {}) }, t("Confirmar que voy")));
  }
  if (booking.status === "completed") parts.push(reviewBox(token, booking.review_rating, reload));
  if (["confirmed", "pending_deposit", "pending_approval"].includes(booking.status)) {
    parts.push(calendarLinks(token, booking, business));
    if (business.address) {
      parts.push(el("p", { class: "small" }, business.address, " · ",
        el("a", { class: "directions", href: mapsUrl(business.address), target: "_blank", rel: "noopener" }, t("Cómo llegar"))));
    }
  }
  parts.push(el("p", {}, el("a", { href: `/turno/${token}/comprobante` }, t("Ver comprobante"))));
  if (booking.can_change) {
    parts.push(
      el("p", { class: "small muted" }, t("Podés cambiarlo o cancelarlo hasta el {0}.", when(booking.change_until, zone))),
      el("button", { class: "btn secondary", onclick: () => movePage(token, booking, business) }, t("Cambiar día u hora")),
      el("button", {
        class: "btn danger",
        onclick: () => {
          const warning = booking.deposit_paid ? t(" El negocio te devuelve la seña.") : "";
          if (!confirm(t("¿Cancelar tu turno de {0}?", booking.service_name) + warning)) return;
          const reason = (prompt(t("Si querés, contale al negocio por qué cancelás.")) || "").trim().slice(0, 200);
          act("cancel", reason ? { reason } : {})();
        },
      }, t("Cancelar turno")),
    );
  }
  parts.push(
    el("button", { class: "btn secondary", onclick: reload }, t("Actualizar")),
    el("p", { class: "small muted" }, t("Guardá este link: con él ves, cambiás o cancelás tu turno.")),
    el("p", {}, el("a", { href: `/${booking.business_slug}` }, t("Ver {0}", booking.business_name))),
  );
  show(...parts);
}

function reviewBox(token, given, done) {
  if (given) return el("p", { class: "notice" }, t("Tu reseña: "), stars(given), t(". ¡Gracias!"));
  let rating = 0;
  const comment = field(t("Comentario (opcional)"), { multiline: true, maxlength: 500 });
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
      await api(`/api/public/bookings/${encodeURIComponent(token)}/review`, { rating, comment: comment.input.value.trim() });
      await done();
    } catch (error) {
      toast(message(error));
    }
  });
  return el("div", { class: "card" }, el("h2", {}, t("¿Cómo te fue?")), row, comment.node, send);
}

/** In the widget the booking pages can't be framed: show the result with links that open a tab. */
function embedDone(created, business) {
  const manage = `${location.origin}/turno/${created.manage_token}`;
  show(
    el("h1", {}, t("¡Listo!")),
    el("div", { class: "card" },
      el("strong", {}, created.service_name),
      el("div", {}, when(created.starts_at, business.timezone)),
      el("p", {}, el("span", { class: "status" }, t(STATUS[created.status] || created.status)))),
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
    el("a", { class: "chip", href: `/api/public/bookings/${encodeURIComponent(token)}/calendar.ics`, download: "turno.ics", target: "_self" }, t("Agregar a mi calendario")),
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
      el("h2", {}, t("Comprobante {0}", r.number)),
      el("p", { class: "small" }, `${r.customer_name} · ${r.customer_phone}`),
      el("p", {}, t("{0} con {1}", r.service_name, r.resource_name), el("br"), when(r.starts_at, r.timezone)
        + (r.seats > 1 ? t(" · {0} personas", r.seats) : "")),
      el("p", {}, el("span", { class: "status", "data-status": r.status }, t(STATUS[r.status] || r.status))),
      el("table", { class: "lines" },
        el("tbody", {},
          r.lines.map((line) => row(lineLabel(line.label), line.amount_minor)),
          row(t("Total"), r.price_minor, true),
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
    toast("Este servicio ya no se puede reservar online. Escribile al negocio.");
    return;
  }
  let picked = null;
  const save = el("button", { class: "btn", disabled: true }, t("Pasar el turno a este horario"));
  save.addEventListener("click", async () => {
    if (!picked) return;
    try {
      await api(`/api/public/bookings/${encodeURIComponent(token)}/move`, {
        starts_at: picked.starts_at,
        ...(picked.resource_id !== null && picked.resource_id !== undefined ? { resource_id: picked.resource_id } : {}),
      });
      toast("Listo, cambiamos tu turno.");
      bookingPage(token).catch(failed);
    } catch (error) {
      toast(message(error));
    }
  });
  show(
    el("h1", {}, t("Cambiar turno")),
    el("p", { class: "muted" }, t("{0} · ahora: {1}", booking.service_name, when(booking.starts_at, business.timezone))),
    slotPicker(business, service, (slot) => { picked = slot; save.disabled = !slot; }, { seats: booking.seats || 1 }),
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

const SLUG = "[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])";

async function route() {
  const path = decodeURIComponent(location.pathname).replace(/\/+$/, "") || "/";
  let match;
  try {
    if (path === "/") return homePage();
    if (path === "/mis-turnos") return await myBookingsPage();
    if ((match = path.match(/^\/turno\/([A-Za-z0-9_-]+)$/))) return await bookingPage(match[1]);
    if ((match = path.match(/^\/turno\/([A-Za-z0-9_-]+)\/comprobante$/))) return await receiptPage(match[1]);
    if ((match = path.match(/^\/pagar\/([A-Za-z0-9_-]+)$/))) return await payPage(match[1]);
    if ((match = path.match(new RegExp(`^(?:/embed)?/(${SLUG})/reservar/(\\d+)$`)))) return await bookPage(match[1], match[2]);
    if ((match = path.match(new RegExp(`^/(${SLUG})/afiche$`)))) return await posterPage(match[1]);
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
setUpHeader();
route();
