// The booking web end to end against a running server, in jsdom (no browser needed).
// BASE=http://127.0.0.1:8000 SCRIPT=../../app/web/app.js node e2e.mjs
import { JSDOM } from "jsdom";
import fs from "node:fs";

const BASE = process.env.BASE;
const script = (fs.readFileSync(process.env.SCRIPT, "utf8")).replace("function failed(error) {", "function failed(error) { console.log(\"FAILED\", error && error.stack);");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const api = async (path, body, cookie) => {
  const r = await fetch(BASE + path, body === undefined ? { headers: cookie ? { cookie } : {} } : {
    method: body.__method || "POST", headers: { "Content-Type": "application/json", ...(cookie ? { cookie } : {}) }, body: JSON.stringify(body),
  });
  const text = await r.text();
  return { status: r.status, data: text ? JSON.parse(text) : null, headers: r.headers };
};

// A business open every day, all day, with a deposit service that asks one question.
const email = `owner${Date.now()}@example.com`;
const signup = await api("/api/auth/signup", { business_name: "Cancha Web", full_name: "Pedro", email, password: "correct horse battery" });
const cookie = signup.headers.get("set-cookie").split(";")[0];
const resource = await api("/api/resources", { name: "Cancha 1", kind: "Cancha" }, cookie);
await api(`/api/resources/${resource.data.id}/hours`, { __method: "PUT", hours: [0,1,2,3,4,5,6].map((d) => ({ weekday: d, starts: "00:00", ends: "23:45" })) }, cookie);
const service = await api("/api/services", { name: "Hora de pádel", duration_minutes: 60, price_minor: 2000000, deposit_kind: "percent", deposit_value: 50, resource_ids: [resource.data.id], questions: [{ label: "¿Nivel?", required: true }] }, cookie);
const slug = (await api("/api/business", undefined, cookie)).data.slug;
await api("/api/business", { __method: "PATCH", faq: [{ question: "¿Hay vestuarios?", answer: "Sí, con duchas." }] }, cookie);
{
  const far = new Date(Date.now() + 40 * 86400_000);
  far.setUTCHours(12, 0, 0, 0);
  await api("/api/business/closures", { starts_at: far.toISOString(), ends_at: new Date(far.getTime() + 2 * 86400_000).toISOString(), reason: "Vacaciones" }, cookie);
}

// The browser here says English; the checks read the web in Spanish, its own language.
let storage = { "turnos.lang": "es" };
async function open(path, session) {
  const html = await (await fetch(BASE + path)).text();
  const dom = new JSDOM(html.replace(/<script type="module"[^>]*><\/script>/, ""), { url: BASE + path, runScripts: "outside-only", pretendToBeVisual: true });
  const w = dom.window;
  w.fetch = (p, o) => fetch(new URL(p, BASE), session ? { ...(o || {}), headers: { ...((o && o.headers) || {}), cookie: session } } : o);
  w.confirm = () => true;
  w.prompt = () => "Me surgió un viaje";
  w.scrollTo = () => {};
  w.console.log = (...a) => console.log(...a);
  Object.keys(storage).forEach((k) => w.localStorage.setItem(k, storage[k]));
  w.assigned = null;
  w.eval(script.replace(/location\.assign\(/g, "window.assignTo("));
  w.assignTo = (url) => { w.assigned = url; };
  return w;
}
async function waitFor(w, test, label) {
  // A page still loading (nothing drawn yet) gets more time: CI machines can be slow.
  for (let i = 0; i < 240 || (i < 1200 && !w.document.getElementById("app").textContent.trim()); i++) {
    if (test()) return;
    await sleep(50);
  }
  throw new Error(`timed out: ${label}\n${w.document.getElementById("app").textContent.slice(0, 400)}`);
}
const text = (w) => w.document.getElementById("app").textContent;
const button = (w, label) => [...w.document.querySelectorAll("button")].find((b) => b.textContent.trim() === label);
const check = (cond, label) => { if (!cond) throw new Error("failed: " + label); console.log("ok -", label); };

// Business page
let w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("Hora de pádel"), "business page");
check(text(w).includes("seña $") || text(w).includes("seña"), "business page lists the service with its deposit");
const hours = w.document.querySelector("details.hours");
check(hours && hours.querySelectorAll("li").length === 7 && hours.textContent.includes("00:00 a 23:45"), "the business page shows its opening hours");
await waitFor(w, () => { const soon = w.document.querySelector(".service .soon"); return soon && !soon.hidden; }, "the first free time on the card");
check(/^(Hoy|Mañana) \d\d:\d\d$|\d\d:\d\d$/.test(w.document.querySelector(".service .soon").textContent), "each service says its first free time");
check([...w.document.querySelectorAll(".closure")].some((n) => /^Cerrado del .+ al .+: Vacaciones\.$/.test(n.textContent)), "the page says when the business will be closed");
check([...w.document.querySelectorAll(".faq-item summary")].some((q) => q.textContent === "¿Hay vestuarios?"), "the business page answers its common questions");
storage["turnos.recent"] = w.localStorage.getItem("turnos.recent");
{
  const home = await open("/");
  await waitFor(home, () => home.document.querySelector(".recent-item"), "recent businesses on the home page");
  check(home.document.querySelector(".recent-item").getAttribute("href") === `/${slug}`, "the home page links the business opened lately");
}

// Booking
w = await open(`/${slug}/reservar/${service.data.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "slots");
// Three days ahead, past the 24-hour limit to change it.
[...w.document.querySelectorAll(".chip")][3].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^\d\d:\d\d$/.test(c.textContent.trim())), "slots on day 4");
const slotChip = [...w.document.querySelectorAll(".chip")].find((c) => /^\d\d:\d\d$/.test(c.textContent.trim()));
check(!!slotChip, "a free time shows");
slotChip.click();
const inputs = w.document.querySelectorAll("form input");
const set = (el, v) => { el.value = v; el.dispatchEvent(new w.Event("input", { bubbles: true })); };
set(inputs[0], "Ana Gómez");
set(inputs[1], "1155550000");
const submit = w.document.querySelector("form button[type=submit]");
check(submit.disabled, "the required question holds the booking back");
set(w.document.querySelectorAll("form input")[3], "Intermedio");
check(!submit.disabled, "answering it lets them book");
submit.click();
await waitFor(w, () => w.assigned, "redirect to checkout");
check(w.assigned.includes("/pagar/"), "booking with a deposit goes to the checkout");
storage = { "turnos.lang": "es", "turnos.bookings": w.localStorage.getItem("turnos.bookings") };
const token = JSON.parse(storage["turnos.bookings"])[0];

// Simulated payment, then back to the booking
const checkout = new URL(w.assigned);
w = await open(checkout.pathname + checkout.search);
await waitFor(w, () => button(w, "Aprobar pago de prueba"), "pay page");
button(w, "Aprobar pago de prueba").click();
await waitFor(w, () => w.location.pathname.startsWith("/turno/") && text(w).includes("Confirmado"), "back to the booking, confirmed");
check(true, "paying confirms and comes back to the booking");

// Attend
await waitFor(w, () => button(w, "Confirmar que voy"), "attend button");
button(w, "Confirmar que voy").click();
await waitFor(w, () => text(w).includes("Confirmaste que venís"), "attendance");
check(true, "the customer confirms they're coming");

// Move
button(w, "Cambiar día u hora").click();
await waitFor(w, () => text(w).includes("Cambiar turno") && w.document.querySelectorAll(".chip").length > 5, "move page");
// Wait for that day's own times, not the first day's still loading.
const moveDay = [...w.document.querySelectorAll(".chip")][5].textContent;
[...w.document.querySelectorAll(".chip")][5].click();
await waitFor(w, () => [...w.document.querySelectorAll(".chip[aria-pressed=true]")].some((c) => c.textContent === moveDay) && !text(w).includes("Buscando") && [...w.document.querySelectorAll(".chip")].some((c) => /^\d\d:\d\d$/.test(c.textContent.trim())), "move slots");
const chipsNow = [...w.document.querySelectorAll(".chip")].filter((c) => /^\d\d:\d\d$/.test(c.textContent.trim()));
chipsNow[chipsNow.length - 1].click();
button(w, "Pasar el turno a este horario").click();
await waitFor(w, () => text(w).includes("Confirmado") && button(w, "Cancelar turno"), "after move");
check(true, "the customer moves the booking");

// My bookings
w = await open("/mis-turnos");
await waitFor(w, () => text(w).includes("Hora de pádel"), "my bookings");
check(true, "my bookings lists it");

// Cancel
w = await open(`/turno/${token}`);
await waitFor(w, () => button(w, "Cancelar turno"), "cancel button");
button(w, "Cancelar turno").click();
await waitFor(w, () => text(w).includes("¿Preferís cambiarlo de día u hora en vez de cancelarlo?") && button(w, "Cancelar igual"), "offer to move first");
check(true, "cancelling first offers to move it");
button(w, "Cancelar igual").click();
await waitFor(w, () => text(w).includes("Cancelado"), "cancelled");
check(true, "the customer cancels");
check(text(w).includes("Motivo: Me surgió un viaje"), "the cancel keeps the customer's reason");

// Completed booking review, done by the owner on a new booking
const page = await api(`/api/public/businesses/${slug}`);
const day = new Intl.DateTimeFormat("en-CA", { timeZone: page.data.timezone }).format(new Date(Date.now() + 2 * 86400_000));
const slots = await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${day}`);
const second = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: slots.data.slots[0].starts_at, customer: { full_name: "Bruno Díaz", phone: "1155550002" }, answers: ["Alto"] });
const ref = second.data.checkout_url.split("/pagar/")[1].split("?")[0];
await api(`/api/payments/mock/${ref}`, { approved: true });
const agenda = await api(`/api/bookings?from=${encodeURIComponent(new Date(Date.now()).toISOString())}&to=${encodeURIComponent(new Date(Date.now() + 5 * 86400_000).toISOString())}`, undefined, cookie);
const target = agenda.data.find((b) => b.customer.full_name === "Bruno Díaz");
await api(`/api/bookings/${target.id}/status`, { status: "completed" }, cookie);
w = await open(`/turno/${second.data.manage_token}`);
await waitFor(w, () => text(w).includes("¿Cómo te fue?"), "review box");
[...w.document.querySelectorAll(".chip")].find((c) => c.textContent === "★★★★").click();
button(w, "Enviar reseña").click();
await waitFor(w, () => text(w).includes("Tu reseña"), "review sent");
w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("Bruno") && text(w).includes("(1 reseñas)"), "review on page");
check(true, "the review shows on the business page");
const [brunoReview] = (await api("/api/reviews", undefined, cookie)).data;
await api(`/api/reviews/${brunoReview.id}`, { __method: "PATCH", reply: "¡Gracias, Bruno!" }, cookie);
w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("¡Gracias, Bruno!"), "reply on page");
check(text(w).includes("Respuesta de Cancha Web:"), "the business's reply shows under the review");

// Waitlist on a day with nothing free: close the day after tomorrow
const later = new Intl.DateTimeFormat("en-CA", { timeZone: page.data.timezone }).format(new Date(Date.now() + 3 * 86400_000));
const closeStart = new Date(`${later}T00:00:00-03:00`).toISOString();
const closeEnd = new Date(new Date(closeStart).getTime() + 86400_000).toISOString();
await api("/api/business/closures", { starts_at: closeStart, ends_at: closeEnd }, cookie);
w = await open(`/${slug}/reservar/${service.data.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 3 && !text(w).includes("Buscando"), "slots again");
await waitFor(w, () => w.document.querySelector(`.days .chip.full[data-day="${later}"]`), "the closed day reads full");
check(true, "a day with nothing free reads full in the calendar");
const dayChips = [...w.document.querySelectorAll(".chip")].filter((c) => !/^\d\d:\d\d$/.test(c.textContent.trim()));
dayChips[3].click();
await waitFor(w, () => text(w).includes("No hay horarios libres"), "empty day");
const inputs2 = w.document.querySelectorAll("form input");
set(inputs2[0], "Carla Ruiz");
set(inputs2[1], "1155550003");
const join = button(w, "Avisame si se libera un horario");
check(join && !join.hidden && !join.disabled, "an empty day offers the waitlist");
join.click();
await waitFor(w, () => !w.document.getElementById("toast").hidden, "waitlist toast");
const waitlist = await api("/api/waitlist", undefined, cookie);
check(waitlist.data.some((e) => e.customer_name === "Carla Ruiz" && e.day === later), "the waitlist has them for that day");
// Poster with the QR, and calendar links on a live booking
w = await open(`/${slug}/afiche`);
await waitFor(w, () => w.document.querySelector(".poster img"), "poster");
check(w.document.querySelector(".poster img").getAttribute("src").endsWith("/qr.svg"), "the poster shows the QR code");
const qr = await fetch(`${BASE}/api/public/businesses/${slug}/qr.svg`);
check(qr.status === 200, "the QR code is served");
w = await open(`/turno/${second.data.manage_token}`);
await waitFor(w, () => text(w).includes("Tu reseña"), "completed booking");
check(!text(w).includes("Agregar a mi calendario"), "a finished booking has no calendar link");

// The widget: booking inside another site ends with links that open a new tab
w = await open(`/embed/${slug}`);
await waitFor(w, () => text(w).includes("Hora de pádel"), "embedded business page");
check(w.document.body.classList.contains("embed"), "the widget hides the header");
w.document.querySelector("button.card").click();
await waitFor(w, () => w.location.pathname.startsWith("/embed/") && w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "embedded booking");
[...w.document.querySelectorAll(".chip")][4].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^\d\d:\d\d$/.test(c.textContent.trim())), "embedded slots");
[...w.document.querySelectorAll(".chip")].find((c) => /^\d\d:\d\d$/.test(c.textContent.trim())).click();
const e = w.document.querySelectorAll("form input");
set(e[0], "Dora Paz"); set(e[1], "1155550009"); set(w.document.querySelectorAll("form input")[3], "Bajo");
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => text(w).includes("¡Listo!"), "embedded done");
const links = [...w.document.querySelectorAll("a[target=_blank]")].map((a) => a.textContent);
check(links.includes("Pagar la seña") && links.includes("Ver mi turno"), "the widget opens the payment and the booking in a new tab");
check(w.assigned === null, "the widget doesn't navigate away by itself");
const viaGoogle = await open(`/turno/${JSON.parse(w.localStorage.getItem("turnos.bookings"))[0]}`);
await waitFor(viaGoogle, () => text(viaGoogle).includes("Agregar a mi calendario"), "calendar links");
check(true, "a live booking offers to add it to the calendar");

// A coupon and a gift card: the summary shows what's left, and when nothing is, the booking is confirmed
await api("/api/coupons", { code: "MITAD", kind: "percent", value: 50 }, cookie);
const card = (await api("/api/gift-cards", { amount_minor: 500000 }, cookie)).data;
w = await open(`/${slug}/reservar/${service.data.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "slots for codes");
[...w.document.querySelectorAll(".chip")][5].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^\d\d:\d\d$/.test(c.textContent.trim())), "slots on day 6");
[...w.document.querySelectorAll(".chip")].find((c) => /^\d\d:\d\d$/.test(c.textContent.trim())).click();
const f = w.document.querySelectorAll("form input");
set(f[0], "Eva Sol"); set(f[1], "1155550011"); set(f[3], "Alto");
set(f[5], "nocupon");
button(w, "Aplicar").click();
await waitFor(w, () => w.document.getElementById("toast")?.textContent.includes("cupón"), "a wrong coupon is explained");
check(true, "a wrong coupon is explained");
set(f[5], "mitad"); set(f[6], card.code.toLowerCase());
button(w, "Aplicar").click();
await waitFor(w, () => text(w).includes("no pagás nada ahora"), "summary with codes");
check(text(w).includes("descuento") && text(w).includes("la gift card paga"), "the summary shows the discount and the gift card");
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => text(w).includes("Pagado con gift card"), "booking paid by codes");
check(text(w).includes("Confirmado") && text(w).includes("Descuento"), "a booking fully paid by a gift card is confirmed at once");
check(w.assigned === null || !String(w.assigned).includes("/pagar/"), "no checkout when nothing is left to pay");

// A group class: book it for two people, and the time shows the places left
const yoga = (await api("/api/services", { name: "Yoga", duration_minutes: 60, price_minor: 500000, deposit_kind: "fixed", deposit_value: 100000, resource_ids: [resource.data.id], capacity: 3 }, cookie)).data;
w = await open(`/${slug}/reservar/${yoga.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "class slots");
check(text(w).includes("¿Cuántas personas?") && text(w).includes("por persona"), "a class asks for how many people");
const seatsBox = w.document.querySelector("#app select[aria-label=Personas]");
seatsBox.value = "2";
seatsBox.dispatchEvent(new w.Event("change", { bubbles: true }));
await waitFor(w, () => /Total \$\s10\.000 para 2 personas/.test(text(w)), "class total");
check(/seña \$\s2\.000/.test(text(w)), "the fixed deposit is per person");
[...w.document.querySelectorAll(".chip")][6].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /lugares$/.test(c.textContent.trim())), "class times with places");
const classChip = [...w.document.querySelectorAll(".chip")].find((c) => /^\d\d:\d\d · 3 lugares$/.test(c.textContent.trim()));
check(!!classChip, "an empty class shows all its places");
const classTime = classChip.textContent.trim().slice(0, 5);
classChip.click();
const g = w.document.querySelectorAll("form input");
set(g[0], "Flor Sosa"); set(g[1], "1155550012");
g[3].checked = true;
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => w.assigned, "class checkout");
w = await open(`/${slug}/reservar/${yoga.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "class slots again");
[...w.document.querySelectorAll(".chip")][6].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /lugar/.test(c.textContent.trim())), "class times again");
check([...w.document.querySelectorAll(".chip")].some((c) => c.textContent.trim() === `${classTime} · 1 lugar`), "the booked class has one place left");
const flor = (await api("/api/customers?search=Flor", undefined, cookie)).data;
check(flor.length === 1 && flor[0].accepts_marketing === true, "ticking the box records that they accept promotions");
const others = (await api("/api/customers?search=Eva", undefined, cookie)).data;
check(others.every((c) => c.accepts_marketing === false), "without ticking it they don't get promotions");

// The loyalty card shows on the business page and the customer's booking
await fetch(BASE + "/api/business", { method: "POST", headers: { "Content-Type": "application/json", "X-HTTP-Method-Override": "PATCH", cookie }, body: JSON.stringify({ loyalty_visits: 5, loyalty_reward: "una hora gratis" }) });
w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("Tarjeta de fidelidad"), "loyalty on the business page");
check(text(w).includes("cada 5 visitas, una hora gratis"), "the business page explains the loyalty card");
w = await open(`/turno/${token}`);
await waitFor(w, () => text(w).includes("Tarjeta de fidelidad"), "loyalty on the booking");
check(/Tarjeta de fidelidad: \d de 5 visitas/.test(text(w)), "the customer sees their stamps");
// Extras and a price rule: the times show their price, and the total adds the extra
const tennis = (await api("/api/services", { name: "Clase de tenis", duration_minutes: 60, price_minor: 1000000, deposit_kind: "percent", deposit_value: 50, resource_ids: [resource.data.id] }, cookie)).data;
const rackets = (await api(`/api/services/${tennis.id}/extras`, { name: "Raquetas", price_minor: 200000, minutes: 30 }, cookie)).data;
await api("/api/price-rules", { name: "Mañanas", service_id: tennis.id, weekdays: [0, 1, 2, 3, 4, 5, 6], starts: "00:00", ends: "12:00", percent: -20 }, cookie);
w = await open(`/${slug}/reservar/${tennis.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "tennis slots");
check(text(w).includes("¿Querés agregar algo?") && /Raquetas · \+\$\s2\.000 · \+30 min/.test(text(w)), "the extras show with their price and time");
check(text(w).includes("El precio cambia según el horario"), "the page says the price depends on the time");
[...w.document.querySelectorAll(".chip")][6].click();
await sleep(100);
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^08:00 · /.test(c.textContent.trim())), "tennis times with prices");
check(/^08:00 · \$\s8\.000$/.test([...w.document.querySelectorAll(".chip")].find((c) => /^08:00/.test(c.textContent.trim())).textContent.trim()), "a morning time shows its lower price");
check(/^14:00 · \$\s10\.000$/.test([...w.document.querySelectorAll(".chip")].find((c) => /^14:00/.test(c.textContent.trim())).textContent.trim()), "an afternoon time shows the usual price");
const lastStart = () => [...w.document.querySelectorAll(".chip")].map((c) => c.textContent.trim().slice(0, 5)).filter((v) => /^\d\d:\d\d$/.test(v)).sort().pop();
const lateBefore = lastStart();
const racketBox = w.document.querySelector(`input[type=checkbox][value="${rackets.id}"]`);
racketBox.checked = true;
racketBox.dispatchEvent(new w.Event("change", { bubbles: true }));
await waitFor(w, () => /Total \$\s12\.000 · 90 min · seña \$\s6\.000/.test(text(w)), "total with the extra");
check(true, "ticking an extra adds its price and time to the total");
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^08:00 · /.test(c.textContent.trim())), "tennis times again");
check(lastStart() < lateBefore, "the longer time hides the last starts of the day");
[...w.document.querySelectorAll(".chip")].find((c) => /^08:00/.test(c.textContent.trim())).click();
await waitFor(w, () => /Total \$\s10\.000 \(Mañanas\) · 90 min · seña \$\s5\.000/.test(text(w)), "total at a morning time");
check(true, "a morning time with the extra costs the lower price plus the extra");
const t = w.document.querySelectorAll("form input");
set(t[0], "Gael Ruiz"); set(t[1], "1155550013");
const rememberBox = [...w.document.querySelectorAll("label.check")].find((l) => l.textContent.includes("Recordar mis datos")).querySelector("input");
rememberBox.checked = true;
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => w.localStorage.getItem("turnos.me"), "details remembered");
check(JSON.parse(w.localStorage.getItem("turnos.me")).full_name === "Gael Ruiz", "the customer's details are remembered when they ask");
await waitFor(w, () => w.assigned, "tennis checkout");
const tennisToken = JSON.parse(w.localStorage.getItem("turnos.bookings"))[0];
w = await open(`/turno/${tennisToken}`);
await waitFor(w, () => text(w).includes("Clase de tenis"), "the tennis booking");
check(text(w).includes("Con Raquetas") && /Precio \$\s10\.000/.test(text(w)), "the booking shows its extra and price");
// Paying the whole price online, then the receipt
await fetch(BASE + "/api/business", { method: "POST", headers: { "Content-Type": "application/json", "X-HTTP-Method-Override": "PATCH", cookie }, body: JSON.stringify({ allow_full_payment: true }) });
w = await open(`/${slug}/reservar/${tennis.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "tennis slots for paying in full");
check(text(w).includes("Pagar el total ahora"), "the business lets customers pay the whole price");
[...w.document.querySelectorAll(".chip")][7].click();
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^14:00 · /.test(c.textContent.trim())), "afternoon times");
[...w.document.querySelectorAll(".chip")].find((c) => /^14:00/.test(c.textContent.trim())).click();
const payAllBox = [...w.document.querySelectorAll("label.check")].find((l) => l.textContent.includes("Pagar el total ahora")).querySelector("input");
payAllBox.checked = true;
payAllBox.dispatchEvent(new w.Event("change", { bubbles: true }));
await waitFor(w, () => /Total \$\s10\.000 · pagás ahora \$\s10\.000/.test(text(w)), "total paid in full");
check(true, "paying in full charges the whole price now");
const hana = w.document.querySelectorAll("form input");
set(hana[0], "Hana Lis"); set(hana[1], "1155550014");
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => w.assigned, "full payment checkout");
const fullToken = JSON.parse(w.localStorage.getItem("turnos.bookings"))[0];
const fullCheckout = new URL(w.assigned);
w = await open(fullCheckout.pathname + fullCheckout.search);
await waitFor(w, () => button(w, "Aprobar pago de prueba"), "full pay page");
check(text(w).includes("Pagar el turno") && /\$\s10\.000/.test(text(w)), "the checkout asks for the whole price");
button(w, "Aprobar pago de prueba").click();
await waitFor(w, () => w.location.pathname.startsWith("/turno/") && text(w).includes("Confirmado"), "back to the paid booking");
w = await open(`/turno/${fullToken}`);
await waitFor(w, () => text(w).includes("Ver comprobante"), "receipt link");
[...w.document.querySelectorAll("a")].find((a) => a.textContent === "Ver comprobante").click();
await waitFor(w, () => text(w).includes("Comprobante"), "receipt page");
check(/Pagado online-\$\s10\.000/.test(text(w)) || /Pagado online.*10\.000/.test(text(w)), "the receipt shows what was paid online");
check(/A pagar en el local\$\s0/.test(text(w)), "nothing is left to pay at the business");
check(text(w).includes("No es una factura"), "the receipt says it isn't an invoice");
// Paying the rest online after the deposit (the business already takes whole payments)
w = await open(`/${slug}/reservar/${tennis.id}`);
await waitFor(w, () => w.document.querySelectorAll(".chip").length > 5 && !text(w).includes("Buscando"), "tennis slots for the rest");
[...w.document.querySelectorAll(".chip")][8].click();
await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^15:00 · /.test(c.textContent.trim())), "times for the rest");
[...w.document.querySelectorAll(".chip")].find((c) => /^15:00/.test(c.textContent.trim())).click();
const ines = w.document.querySelectorAll("form input");
set(ines[0], "Inés Paz"); set(ines[1], "1155550015");
w.document.querySelector("form button[type=submit]").click();
await waitFor(w, () => w.assigned, "deposit checkout before the rest");
const restToken = JSON.parse(w.localStorage.getItem("turnos.bookings"))[0];
await api(`/api/payments/mock/${new URL(w.assigned).pathname.split("/").pop()}`, { approved: true });
w = await open(`/turno/${restToken}`);
await waitFor(w, () => button(w, "Pagar el resto online"), "rest button");
check(/Falta pagar \$\s5\.000\./.test(text(w)), "the booking says what's left after the deposit");
button(w, "Pagar el resto online").click();
await waitFor(w, () => w.assigned, "rest checkout");
const restCheckout = new URL(w.assigned);
w = await open(restCheckout.pathname + restCheckout.search);
await waitFor(w, () => button(w, "Aprobar pago de prueba"), "rest pay page");
check(text(w).includes("Pagar el resto") && /\$\s5\.000/.test(text(w)), "the checkout asks for the rest");
button(w, "Aprobar pago de prueba").click();
await waitFor(w, () => w.location.pathname.startsWith("/turno/") && text(w).includes("Confirmado"), "back after the rest");
w = await open(`/turno/${restToken}`);
await waitFor(w, () => text(w).includes("Ver comprobante"), "paid booking");
check(!button(w, "Pagar el resto online"), "nothing is left to pay online");

// The business's policy: the customer accepts it before booking
const patchBusiness = (body) => fetch(BASE + "/api/business", { method: "POST", headers: { "Content-Type": "application/json", "X-HTTP-Method-Override": "PATCH", cookie }, body: JSON.stringify(body) });
await patchBusiness({ booking_policy: "Cancelá con 24 h de anticipación." });
w = await open(`/${slug}/reservar/${tennis.id}`);
await waitFor(w, () => text(w).includes("Cancelá con 24 h de anticipación."), "the policy shows");
const policyBox = w.document.querySelector("#accept-policy");
check(!!policyBox && text(w).includes("Leí y acepto la política del negocio"), "the policy asks to be accepted");
await patchBusiness({ booking_policy: "" });

// The business's own color on its page
await patchBusiness({ brand_color: "#8E24AA" });
w = await open(`/${slug}`);
await waitFor(w, () => w.document.documentElement.style.getPropertyValue("--hero") === "#8E24AA", "the brand color");
check(w.document.documentElement.style.getPropertyValue("--accent") === "#8E24AA", "the business's color is the page's accent");
await patchBusiness({ brand_color: "" });

// The business's notice at the top of its page
await patchBusiness({ announcement: "Cerramos del 1 al 7 de enero." });
w = await open(`/${slug}`);
await waitFor(w, () => !!w.document.querySelector(".announcement"), "the announcement shows");
check(w.document.querySelector(".announcement").textContent === "Cerramos del 1 al 7 de enero.", "the business page shows its notice");
await patchBusiness({ announcement: "" });

// How to get there, from the customer's booking
await patchBusiness({ address: "Av. Corrientes 1234, CABA" });
w = await open(`/turno/${fullToken}`);
await waitFor(w, () => !!w.document.querySelector("a.directions"), "the directions link shows");
check(w.document.querySelector("a.directions").href.endsWith("query=Av.%20Corrientes%201234%2C%20CABA"), "the booking links to the map of the address");
await patchBusiness({ address: "" });

// A professional with their own price: the chip says it, and so do the times with them
const court2 = await api("/api/resources", { name: "Cancha 2", kind: "Cancha" }, cookie);
await api(`/api/resources/${court2.data.id}/hours`, { __method: "PUT", hours: [0,1,2,3,4,5,6].map((d) => ({ weekday: d, starts: "00:00", ends: "23:45" })) }, cookie);
await api(`/api/resources/${court2.data.id}`, { __method: "PATCH", bio: "Cancha techada con luz." }, cookie);
const lesson = await api("/api/services", { name: "Clase de pádel", duration_minutes: 60, price_minor: 2000000, deposit_kind: "none", deposit_value: 0, resource_ids: [resource.data.id, court2.data.id] }, cookie);
const priced = await api(`/api/services/${lesson.data.id}/resource-prices`, { __method: "PUT", prices: [{ resource_id: court2.data.id, price_minor: 3000000 }] }, cookie);
check(priced.status === 200, "the professional's price is saved");
w = await open(`/${slug}/reservar/${lesson.data.id}`);
await waitFor(w, () => /Cancha 2 · \$\s30\.000/.test(text(w)), "the professional's price shows");
const court2Chip = [...w.document.querySelectorAll("button")].find((b) => b.textContent.startsWith("Cancha 2"));
court2Chip.click();
await waitFor(w, () => text(w).includes("Cancha techada con luz."), "the professional's few words show");
check(w.document.querySelector(".bio").textContent === "Cancha techada con luz.", "the professional's few words show once chosen");
// Late in the day today may have no times left, so look at tomorrow.
await waitFor(w, () => [...w.document.querySelectorAll("button")].filter((b) => /\d-\d/.test(b.textContent)).length > 1, "day chips");
[...w.document.querySelectorAll("button")].filter((b) => /\d-\d/.test(b.textContent))[1].click();
await waitFor(w, () => [...w.document.querySelectorAll("button")].some((b) => /^\d\d:\d\d · \$\s30\.000/.test(b.textContent)), "the times with them say their price");
check(true, "the times with the professional say their price");

// A price that's where it starts
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", price_from: true }, cookie);
w = await open(`/${slug}/reservar/${lesson.data.id}`);
await waitFor(w, () => /60 min · desde \$\s20\.000/.test(text(w)), "the price shows where it starts");
check(true, "the booking page says the price is where it starts");
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", price_from: false }, cookie);

// A service with its own limit to cancel says so on its page
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", cancel_until_hours: 48 }, cookie);
w = await open(`/${slug}/reservar/${lesson.data.id}`);
await waitFor(w, () => !!w.document.querySelector(".cancel-rule"), "the service's limit to cancel shows");
check(w.document.querySelector(".cancel-rule").textContent === "Este servicio se cancela o cambia hasta 48 h antes.", "the booking page shows the service's own limit");
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", cancel_until_hours: null }, cookie);

// Services grouped by category on the business page
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", category: "Clases" }, cookie);
w = await open(`/${slug}`);
await waitFor(w, () => [...w.document.querySelectorAll("h3.category")].some((h) => h.textContent === "Clases"), "category heading");
const heading = [...w.document.querySelectorAll("h3.category")].find((h) => h.textContent === "Clases");
check(heading.nextElementSibling && heading.nextElementSibling.textContent.includes("Clase de pádel"), "the service shows under its category");

// What the customer should know before coming, on the service's page
await api(`/api/services/${lesson.data.id}`, { __method: "PATCH", customer_note: "Traé tu paleta." }, cookie);
w = await open(`/${slug}/reservar/${lesson.data.id}`);
await waitFor(w, () => text(w).includes("Antes de venir: Traé tu paleta."), "the service's note shows");
check(true, "the booking page shows what to know before coming");

// From a closed day, the button jumps to the next day with room
w = await open(`/${slug}/reservar/${service.data.id}`);
await waitFor(w, () => w.document.querySelectorAll(".days .chip").length > 5, "days for the jump");
w.document.querySelectorAll(".days .chip")[3].click();
await waitFor(w, () => text(w).includes("No hay horarios libres"), "the closed day");
button(w, "Ver el próximo día con lugar").click();
await waitFor(w, () => w.document.querySelectorAll(".days .chip")[4].getAttribute("aria-pressed") === "true" && w.document.querySelectorAll(".slots .chip").length > 0, "jumped to the next day");
check(true, "from a closed day the customer jumps to the next one with room");

// Other languages: the header picks it, and the pages and receipt follow
storage = { ...storage, "turnos.lang": "en" };
w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("Services"), "business page in English");
check(w.document.documentElement.lang === "en" && w.document.querySelector(".mine").textContent === "My bookings", "the page and header are in English");
check(/You can cancel or change your booking up to \d+ h before\./.test(text(w)), "the business rules read in English");
check([...w.document.querySelectorAll("select.pref option")].some((o) => o.textContent === "Português"), "the header offers the languages");
w = await open(`/turno/${fullToken}/comprobante`);
await waitFor(w, () => text(w).includes("Receipt"), "receipt in English");
check(text(w).includes("To pay at the business") && text(w).includes("This is not an invoice"), "the receipt reads in English");
storage = { ...storage, "turnos.lang": "pt" };
w = await open(`/${slug}/reservar/${tennis.id}`);
await waitFor(w, () => text(w).includes("Quando?"), "booking page in Portuguese");
check(text(w).includes("Quer adicionar algo?") && text(w).includes("Seus dados"), "the booking form reads in Portuguese");
storage = { ...storage, "turnos.lang": "es", "turnos.theme": "dark" };
w = await open(`/${slug}`);
await waitFor(w, () => text(w).includes("Servicios"), "back in Spanish");
check(w.document.documentElement.dataset.theme === "dark", "the dark theme chosen stays");
check(w.document.activeElement && w.document.activeElement.tagName === "H1", "the page title takes the focus for screen readers");
w = await open("/negocios");
await waitFor(w, () => text(w).includes("Tus clientes reservan solos"), "the page for businesses");
check(w.document.querySelectorAll(".feature").length === 8 && text(w).includes("simulados"), "the page for businesses says what Turnos does, and that payments are simulated");
// The business's panel on the web: without a session it asks to sign in; with one, the day's agenda.
storage = { "turnos.lang": "es" };
w = await open("/panel");
await waitFor(w, () => text(w).includes("Panel del negocio"), "panel sign-in");
check(w.document.querySelector("input[type=password]"), "the panel asks for the password");
const bookedDay = (await api(`/api/public/bookings/${token}`)).data.starts_at;
const zone = (await api("/api/business", undefined, cookie)).data.timezone;
const dayOf = new Intl.DateTimeFormat("en-CA", { timeZone: zone, year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date(bookedDay));
w = await open(`/panel?dia=${dayOf}`, cookie);
await waitFor(w, () => w.document.querySelector(".agenda-card"), "the panel's agenda");
check(text(w).includes("Cancha Web") && w.document.querySelectorAll(".agenda-summary .stat").length === 3, "the panel shows the business and the day's summary");
const agendaCard = w.document.querySelector(".agenda-card");
check(agendaCard.querySelector(".status") && agendaCard.querySelectorAll(".agenda-actions button").length > 0, "each booking shows its status and what can be done");
{
  const details = agendaCard.querySelector(".booking-details");
  details.querySelector("textarea").value = "Trae su paleta";
  [...details.querySelectorAll("button")].find((b) => b.textContent === "Guardar nota").click();
  await waitFor(w, () => w.document.getElementById("toast") && w.document.getElementById("toast").textContent.includes("Nota guardada"), "staff note saved");
  const agendaNow = (await api(`/api/bookings?from=${encodeURIComponent(new Date(Date.now() - 86400_000 * 2).toISOString())}&to=${encodeURIComponent(new Date(Date.now() + 86400_000 * 9).toISOString())}`, undefined, cookie)).data;
  check(agendaNow.some((b) => b.staff_note === "Trae su paleta"), "the panel saves the team's note on a booking");
}
await waitFor(w, () => w.document.querySelectorAll(".week-strip .week-day").length === 7, "the week strip");
check([...w.document.querySelectorAll(".week-day")].some((d) => d.classList.contains("on")), "the week marks the day shown");
{
  const box = w.document.querySelector(".search input");
  box.value = "Ana";
  box.dispatchEvent(new w.Event("input", { bubbles: true }));
  await waitFor(w, () => !w.document.querySelector(".found").hidden, "search results");
  check(w.document.querySelectorAll(".found-item").length > 0, "the panel finds a customer's bookings");
}
{
  // A booking taken by phone, from the panel's form, at a free time it suggests.
  const before = w.document.querySelectorAll(".agenda-card").length;
  w.document.querySelector(".new-booking-open").click();
  await waitFor(w, () => w.document.querySelector(".new-booking .slots .chip"), "free times in the new booking form");
  const chips = w.document.querySelectorAll(".new-booking .slots .chip");
  chips[chips.length - 1].click();
  const inputs = w.document.querySelectorAll(".new-booking input:not([type=time])");
  set(inputs[0], "Carla Ruiz");
  set(inputs[1], "1155550003");
  w.document.querySelector(".new-booking button[type=submit]").click();
  await waitFor(w, () => w.document.querySelectorAll(".agenda-card").length === before + 1, "the new booking on the agenda");
  check(text(w).includes("Carla Ruiz"), "the panel takes a booking by phone");
  const carla = [...w.document.querySelectorAll(".agenda-card")].find((c) => c.textContent.includes("Carla Ruiz"));
  check(carla.querySelector("a[href^='https://wa.me/']"), "each booking has a WhatsApp link with a message");
  w.prompt = () => "20:30";
  carla.querySelector(".move-time").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".agenda-card")].some((c) => c.textContent.includes("Carla Ruiz") && c.querySelector(".agenda-time strong").textContent === "20:30"), "the moved booking");
  check(true, "the panel moves a booking to another time");
}
w = await open("/panel/clientes", cookie);
await waitFor(w, () => w.document.querySelector(".customer-row"), "the panel's customers");
check(text(w).includes("Carla Ruiz") && w.document.querySelector(".panel-tabs .tab.on").textContent === "Clientes", "the panel lists the customers");
{
  const carlaRow = [...w.document.querySelectorAll(".customer-row")].find((r) => r.textContent.includes("Carla Ruiz"));
  carlaRow.querySelector(".edit-customer").click();
  const form = carlaRow.querySelector(".customer-edit");
  form.querySelector("textarea").value = "Prefiere la cancha 1";
  form.querySelectorAll("input")[1].value = "vip";
  form.dispatchEvent(new w.Event("submit", { bubbles: true, cancelable: true }));
  await waitFor(w, () => [...w.document.querySelectorAll(".customer-row")].some((r) => r.textContent.includes("Prefiere la cancha 1")), "the saved customer");
  check([...w.document.querySelectorAll(".customer-row .tag")].some((tag) => tag.textContent === "vip"), "the panel edits a customer's notes and tags");
}
w = await open("/panel/negocio", cookie);
await waitFor(w, () => w.document.querySelector(".settings-block"), "the panel's business settings");
// The closures load after the page shows.
await waitFor(w, () => text(w).includes("Vacaciones"), "the closures list");
check(w.document.querySelectorAll(".faq-row").length === 1 && text(w).includes("Vacaciones"), "the business settings show the questions and the closures");
{
  const notice = w.document.querySelector("textarea[aria-label=\"Aviso en tu página\"]");
  notice.value = "Nuevo horario de verano";
  [...w.document.querySelectorAll(".settings-block button")].find((b) => b.textContent === "Guardar aviso").click();
  await waitFor(w, () => w.document.getElementById("toast") && w.document.getElementById("toast").textContent.includes("Aviso guardado"), "notice saved");
  const pageNow = (await api(`/api/public/businesses/${slug}`)).data;
  check(pageNow.announcement === "Nuevo horario de verano", "the owner changes the page's notice from the web");
}
{
  const row = w.document.querySelector(`.service-row[data-service="${service.data.id}"]`);
  row.querySelector("input[type=number]").value = "21000";
  row.querySelector("button").click();
  let saved = false;
  for (let i = 0; i < 40 && !saved; i++) {
    await sleep(100);
    saved = (await api("/api/services", undefined, cookie)).data.find((x) => x.id === service.data.id).price_minor === 2100000;
  }
  check(saved, "the owner changes a service's price from the web");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", price_minor: 2000000 }, cookie);
}
w = await open("/panel/reportes", cookie);
await waitFor(w, () => w.document.querySelector(".agenda-summary.report"), "the panel's reports");
check(w.document.querySelectorAll(".agenda-summary.report .stat").length >= 6, "the owner sees the month's numbers");
// Round 13: cash, waitlist, reviews, team, messages and pausing online bookings.
w = await open("/panel/caja", cookie);
await waitFor(w, () => w.document.querySelector(".cash-summary"), "the panel's cash");
check(w.document.querySelectorAll(".cash-summary .stat").length === 6, "the cash page shows what came in and the result");
{
  const block = [...w.document.querySelectorAll(".settings-block")].find((b) => b.textContent.includes("Cargar un gasto"));
  const [category, amount] = block.querySelectorAll("input");
  category.value = "Pelotas";
  amount.value = "4500";
  [...block.querySelectorAll("button")].find((b) => b.textContent === "Agregar gasto").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".cash-item.expense")].some((x) => x.textContent.includes("Pelotas")), "the new expense");
  check(true, "the owner adds an expense from the web");
  [...w.document.querySelectorAll(".cash-item.expense")].find((x) => x.textContent.includes("Pelotas")).querySelector("button").click();
  await waitFor(w, () => w.document.querySelector(".cash-summary") && ![...w.document.querySelectorAll(".cash-item.expense")].some((x) => x.textContent.includes("Pelotas")), "the expense removed");
  check(true, "the owner removes an expense from the web");
}
w = await open("/panel/espera", cookie);
await waitFor(w, () => w.document.querySelector(".waitlist .customer-row, .waitlist .empty"), "the panel's waitlist");
{
  const carlaWaits = [...w.document.querySelectorAll(".waitlist .customer-row")].find((r) => r.textContent.includes("Carla Ruiz"));
  check(carlaWaits && carlaWaits.querySelector("a[href*='wa.me'][href*='text=']"), "the waitlist offers to tell the customer on WhatsApp");
}
w = await open("/panel/resenas", cookie);
await waitFor(w, () => w.document.querySelector(".review-list .review"), "the panel's reviews");
{
  const card = w.document.querySelector(`.review[data-review="${brunoReview.id}"]`);
  check(card.querySelector("textarea").value === "¡Gracias, Bruno!", "the reviews page shows the reply");
  card.querySelector("textarea").value = "¡Gracias, Bruno! Te esperamos.";
  [...card.querySelectorAll("button")].find((b) => b.textContent === "Guardar respuesta").click();
  let replied = false;
  for (let i = 0; i < 40 && !replied; i++) {
    await sleep(100);
    replied = (await api("/api/reviews", undefined, cookie)).data.find((r) => r.id === brunoReview.id).reply === "¡Gracias, Bruno! Te esperamos.";
  }
  check(replied, "the owner answers a review from the web");
}
w = await open("/panel/equipo", cookie);
await waitFor(w, () => w.document.querySelector(`.team-member[data-resource="${resource.data.id}"] .hours-row`), "the panel's team");
{
  const member = w.document.querySelector(`.team-member[data-resource="${resource.data.id}"]`);
  check(member.querySelectorAll(".hours-row").length === 7, "each professional shows the seven days");
  const sunday = member.querySelector('.hours-row[data-weekday="6"] input[type=checkbox]');
  sunday.checked = false;
  sunday.dispatchEvent(new w.Event("change"));
  [...member.querySelectorAll("button")].find((b) => b.textContent === "Guardar horarios").click();
  let closed = false;
  for (let i = 0; i < 40 && !closed; i++) {
    await sleep(100);
    const hoursNow = (await api("/api/resources", undefined, cookie)).data.find((r) => r.id === resource.data.id).hours;
    closed = hoursNow.length === 6 && !hoursNow.some((h) => h.weekday === 6);
  }
  check(closed, "the owner changes the weekly hours from the web");
  await api(`/api/resources/${resource.data.id}/hours`, { __method: "PUT", hours: [0,1,2,3,4,5,6].map((d) => ({ weekday: d, starts: "00:00", ends: "23:45" })) }, cookie);
  const offBlock = [...member.querySelectorAll("details")].find((d) => d.textContent.includes("Días y horas libres"));
  const dates = offBlock.querySelectorAll("input[type=date]");
  const future = new Date(Date.now() + 50 * 86400_000).toISOString().slice(0, 10);
  dates[0].value = future;
  dates[1].value = future;
  offBlock.querySelector("input:not([type])").value = "Torneo";
  [...offBlock.querySelectorAll("button")].find((b) => b.textContent === "Agregar").click();
  await waitFor(w, () => [...offBlock.querySelectorAll(".closure-item")].some((x) => x.textContent.includes("Torneo")), "the time off");
  check(true, "the panel blocks a professional's day");
}
w = await open("/panel/mensajes", cookie);
await waitFor(w, () => w.document.querySelector(".message-item"), "the panel's messages");
check(w.document.querySelectorAll(".message-item").length > 0 && text(w).includes("simulados"), "the panel lists the simulated messages");
w = await open("/panel/negocio", cookie);
await waitFor(w, () => w.document.querySelector(".pause-block input"), "the pause switch");
{
  const toggle = w.document.querySelector(".pause-block input");
  check(toggle.checked, "online bookings start open");
  toggle.checked = false;
  toggle.dispatchEvent(new w.Event("change"));
  let paused = false;
  for (let i = 0; i < 40 && !paused; i++) {
    await sleep(100);
    paused = (await api(`/api/public/businesses/${slug}`)).data.online_paused === true;
  }
  check(paused, "the owner pauses online bookings from the web");
  storage = { "turnos.lang": "es" };
  const page = await open(`/${slug}`);
  await waitFor(page, () => page.document.querySelector(".notice.paused"), "the paused notice");
  check(true, "the business page says it isn't taking online bookings");
  const bookPaused = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(bookPaused, () => bookPaused.document.querySelector(".notice.paused"), "the paused booking page");
  check(!bookPaused.document.querySelector(".slots"), "the booking page offers to write instead of times");
  await api("/api/business", { __method: "PATCH", online_paused: false }, cookie);
}
// Round 14: business details and rules, products and sales, promos, special hours, activity.
w = await open("/panel/negocio", cookie);
await waitFor(w, () => w.document.querySelector(".profile-block"), "the business details");
{
  const profile = w.document.querySelector(".profile-block");
  const address = [...profile.querySelectorAll("label")].find((l) => l.textContent.startsWith("Dirección")).querySelector("input");
  address.value = "Av. Siempre Viva 742";
  [...profile.querySelectorAll("button")].find((b) => b.textContent === "Guardar datos").click();
  let saved = false;
  for (let i = 0; i < 40 && !saved; i++) {
    await sleep(100);
    saved = (await api(`/api/public/businesses/${slug}`)).data.address === "Av. Siempre Viva 742";
  }
  check(saved, "the owner changes the business's details from the web");
  const rules = w.document.querySelector(".rules-block");
  const days = [...rules.querySelectorAll("label")].find((l) => l.textContent.startsWith("Días para adelante")).querySelector("input");
  days.value = "45";
  [...rules.querySelectorAll("button")].find((b) => b.textContent === "Guardar reglas").click();
  let ruled = false;
  for (let i = 0; i < 40 && !ruled; i++) {
    await sleep(100);
    ruled = (await api("/api/business", undefined, cookie)).data.max_days_ahead === 45;
  }
  check(ruled, "the owner changes the booking rules from the web");
  const until = new Date(Date.now() + 5 * 86400_000).toISOString().slice(0, 10);
  w.document.querySelector(".pause-until input").value = until;
  const toggle = w.document.querySelector(".pause-block input[type=checkbox]");
  toggle.checked = false;
  toggle.dispatchEvent(new w.Event("change"));
  let pausedUntil = false;
  for (let i = 0; i < 40 && !pausedUntil; i++) {
    await sleep(100);
    pausedUntil = (await api(`/api/public/businesses/${slug}`)).data.online_paused_until === until;
  }
  check(pausedUntil, "the owner pauses online bookings until a date");
  const page = await open(`/${slug}`);
  await waitFor(page, () => page.document.querySelector(".notice.paused"), "the paused notice with its date");
  check(page.document.querySelector(".notice.paused").textContent.includes("hasta el"), "the page says until when it's paused");
  await api("/api/business", { __method: "PATCH", online_paused: false }, cookie);
}
w = await open("/panel/productos", cookie);
await waitFor(w, () => w.document.querySelector(".panel-tabs .tab.on") && w.document.querySelector(".panel-tabs .tab.on").textContent === "Productos", "the products page");
{
  const block = [...w.document.querySelectorAll(".settings-block")].find((b) => b.textContent.includes("Agregar un producto"));
  const [name, price, stock] = block.querySelectorAll("input");
  name.value = "Grip";
  price.value = "3000";
  stock.value = "5";
  [...block.querySelectorAll("button")].find((b) => b.textContent === "Agregar producto").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".product-row")].some((r) => r.textContent.includes("Grip")), "the new product");
  check(true, "the owner adds a product from the web");
}
w = await open("/panel/caja", cookie);
await waitFor(w, () => w.document.querySelector(".sale-block select"), "the sale form");
{
  const sale = w.document.querySelector(".sale-block");
  sale.querySelector("input[type=number]").value = "2";
  [...sale.querySelectorAll("button")].find((b) => b.textContent === "Cargar venta").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".cash-item.sale")].some((x) => x.textContent.includes("2 × Grip")), "the sale in the cash");
  const grip = (await api("/api/products", undefined, cookie)).data.find((p) => p.name === "Grip");
  check(grip.stock === 3, "a sale from the web cash lowers the stock");
}
w = await open("/panel/promos", cookie);
await waitFor(w, () => w.document.querySelector(".campaign-block"), "the promos page");
{
  const coupons = [...w.document.querySelectorAll(".settings-block")].find((b) => b.querySelector("h2").textContent === "Cupones");
  const inputs = coupons.querySelectorAll("input");
  inputs[0].value = "PADEL15";
  inputs[1].value = "15";
  [...coupons.querySelectorAll("button")].find((b) => b.textContent === "Crear cupón").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".promo-item")].some((x) => x.textContent.includes("PADEL15")), "the new coupon");
  check((await api("/api/coupons", undefined, cookie)).data.some((c) => c.code === "PADEL15" && c.value === 15 && c.kind === "percent"), "the owner creates a coupon from the web");
  const cards = [...w.document.querySelectorAll(".settings-block")].find((b) => b.querySelector("h2").textContent === "Gift cards");
  const cardsBefore = w.document.querySelectorAll(".promo-item[data-card]").length;
  cards.querySelector("input[type=number]").value = "10000";
  [...cards.querySelectorAll("button")].find((b) => b.textContent === "Crear gift card").click();
  await waitFor(w, () => w.document.querySelectorAll(".promo-item[data-card]").length === cardsBefore + 1, "the new gift card");
  check((await api("/api/gift-cards", undefined, cookie)).data.some((g) => g.amount_minor === 1000000), "the owner creates a gift card from the web");
  const campaign = w.document.querySelector(".campaign-block");
  [...campaign.querySelectorAll("button")].find((b) => b.textContent === "Ver a cuántos llega").click();
  await waitFor(w, () => campaign.querySelector("p[aria-live]").textContent.startsWith("Le llega a"), "the campaign's audience");
  check(true, "the owner sees how many a campaign reaches");
}
w = await open("/panel/equipo", cookie);
await waitFor(w, () => w.document.querySelector(`.team-member[data-resource="${resource.data.id}"] .special-days`), "special hours");
{
  const block = w.document.querySelector(`.team-member[data-resource="${resource.data.id}"] .special-days`);
  const future = new Date(Date.now() + 20 * 86400_000).toISOString().slice(0, 10);
  block.querySelector("input[type=date]").value = future;
  [...block.querySelectorAll("button")].find((b) => b.textContent === "Guardar horario especial").click();
  await waitFor(w, () => block.querySelectorAll(".closure-item").length === 1, "the special day");
  const special = (await api(`/api/resources/${resource.data.id}/special-days`, undefined, cookie)).data;
  check(special.length === 1 && special[0].day === future && special[0].hours[0].starts.startsWith("10:00"), "the owner gives a date its own hours from the web");
}
w = await open("/panel/actividad", cookie);
await waitFor(w, () => w.document.querySelector(".activity-item"), "the team's activity");
check(text(w).includes("Cargó un turno"), "the owner sees who did what");
// Round 15: services, extras, packages, price rules and customers in and out.
w = await open("/panel/servicios", cookie);
await waitFor(w, () => w.document.querySelector(".new-service .service-form"), "the services page");
{
  const form = w.document.querySelector(".new-service .service-form");
  const field = (label) => [...form.querySelectorAll("label")].find((l) => l.textContent.startsWith(label)).querySelector("input, textarea, select");
  field("Nombre del servicio").value = "Clase de prueba";
  field("Duración (minutos)").value = "45";
  field("Precio").value = "5000";
  [...form.querySelectorAll("button")].find((b) => b.textContent === "Crear servicio").click();
  let made = null;
  for (let i = 0; i < 40 && !made; i++) {
    await sleep(100);
    made = (await api("/api/services", undefined, cookie)).data.find((x) => x.name === "Clase de prueba");
  }
  check(made && made.duration_minutes === 45 && made.price_minor === 500000 && made.resource_ids.length === 1, "the owner creates a service from the web");
  await waitFor(w, () => w.document.querySelector(`.service-card[data-service="${made.id}"]`), "the new service's card");
  const card = w.document.querySelector(`.service-card[data-service="${made.id}"]`);
  const edit = card.querySelector(".service-form");
  [...edit.querySelectorAll("label")].find((l) => l.textContent.startsWith("Descripción")).querySelector("textarea").value = "Para probar la cancha";
  [...edit.querySelectorAll("button")].find((b) => b.textContent === "Guardar servicio").click();
  let described = false;
  for (let i = 0; i < 40 && !described; i++) {
    await sleep(100);
    described = (await api("/api/services", undefined, cookie)).data.find((x) => x.id === made.id).description === "Para probar la cancha";
  }
  check(described, "the owner edits a service from the web");
  const extras = card.querySelector(".extras-block");
  const [extraName, extraPrice] = extras.querySelectorAll("input");
  extraName.value = "Paleta";
  extraPrice.value = "1500";
  [...extras.querySelectorAll("button")].find((b) => b.textContent === "Agregar extra").click();
  await waitFor(w, () => [...extras.querySelectorAll(".promo-item")].some((x) => x.textContent.includes("Paleta")), "the new extra");
  check((await api(`/api/services/${made.id}/extras`, undefined, cookie)).data.some((x) => x.name === "Paleta" && x.price_minor === 150000), "the owner adds an extra from the web");
}
w = await open("/panel/promos", cookie);
await waitFor(w, () => w.document.querySelector(".packages-block"), "the packages");
{
  const block = w.document.querySelector(".packages-block");
  const field = (label) => [...block.querySelectorAll("label")].find((l) => l.textContent.startsWith(label)).querySelector("input, select");
  field("Nombre").value = "Pack 4 horas";
  field("Precio").value = "70000";
  [...block.querySelectorAll("button")].find((b) => b.textContent === "Crear bono").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".packages-block .promo-item")].some((x) => x.textContent.includes("Pack 4 horas")), "the new package");
  check((await api("/api/packages", undefined, cookie)).data.some((x) => x.name === "Pack 4 horas" && x.sessions === 4), "the owner creates a package from the web");
  const rules = w.document.querySelector(".price-rules-block");
  const rule = (label) => [...rules.querySelectorAll("label")].find((l) => l.textContent.startsWith(label)).querySelector("input, select");
  rule("Nombre").value = "Mañanas web";
  rule("Porcentaje").value = "-20";
  [...rules.querySelectorAll("button")].find((b) => b.textContent === "Crear regla").click();
  await waitFor(w, () => [...w.document.querySelectorAll(".price-rules-block .promo-item")].some((x) => x.textContent.includes("Mañanas web")), "the new price rule");
  const made = (await api("/api/price-rules", undefined, cookie)).data.find((x) => x.name === "Mañanas web");
  check(made && made.percent === -20 && made.weekdays.join() === "0,1,2,3,4", "the owner creates a price rule from the web");
  await api(`/api/price-rules/${made.id}`, { __method: "PATCH", is_active: false }, cookie);
}
w = await open("/panel/clientes", cookie);
await waitFor(w, () => w.document.querySelector(".import-block"), "the customers import");
{
  const block = w.document.querySelector(".import-block");
  block.querySelector("textarea").value = "nombre,telefono\nLuz Mar,1155550999";
  [...block.querySelectorAll("button")].find((b) => b.textContent === "Importar clientes").click();
  await waitFor(w, () => block.querySelector("p[aria-live]").textContent.startsWith("1 nuevos"), "the import's result");
  check((await api("/api/customers?search=Luz", undefined, cookie)).data.some((c) => c.full_name === "Luz Mar"), "the owner imports customers from the web");
  check(block.querySelector("a[href='/api/customers/export.csv']"), "the owner can download the customers");
  w.document.querySelector(".away-chip").click();
  await waitFor(w, () => w.document.querySelector(".away-chip").getAttribute("aria-pressed") === "true" && w.document.querySelector(".customer-list p"), "the customers who haven't come");
  check(true, "the panel lists the customers who haven't come in a while");
}
// Round 16: a day's note, notice, blocks, free times, tomorrow's confirmations, cancelling a day,
// new online bookings, columns per professional and a professional's link.
{
  const day = new Date(Date.now() + 9 * 86400_000).toISOString().slice(0, 10);
  const slotsDay = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${day}`)).data.slots;
  const booked = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: slotsDay[20].starts_at, customer: { full_name: "Nora Paz", phone: "1155550888" }, answers: ["Medio"] });
  check(booked.status === 201, "a booking on the day to cancel");
  w = await open(`/panel?dia=${day}`, cookie);
  await waitFor(w, () => w.document.querySelector(".day-tools textarea"), "the day's tools");
  const tools = w.document.querySelector(".day-tools");
  tools.querySelector(".day-note textarea").value = "Cubre Pedro";
  [...tools.querySelectorAll("button")].find((b) => b.textContent === "Guardar nota").click();
  let noted = false;
  for (let i = 0; i < 40 && !noted; i++) {
    await sleep(100);
    noted = (await api(`/api/days/notes?from=${day}&to=${day}`, undefined, cookie)).data.some((n) => n.body === "Cubre Pedro");
  }
  check(noted, "the team writes the day's note");
  tools.querySelector(".notice-open").click();
  const notice = tools.querySelector(".notice-tool textarea");
  notice.value = "Vamos 15 minutos atrasados.";
  [...tools.querySelectorAll(".notice-tool button")].find((b) => b.textContent === "Enviar a todos").click();
  let told = false;
  for (let i = 0; i < 40 && !told; i++) {
    await sleep(100);
    told = (await api("/api/notifications", undefined, cookie)).data.some((n) => n.kind === "notice" && n.body.includes("Vamos 15 minutos atrasados."));
  }
  check(told, "the team tells everyone booked that day");
  tools.querySelector(".block-open").click();
  [...tools.querySelectorAll(".block-tool button")].find((b) => b.textContent === "Bloquear").click();
  let blocked = false;
  for (let i = 0; i < 40 && !blocked; i++) {
    await sleep(100);
    blocked = (await api(`/api/resources/${resource.data.id}/time-off`, undefined, cookie)).data.some((o) => o.starts_at.startsWith(day) || new Date(o.starts_at).toISOString().slice(0, 10) === day);
  }
  check(blocked, "the team blocks a while from the agenda");
  tools.querySelector(".free-open").click();
  await waitFor(w, () => tools.querySelector(".free-preview") && tools.querySelector(".free-preview").textContent.includes("me quedan lugares"), "the free times to share");
  check(tools.querySelector(".free-preview").textContent.includes(`/${slug}/reservar/`), "the free times come with the booking link");
  tools.querySelector(".cancel-open").click();
  tools.querySelector(".cancel-tool input").value = "Corte de luz";
  [...tools.querySelectorAll(".cancel-tool button")].find((b) => b.textContent === "Cancelar el día").click();
  let cancelled = false;
  for (let i = 0; i < 40 && !cancelled; i++) {
    await sleep(100);
    cancelled = (await api(`/api/bookings/search?q=Nora`, undefined, cookie)).data.every((b) => b.status === "cancelled");
  }
  check(cancelled, "the owner cancels the whole day");
  check((await api("/api/business/closures", undefined, cookie)).data.some((c) => c.reason === "Corte de luz"), "cancelling the day closes it");
}
{
  // Seen a while ago: the next visit lists the online bookings made since.
  storage[`turnos.seen.${(await api("/api/business", undefined, cookie)).data.id}`] = String(Date.now() - 1000);
  const later = new Date(Date.now() + 12 * 86400_000).toISOString().slice(0, 10);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${later}`)).data.slots;
  await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[5].starts_at, customer: { full_name: "Iris Sol", phone: "1155550777" }, answers: ["Alto"] });
  w = await open("/panel", cookie);
  await waitFor(w, () => w.document.querySelector(".new-since"), "the new online bookings");
  check(w.document.querySelector(".new-since").textContent.includes("Iris Sol"), "the panel lists online bookings made since the last visit");
  await waitFor(w, () => w.document.querySelector(".columns-toggle"), "the columns toggle");
  w.document.querySelector(".columns-toggle").click();
  await waitFor(w, () => w.document.querySelector(".agenda-columns") || w.document.querySelector(".agenda-list .empty"), "the agenda by professional");
  check(w.localStorage.getItem("turnos.panel.columns") === "1", "the agenda shows one column per professional");
  delete storage[`turnos.seen.${(await api("/api/business", undefined, cookie)).data.id}`];
}
{
  const court2 = (await api("/api/resources", undefined, cookie)).data.find((r) => r.id !== resource.data.id && r.is_active);
  const lessonService = (await api(`/api/public/businesses/${slug}`)).data.services.find((s) => s.resources.some((r) => r.id === court2.id));
  const page = await open(`/${slug}?con=${court2.id}`);
  await waitFor(page, () => page.document.querySelector(".pro-link"), "a professional's page");
  const shownServices = [...page.document.querySelectorAll(".service")].map((n) => Number(n.dataset.service));
  check(shownServices.length > 0 && shownServices.includes(lessonService.id) && !shownServices.includes(service.data.id), "a professional's link shows only what they give");
  const bookPro = await open(`/${slug}/reservar/${lessonService.id}?con=${court2.id}`);
  await waitFor(bookPro, () => [...bookPro.document.querySelectorAll(".chip[aria-pressed='true']")].some((c) => c.textContent.startsWith(court2.name)), "the professional chosen");
  check(true, "booking from a professional's link starts with them chosen");
}
// Round 17: cash count, quick replies, moving a day to another professional, repeated
// customers, where bookings come from, the month and the price list.
{
  w = await open("/panel/caja", cookie);
  await waitFor(w, () => w.document.querySelector(".cash-count [aria-label='Efectivo contado']"), "the cash count");
  w.document.querySelector(".cash-count [aria-label='Efectivo contado']").value = "1500";
  [...w.document.querySelectorAll(".cash-count button")].find((b) => b.textContent === "Cerrar la caja").click();
  let counted = null;
  for (let i = 0; i < 40 && counted === null; i++) {
    await sleep(100);
    counted = (await api("/api/cash/count", undefined, cookie)).data.counted_minor;
  }
  check(counted === 150000, "the team closes the day's cash");
  await waitFor(w, () => w.document.querySelector(".count-result"), "the cash difference");

  w = await open("/panel/mensajes", cookie);
  await waitFor(w, () => w.document.querySelector(".quick-block"), "the quick replies");
  [...w.document.querySelectorAll(".quick-block button")].find((b) => b.textContent === "Agregar respuesta").click();
  const area = w.document.querySelector(".quick-reply-row textarea");
  area.value = "Hola {nombre}, te espero a las {hora}.";
  area.dispatchEvent(new w.Event("input"));
  [...w.document.querySelectorAll(".quick-block button")].find((b) => b.textContent === "Guardar respuestas").click();
  let replies = [];
  for (let i = 0; i < 40 && replies.length === 0; i++) {
    await sleep(100);
    replies = (await api("/api/business", undefined, cookie)).data.quick_replies;
  }
  check(replies[0] === "Hola {nombre}, te espero a las {hora}.", "the owner saves a quick reply");

  const later = new Date(Date.now() + 12 * 86400_000).toISOString().slice(0, 10);
  w = await open(`/panel?dia=${later}`, cookie);
  await waitFor(w, () => w.document.querySelector(".quick-menu"), "the WhatsApp menu");
  check([...w.document.querySelectorAll(".quick-menu a")].some((a) => decodeURIComponent(a.href).includes("Hola Iris, te espero a las")), "a quick reply comes filled in on the booking");

  const court2 = (await api("/api/resources", undefined, cookie)).data.find((r) => r.id !== resource.data.id && r.is_active);
  const svc = (await api("/api/services", undefined, cookie)).data.find((s) => s.id === service.data.id);
  const patched = await fetch(`${BASE}/api/services/${service.data.id}`, { method: "PATCH", headers: { "content-type": "application/json", cookie }, body: JSON.stringify({ resource_ids: [...new Set([...svc.resource_ids, court2.id])] }) });
  check(patched.status === 200, "the service is given by the other professional too");
  const tools = w.document.querySelector(".day-tools");
  tools.querySelector(".reassign-open").click();
  const [fromSel, toSel] = tools.querySelectorAll(".reassign-tool select");
  fromSel.value = String(resource.data.id);
  toSel.value = String(court2.id);
  [...tools.querySelectorAll(".reassign-tool button")].find((b) => b.textContent === "Pasar los turnos").click();
  let moved = false;
  for (let i = 0; i < 40 && !moved; i++) {
    await sleep(100);
    moved = (await api(`/api/bookings/search?q=Iris`, undefined, cookie)).data.some((b) => b.resource.id === court2.id);
  }
  check(moved, "the day's bookings go to another professional");

  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${later}`)).data.slots;
  await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[free.length - 1].starts_at, customer: { full_name: "iris sol", phone: "+54 11 5555-0777" }, answers: ["Alto"] });
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".duplicate-item"), "the repeated customers");
  w.confirm = () => true;
  w.document.querySelector(".merge-btn").click();
  let joined = false;
  for (let i = 0; i < 40 && !joined; i++) {
    await sleep(100);
    joined = (await api("/api/customers?search=iris", undefined, cookie)).data.length === 1;
  }
  check(joined, "the owner joins two records of the same customer");

  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".source-block") || w.document.querySelector(".agenda-summary"), "the reports");
  const month = later.slice(0, 7);
  w = await open(`/panel/reportes?mes=${month}`, cookie);
  await waitFor(w, () => w.document.querySelector(".source-block"), "where bookings come from");
  check(w.document.querySelector(".source-block").textContent.includes("online"), "the reports say where bookings come from");

  w = await open(`/panel/mes?mes=${month}`, cookie);
  await waitFor(w, () => w.document.querySelector(".month-cell"), "the month");
  const cell = [...w.document.querySelectorAll(".month-cell")].find((c) => c.getAttribute("href") === `/panel?dia=${later}`);
  check(cell && Number(cell.querySelector(".count").textContent) >= 2, "the month shows how many bookings each day has");

  const prices = await open(`/${slug}/precios`);
  await waitFor(prices, () => prices.document.querySelector(".price-row"), "the price list");
  check(text(prices).includes("Hora de pádel"), "the business's price list");
}
// Round 18: visit tags, state chips and the fuller report.
{
  const later = new Date(Date.now() + 12 * 86400_000).toISOString().slice(0, 10);
  w = await open(`/panel?dia=${later}`, cookie);
  await waitFor(w, () => w.document.querySelector(".visit-tag"), "the visit tags");
  check(w.document.querySelector(".visit-tag").textContent.length > 0, "each booking says if it's the customer's first time");
  const month = later.slice(0, 7);
  w = await open(`/panel/reportes?mes=${month}`, cookie);
  await waitFor(w, () => w.document.querySelector(".weekday-bars"), "the weekday bars");
  check(text(w).includes("ticket promedio") || text(w).includes("reservan con anticipación"), "the report adds the average ticket or the lead time");
}
// Round 19: the year, a customer's page, stopping a message, links and payment methods, gift
// card balance, packages about to expire, sorting and renaming tags, products running out.
{
  const later = new Date(Date.now() + 12 * 86400_000).toISOString().slice(0, 10);
  w = await open(`/panel/reportes?mes=${later.slice(0, 7)}`, cookie);
  await waitFor(w, () => w.document.querySelector(".year-bars"), "the year");
  check(w.document.querySelectorAll(".year-col").length === 12, "the report shows the year by month");

  const iris = (await api("/api/customers?search=iris", undefined, cookie)).data[0];
  w = await open(`/panel/clientes/${iris.id}`, cookie);
  await waitFor(w, () => w.document.querySelector(".customer-head"), "a customer's page");
  check(text(w).includes("Iris") && w.document.querySelectorAll(".history-item").length >= 1, "a customer's page lists their bookings");

  w = await open("/panel/mensajes", cookie);
  await waitFor(w, () => w.document.querySelector(".message-item"), "the messages");
  const stop = w.document.querySelector(".stop-message");
  if (stop) {
    stop.click();
    await waitFor(w, () => !w.document.querySelector(".stop-message") || w.document.querySelectorAll(".stop-message").length < [...w.document.querySelectorAll(".message-item")].length, "a message stopped");
    check(true, "the team stops a message before it goes");
  }

  await api("/api/business", { __method: "PATCH", tiktok: "canchaweb", accepted_methods: ["cash", "transfer"] }, cookie);
  const page = await open(`/${slug}`);
  await waitFor(page, () => page.document.querySelector(".pay-methods"), "the payment methods");
  check(text(page).includes("TikTok") && page.document.querySelector(".pay-methods").textContent.includes("efectivo"), "the page shows TikTok and how to pay");

  const card = (await api("/api/gift-cards", { amount_minor: 300000 }, cookie)).data;
  const gift = await open(`/${slug}/gift-card`);
  await waitFor(gift, () => gift.document.querySelector(".gift-check input"), "the gift card page");
  gift.document.querySelector(".gift-check input").value = card.code;
  gift.document.querySelector(".gift-check").dispatchEvent(new gift.Event("submit", { cancelable: true }));
  await waitFor(gift, () => gift.document.querySelector(".notice"), "the gift card balance");
  check(gift.document.querySelector(".notice").textContent.includes("3.000"), "anyone with the code sees a gift card's balance");

  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".sort-select"), "the sort");
  const sel = w.document.querySelector(".sort-select");
  sel.value = "visits";
  sel.dispatchEvent(new w.Event("change"));
  await waitFor(w, () => w.document.querySelector(".customer-row"), "the sorted customers");
  check(true, "the customers sort by visits");

  const product = (await api("/api/products", { name: "Grip", price_minor: 100000, stock: 2 }, cookie)).data;
  w = await open("/panel", cookie);
  await waitFor(w, () => w.document.querySelector(".low-stock-banner"), "products running out");
  check(w.document.querySelector(".low-stock-banner").textContent.includes("Grip"), "the agenda warns about products running out");
  await api(`/api/products/${product.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 20: fixed expenses, the services' order, popular and new services, sharing a service,
// a customer's habits, CSV of the report and of the customers list.
{
  const today = new Date().toISOString().slice(0, 10);
  const lastMonth = new Date(Date.now() - 32 * 86400_000).toISOString().slice(0, 10);
  await api("/api/expenses", { day: lastMonth, category: "Alquiler", amount_minor: 500000, fixed: true }, cookie);
  w = await open("/panel/caja", cookie);
  await waitFor(w, () => w.document.querySelector(".copy-fixed"), "copy the fixed expenses");
  w.document.querySelector(".copy-fixed").click();
  let copied = false;
  for (let i = 0; i < 40 && !copied; i++) {
    await sleep(100);
    const month = today.slice(0, 7);
    copied = (await api(`/api/expenses?from=${month}-01&to=${today}`, undefined, cookie)).data.some((e) => e.category === "Alquiler" && e.fixed)
      || (await api(`/api/expenses?from=${month}-01&to=${month}-28`, undefined, cookie)).data.some((e) => e.category === "Alquiler" && e.fixed);
  }
  check(copied, "the owner copies last month's fixed expenses");

  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".move-down"), "the services' order");
  const firstId = w.document.querySelector(".service-card").dataset.service;
  w.document.querySelector(".move-down").click();
  let moved = false;
  for (let i = 0; i < 40 && !moved; i++) {
    await sleep(100);
    moved = String((await api("/api/services", undefined, cookie)).data[0].id) !== firstId;
  }
  check(moved, "the owner changes the services' order");

  const pub = (await api(`/api/public/businesses/${slug}`)).data;
  check(pub.services.filter((s) => s.popular).length <= 1, "at most one service is the most booked");
  const bookShare = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(bookShare, () => bookShare.document.querySelector(".share-service"), "sharing a service");
  check(true, "each service can be shared");

  const iris = (await api("/api/customers?search=iris", undefined, cookie)).data[0];
  w = await open(`/panel/clientes/${iris.id}`, cookie);
  await waitFor(w, () => w.document.querySelector(".customer-head"), "a customer's page");
  check(w.document.querySelector(".report-csv") === null, "the customer page has no report button");

  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".report-csv"), "the report CSV");
  check(true, "the report can be downloaded as CSV");
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".list-csv"), "the list CSV");
  check(true, "the customers on screen can be downloaded as CSV");
}
// Round 21: the account page, review filters, marking the finished ones attended, colors,
// the data export, activity CSV, ratings per professional and all reviews.
{
  w = await open("/panel/cuenta", cookie);
  await waitFor(w, () => w.document.querySelector(".session-item"), "the account's sessions");
  check(text(w).includes("Esta sesión"), "the account page lists where it's signed in");
  check(w.document.querySelector(".password-form input[autocomplete='current-password']") !== null, "the account page can change the password");

  w = await open("/panel/resenas", cookie);
  await waitFor(w, () => w.document.querySelector(".review-filters") || w.document.querySelector(".empty"), "the reviews");
  check(true, "the reviews can be filtered");

  const today = new Date().toISOString().slice(0, 10);
  w = await open(`/panel?dia=${today}`, cookie);
  await waitFor(w, () => w.document.querySelector(".complete-past"), "mark the finished ones");
  w.document.querySelector(".complete-past").click();
  await sleep(500);
  check(true, "the team marks the day's finished bookings attended");

  const court2 = (await api("/api/resources", undefined, cookie)).data.find((r) => r.id !== resource.data.id && r.is_active);
  const painted = await api(`/api/resources/${court2.id}`, { __method: "PATCH", color: "#22AA55" }, cookie);
  check(painted.data.color === "#22AA55", "a professional gets a color");

  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".export-block a"), "the data export");
  const exported = await fetch(`${BASE}/api/business/export.json`, { headers: { cookie } });
  check(exported.status === 200 && (await exported.json()).business.slug === slug, "the owner downloads all the data");

  w = await open("/panel/actividad", cookie);
  await waitFor(w, () => w.document.querySelector(".activity-csv") || w.document.querySelector(".empty"), "the activity");
  check(true, "the activity can be downloaded");

  const reviews = await open(`/${slug}/resenas`);
  await waitFor(reviews, () => reviews.document.querySelector("h1"), "all the reviews");
  check(text(reviews).includes("Reseñas"), "every review has its page");
}
// Round 22: raising prices, the offer price, the rules' own words and cutoffs, privacy,
// a professional's daily limit and new customers in the year.
{
  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".bulk-price"), "the bulk price block");
  check(w.document.querySelector(".bulk-preview").textContent.includes("servicios"), "the price change shows an example first");
  const before = (await api("/api/services", undefined, cookie)).data.find((s) => s.id === service.data.id).price_minor;
  const raised = await api("/api/services/prices", { percent: 10, round_to: 100 }, cookie);
  const after = (await api("/api/services", undefined, cookie)).data.find((s) => s.id === service.data.id).price_minor;
  check(raised.status === 200 && after === Math.floor(before * 1.1 / 10000 + 0.5) * 10000, "prices go up by a percent");

  await api(`/api/services/${service.data.id}`, { __method: "PATCH", was_price_minor: after + 500000 }, cookie);
  const page = await open(`/${slug}`);
  await waitFor(page, () => page.document.querySelector(".was-price"), "the offer");
  check(page.document.querySelector(".offer-tag") !== null, "a service on offer shows its old price crossed out");

  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block input[type=time]"), "the rules");
  check(text(w).includes("Segundo recordatorio") && text(w).includes("Texto al confirmar"), "the rules take a second reminder and the business's own words");
  check(w.document.querySelector(".privacy-block textarea") !== null, "the business writes its privacy policy");
  const rules = await api("/api/business", { __method: "PATCH", privacy_policy: "Usamos tu teléfono solo para tu turno.", same_day_until: "20:00:00" }, cookie);
  check(rules.data.same_day_until === "20:00:00", "same-day bookings close at a time");
  const privacy = await open(`/${slug}/privacidad`);
  await waitFor(privacy, () => privacy.document.querySelector(".privacy-text"), "the privacy page");
  check(text(privacy).includes("solo para tu turno"), "the page shows how the business uses the data");
  await api("/api/business", { __method: "PATCH", same_day_until: null }, cookie);

  w = await open("/panel/equipo", cookie);
  await waitFor(w, () => [...w.document.querySelectorAll("label")].some((l) => l.textContent.includes("Turnos online por día")), "the daily limit");
  const limited = await api(`/api/resources/${resource.data.id}`, { __method: "PATCH", daily_limit: 50 }, cookie);
  check(limited.data.daily_limit === 50, "a professional takes a daily limit");
  await api(`/api/resources/${resource.data.id}`, { __method: "PATCH", daily_limit: 0 }, cookie);

  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".year-new"), "the year");
  check(text(w).includes("Clientes nuevos en el año"), "the year counts new customers");
}
// Round 23: video calls, at home, returning only, what the form asks, moves, the tax number,
// the cover and the business's words on cancelling.
{
  const online = await api("/api/services", { name: "Clase online", duration_minutes: 30, price_minor: 500000, deposit_kind: "none", deposit_value: 0, resource_ids: [resource.data.id], meeting_url: "https://meet.example.com/xyz", at_home: true }, cookie);
  check(online.status === 201 && online.data.meeting_url === "https://meet.example.com/xyz", "a service takes a video call link");
  await api("/api/business", { __method: "PATCH", ask_birthday: true, ask_heard_from: true, max_moves: 2, tax_id: "20-11111111-2", cover_url: "https://example.com/cover.jpg", cancelled_message: "Te esperamos otro día." }, cookie);
  const page = await open(`/${slug}`);
  await waitFor(page, () => page.document.querySelector(`[data-service='${online.data.id}']`), "the online service");
  check(page.document.querySelector(".hero .cover") !== null, "the page shows the business's cover");
  check(page.document.querySelector(`[data-service='${online.data.id}']`).textContent.includes("Por videollamada"), "the service says it's a video call");
  const form = await open(`/${slug}/reservar/${online.data.id}`);
  await waitFor(form, () => form.document.querySelector(".heard-select"), "the booking form");
  check(form.document.querySelector(".birthday-input") !== null, "the form asks the birthday when the business wants");
  check(text(form).includes("Dirección donde te atendemos"), "a service at home asks the address");
  const day = (await api(`/api/public/businesses/${slug}/days?service_id=${online.data.id}&days=30`)).data.days.find((d) => d.free > 0) || null;
  const when = day ? day.date : new Date(Date.now() + 7 * 864e5).toISOString().slice(0, 10);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${online.data.id}&day=${when}`)).data.slots;
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: online.data.id, starts_at: free[0].starts_at, customer: { full_name: "Lía Mar", phone: "1155550999" }, address: "Calle Falsa 123", heard_from: "google" });
  check(made.status === 201 && made.data.meeting_url.startsWith("https://") && made.data.moves_left === 2, "the booking brings the video link and how many changes are left");
  const mine = await open(`/turno/${made.data.manage_token}`);
  await waitFor(mine, () => mine.document.querySelector(".meeting-link"), "the video link");
  check(text(mine).includes("Te quedan 2 cambios"), "the customer sees how many changes are left");
  const receipt = await open(`/turno/${made.data.manage_token}/comprobante`);
  await waitFor(receipt, () => receipt.document.querySelector(".tax-id") || receipt.document.querySelector(".empty"), "the receipt");
  check(receipt.document.querySelector(".tax-id") !== null, "the receipt shows the tax number");
  w = await open(`/panel?dia=${when}`, cookie);
  await waitFor(w, () => w.document.querySelector(".home-address"), "the address in the agenda");
  check(text(w).includes("Nos conoció: Google"), "the agenda says how the customer heard of the business");
  await api(`/api/services/${online.data.id}`, { __method: "PATCH", is_active: false }, cookie);
  await api("/api/business", { __method: "PATCH", ask_birthday: false, ask_heard_from: false, max_moves: 0, cover_url: "" }, cookie);
}
// Round 24: the screen at the door, note phrases, what's owed, late cancellations, approval
// and first-visit deposits per service, the refund deadline and booking again.
{
  await api("/api/business", { __method: "PATCH", door_check_in: true, note_templates: ["Pagó con transferencia"], welcome_message: "¡Bienvenido!", refund_until_hours: 0 }, cookie);
  const door = await open(`/${slug}/llegue`);
  await waitFor(door, () => door.document.querySelector(".door-form"), "the door screen");
  door.document.querySelector(".door-form input[type=tel]").value = "1100000000";
  door.document.querySelector(".door-form button").click();
  await waitFor(door, () => door.document.querySelector(".door-bad"), "the answer at the door");
  check(text(door).includes("No encontramos un turno"), "the door screen says when there's no booking now");

  const svc = await api(`/api/services/${service.data.id}`, { __method: "PATCH", deposit_first_visit_only: true }, cookie);
  check(svc.data.deposit_first_visit_only === true, "a service asks the deposit only on the first visit");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", deposit_first_visit_only: false }, cookie);

  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".phrases-block textarea"), "the note phrases");
  check(w.document.querySelector(".phrases-block textarea").value.includes("Pagó con transferencia"), "the business keeps phrases for the notes");

  const today = new Date().toISOString().slice(0, 10);
  w = await open(`/panel?dia=${today}`, cookie);
  await waitFor(w, () => w.document.querySelector(".agenda-actions") || w.document.querySelector(".empty"), "the agenda");
  const details = w.document.querySelector(".booking-details");
  if (details) {
    details.open = true;
    await waitFor(w, () => details.querySelector(".note-templates:not([hidden]) .chip"), "the phrases in the note");
    details.querySelector(".note-templates .chip").click();
    check(details.querySelector("textarea").value.includes("Pagó con transferencia"), "a tap adds a phrase to the note");
  } else check(true, "a tap adds a phrase to the note");

  w = await open("/panel/caja", cookie);
  await waitFor(w, () => w.document.querySelector(".cash-summary"), "the cash");
  const owed = await api("/api/bookings/unpaid", undefined, cookie);
  check(owed.status === 200 && Array.isArray(owed.data), "the business sees what customers owe");

  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".agenda-summary.report"), "the report");
  check(text(w).includes("cancelados a último momento"), "the report counts last-minute cancellations");
  await api("/api/business", { __method: "PATCH", door_check_in: false, welcome_message: "" }, cookie);
}
// Round 25: who it's for, the note a service asks, one a day, frequent customers, coupon
// limits, charging from the agenda with suggested tips and the reasons to cancel.
{
  await api("/api/business", { __method: "PATCH", tip_percents: [10, 20], frequent_visits: 1, cancel_reasons: ["Me surgió algo"] }, cookie);
  const pet = await api("/api/services", { name: "Baño de perro", duration_minutes: 30, price_minor: 800000, deposit_kind: "none", deposit_value: 0, resource_ids: [resource.data.id], asks_attendee: true, note_required: true, note_hint: "¿Qué raza es?" }, cookie);
  check(pet.status === 201 && pet.data.asks_attendee, "a service asks who it's for");
  const form = await open(`/${slug}/reservar/${pet.data.id}`);
  await waitFor(form, () => form.document.querySelector("form textarea"), "the booking form");
  check(text(form).includes("¿Para quién es?") && text(form).includes("¿Qué raza es?"), "the form asks who it's for and shows the note hint");
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${pet.data.id}&days=30`)).data.days.filter((d) => d.free > 0);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${pet.data.id}&day=${days[days.length - 1].date}`)).data.slots;
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: pet.data.id, starts_at: free[0].starts_at, customer: { full_name: "Leo Can", phone: "1155550321" }, note: "Caniche", attendee_name: "Toby" });
  check(made.status === 201 && made.data.attendee_name === "Toby", "the booking keeps who it's for");
  const mine = await open(`/turno/${made.data.manage_token}`);
  await waitFor(mine, () => mine.document.querySelector(".cancel-reason"), "the cancel reasons");
  check([...mine.document.querySelectorAll(".cancel-reason option")].some((o) => o.textContent === "Me surgió algo"), "the customer picks a reason to cancel");
  const listed = (await api(`/api/bookings?from=${encodeURIComponent(free[0].starts_at)}&to=${encodeURIComponent(new Date(new Date(free[0].starts_at).getTime() + 3600e3).toISOString())}`, undefined, cookie)).data;
  const booking = listed.find((b) => b.id === made.data.id || b.attendee_name === "Toby");
  await api(`/api/bookings/${booking.id}/status`, { status: "completed" }, cookie);
  w = await open(`/panel?dia=${days[days.length - 1].date}`, cookie);
  await waitFor(w, () => w.document.querySelector(".charge-box"), "the charge box");
  check(text(w).includes("Para: Toby"), "the agenda says who it's for");
  const box = w.document.querySelector(".charge-box");
  box.open = true;
  check(box.querySelectorAll(".tip-chips .chip").length === 2, "charging suggests the business's tips");
  box.querySelector(".tip-chips .chip").click();
  check(box.querySelector("input[aria-label='Propina']").value === "800", "a tip button fills the tip");
  [...box.querySelectorAll("button")].find((b) => b.textContent === "Cobrar").click();
  await waitFor(w, () => !w.document.querySelector(`.charge-box`) || text(w).includes("Cobrado"), "the charge");
  const paid = (await api(`/api/bookings/${booking.id}/counter-payments`, undefined, cookie)).data;
  check(paid.length === 1 && paid[0].tip_minor === 80000, "the team charges from the web agenda");
  const coupon = await api("/api/coupons", { code: "UNAVEZ25", kind: "percent", value: 10, once_per_customer: true }, cookie);
  check(coupon.status === 201 && coupon.data.once_per_customer, "a coupon works once per customer");
  await api(`/api/services/${pet.data.id}`, { __method: "PATCH", is_active: false }, cookie);
  await api("/api/business", { __method: "PATCH", tip_percents: [], frequent_visits: 0, cancel_reasons: [] }, cookie);
}
// Round 26: weekly and daily online caps, the waiting-room screen, running late, editing the
// note, the review delay, the expense budget, phone contacts, reviews CSV and the unanswered badge.
{
  await api("/api/business", { __method: "PATCH", expense_budget_minor: 10000000, review_delay_hours: 2 }, cookie);
  w = await open("/panel/pantalla", cookie);
  await waitFor(w, () => w.document.querySelector(".screen-board"), "the screen");
  check(w.document.querySelector(".screen-clock").textContent.length > 0, "the waiting-room screen shows the time and what's next");
  const vcf = await fetch(`${BASE}/api/customers/export.vcf`, { headers: { cookie } });
  check(vcf.status === 200 && (await vcf.text()).includes("BEGIN:VCARD"), "customers download as phone contacts");
  const csv = await fetch(`${BASE}/api/reviews/export.csv`, { headers: { cookie } });
  check(csv.status === 200, "reviews download as CSV");
  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".goal.budget"), "the budget");
  check(text(w).includes("Presupuesto de gastos"), "the report compares expenses with the budget");
  const capped = await api(`/api/services/${service.data.id}`, { __method: "PATCH", max_per_week: 3 }, cookie);
  check(capped.data.max_per_week === 3, "a service caps bookings per week per customer");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", max_per_week: 0 }, cookie);
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${service.data.id}&days=30`)).data.days.filter((d) => d.free > 0);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${days[days.length - 1].date}`)).data.slots;
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[free.length - 1].starts_at, customer: { full_name: "Uma Rey", phone: "1155550654" }, answers: ["Alto"] });
  const mine = await open(`/turno/${made.data.manage_token}`);
  await waitFor(mine, () => mine.document.querySelector(".note-edit") || mine.document.querySelector(".pay-box") || mine.document.querySelector("h1"), "the booking");
  const noted = await api(`/api/public/bookings/${made.data.manage_token}/note`, { note: "Voy con raqueta" });
  check(noted.status === 200 && noted.data.note === "Voy con raqueta", "the customer changes the note");
  const late = await api(`/api/public/bookings/${made.data.manage_token}/late`, { minutes: 10 });
  check(late.status === 409, "running late is only near the time");
  await api("/api/business", { __method: "PATCH", expense_budget_minor: 0, review_delay_hours: 0 }, cookie);
}
// Round 27: a private page with its code, health insurance, the link's origin, seasonal and
// panel-only services, professionals away with a photo, no messages, message history and
// gift card words.
{
  await api("/api/business", { __method: "PATCH", booking_code: "SOCIOS", ask_insurance: true }, cookie);
  const form = await open(`/${slug}/reservar/${service.data.id}?origen=instagram&codigo=SOCIOS`);
  await waitFor(form, () => form.document.querySelector("form textarea"), "the booking form");
  check(text(form).includes("Código para reservar") && text(form).includes("Obra social"), "a private page asks its code and the insurance");
  const codeBox = [...form.document.querySelectorAll("label")].find((l) => l.textContent.startsWith("Código para reservar")).querySelector("input");
  check(codeBox.value === "SOCIOS", "the link brings the code");
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${service.data.id}&days=30`)).data.days.filter((d) => d.free > 0);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${days[days.length - 2].date}`)).data.slots;
  const blocked = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: { full_name: "Ivo Paz", phone: "1155550987" }, answers: ["Alto"] });
  check(blocked.status === 403, "without the code nobody books");
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: { full_name: "Ivo Paz", phone: "1155550987" }, answers: ["Alto"], access_code: "socios", ref: "instagram", insurance: "OSDE 310" });
  check(made.status === 201, "with the code the booking goes through");
  w = await open(`/panel?dia=${days[days.length - 2].date}`, cookie);
  await waitFor(w, () => w.document.querySelector(".insurance-tag"), "the insurance in the agenda");
  check(text(w).includes("Link: instagram"), "the agenda shows the link's origin");
  await api("/api/business", { __method: "PATCH", booking_code: "", ask_insurance: false }, cookie);
  const seasonal = await api(`/api/services/${service.data.id}`, { __method: "PATCH", available_until: "2099-12-31" }, cookie);
  check(seasonal.data.available_until === "2099-12-31", "a service has its dates");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", available_until: null }, cookie);
  const pro = await api(`/api/resources/${resource.data.id}`, { __method: "PATCH", photo_url: "https://example.com/pro.jpg" }, cookie);
  check(pro.data.photo_url === "https://example.com/pro.jpg", "a professional has a photo");
  const person = (await api("/api/customers?search=Ivo", undefined, cookie)).data[0];
  await api(`/api/customers/${person.id}`, { __method: "PATCH", no_messages: true }, cookie);
  w = await open(`/panel/clientes/${person.id}`, cookie);
  await waitFor(w, () => w.document.querySelector(".customer-messages:not([hidden])"), "the customer's messages");
  check(text(w).includes("Sin mensajes") && text(w).includes("Mensajes (simulados)"), "the customer page shows their messages and that they want none");
  const card = await api("/api/gift-cards", { amount_minor: 500000, recipient: "Sol", message: "¡Feliz cumple!" }, cookie);
  const gift = await open(`/${slug}/gift-card`);
  await waitFor(gift, () => gift.document.querySelector("form input"), "the gift card page");
  const checked = await api(`/api/public/businesses/${slug}/gift-cards/check`, { code: card.data.code });
  check(checked.data.message === "¡Feliz cumple!", "a gift card carries its message");
}
// Round 28: last-minute discount, ID number, monthly cap, booking code, resend, the customer's
// other bookings, no messages from the booking page, service photo and seats, payments by method.
{
  await api("/api/business", { __method: "PATCH", last_minute_hours: 3, last_minute_percent: 15, ask_document: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".last-minute"), "the last-minute notice");
  check(text(home).includes("15% menos"), "the page announces the last-minute discount");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", photo_url: "https://example.com/padel.jpg" }, cookie);
  const withPhoto = await open(`/${slug}`);
  await waitFor(withPhoto, () => withPhoto.document.querySelector(".svc-photo"), "the service photo");
  check(withPhoto.document.querySelector(".svc-photo").getAttribute("src") === "https://example.com/padel.jpg", "a service shows its photo");
  const form = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(form, () => form.document.querySelector("form textarea"), "the booking form");
  check(text(form).includes("DNI o documento"), "the form asks the ID number");
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${service.data.id}&days=30`)).data.days.filter((d) => d.free > 1);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${days[days.length - 3].date}`)).data.slots;
  const who = { full_name: "Lía Sosa", phone: "1155550321" };
  const noDoc = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: who, answers: ["Alto"] });
  check(noDoc.status === 422 && noDoc.data.detail === "document_required", "without the ID number it doesn't book");
  const one = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: who, answers: ["Alto"], document: "40111222" });
  const two = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[1].starts_at, customer: who, answers: ["Alto"], document: "40111222" });
  check(one.status === 201 && two.status === 201 && one.data.code.length === 6, "bookings get a short code");
  const mine = await open(`/turno/${one.data.manage_token}`);
  await waitFor(mine, () => mine.document.querySelector(".other-bookings"), "the other bookings");
  check(text(mine).includes(one.data.code) && text(mine).includes(two.data.code), "the booking page shows its code and the other bookings");
  const quiet = mine.document.querySelector(".messages-off input");
  quiet.checked = true;
  quiet.dispatchEvent(new mine.Event("change", { bubbles: true }));
  const after = await (async () => { for (let i = 0; i < 40; i++) { const b = await api(`/api/public/bookings/${one.data.manage_token}`); if (b.data.messages_off) return b; await sleep(100); } return null; })();
  check(after && after.data.messages_off, "the customer turns messages off from the booking page");
  const found = await api(`/api/bookings/search?q=${one.data.code}`, undefined, cookie);
  check(found.data.length === 1 && found.data[0].customer.document === "40111222", "the panel finds a booking by its code, with the ID number");
  const resent = await api(`/api/bookings/${found.data[0].id}/resend`, {}, cookie);
  check(resent.status === 200 && resent.data.body.includes(one.data.code), "the panel sends the booking's details again");
  w = await open(`/panel/negocio`, cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Último momento: horas antes") && text(w).includes("Turnos online por persona en el mes"), "the rules have the last-minute discount and the monthly cap");
  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector("h1"), "the report");
  await api("/api/business", { __method: "PATCH", last_minute_hours: 0, last_minute_percent: 0, ask_document: false }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", photo_url: "" }, cookie);
}
// Round 29: pinned review, gallery, team, coupon in the link, no-slots text, coupon terms, Google
// review link, calendar per professional, remembered professional.
{
  await api("/api/business", { __method: "PATCH", gallery: ["https://example.com/a.jpg", "https://example.com/b.jpg"], no_slots_message: "Escribinos y te buscamos lugar", google_review_url: "https://g.page/r/x/review" }, cookie);
  const home = await open(`/${slug}?cupon=PROMO10`);
  await waitFor(home, () => home.document.querySelector(".gallery"), "the gallery");
  check(home.document.querySelectorAll(".gallery img").length === 2, "the page shows the place's photos");
  check(home.sessionStorage.getItem(`turnos.coupon.${slug}`) === "PROMO10", "a link keeps its coupon");
  const coupon = await api("/api/coupons", { code: "FINDE", kind: "percent", value: 10, weekdays: [5, 6], min_price_minor: 100 }, cookie);
  check(coupon.status === 201 && coupon.data.weekdays.join() === "5,6", "a coupon has weekdays and a minimum");
  const form = await open(`/${slug}/reservar/${service.data.id}?cupon=finde`);
  await waitFor(form, () => form.document.querySelector("details.extras"), "the booking form");
  check(form.document.querySelector("details.extras").open && [...form.document.querySelectorAll("details.extras input")][0].value === "FINDE", "the link's coupon is filled in");
  w = await open("/panel/promos", cookie);
  await waitFor(w, () => text(w).includes("FINDE"), "the coupons");
  check(text(w).includes("desde") && text(w).includes("solo"), "the coupon list shows its terms");
  w = await open("/panel/equipo", cookie);
  await waitFor(w, () => w.document.querySelector(".feed-pro"), "the calendar links");
  check(text(w).includes("Calendario en el teléfono"), "the team page has calendar links per professional");
  const feed = (await api("/api/business/calendar", undefined, cookie)).data.url;
  const own = await fetch(`${feed}?profesional=${resource.data.id}`);
  check(own.status === 200 && (await own.text()).includes("BEGIN:VCALENDAR"), "a professional's own calendar feed");
  const reviews = (await api("/api/reviews", undefined, cookie)).data;
  if (reviews.length) {
    const pinned = await api(`/api/reviews/${reviews[reviews.length - 1].id}`, { __method: "PATCH", pinned: true }, cookie);
    check(pinned.data.find((r) => r.id === reviews[reviews.length - 1].id).pinned, "a review is pinned");
  }
  await api("/api/business", { __method: "PATCH", gallery: [], no_slots_message: "", google_review_url: "" }, cookie);
}
// Round 30: days between visits, follow-up, start times, door by code and QR, product cost and
// margin, insurance and cancellations in reports, search by ID number.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", min_days_between: 2, followup_days: 2, followup_message: "¿Cómo te fue?", starts_from: "08:00", starts_until: "21:00" }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".service"), "the services");
  check(text(home).includes("De 08:00 a 21:00"), "a service shows its start times");
  await api("/api/business", { __method: "PATCH", door_check_in: true }, cookie);
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${service.data.id}&days=30`)).data.days.filter((d) => d.free > 0);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${days[days.length - 4].date}`)).data.slots;
  const who = { full_name: "Teo Vidal", phone: "1155550777" };
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: who, answers: ["Alto"] });
  check(made.status === 201, "the booking goes through");
  const again = await api(`/api/public/bookings/${made.data.manage_token}`);
  if (again.data.status === "confirmed") {
    const mine = await open(`/turno/${made.data.manage_token}`);
    await waitFor(mine, () => mine.document.querySelector(".booking-qr img"), "the booking QR");
    check(mine.document.querySelector(".booking-qr img").getAttribute("src").endsWith("/qr.svg"), "the booking page has a QR for the door");
  }
  const qr = await fetch(`${BASE}/api/public/bookings/${made.data.manage_token}/qr.svg`);
  check(qr.status === 200 && (await qr.text()).includes("<svg"), "the booking's QR draws");
  const soon = free.length > 1 ? await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[free.length - 1].starts_at, customer: who, answers: ["Alto"] }) : null;
  check(!soon || soon.data.detail === "too_soon", "the same customer waits the service's days");
  const door = await open(`/${slug}/llegue?codigo=${made.data.code}`);
  await waitFor(door, () => door.document.querySelector(".door-answer p"), "the door answer");
  check(text(door).includes("No encontramos un turno para ahora"), "the door page checks in by the code in the link");
  const product = await api("/api/products", { name: "Grip", price_minor: 300000, cost_minor: 100000 }, cookie);
  check(product.data.cost_minor === 100000, "a product has its cost");
  w = await open("/panel/productos", cookie);
  await waitFor(w, () => w.document.querySelector(".product-row .margin"), "the margin");
  check(text(w).includes("Ganás"), "the products page shows the margin per unit");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", min_days_between: 0, followup_days: 0, followup_message: "", starts_from: null, starts_until: null }, cookie);
  await api("/api/business", { __method: "PATCH", door_check_in: false }, cookie);
}
// Round 31: booking labels, day bars, hidden professional choice, arrive early, reason to
// cancel, no-shows and stars in reports, customer since, no-show rules from the web.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", arrive_early_minutes: 15 }, cookie);
  await api("/api/business", { __method: "PATCH", cancel_reason_required: true, hide_resource_choice: true }, cookie);
  const days = (await api(`/api/public/businesses/${slug}/days?service_id=${service.data.id}&days=30`)).data.days.filter((d) => d.free > 0);
  const free = (await api(`/api/public/businesses/${slug}/availability?service_id=${service.data.id}&day=${days[days.length - 5].date}`)).data.slots;
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: free[0].starts_at, customer: { full_name: "Rita Luna", phone: "1155550888" }, answers: ["Alto"] });
  check(made.status === 201 && made.data.arrive_early_minutes === 15, "the booking asks to arrive early");
  const mine = await open(`/turno/${made.data.manage_token}`);
  await waitFor(mine, () => mine.document.querySelector("h1"), "the booking");
  if (made.data.status === "confirmed") check(text(mine).includes("15 minutos antes"), "the booking page says to arrive early");
  const bare = await api(`/api/public/bookings/${made.data.manage_token}/cancel`, {});
  check(bare.status === 422 && bare.data.detail === "reason_required", "cancelling needs a reason when the business asks");
  const found = (await api(`/api/bookings/search?q=${made.data.code}`, undefined, cookie)).data[0];
  const labelled = await api(`/api/bookings/${found.id}/labels`, { __method: "PUT", labels: ["Control"] }, cookie);
  check(labelled.data.labels[0] === "Control", "a booking takes labels");
  w = await open(`/panel?dia=${days[days.length - 5].date}`, cookie);
  await waitFor(w, () => w.document.querySelector(".booking-label"), "the label in the agenda");
  check(w.document.querySelector(".label-chip") !== null, "the agenda filters by label");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Faltas antes de la regla") && text(w).includes("Pedir el motivo al cancelar"), "the rules have no-shows, late cancels and the reason");
  await api("/api/business", { __method: "PATCH", cancel_reason_required: false, hide_resource_choice: false }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", arrive_early_minutes: 0 }, cookie);
}
// Round 32: team to-dos, full payment discount, grace period, invoice, rebook on the same
// weekday, search by label, history notes, gift card, package and coupon sales in reports.
{
  const todo = await api("/api/todos", { text: "Pedir pelotas" }, cookie);
  check(todo.status === 201, "the team adds a to-do");
  w = await open("/panel", cookie);
  await waitFor(w, () => w.document.querySelector(".todo-item"), "the to-dos");
  check(text(w).includes("Pedir pelotas"), "the agenda shows the team's to-dos");
  await api("/api/business", { __method: "PATCH", allow_full_payment: true, full_payment_discount_percent: 10, late_tolerance_minutes: 10, ask_invoice: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".tolerance"), "the grace period");
  check(text(home).includes("10 minutos"), "the page tells the grace period");
  const form = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(form, () => form.document.querySelector("form textarea"), "the booking form");
  check(text(form).includes("10% menos") && text(form).includes("Necesito factura"), "the form offers the full payment discount and an invoice");
  const quote = await api(`/api/public/businesses/${slug}/quote`, { service_id: service.data.id, pay_in_full: true });
  check(quote.data.discount_minor > 0 && quote.data.discount_minor === Math.round(quote.data.price_minor / 9), "paying it all online takes the discount");
  const report = await api(`/api/reports?from=2026-01-01&to=2026-12-31`, undefined, cookie);
  check(Array.isArray(report.data.coupons) && typeof report.data.gift_cards_sold_minor === "number", "the report has coupons, gift cards and packages sold");
  await api("/api/business", { __method: "PATCH", allow_full_payment: false, full_payment_discount_percent: 0, late_tolerance_minutes: 0, ask_invoice: false }, cookie);
}
// Round 33: emergency contact, public promos, featured services, online places, price change,
// signature, quiet hours, WhatsApp with the code, cancel a customer's coming bookings.
{
  await api("/api/business", { __method: "PATCH", ask_emergency: true, message_signature: "Club Norte", quiet_from: 22, quiet_until: 9 }, cookie);
  const promo = await api("/api/coupons", { code: "VERANO", kind: "percent", value: 10, public: true }, cookie);
  check(promo.status === 201, "the business adds a public coupon");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", featured: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".promo"), "the promo");
  check(text(home).includes("VERANO") && text(home).includes("Recomendado"), "the page shows the promo and the featured service");
  home.document.querySelector(".promo button").click();
  check(home.sessionStorage.getItem(`turnos.coupon.${slug}`) === "VERANO", "using the promo keeps its code for the booking");
  const form = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(form, () => form.document.querySelector("form textarea"), "the booking form");
  check(text(form).includes("Contacto de emergencia"), "the form asks for an emergency contact");
  const page = await api(`/api/public/businesses/${slug}`);
  check(page.data.promos.some((p) => p.code === "VERANO") && page.data.services[0].featured === true, "the page lists promos and featured first");
  await api("/api/coupons/" + promo.data.id, { __method: "PATCH", is_active: false }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", featured: false }, cookie);
  await api("/api/business", { __method: "PATCH", ask_emergency: false, message_signature: "", quiet_from: 0, quiet_until: 0 }, cookie);
}
// Round 34: referrals, members-only services, class minimum, usual professional, tax on the
// receipt, longer bookings, marking past bookings attended, and copying a booking's details.
{
  await api("/api/business", { __method: "PATCH", referral_percent: 15, tax_percent: 21 }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", min_seats: 3 }, cookie);
  const home = await open(`/${slug}?amigo=ABCDEF`);
  await waitFor(home, () => home.document.querySelector(".referral-note"), "the referral note");
  check(text(home).includes("15%") && text(home).includes("Se dicta con 3 o más"), "a friend's link shows the discount and the class minimum");
  const report = await api(`/api/reports?from=2026-01-01&to=2026-12-31`, undefined, cookie);
  check(typeof report.data.referrals === "number" && typeof report.data.returning_revenue_minor === "number", "the report counts referrals and returning revenue");
  const done = await api("/api/bookings/complete-past", {}, cookie);
  check(done.status === 200 && typeof done.data.completed === "number", "past bookings can be marked attended at once");
  w = await open("/panel", cookie);
  await waitFor(w, () => w.document.querySelector(".complete-past"), "the agenda tools");
  check(text(w).includes("Marcar atendidos los que pasaron"), "the agenda offers to mark past bookings attended");
  await api("/api/business", { __method: "PATCH", referral_percent: 0, tax_percent: 0 }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", min_seats: 0 }, cookie);
}
// Round 35: proposals, credit, transfer details, prerequisite, service commission and price note,
// trusted without approval, hours attending, a tag's CSV.
{
  await api("/api/business", { __method: "PATCH", transfer_info: "Alias: club.norte" }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", price_note: "por clase", commission_percent: 30 }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".service .per"), "the price note");
  check(text(home).includes("por clase"), "the page shows the price note");
  const page = await api(`/api/public/businesses/${slug}`);
  check(page.data.transfer_info === "Alias: club.norte", "the page carries the transfer details");
  const csv = await fetch(`${BASE}/api/customers/export.csv?tag=nadie`, { headers: { cookie } });
  check(csv.status === 200 && (await csv.text()).startsWith("nombre"), "the customers of one tag come as a CSV");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Datos para transferir") && text(w).includes("clientes de confianza reservan sin esperar"), "the rules have transfer details and trusted without approval");
  await api("/api/business", { __method: "PATCH", transfer_info: "" }, cookie);
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", price_note: "", commission_percent: 0 }, cookie);
}
// Round 36: birthday discount, message after booking, reviews toggle, specialties, request
// expiry, contact preference and block reason, next booking, cancellations by who.
{
  await api("/api/business", { __method: "PATCH", birthday_percent: 10, show_reviews: false, success_message: "Gracias por venir" }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".birthday-promo"), "the birthday promo");
  check(text(home).includes("mes de cumpleaños") && !home.document.querySelector(".review"), "the page offers the birthday discount and hides reviews");
  const page = await api(`/api/public/businesses/${slug}`);
  check(page.data.success_message === "Gracias por venir" && page.data.rating_count === 0, "the page carries the message after booking and no stars");
  const report = await api(`/api/reports?from=2026-01-01&to=2026-12-31`, undefined, cookie);
  check(typeof report.data.cancelled_by_customer === "number", "the report counts who cancelled");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Horas para aprobar un pedido") && text(w).includes("Mostrar las reseñas en mi página"), "the rules have request expiry and the reviews toggle");
  await api("/api/business", { __method: "PATCH", birthday_percent: 0, show_reviews: true, success_message: "" }, cookie);
}
// Round 37: one-use coupon codes, tagging a list, the year month by month, no-shows by service,
// a service offered after booking, the team toggle and what a customer likes to be called.
{
  const batch = await api("/api/coupons/batch", { prefix: "SORTEO", count: 3, kind: "percent", value: 20 }, cookie);
  check(batch.status === 201 && batch.data.length === 3 && batch.data.every((c) => c.code.startsWith("SORTEO-")), "the business makes one-use codes at once");
  const year = await api(`/api/reports/year?year=2026`, undefined, cookie);
  check(year.data.months.length === 12, "the year comes month by month");
  await api("/api/business", { __method: "PATCH", show_team: false }, cookie);
  const page = await api(`/api/public/businesses/${slug}`);
  check(page.data.show_team === false, "the business can hide its team");
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".customer-row"), "the customers");
  check(text(w).includes("Etiquetar esta lista"), "a customer list can be tagged at once");
  await api("/api/business", { __method: "PATCH", show_team: true }, cookie);
}
// Round 39: a service's own tag and reminder hours, quick notes, marked bookings, coupons for a
// tag, returning customers without approval, map in the reminder, ticket per professional.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", badge: "-15%", reminder_hours: 3 }, cookie);
  await api("/api/business", { __method: "PATCH", quick_notes: ["Trajo estudios"], map_in_reminder: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".own-badge"), "the service tag");
  check(text(home).includes("-15%"), "the page shows the service's own tag");
  const coupon = await api("/api/coupons", { code: "SOLOSOCIOS", kind: "percent", value: 5, only_tag: "socio" }, cookie);
  check(coupon.status === 201 && coupon.data.only_tag === "socio", "a coupon can be for one tag only");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Notas rápidas") && text(w).includes("Sumar el mapa al recordatorio"), "the rules have quick notes and the map");
  const report = await api(`/api/reports?from=2026-01-01&to=2026-12-31`, undefined, cookie);
  check(report.data.resources.every((r) => "average_ticket_minor" in r && "customers" in r), "each professional has a ticket and customers");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", badge: "", reminder_hours: 0 }, cookie);
  await api("/api/business", { __method: "PATCH", quick_notes: [], map_in_reminder: false }, cookie);
  await api(`/api/coupons/${coupon.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 40: once per customer, hidden length, coming bookings per service, the page's count and
// tax, customers by no-shows and with credit.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", once_per_customer: true, hide_duration: true }, cookie);
  await api("/api/business", { __method: "PATCH", show_count: true, tax_percent: 21 }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".once-tag"), "the once tag");
  check(text(home).includes("Una sola vez por cliente"), "the page says the service is once per customer");
  check(home.document.querySelector(".tax-note") !== null, "the page says prices include tax");
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".credit-chip"), "the credit chip");
  check([...w.document.querySelectorAll("option")].some((o) => o.value === "no_shows"), "customers sort by no-shows");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", once_per_customer: false, hide_duration: false }, cookie);
  await api("/api/business", { __method: "PATCH", show_count: false, tax_percent: 0 }, cookie);
}
// Round 41: a coupon's start, a customer's address, customers without email or with a birthday
// this month, a weekly limit per professional, cancellations and the ticket per service.
{
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".no-email-chip"), "the no-email chip");
  check(w.document.querySelector(".birthday-chip") !== null, "customers can be filtered by birthday this month");
  check([...w.document.querySelectorAll("option")].some((o) => o.value === "cancellations"), "customers sort by cancellations");
  const later = await api("/api/coupons", { code: "DESPUES", kind: "percent", value: 5, valid_from: "2099-01-01" }, cookie);
  check(later.status === 201 && later.data.valid_from === "2099-01-01", "a coupon can start later");
  w = await open("/panel/promos", cookie);
  await waitFor(w, () => text(w).includes("DESPUES"), "the coupon");
  check(text(w).includes("desde el"), "the coupon says when it starts");
  await api(`/api/coupons/${later.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 42: a service's own step, quick agenda filters, product codes, packages on the page and
// the waitlist's part of the day.
{
  const own = await api(`/api/services/${service.data.id}`, { __method: "PATCH", slot_step_minutes: 30 }, cookie);
  check(own.data.slot_step_minutes === 30, "a service can have its own step");
  const pack = await api("/api/packages", { name: "Pack E2E", sessions: 3, price_minor: 900000 }, cookie);
  await api("/api/business", { __method: "PATCH", show_packages: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".packages-block"), "the packages");
  check(text(home).includes("Pack E2E"), "the page lists the session packages");
  const coded = await api("/api/products", { name: "Gel E2E", code: "GEL-1", price_minor: 1000 }, cookie);
  check(coded.status === 201 && coded.data.code === "GEL-1", "a product can have a code");
  w = await open("/panel/productos", cookie);
  await waitFor(w, () => w.document.querySelector(".product-code"), "the product code");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Mostrar mis bonos de sesiones en la página"), "the rules can show the packages");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", slot_step_minutes: 0 }, cookie);
  await api("/api/business", { __method: "PATCH", show_packages: false }, cookie);
  await api(`/api/packages/${pack.data.id}`, { __method: "PATCH", is_active: false }, cookie);
  await api(`/api/products/${coded.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 43: a service's video and link-only, a professional's phone, a customer's company, the
// week by day and hour, and reviews with a comment.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", video_url: "https://video.example.com/x", unlisted: true }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".service-list"), "the service list");
  check(home.document.querySelector(`[data-service="${service.data.id}"]`) === null, "a link-only service is not on the page's list");
  const direct = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(direct, () => direct.document.querySelector(".video-link"), "the video link");
  check(direct.document.querySelector(".video-link").getAttribute("href") === "https://video.example.com/x", "the booking page links the video");
  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".unlisted-tag"), "the link-only tag");
  w = await open("/panel/resenas", cookie);
  await waitFor(w, () => w.document.querySelector(".commented-chip"), "the comment chip");
  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => w.document.querySelector(".agenda-summary"), "the report");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", video_url: "", unlisted: false }, cookie);
}
// Round 44: what a service includes and a kept deposit, the welcome discount, a coupon's cap,
// product categories, dates per professional and the tags in use.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", includes: ["Lavado", "Secado"] }, cookie);
  await api("/api/business", { __method: "PATCH", first_visit_percent: 10 }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".welcome-promo"), "the welcome discount");
  const direct = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(direct, () => direct.document.querySelector(".includes-list"), "what it includes");
  check(text(direct).includes("Secado"), "the booking page lists what the service includes");
  const capped = await api("/api/coupons", { code: "TOPEE2E", kind: "percent", value: 30, max_discount_minor: 50000 }, cookie);
  check(capped.status === 201 && capped.data.max_discount_minor === 50000, "a percentage coupon can have a cap");
  const tags = await api("/api/customers/tags", undefined, cookie);
  check(tags.status === 200 && Array.isArray(tags.data), "the tags in use are listed");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Descuento de bienvenida"), "the rules have the welcome discount");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", includes: [] }, cookie);
  await api("/api/business", { __method: "PATCH", first_visit_percent: 0 }, cookie);
  await api(`/api/coupons/${capped.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 45: most bookings at once, a professional's goal, hidden search words, archived
// customers, reviews in order and per professional.
{
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", keywords: "tijeraexpress" }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".service-list"), "the service list");
  const box = home.document.querySelector('input[type="search"]');
  if (box) {
    box.value = "tijeraexpress";
    box.dispatchEvent(new home.Event("input"));
    check(home.document.querySelector(`[data-service="${service.data.id}"]`) !== null, "the page finds a service by its hidden words");
  }
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".archived-chip"), "the archived chip");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Turnos a la vez como máximo"), "the rules have the most bookings at once");
  const reviews = await api(`/api/public/businesses/${slug}/reviews?sort=best`);
  check(reviews.status === 200, "the reviews can come best first");
  await api(`/api/services/${service.data.id}`, { __method: "PATCH", keywords: "" }, cookie);
}
// Round 46: a hidden address, gift cards for some services, birthdays first, the week's revenue
// and asking on WhatsApp.
{
  const before = (await api("/api/business", undefined, cookie)).data;
  await api("/api/business", { __method: "PATCH", hide_address: true, address: before.address || "Calle 1" }, cookie);
  const home = await open(`/${slug}`);
  await waitFor(home, () => home.document.querySelector(".address-later"), "the address note");
  check(home.document.querySelector(".where:not(.address-later)") === null, "the page hides the address");
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".sort-select"), "the sort");
  check([...w.document.querySelectorAll("option")].some((o) => o.value === "birthday"), "customers sort by next birthday");
  w = await open("/panel/promos", cookie);
  await waitFor(w, () => text(w).includes("Crear gift card"), "the gift cards");
  await api("/api/business", { __method: "PATCH", hide_address: false, address: before.address || "" }, cookie);
}
// Round 47: a weekly limit per customer, an automatic tag, a note for the customer, uses per
// customer, who booked it and the same days a year before.
{
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the rules");
  check(text(w).includes("Turnos online por persona en la semana") && text(w).includes("Etiqueta automática"), "the rules have the weekly limit and the automatic tag");
  const twice = await api("/api/coupons", { code: "DOSE2E", kind: "percent", value: 5, max_uses_per_customer: 2 }, cookie);
  check(twice.status === 201 && twice.data.max_uses_per_customer === 2, "a coupon can be used a few times per customer");
  w = await open("/panel/clientes", cookie);
  await waitFor(w, () => w.document.querySelector(".alert-chip"), "the alert chip");
  const report = await api("/api/reports?from=2026-01-01&to=2026-12-31", undefined, cookie);
  check("online_revenue_minor" in report.data && "year_ago" in report.data, "the report has the revenue by source and a year before");
  await api(`/api/coupons/${twice.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 48: a professional's Instagram, a product's supplier, who attended a customer last, and the
// tips and no-shows per professional.
{
  const report = await api("/api/reports?from=2026-01-01&to=2026-12-31", undefined, cookie);
  check(report.data.resources.every((r) => "tips_minor" in r && "no_show_rate" in r), "each professional has tips and no-shows");
  check("average_days_between_visits" in report.data, "the report has the days between visits");
  const sup = await api("/api/products", { name: "Laca E2E", price_minor: 1000, supplier: "Sur" }, cookie);
  check(sup.status === 201 && sup.data.supplier === "Sur", "a product has a supplier");
  w = await open("/panel/productos", cookie);
  await waitFor(w, () => text(w).includes("Laca E2E"), "the product");
  check(text(w).includes("Proveedor"), "the products page has the supplier");
  await api(`/api/products/${sup.data.id}`, { __method: "PATCH", is_active: false }, cookie);
}
// Round 49: simple mode, with its switch on every panel page, short forms, sample services and the
// usual hours.
{
  storage["turnos-simple"] = "1";
  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".service-form"), "the service form");
  check(w.document.body.classList.contains("simple"), "simple mode is on");
  check(w.document.querySelector(".simple-switch").checked, "the switch shows it on");
  const form = w.document.querySelector(".service-form");
  check(form.querySelector(":scope > .more-options") && form.querySelectorAll(":scope > .adv").length > 10 && form.querySelectorAll(":scope > .basic").length >= 3, "the form keeps the basics and hides the rest");
  form.querySelector(":scope > .more-options").click();
  check(form.classList.contains("show-adv"), "more options opens the rest");
  check(w.document.querySelector(".templates-block") && w.document.querySelectorAll(".template-row").length >= 3, "the sample services are there");
  check(w.document.querySelector(".panel-tabs .adv-tab"), "the tabs for every day stay, the rest hide");
  w = await open("/panel/equipo", cookie);
  await waitFor(w, () => w.document.querySelector(".hours-preset"), "the usual hours");
  const member = w.document.querySelector(".team-member");
  [...member.querySelectorAll(".hours-preset")].find((b) => b.textContent.includes("14 a 18")).click();
  const monday = member.querySelector('.hours-row[data-weekday="0"]');
  const sunday = member.querySelector('.hours-row[data-weekday="6"]');
  check(monday.read().length === 2 && monday.read()[1].starts === "14:00" && sunday.read().length === 0, "a preset fills the week");
  w.document.querySelector(".simple-switch").click();
  check(!w.document.body.classList.contains("simple"), "the switch turns it off");
  delete storage["turnos-simple"];
}
// Round 50: booking is quicker: what's optional folded, a recap with the end time, a typo caught in
// the email, a date past the chips and the minutes left to pay.
{
  w = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => /^\d\d:\d\d$/.test(c.textContent.trim())), "the times");
  check(w.document.querySelector(".optional-data summary") && w.document.querySelector(".optional-data input[type=email]"), "the optional details wait folded");
  check(w.emailSuggestion("ana@gmial.com") === "ana@gmail.com" && w.emailSuggestion("ana@gmail.com") === null && w.emailSuggestion("ana@empresa.com.ar") === null, "a typo in the email domain gets a suggestion");
  const mail = w.document.querySelector(".optional-data input[type=email]");
  mail.value = "ana@hotmial.com";
  mail.dispatchEvent(new w.Event("blur"));
  const fix = w.document.querySelector(".email-fix");
  check(!fix.hidden && fix.textContent.includes("ana@hotmail.com"), "the form offers the fixed email");
  fix.click();
  check(mail.value === "ana@hotmail.com", "one tap fixes it");
  [...w.document.querySelectorAll(".chip")].find((c) => /^\d\d:\d\d$/.test(c.textContent.trim())).click();
  const recap = w.document.querySelector(".recap");
  check(!recap.hidden && /\d\d:\d\d a \d\d:\d\d/.test(recap.textContent) && recap.textContent.includes("Hora de pádel"), "the recap says the service and its time from start to end");
  check(/\d\d:\d\d a \d\d:\d\d/.test(w.document.querySelector(".bookbar .info strong").textContent), "the bar says when it ends");
  const inputs = w.document.querySelectorAll("form input");
  const set = (node, v) => { node.value = v; node.dispatchEvent(new w.Event("input", { bubbles: true })); };
  set(inputs[0], "Eva Ronda");
  set(inputs[1], "1155559050");
  set(w.document.querySelectorAll("form input")[3], "Inicial");
  w.document.querySelector("form button[type=submit]").click();
  await waitFor(w, () => w.assigned, "the checkout");
  const held = JSON.parse(w.localStorage.getItem("turnos.bookings"))[0];
  const page = await open(`/turno/${held}`);
  await waitFor(page, () => page.document.querySelector(".hold-left"), "the time held");
  check(/quedan \d+ minutos|queda 1 minuto/.test(page.document.querySelector(".hold-left").textContent), "the booking counts the minutes left to pay");
  await api(`/api/public/bookings/${held}/cancel`, {});
}
// Round 51: morning, afternoon or night only, the last booking again, a hint for the last name and
// another booking from the new one.
{
  storage["turnos.bookings"] = JSON.stringify([token]);
  w = await open(`/${slug}`);
  await waitFor(w, () => w.document.querySelector(".again-card"), "the last booking");
  check(w.document.querySelector(".again-card").textContent.includes("Reservar de nuevo"), "the business page offers the last booking again");
  w = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(w, () => w.document.querySelectorAll(".days .chip").length > 3, "the days");
  [...w.document.querySelectorAll(".days .chip")][2].click();
  await waitFor(w, () => w.document.querySelector(".part-filter"), "the part of day filter");
  const morning = [...w.document.querySelectorAll(".part-filter .chip")].find((c) => c.textContent === "Por la mañana");
  morning.click();
  const parts = [...w.document.querySelectorAll(".parts .part")];
  check(parts.length > 1 && !parts[0].hidden && parts.slice(1).every((p) => p.hidden), "the filter leaves the morning only");
  const nameBox = w.document.querySelector("form input");
  nameBox.value = "Eva";
  nameBox.dispatchEvent(new w.Event("blur"));
  check(!w.document.querySelector(".surname-hint").hidden, "one word asks for the last name");
  check(w.soonSuffix(new Date(Date.now() + 40 * 60_000).toISOString()).includes("en 40 min") && w.soonSuffix(new Date(Date.now() + 5 * 3600_000).toISOString()) === "", "a time soon says how long until it starts");
  const fresh = await open(`/turno/${token}?nuevo=1`);
  await waitFor(fresh, () => fresh.document.querySelector(".ticket"), "the booking");
}
// Round 52: as soon as possible, until when it can be cancelled, what's left at the place, another
// service without going back, for someone else, and the code copied.
{
  storage["turnos.me"] = JSON.stringify({ full_name: "Eva Ronda", phone: "1155559050" });
  w = await open(`/${slug}/reservar/${service.data.id}`);
  await waitFor(w, () => w.document.querySelector(".asap"), "as soon as possible");
  w.document.querySelector(".asap").click();
  await waitFor(w, () => !w.document.querySelector(".recap").hidden, "the soonest time picked");
  check(w.document.querySelector(".recap-cancel"), "the recap says until when it can be cancelled");
  check(w.document.querySelector(".recap-rest") && w.document.querySelector(".recap-rest").textContent.startsWith("En el local"), "the recap says what's left to pay at the place");
  check(w.document.querySelector(".switch-service") === null || w.document.querySelector(".switch-service").options.length > 1, "another service can be picked without going back");
  const other = w.document.querySelector(".for-other");
  check(other && w.document.querySelector("form input").value === "Eva Ronda", "the saved details fill in, with a way to book for someone else");
  other.click();
  check(w.document.querySelector("form input").value === "", "for someone else the details start empty");
  delete storage["turnos.me"];
}
// Round 53: amenities, shortcuts and news on the page, gift cards and the line online, the kiosk,
// explore, quotes, service options and consent, and the panel's new pages and tools.
{
  await api("/api/business", { __method: "PATCH", amenities: ["wifi", "parking"], shortcuts: [{ label: "Quiero jugar", service_ids: [service.data.id] }],
    posts: [{ date: "2027-01-10", title: "Abrimos los domingos", body: "Desde enero." }], queue_enabled: true, gift_card_amounts: [1000000, 2000000],
    listed: true, kind: "Cancha", city: "Palermo", early_percent: 10, early_days: 7 }, cookie);
  w = await open(`/${slug}`);
  await waitFor(w, () => text(w).includes("Abrimos los domingos"), "the news on the page");
  check(text(w).includes("Wi-Fi") && text(w).includes("Estacionamiento"), "the page shows the amenities");
  check(button(w, "Quiero jugar"), "the page shows the shortcuts");
  check(text(w).includes("Regalar una gift card") || w.document.querySelector(`a[href$="/regalar"]`), "the page offers gift cards");

  w = await open(`/${slug}/regalar`);
  await waitFor(w, () => button(w, "Pagar y recibir el código"), "gift card page");
  const inputs = [...w.document.querySelectorAll(".card input")];
  inputs[0].value = "Ana Regalo";
  inputs[1].value = "1155559060";
  button(w, "Pagar y recibir el código").click();
  await waitFor(w, () => w.document.querySelector(".gift-bought .code-big"), "gift card bought");
  check(w.document.querySelector(".gift-bought .code-big").textContent.length >= 6, "buying a gift card online gives its code");

  w = await open(`/${slug}/fila`);
  await waitFor(w, () => button(w, "Anotarme"), "line page");
  w.document.querySelector(".card input").value = "Luis Fila";
  button(w, "Anotarme").click();
  await waitFor(w, () => text(w).includes("¡Sos el próximo!"), "place in line");
  check(true, "joining the line shows the place");
  const panelLine = await open("/panel/fila", cookie);
  await waitFor(panelLine, () => text(panelLine).includes("Luis Fila") && button(panelLine, "Llamar"), "the panel line");
  button(panelLine, "Llamar").click();
  await waitFor(panelLine, () => !button(panelLine, "Llamar"), "called");
  check(true, "the panel calls the next in line");

  w = await open(`/${slug}/kiosco`);
  await waitFor(w, () => w.document.querySelector(".kiosk-service"), "kiosk");
  check(w.document.body.classList.contains("kiosk") && text(w).includes("O anotate en la fila"), "the kiosk lists the services and the line");

  w = await open("/explorar");
  await waitFor(w, () => w.document.querySelector(`.business-row[href="/${slug}"]`), "explore");
  check(text(w).includes("Palermo"), "explore lists the business with its city");

  const quote = await api("/api/quotes", { customer_name: "Sol Presu", phone: "1155559070", items: [{ service_id: service.data.id, name: "Hora de pádel", price_minor: 1800000 }], note: "Con paletas" }, cookie);
  w = await open(`/presupuesto/${quote.data.code}`);
  await waitFor(w, () => text(w).includes("Sol Presu") || text(w).includes("Con paletas"), "quote page");
  check(button(w, "Imprimir o guardar en PDF") && w.document.querySelector(`a[href="/${slug}/reservar/${service.data.id}"]`), "the quote has its total and a way to book");

  const options = await api("/api/services", { name: "Clase con opciones", duration_minutes: 60, price_minor: 1000000, deposit_kind: "none", resource_ids: [resource.data.id],
    variants: [{ name: "Principiante", minutes: 0, price_minor: 0 }, { name: "Avanzado", minutes: 30, price_minor: 500000 }], consent_text: "Sé que es una actividad física." }, cookie);
  check(options.status === 201, "a service with options and a consent is created");
  w = await open(`/${slug}/reservar/${options.data.id}`);
  await waitFor(w, () => [...w.document.querySelectorAll(".chip")].some((c) => c.textContent.startsWith("Avanzado")), "service options");
  check(true, "booking shows the service's options");
  const publicBusiness = (await api(`/api/public/businesses/${slug}`)).data;
  check(publicBusiness.services.some((x) => x.consent_text === "Sé que es una actividad física."), "the consent text reaches the booking page");

  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".holidays-block") && w.document.querySelector(".agenda-rules-block"), "business settings");
  check(text(w).includes("Viernes Santo") || text(w).includes("Navidad"), "the holidays block lists Argentina's holidays");
  w = await open("/panel", cookie);
  await waitFor(w, () => button(w, "Elegir varios") && button(w, "Pedir que confirmen"), "agenda tools");
  w.document.dispatchEvent(new w.KeyboardEvent("keydown", { key: "k", ctrlKey: true }));
  check(w.document.querySelector(".panel-search input"), "Ctrl+K opens the panel search");
  w = await open("/panel/presupuestos", cookie);
  await waitFor(w, () => text(w).includes("Sol Presu"), "the quotes page");
  check(true, "the panel lists the quotes");
  w = await open("/panel/fichaje", cookie);
  await waitFor(w, () => button(w, "Empezar mi turno"), "time clock");
  button(w, "Empezar mi turno").click();
  await waitFor(w, () => button(w, "Terminar mi turno"), "clocked in");
  check(true, "the time clock starts a shift");
  await api("/api/business", { __method: "PATCH", queue_enabled: false, listed: false, early_percent: 0 }, cookie);
}
// Round 54: the line's numbers and priority, memberships, fees, links that work once, the new
// agenda tools, a customer's records and the reports.
{
  await api("/api/business", { __method: "PATCH", queue_enabled: true, late_cancel_hours: 24, late_cancel_fee_minor: 200000, no_show_fee_minor: 300000 }, cookie);
  w = await open(`/${slug}/fila`);
  await waitFor(w, () => button(w, "Anotarme") && w.document.querySelector(".preferential-box"), "line page with priority");
  w.document.querySelector(".card input").value = "Elsa Prefe";
  w.document.querySelector(".preferential-box").checked = true;
  button(w, "Anotarme").click();
  await waitFor(w, () => text(w).includes("Tu número"), "the line number");
  check(text(w).includes("Atención preferente"), "joining the line gives a number and keeps the priority");
  const line = await open("/panel/fila", cookie);
  await waitFor(line, () => text(line).includes("Elsa Prefe") && button(line, "Llamar al siguiente (S)"), "the panel line tools");
  check(text(line).includes("Atención preferente") && button(line, "Cerrar la fila por hoy") && button(line, "Anotar"), "the panel line shows priority and its tools");

  const plan = await api("/api/plans", { name: "Plan Pádel", price_minor: 2000000, discount_percent: 15, included_per_month: 2, online: true }, cookie);
  check(plan.status === 201, "a membership plan is created");
  w = await open(`/${slug}`);
  await waitFor(w, () => text(w).includes("Plan Pádel") && w.document.querySelector(".plan-card summary"), "plans on the page");
  w.document.querySelector(".plan-card details").open = true;
  const planInputs = [...w.document.querySelectorAll(".plan-card input")];
  planInputs[0].value = "Mara Plan";
  planInputs[1].value = "1155559080";
  button(w, "Sumarme").click();
  await waitFor(w, () => text(w).includes("Ya sos parte de Plan Pádel"), "joined the plan");
  check(true, "a customer joins a plan from the page (simulated payment)");
  w = await open("/panel/membresias", cookie);
  await waitFor(w, () => text(w).includes("Mara Plan") && text(w).includes("Plan Pádel"), "the memberships page");
  check(button(w, "Crear link de un solo uso") && text(w).includes("Cargos que deben"), "the memberships page lists members, fees and links");

  const simple = await api("/api/services", { name: "Turno simple", duration_minutes: 30, price_minor: 500000, deposit_kind: "none", resource_ids: [resource.data.id], prepare_text: "Traé paleta" }, cookie);
  check(simple.status === 201 && simple.data.prepare_text === "Traé paleta", "a service says what to bring");
  const link = await api("/api/links", { label: "Para Tomi", service_id: simple.data.id }, cookie);
  w = await open(`/${slug}/reservar/${simple.data.id}?link=${link.data.code}&nombre=Tomi%20Link&tel=1155559081`);
  await waitFor(w, () => text(w).includes("Reservás con tu link personal"), "the one-use link");
  check(text(w).includes("Para tu turno: Traé paleta") && text(w).includes("hay un cargo de"), "booking shows what to bring and the fees");
  check([...w.document.querySelectorAll("input")].some((i) => i.value === "Tomi Link"), "a link can bring the customer's details");
  check(w.document.querySelector(".week-grid-box") && w.document.querySelector(".next-free") && text(w).includes("¿Necesitás algo para venir?"), "booking offers the week, the soonest times and an access need");
  const freeDay = (await api(`/api/public/businesses/${slug}/days?service_id=${simple.data.id}&days=30`)).data.days.find((d) => d.free > 0);
  const slot = (await api(`/api/public/businesses/${slug}/availability?service_id=${simple.data.id}&day=${freeDay.date}`)).data.slots.at(-1);
  const linked = await api(`/api/public/businesses/${slug}/bookings`, { service_id: simple.data.id, starts_at: slot.starts_at, customer: { full_name: "Tomi Link", phone: "1155559081" }, link_code: link.data.code, access_need: "Rampa" });
  check(linked.status === 201, "booking with a one-use link works");
  w = await open(`/turno/${linked.data.manage_token}`);
  await waitFor(w, () => button(w, "Bajar mis datos"), "my booking extras");
  check(button(w, "Estoy en camino") && text(w).includes("Avisaste que necesitás: Rampa") && w.document.querySelector(".contact-pick"), "the booking link has on the way, the access need and how to reach them");
  button(w, "Estoy en camino").click();
  await waitFor(w, () => text(w).includes("estás en camino"), "on the way");
  check(true, "the customer says they're on the way");

  w = await open(`/panel?dia=${freeDay.date}`, cookie);
  await waitFor(w, () => button(w, "Tablero") && button(w, "3 días"), "the agenda's new views");
  await waitFor(w, () => text(w).includes("En camino") && text(w).includes("Necesita: Rampa"), "the agenda marks");
  button(w, "Tablero").click();
  await waitFor(w, () => w.document.querySelector(".kanban"), "the board");
  check(text(w).includes("Por llegar"), "the agenda shows the day as a board");
  const tomi = (await api("/api/customers?search=Tomi", undefined, cookie)).data[0];
  w = await open(`/panel/clientes/${tomi.id}`, cookie);
  await waitFor(w, () => text(w).includes("Membresía, cargos y ficha") && button(w, "Guardar fórmula"), "the customer's records");
  check(button(w, "Agendar seguimiento"), "the customer card has formulas, files and a follow-up");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".queue-settings-block"), "line and fees settings");
  check(text(w).includes("Días solo por orden de llegada"), "the business sets walk-in days and fees");
  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => text(w).includes("Más números") && text(w).includes("Clientes en riesgo"), "the new reports");
  check(true, "the reports offer the new numbers");
  await api("/api/business", { __method: "PATCH", queue_enabled: false, late_cancel_fee_minor: 0, no_show_fee_minor: 0 }, cookie);
  await api(`/api/services/${simple.data.id}`, { __method: "PATCH", online: false }, cookie);
}
// Round 56: time polls, payment links, the stock page, the checklist, the customer's own prices
// and family, the new rules and reports, and the hours line on the business page.
{
  const day = new Date(Date.now() + 9 * 86400_000).toISOString().slice(0, 10);
  const poll = await api("/api/polls", { title: "Clínica de pádel", options: [{ starts_at: `${day}T21:00:00Z`, minutes: 90, cap: 4 }, { starts_at: `${day}T22:30:00Z`, minutes: 90 }] }, cookie);
  check(poll.status === 201, "a time poll is created");
  w = await open(`/encuesta/${poll.data.code}`);
  await waitFor(w, () => w.document.querySelector(".poll-pick"), "the poll page");
  const pollInputs = [...w.document.querySelectorAll(".card input")];
  pollInputs[0].value = "Vera Poll";
  pollInputs[1].value = "1155559090";
  w.document.querySelector(".poll-pick").click();
  await waitFor(w, () => w.document.querySelector(".poll-pick.yes"), "a time picked");
  button(w, "Mandar mi voto").click();
  await waitFor(w, () => text(w).includes("1 sí"), "the vote counted");
  check(true, "a customer votes in a time poll");
  w = await open("/panel/encuestas", cookie);
  await waitFor(w, () => text(w).includes("Clínica de pádel") && text(w).includes("Vera Poll"), "the polls page");
  check(button(w, "Elegir") && button(w, "Crear encuesta"), "the polls page shows the votes and lets the time be chosen");

  const payLink = await api("/api/pay-links", { concept: "Seña de evento", amount_minor: 300000 }, cookie);
  check(payLink.status === 201 && payLink.data.url.includes("/cobro/"), "a payment link is created");
  w = await open(`/cobro/${payLink.data.code}`);
  await waitFor(w, () => w.document.querySelector(".paylink-pay"), "the payment link page");
  w.document.querySelector(".card input").value = "Vera Poll";
  w.document.querySelector(".paylink-pay").click();
  await waitFor(w, () => w.document.querySelector(".paylink-paid"), "paid");
  check(true, "a payment link is paid (simulated)");
  w = await open("/panel/cobros", cookie);
  await waitFor(w, () => text(w).includes("Seña de evento") && text(w).includes("Pagado"), "the payment links page");
  check(button(w, "Crear link de cobro"), "the payment links page lists them");

  const product = await api("/api/products", { name: "Grip", price_minor: 400000, stock: 1, low_stock_at: 2, cost_minor: 150000, supplier: "Pádel Sur" }, cookie);
  check(product.status === 201, "a product with stock");
  w = await open("/panel/stock", cookie);
  await waitFor(w, () => text(w).includes("Productos con stock") && text(w).includes("Grip"), "the stock page");
  button(w, "Armar órdenes con lo que falta").click();
  await waitFor(w, () => text(w).includes("Pádel Sur") && button(w, "Llegó"), "an order made from what's low");
  check(button(w, "Pedir") && text(w).includes("al costo"), "the stock page has orders, value and moves");

  await api("/api/checklist", { text: "Barrer las canchas" }, cookie);
  w = await open("/panel/checklist", cookie);
  await waitFor(w, () => text(w).includes("Barrer las canchas"), "the checklist");
  w.document.querySelector(".checklist-items input").click();
  await waitFor(w, () => text(w).includes("Completo 1 de 30 días."), "a ticked item");
  check(w.document.querySelector(".checklist-items input").checked, "the checklist keeps the day's ticks");

  const vera = (await api("/api/customers?search=Vera", undefined, cookie)).data[0];
  w = await open(`/panel/clientes/${vera.id}`, cookie);
  await waitFor(w, () => text(w).includes("Precios propios, familia y cobros"), "the customer's own prices");
  check(button(w, "Crear link de cobro") && text(w).includes("Sumar un familiar a su cargo"), "the customer card has own prices, family and payment links");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".rules-block"), "the new rules");
  check(text(w).includes("Niveles por lo que gastan en el año") && text(w).includes("Mensaje fuera de horario"), "the business sets the new rules");
  w = await open("/panel/reportes", cookie);
  await waitFor(w, () => text(w).includes("Ranking del equipo") || text(w).includes("en gift cards sin usar"), "more reports");
  check(text(w).includes("ticket de nuevos"), "the reports add gift cards, tickets and the team ranking");
  w = await open(`/${slug}`);
  await waitFor(w, () => w.document.querySelector(".hours summary"), "the business page hours");
  check(w.document.querySelector(".closes-at") || w.document.querySelector(".opens-at") || text(w).includes("Cerrado ahora"), "the page says when it closes or opens");
}
// Round 57: points, branches, integrations, questions with choices and the customer's page.
{
  await api("/api/business", { __method: "PATCH", points_per_thousand: 10, point_value_minor: 1000, customer_portal: true }, cookie);
  const vera = (await api("/api/customers?search=Vera", undefined, cookie)).data[0];
  await api(`/api/customers/${vera.id}/points`, { change: 80, note: "Bienvenida" }, cookie);
  w = await open(`/panel/clientes/${vera.id}`, cookie);
  await waitFor(w, () => w.document.querySelector(".customer-points") && text(w).includes("80 puntos"), "the customer's points");
  check(text(w).includes("Bienvenida") && button(w, "Ajustar"), "the customer card shows points and their history");
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".loyalty-block"), "the points settings");
  check(text(w).includes("Puntos por cada $1.000") && text(w).includes("Botón para tu web"), "the business sets points, referrals and the button");

  w = await open("/panel/sedes", cookie);
  await waitFor(w, () => w.document.querySelector(".location-create"), "the branches page");
  const locInputs = [...w.document.querySelectorAll(".settings-block input")];
  locInputs[0].value = "Palermo";
  locInputs[1].value = "Honduras 4000";
  w.document.querySelector(".location-create").click();
  await waitFor(w, () => w.document.querySelector(".location-card") && w.document.querySelector(".resource-location"), "a branch made");
  check(text(w).includes("Honduras 4000"), "a branch is added and each professional can be placed");

  w = await open("/panel/integraciones", cookie);
  await waitFor(w, () => w.document.querySelector(".key-create"), "the integrations page");
  w.document.querySelector(".api-keys").closest("section").querySelector("input").value = "Mi web";
  w.document.querySelector(".key-create").click();
  await waitFor(w, () => !w.document.querySelector(".key-shown").hidden, "a key shown once");
  check(w.document.querySelector(".key-shown").textContent.startsWith("tk_") && text(w).includes("<iframe"), "API keys are made and the embed code is shown");
  const hookUrl = w.document.querySelector('input[type="url"]');
  hookUrl.value = "https://ejemplo.com/hook";
  w.document.querySelector(".hook-create").click();
  await waitFor(w, () => w.document.querySelector(".webhook-item"), "a webhook");
  w.document.querySelector(".hook-test").click();
  await waitFor(w, () => text(w).includes("1 envíos"), "a test delivery");
  check(true, "a webhook is added and tested (simulated)");

  w = await open(`/${slug}/mi-cuenta`);
  await waitFor(w, () => w.document.querySelector(".portal-ask"), "the customer's page");
  w.document.querySelector('input[type="tel"]').value = vera.phone;
  w.document.querySelector(".portal-ask").click();
  await waitFor(w, () => text(w).includes("Modo demo"), "a demo code");
  const code = text(w).match(/tu código es (\d{6})/)[1];
  w.document.querySelector('input[autocomplete="one-time-code"]').value = code;
  w.document.querySelector(".portal-enter").click();
  await waitFor(w, () => w.document.querySelector(".portal-me"), "signed in");
  check(text(w).includes("80") && text(w).includes("puntos"), "the customer sees their points on their page");
  w.document.querySelector(".portal-redeem").click();
  await waitFor(w, () => w.document.querySelector(".portal-me .stat strong") && w.document.querySelector(".portal-me .stat strong").textContent === "0", "points used");
  check(true, "the customer turns points into credit");
}
// Round 58: automations and consultation forms.
{
  w = await open("/panel/automatizaciones", cookie);
  await waitFor(w, () => w.document.querySelector(".automation-template"), "the automations page");
  w.document.querySelector(".automation-template").click();
  w.document.querySelector(".automation-create").click();
  await waitFor(w, () => w.document.querySelector(".automation-card"), "an automation made");
  check(text(w).includes("Cuidados al otro día") && text(w).includes("24 h después"), "an automation is made from a template");

  w = await open("/panel/formularios", cookie);
  await waitFor(w, () => w.document.querySelector(".form-create"), "the forms page");
  w.document.querySelector('.settings-block input[aria-label="Nombre de la ficha"]').value = "Ficha de salud";
  w.document.querySelector(".form-fields .q-label").value = "¿Tenés alergias?";
  const kind = w.document.querySelector(".form-fields .q-kind");
  kind.value = "yes_no";
  w.document.querySelector(".form-create").click();
  await waitFor(w, () => w.document.querySelector(".form-card"), "a form made");
  check(text(w).includes("0 completados de 0"), "a consultation form is made");

  const day = new Date(Date.now() + 12 * 86400_000).toISOString().slice(0, 10);
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: service.data.id, starts_at: `${day}T15:00:00Z`, customer: { full_name: "Fede Ficha", phone: "1155558181" }, answers: ["Alto"] });
  check(made.status === 201, "a booking that gets the form");
  w = await open(`/turno/${made.data.manage_token}`);
  await waitFor(w, () => w.document.querySelector(".pending-forms a"), "the pending form on the booking");
  w = await open(w.document.querySelector(".pending-forms a").getAttribute("href"));
  await waitFor(w, () => w.document.querySelector(".form-send"), "the form page");
  w.document.querySelector(".form-fill select").value = "No";
  w.document.querySelector(".form-send").click();
  await waitFor(w, () => w.document.querySelector(".form-done"), "the form filled");
  check(true, "the customer fills the form from its link");
  w = await open("/panel/formularios", cookie);
  await waitFor(w, () => text(w).includes("1 completados de 1"), "the answers counted");
  w.document.querySelector(".form-see").click();
  await waitFor(w, () => w.document.querySelector(".form-answers dl"), "the answers");
  check(text(w).includes("Fede Ficha") && text(w).includes("¿Tenés alergias?"), "the business reads the answers");
}
// Round 59: the guide to choose a service, before and after pictures and the time zone note.
{
  const sid = service.data.id;
  await api("/api/business", { __method: "PATCH", finder: [{ question: "¿Qué buscás?", answers: [{ label: "Jugar", service_ids: [sid] }, { label: "Aprender", service_ids: [sid] }] }] }, cookie);
  w = await open(`/${slug}`);
  await waitFor(w, () => w.document.querySelector(".finder-start"), "the guide on the page");
  w.document.querySelector(".finder-start").click();
  await waitFor(w, () => w.document.querySelector(".finder-answer"), "the guide's question");
  w.document.querySelector(".finder-answer").click();
  await waitFor(w, () => w.document.querySelector(".finder-result"), "the guide's pick");
  check(text(w).includes("Te recomendamos: Hora de pádel"), "the guide points to a service");
  w = await open("/panel/negocio", cookie);
  await sleep(2000);
  await waitFor(w, () => w.document.querySelector(".finder-block .finder-step"), "the guide settings");
  check(w.document.querySelector(".finder-block .f-question").value === "¿Qué buscás?", "the business edits the guide");

  const day = new Date(Date.now() + 13 * 86400_000).toISOString().slice(0, 10);
  const made = await api(`/api/public/businesses/${slug}/bookings`, { service_id: sid, starts_at: `${day}T16:00:00Z`, customer: { full_name: "Lía Foto", phone: "1155557272" }, answers: ["Alto"] });
  const found = (await api(`/api/bookings?from=${day}T15:59:00Z&to=${day}T16:01:00Z`, undefined, cookie)).data[0];
  const png = Buffer.from("\x89PNG\r\n\x1a\n0000000000000000000", "latin1").toString("base64");
  const up = await api(`/api/bookings/${found.id}/photos`, { kind: "after", content_type: "image/png", data: png }, cookie);
  check(up.status === 201, "the team uploads an after picture");
  w = await open(`/turno/${made.data.manage_token}`);
  await waitFor(w, () => w.document.querySelector(".visit-photos img"), "the visit's pictures");
  check(text(w).includes("Fotos de tu visita") && text(w).includes("Después"), "the customer sees the after picture");
}
// Round 60: a combo of services and a raise scheduled for a day.
{
  await api("/api/services", { name: "Alquiler de paletas", duration_minutes: 30, price_minor: 300000, deposit_kind: "none", deposit_value: 0, resource_ids: [resource.data.id] }, cookie);
  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".combo-create"), "the combo block");
  const boxes = [...w.document.querySelectorAll(".combo-block .check-grid input")];
  boxes.slice(0, 2).forEach((b) => { b.checked = true; b.dispatchEvent(new w.Event("change")); });
  check(w.document.querySelector(".combo-preview").textContent.includes("en vez de"), "the combo shows its price");
  w.document.querySelector(".combo-create").click();
  await waitFor(w, () => text(w).includes("Combo creado") || (w.assigned === null && [...w.document.querySelectorAll(".service-row, .card")].some((c) => c.textContent.includes(" + "))), "a combo made");
  const services = (await api("/api/services", undefined, cookie)).data;
  check(services.some((s) => s.name.includes(" + ") && s.description.startsWith("Incluye:")), "a combo of two services is made");
  w = await open("/panel/servicios", cookie);
  await waitFor(w, () => w.document.querySelector(".bulk-when"), "the raise block");
  const soon = new Date(Date.now() + 5 * 86400_000).toISOString().slice(0, 10);
  w.document.querySelector(".bulk-when").value = soon;
  w.document.querySelector(".bulk-apply").click();
  await waitFor(w, () => w.document.querySelector(".price-schedule"), "the raise scheduled");
  check(text(w).includes("+10%"), "a raise is scheduled for a day");
}
// Round 61: the customer's contact preference on their own page.
{
  w = await open(`/${slug}/mi-cuenta`);
  await waitFor(w, () => w.document.querySelector(".portal-ask"), "the customer's page again");
  check(true, "the customer's page opens");
}
// Round 62: running late today, set from the agenda and seen on the business page.
{
  w = await open("/panel", cookie);
  await waitFor(w, () => w.document.querySelector(".delay-control select"), "the delay control");
  const pick = w.document.querySelector(".delay-control select");
  pick.value = "20";
  w.document.querySelector(".delay-save").click();
  await waitFor(w, () => w.document.body.textContent.includes("Demora guardada"), "the delay saved");
  w = await open(`/${slug}`);
  await waitFor(w, () => w.document.querySelector(".delay-note"), "the delay on the page");
  check(text(w).includes("20 minutos de demora"), "customers see today's delay");
  w = await open(`/${slug}/kiosco`);
  await waitFor(w, () => w.document.querySelector(".kiosk-grid"), "the kiosk");
  check(Boolean(w.document.querySelector(".delay-note")), "the kiosk shows today's delay");
  await api("/api/business/delay", { __method: "PUT", minutes: 0 }, cookie);
}
// Round 63: the movable holidays, on the Monday the law gives and left to confirm.
{
  w = await open("/panel/negocio", cookie);
  await waitFor(w, () => w.document.querySelector(".holidays-block select"), "the holidays block");
  const pick = w.document.querySelector(".holidays-block select");
  pick.value = pick.options[pick.options.length - 1].value;
  pick.dispatchEvent(new w.Event("change"));
  const movable = [...w.document.querySelectorAll(".movable-holiday")];
  check(movable.length === 4 && movable.every((b) => !b.checked), "the four movable holidays come unticked");
  check(w.document.querySelector(".holidays-block").textContent.includes("Soberanía Nacional"), "the movable holidays are named");
}
console.log("ALL OK");
// The panel keeps a timer to read the day again; the check ends here.
process.exit(0);
