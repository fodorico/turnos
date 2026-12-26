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
  not_completed: "Vas a poder dejar tu reseña después del turno.",
  already_reviewed: "Ya dejaste una reseña para este turno.",
  payment_not_found: "No encontramos ese pago.",
  invalid_coupon: "Ese cupón no existe, venció o no sirve para este servicio.",
  invalid_gift_card: "Esa gift card no existe, venció o no tiene saldo.",
  no_package: "No encontramos un bono con sesiones para este servicio a tu teléfono. Revisá el número.",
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
    if (error.code === "unreachable") return "No se pudo conectar. Revisá tu conexión.";
    if (ERRORS[error.code]) return ERRORS[error.code];
    if (error.status === 422) return "Revisá los datos: hay alguno que no es válido.";
  }
  return "Algo salió mal. Probá de nuevo.";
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
}

function go(path) {
  history.pushState(null, "", path);
  route();
}

function money(minor, currency) {
  return new Intl.NumberFormat("es-AR", { style: "currency", currency, maximumFractionDigits: 0 }).format(minor / 100);
}

function when(iso, timeZone) {
  return new Intl.DateTimeFormat("es-AR", {
    timeZone, weekday: "short", day: "numeric", month: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).format(new Date(iso));
}

function clock(iso, timeZone) {
  return new Intl.DateTimeFormat("es-AR", { timeZone, hour: "2-digit", minute: "2-digit", hourCycle: "h23" }).format(new Date(iso));
}

/** The calendar day of `date` in the business's time zone, as YYYY-MM-DD. */
function localDay(date, timeZone) {
  return new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(date);
}

function dayLabel(isoDay) {
  const [y, m, d] = isoDay.split("-").map(Number);
  return new Intl.DateTimeFormat("es-AR", { timeZone: "UTC", weekday: "short", day: "numeric", month: "numeric" })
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
  return el("span", { class: "stars", "aria-label": `${full} de 5` }, "★".repeat(full) + "☆".repeat(5 - full));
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
  show(el("p", {}, message(error)), el("button", { class: "btn secondary", onclick: route }, "Reintentar"));
}

// Pages

function homePage() {
  const slug = field("Link o nombre del negocio", { placeholder: "peluqueria-dona-rosa", autocomplete: "off" });
  const token = field("O el link de tu turno", { placeholder: "…/turno/…", autocomplete: "off" });
  show(
    el("h1", {}, "Reservá tu turno"),
    el("p", { class: "muted" }, "Pegá el link que te pasó el negocio, o el de un turno que ya reservaste."),
    slug.node,
    el("button", {
      class: "btn",
      onclick: () => {
        const value = slug.input.value.trim().replace(/\/+$/, "").split("/").pop().toLowerCase();
        if (/^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$/.test(value)) go(`/${value}`);
        else toast("Ese link no parece de un negocio.");
      },
    }, "Ver negocio"),
    token.node,
    el("button", {
      class: "btn secondary",
      onclick: () => {
        const text = token.input.value.trim();
        const value = text.includes("/turno/") ? text.split("/turno/")[1].split(/[?#/]/)[0] : text;
        if (/^[A-Za-z0-9_-]{16,}$/.test(value)) go(`/turno/${value}`);
        else toast("Ese link no parece de un turno.");
      },
    }, "Ver mi turno"),
  );
}

async function myBookingsPage() {
  const tokens = savedTokens();
  if (!tokens.length) {
    show(el("h1", {}, "Mis turnos"), el("p", { class: "muted" }, "Los turnos que reserves desde este navegador van a aparecer acá."));
    return;
  }
  const cards = await Promise.all(tokens.map(async (token) => {
    try {
      const booking = await api(`/api/public/bookings/${encodeURIComponent(token)}`);
      return el("button", { class: "card", onclick: () => go(`/turno/${token}`) },
        el("strong", {}, `${booking.service_name} · ${booking.business_name}`),
        el("div", { class: "small" }, new Date(booking.starts_at).toLocaleString("es-AR", { dateStyle: "short", timeStyle: "short" })),
        el("span", { class: "status" }, STATUS[booking.status] || booking.status));
    } catch {
      return null;
    }
  }));
  show(el("h1", {}, "Mis turnos"), cards.filter(Boolean));
}

async function businessPage(slug) {
  const business = await api(`/api/public/businesses/${encodeURIComponent(slug)}`);
  document.title = `${business.name} · Turnos`;
  const contact = el("div", { class: "row" },
    business.whatsapp && el("a", { class: "chip", href: `https://wa.me/${business.whatsapp.replace(/\D/g, "")}`, target: "_blank", rel: "noopener" }, "WhatsApp"),
    business.phone && el("a", { class: "chip", href: `tel:${business.phone.replace(/[^\d+]/g, "")}` }, "Llamar"),
    business.instagram && el("a", { class: "chip", href: `https://instagram.com/${encodeURIComponent(business.instagram.replace(/^@/, ""))}`, target: "_blank", rel: "noopener" }, "Instagram"));
  show(
    el("h1", {}, business.name),
    business.description && el("p", {}, business.description),
    business.address && el("p", { class: "muted" }, business.address,
      " · ", el("a", { href: `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(business.address)}`, target: "_blank", rel: "noopener" }, "Ver en el mapa")),
    contact,
    !EMBED && el("div", { class: "row no-print" },
      el("button", { type: "button", class: "chip", onclick: () => share(business.name, `${location.origin}/${slug}`) }, "Compartir"),
      el("a", { class: "chip", href: `/${slug}/afiche` }, "Afiche con QR")),
    business.rating_average !== null && business.rating_average !== undefined &&
      el("p", {}, stars(business.rating_average), ` ${business.rating_average.toFixed(1).replace(".", ",")} (${business.rating_count} reseñas)`),
    business.requires_approval && el("p", { class: "notice small" }, "El negocio confirma cada pedido de turno antes de que quede reservado."),
    business.loyalty_visits > 0 && el("p", { class: "notice small" },
      `Tarjeta de fidelidad: cada ${business.loyalty_visits} visitas${business.loyalty_reward ? `, ${business.loyalty_reward}` : " tenés un premio"}.`),
    el("h2", {}, "Servicios"),
    business.services.length === 0 && el("p", { class: "muted" }, "Este negocio todavía no tiene servicios para reservar."),
    business.services.map((service) => el("button", { class: "card", onclick: () => go(`${base(slug)}/reservar/${service.id}`) },
      el("strong", {}, service.name),
      service.description && el("div", { class: "small muted" }, service.description),
      service.capacity > 1 && el("div", { class: "small" }, `Clase grupal, hasta ${service.capacity} personas`),
      el("div", { class: "small" }, `${service.duration_minutes} min · ${money(service.price_minor, business.currency)}${service.capacity > 1 ? " por persona" : ""}`
        + (service.deposit_minor > 0 ? ` · seña ${money(service.deposit_minor, business.currency)}` : " · sin seña")))),
    el("p", { class: "small muted" }, `Podés cancelar o cambiar tu turno hasta ${business.cancel_until_hours} h antes.`),
    business.reviews.length > 0 && el("h2", {}, "Reseñas"),
    business.reviews.map((review) => el("div", { class: "card" },
      el("div", {}, stars(review.rating), ` ${review.first_name}`),
      review.comment && el("div", { class: "small" }, review.comment))),
  );
}

/** Free times for a service: day chips, then the slots of the chosen day. */
// For a group class, `seats` says for how many people to look (a number or a function).
// `extraIds` (a function) gives the extras chosen: those with minutes need a longer time.
function slotPicker(business, service, onPick, { initialDay, seats = 1, extraIds = () => [] } = {}) {
  const howMany = () => (typeof seats === "function" ? seats() : seats);
  const zone = business.timezone;
  const days = nextDays(zone, Math.min(business.max_days_ahead + 1, 30));
  const state = { day: initialDay || days[0], resource: null };
  const box = el("div");
  const resources = service.resources.length > 1
    ? el("div", {}) : null;
  // Only the latest search draws: an earlier one that answers late is dropped.
  let searches = 0;
  async function render() {
    const search = ++searches;
    if (resources) {
      resources.replaceChildren(el("label", {}, "¿Con quién?"),
        chips([[null, "Cualquiera"], ...service.resources.map((r) => [r.id, r.name])], state.resource, (value) => { state.resource = value; onPick(null); render(); }));
    }
    const dayChips = chips(days.map((day) => [day, dayLabel(day)]), state.day, (value) => { state.day = value; onPick(null); render(); });
    box.replaceChildren(dayChips, el("p", { class: "muted small" }, "Buscando horarios…"));
    const query = new URLSearchParams({ service_id: service.id, day: state.day });
    if (state.resource !== null) query.set("resource_id", state.resource);
    if (howMany() > 1) query.set("seats", howMany());
    extraIds().forEach((id) => query.append("extra_ids", id));
    try {
      const { slots } = await api(`/api/public/businesses/${encodeURIComponent(business.slug)}/availability?${query}`);
      if (search !== searches) return;
      if (!slots.length) {
        box.replaceChildren(dayChips, el("p", { class: "muted" }, "No hay horarios libres ese día."));
        onPick(null, { empty: true, day: state.day });
        return;
      }
      let selected = null;
      // With price rules, each time says what it costs.
      const label = (slot) => clock(slot.starts_at, zone)
        + (slot.seats_left !== null && slot.seats_left !== undefined ? ` · ${slot.seats_left} ${slot.seats_left === 1 ? "lugar" : "lugares"}` : "")
        + (service.has_price_rules && slot.price_minor !== null && slot.price_minor !== undefined ? ` · ${money(slot.price_minor, business.currency)}` : "");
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
  const name = field("Nombre y apellido", { autocomplete: "name", required: true });
  const phone = field("Teléfono", { type: "tel", autocomplete: "tel", inputmode: "tel", required: true });
  const email = field("Email (opcional)", { type: "email", autocomplete: "email" });
  const note = field("Nota para el negocio (opcional)", { multiline: true, maxlength: 500 });
  const questions = service.questions.map((question) =>
    field(question.required ? `${question.label} *` : question.label, { maxlength: 500, required: question.required }));
  const coupon = field("Cupón de descuento", { autocomplete: "off", maxlength: 30 });
  const gift = field("Código de gift card", { autocomplete: "off", maxlength: 30 });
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
  const seatsBox = el("select", { "aria-label": "Personas" },
    Array.from({ length: Math.min(service.capacity, 10) }, (_, i) => el("option", { value: String(i + 1) }, i === 0 ? "1 persona" : `${i + 1} personas`)));
  const seats = () => (isClass ? Number(seatsBox.value) : 1);
  const total = el("p", { class: "small", hidden: true, "aria-live": "polite" });
  const apply = el("button", { class: "btn secondary", type: "button" }, "Aplicar");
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
    const timed = service.has_price_rules && picked;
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
        ...(payAll.checked ? { pay_in_full: true } : {}),
      });
      if (asked !== quotes) return;
      if (!given.coupon_code && !given.gift_card_code) {
        total.textContent = `Total ${money(quote.price_minor, business.currency)}${seats() > 1 ? ` para ${seats()} personas` : ""}`
          + (quote.rule_name ? ` (${quote.rule_name})` : "")
          + (quote.extra_minutes ? ` · ${service.duration_minutes + quote.extra_minutes} min` : "")
          + (quote.deposit_minor ? ` · ${payAll.checked ? "pagás ahora" : "seña"} ${money(quote.deposit_minor, business.currency)}` : "");
        total.hidden = false;
        summary.hidden = true;
        return;
      }
      total.hidden = true;
      const cur = business.currency;
      const lines = [`Precio ${money(quote.price_minor, cur)}`];
      if (quote.discount_minor) lines.push(`descuento ${money(quote.discount_minor, cur)}`);
      if (quote.deposit_minor) lines.push(`seña ${money(quote.deposit_minor, cur)}`);
      if (quote.gift_card_minor) lines.push(`la gift card paga ${money(quote.gift_card_minor, cur)}`);
      lines.push(quote.to_pay_minor ? `pagás ahora ${money(quote.to_pay_minor, cur)}` : "no pagás nada ahora");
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
    el("summary", {}, "¿Tenés un cupón, gift card o bono?"),
    coupon.node, gift.node,
    el("label", { class: "check" }, usePackage, " Usar una sesión de mi bono"),
    apply, summary);
  const submit = el("button", { class: "btn", type: "submit", disabled: true }, "Reservar");
  const waitlist = el("button", { class: "btn secondary", type: "button", hidden: true }, "Avisame si se libera un horario");
  const promos = el("input", { type: "checkbox" });
  const customer = () => ({
    full_name: name.input.value.trim(),
    phone: phone.input.value.trim(),
    ...(email.input.value.trim() ? { email: email.input.value.trim() } : {}),
    ...(promos.checked ? { accepts_marketing: true } : {}),
  });
  const ready = () => customer().full_name && customer().phone.replace(/\D/g, "").length >= 6;
  const answered = () => service.questions.every((q, i) => !q.required || questions[i].input.value.trim());
  const update = () => {
    submit.disabled = !(picked && ready() && answered());
    waitlist.hidden = !emptyDay;
    waitlist.disabled = !ready();
  };
  const picker = slotPicker(business, service, (slot, info = {}) => {
    picked = slot;
    emptyDay = info.empty ? info.day : null;
    update();
    if (service.has_price_rules && slot) refreshQuote();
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
      toast(`Listo, te avisamos si se libera un horario de ${service.name} el ${dayLabel(emptyDay)}.`);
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
    el("h2", {}, "Tus datos"),
    name.node, phone.node, email.node, note.node,
    questions.map((q) => q.node),
    el("label", { class: "check small" }, promos, ` Quiero recibir novedades y promociones de ${business.name}`),
    canPayAll && el("label", { class: "check" }, payAll, " Pagar el total ahora"),
    extras,
    business.requires_approval
      ? el("p", { class: "small muted" }, "El negocio tiene que aceptar tu pedido. Te avisamos cuando lo haga.")
      : service.deposit_minor > 0 && el("p", { class: "small muted" }, `Para confirmar el turno pagás una seña de ${money(service.deposit_minor, business.currency)}. Te guardamos el horario mientras pagás.`),
    submit, waitlist);
  show(
    el("p", {}, el("a", { href: base(slug) }, `← ${business.name}`)),
    el("h1", {}, service.name),
    el("p", { class: "muted" }, `${service.duration_minutes} min · ${money(service.price_minor, business.currency)}${isClass ? " por persona" : ""}`),
    isClass && el("h2", {}, "¿Cuántas personas?"),
    isClass && seatsBox,
    addOns.length > 0 && el("h2", {}, "¿Querés agregar algo?"),
    addOns.length > 0 && el("div", { class: "stack" }, addOns.map(({ extra, box }) =>
      el("label", { class: "check" }, box,
        ` ${extra.name} · +${money(extra.price_minor, business.currency)}${extra.minutes ? ` · +${extra.minutes} min` : ""}`))),
    total,
    service.has_price_rules && el("p", { class: "small muted" }, "El precio cambia según el horario."),
    el("h2", {}, "¿Cuándo?"),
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
      el("div", { class: "small muted" }, booking.customer_name + (booking.seats > 1 ? ` · ${booking.seats} personas` : "")),
      el("p", {}, el("span", { class: "status", "data-status": booking.status }, STATUS[booking.status] || booking.status)),
      booking.deposit_minor > 0 && el("div", { class: "small" },
        `Seña ${money(booking.deposit_minor, booking.currency)}${booking.deposit_paid ? " · pagada" : ""}`),
      (booking.extras || []).length > 0 && el("div", { class: "small" },
        `Con ${booking.extras.map((extra) => extra.name).join(", ")}`),
      el("div", { class: "small" }, `Precio ${money(booking.price_minor, booking.currency)}`),
      booking.discount_minor > 0 && el("div", { class: "small" }, `Descuento ${money(booking.discount_minor, booking.currency)}`),
      booking.gift_card_minor > 0 && el("div", { class: "small" }, `Pagado con gift card ${money(booking.gift_card_minor, booking.currency)}`),
      booking.paid_with_package && el("div", { class: "small" }, "Usaste una sesión de tu bono"),
      booking.loyalty_visits > 0 && el("div", { class: "small" },
        booking.loyalty_stamps >= booking.loyalty_visits
          ? `¡Completaste tu tarjeta de fidelidad!${booking.loyalty_reward ? ` Tu premio: ${booking.loyalty_reward}.` : ""}`
          : `Tarjeta de fidelidad: ${booking.loyalty_stamps} de ${booking.loyalty_visits} visitas`),
      booking.refund_due && el("div", { class: "small" }, "El negocio te tiene que devolver la seña."),
    ),
  ];
  if (booking.status === "pending_deposit" && !booking.deposit_paid) {
    if (booking.hold_expires_at) parts.push(el("p", { class: "small" }, `Te guardamos el horario hasta las ${clock(booking.hold_expires_at, zone)}.`));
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
    }, booking.checkout_url ? "Pagar la seña" : "Intentar el pago de nuevo"));
  }
  if (booking.status === "pending_approval") parts.push(el("p", { class: "notice small" }, "Te avisamos cuando el negocio acepte tu pedido."));
  if (booking.status === "confirmed") {
    parts.push(booking.attendance_confirmed_at
      ? el("p", { class: "notice" }, "Confirmaste que venís. ¡Te esperamos!")
      : el("button", { class: "btn", onclick: act("attend", {}) }, "Confirmar que voy"));
  }
  if (booking.status === "completed") parts.push(reviewBox(token, booking.review_rating, reload));
  if (["confirmed", "pending_deposit", "pending_approval"].includes(booking.status)) parts.push(calendarLinks(token, booking, business));
  parts.push(el("p", {}, el("a", { href: `/turno/${token}/comprobante` }, "Ver comprobante")));
  if (booking.can_change) {
    parts.push(
      el("p", { class: "small muted" }, `Podés cambiarlo o cancelarlo hasta el ${when(booking.change_until, zone)}.`),
      el("button", { class: "btn secondary", onclick: () => movePage(token, booking, business) }, "Cambiar día u hora"),
      el("button", {
        class: "btn danger",
        onclick: () => {
          const warning = booking.deposit_paid ? " El negocio te devuelve la seña." : "";
          if (confirm(`¿Cancelar tu turno de ${booking.service_name}?${warning}`)) act("cancel", {})();
        },
      }, "Cancelar turno"),
    );
  }
  parts.push(
    el("button", { class: "btn secondary", onclick: reload }, "Actualizar"),
    el("p", { class: "small muted" }, "Guardá este link: con él ves, cambiás o cancelás tu turno."),
    el("p", {}, el("a", { href: `/${booking.business_slug}` }, `Ver ${booking.business_name}`)),
  );
  show(...parts);
}

function reviewBox(token, given, done) {
  if (given) return el("p", { class: "notice" }, "Tu reseña: ", stars(given), ". ¡Gracias!");
  let rating = 0;
  const comment = field("Comentario (opcional)", { multiline: true, maxlength: 500 });
  const send = el("button", { class: "btn", disabled: true }, "Enviar reseña");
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
  return el("div", { class: "card" }, el("h2", {}, "¿Cómo te fue?"), row, comment.node, send);
}

/** In the widget the booking pages can't be framed: show the result with links that open a tab. */
function embedDone(created, business) {
  const manage = `${location.origin}/turno/${created.manage_token}`;
  show(
    el("h1", {}, "¡Listo!"),
    el("div", { class: "card" },
      el("strong", {}, created.service_name),
      el("div", {}, when(created.starts_at, business.timezone)),
      el("p", {}, el("span", { class: "status" }, STATUS[created.status] || created.status))),
    created.checkout_url
      ? el("a", { class: "btn", href: created.checkout_url, target: "_blank", rel: "noopener" }, "Pagar la seña")
      : null,
    el("a", { class: "btn secondary", href: manage, target: "_blank", rel: "noopener" }, "Ver mi turno"),
    el("p", { class: "small muted" }, "Guardá el link de tu turno: con él lo ves, cambiás o cancelás."),
  );
}

function calendarLinks(token, booking, business) {
  const fmt = (iso) => new Date(iso).toISOString().replace(/[-:]/g, "").replace(/\.\d{3}/, "");
  const google = new URL("https://calendar.google.com/calendar/render");
  google.searchParams.set("action", "TEMPLATE");
  google.searchParams.set("text", `${booking.service_name} en ${booking.business_name}`);
  google.searchParams.set("dates", `${fmt(booking.starts_at)}/${fmt(booking.ends_at)}`);
  if (business.address) google.searchParams.set("location", business.address);
  return el("div", { class: "row" },
    el("a", { class: "chip", href: `/api/public/bookings/${encodeURIComponent(token)}/calendar.ics`, download: "turno.ics", target: "_self" }, "Agregar a mi calendario"),
    el("a", { class: "chip", href: google.toString(), target: "_blank", rel: "noopener" }, "Google Calendar"));
}

/** The booking's receipt, ready to print or save as PDF from the browser. */
async function receiptPage(token) {
  const r = await api(`/api/public/bookings/${encodeURIComponent(token)}/receipt`);
  const cur = r.currency;
  const row = (label, amount, strong) => el("tr", {},
    el("td", {}, label), el("td", { class: strong ? "num strong" : "num" }, money(amount, cur)));
  show(
    el("p", { class: "no-print" }, el("a", { href: `/turno/${token}` }, "← Volver al turno")),
    el("div", { class: "card receipt" },
      el("h1", {}, r.business_name),
      (r.business_address || r.business_phone) && el("p", { class: "small muted" }, [r.business_address, r.business_phone].filter(Boolean).join(" · ")),
      el("h2", {}, `Comprobante ${r.number}`),
      el("p", { class: "small" }, `${r.customer_name} · ${r.customer_phone}`),
      el("p", {}, `${r.service_name} con ${r.resource_name}`, el("br"), when(r.starts_at, r.timezone)
        + (r.seats > 1 ? ` · ${r.seats} personas` : "")),
      el("p", {}, el("span", { class: "status", "data-status": r.status }, STATUS[r.status] || r.status)),
      el("table", { class: "lines" },
        el("tbody", {},
          r.lines.map((line) => row(line.label, line.amount_minor)),
          row("Total", r.price_minor, true),
          r.paid_online_minor > 0 && row("Pagado online", -r.paid_online_minor),
          r.gift_card_minor > 0 && row("Pagado con gift card", -r.gift_card_minor),
          !r.paid_with_package && row("A pagar en el local", r.due_minor, true))),
      r.paid_with_package && el("p", { class: "small" }, "Pagado con una sesión de tu bono."),
      r.refund_due && el("p", { class: "small" }, "El negocio te tiene que devolver lo que pagaste."),
      r.payments.length > 0 && el("p", { class: "small muted" }, r.payments.map((p) => `Pago del ${when(p.paid_at, r.timezone)}: ${money(p.amount_minor, cur)}`).join(" · ")),
      el("p", { class: "small muted" }, `Emitido el ${when(r.issued_at, r.timezone)}. No es una factura.`)),
    el("button", { class: "btn no-print", onclick: () => window.print() }, "Imprimir o guardar en PDF"),
  );
}

async function posterPage(slug) {
  const business = await api(`/api/public/businesses/${encodeURIComponent(slug)}`);
  const url = `${location.origin}/${slug}`;
  show(el("div", { class: "poster" },
    el("h1", {}, business.name),
    el("p", {}, "Reservá tu turno escaneando el código"),
    el("img", { src: `/api/public/businesses/${encodeURIComponent(slug)}/qr.svg`, alt: `Código QR de ${url}` }),
    el("p", { class: "url" }, url),
    el("button", { class: "btn no-print", onclick: () => window.print() }, "Imprimir"),
    el("p", { class: "small muted no-print" }, "Para tu web, el turnero se puede poner con este código:"),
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
  const save = el("button", { class: "btn", disabled: true }, "Pasar el turno a este horario");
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
    el("h1", {}, "Cambiar turno"),
    el("p", { class: "muted" }, `${booking.service_name} · ahora: ${when(booking.starts_at, business.timezone)}`),
    slotPicker(business, service, (slot) => { picked = slot; save.disabled = !slot; }, { seats: booking.seats || 1 }),
    save,
    el("button", { class: "btn secondary", onclick: () => bookingPage(token).catch(failed) }, "Volver"),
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
    el("h1", {}, payment.paid_in_full ? "Pagar el turno" : "Pagar la seña"),
    el("p", { class: "notice small" }, "Pago de prueba: no se cobra nada. Cuando el negocio conecte Mercado Pago, acá vas a ver su página de pago."),
    el("div", { class: "card" },
      el("strong", {}, payment.business_name),
      el("div", {}, payment.service_name),
      el("div", { class: "small" }, money(payment.amount_minor, payment.currency))),
    payment.status === "pending"
      ? [el("button", { class: "btn", onclick: pay(true) }, "Aprobar pago de prueba"),
        el("button", { class: "btn secondary", onclick: pay(false) }, "Rechazar pago de prueba")]
      : [el("p", {}, payment.status === "approved" ? "Este pago ya está aprobado." : "Este pago fue rechazado."),
        el("button", { class: "btn", onclick: () => go(back) }, "Volver al turno")],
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
    show(el("h1", {}, "No encontramos esta página"), el("p", {}, el("a", { href: "/" }, "Ir al inicio")));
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
route();
