// Screenshots of the booking web in a real browser (Chromium), against a running server, for
// looking at the design: phone and desktop, light and dark.
// BASE=http://127.0.0.1:8000 OUT=shots node shots.mjs   (needs `playwright` installed)
import { chromium } from "playwright";
import fs from "node:fs";

const BASE = process.env.BASE;
const OUT = process.env.OUT || "shots";
fs.mkdirSync(OUT, { recursive: true });

const api = async (path, body, cookie) => {
  const r = await fetch(BASE + path, body === undefined ? { headers: cookie ? { cookie } : {} } : {
    method: body.__method || "POST", headers: { "Content-Type": "application/json", ...(cookie ? { cookie } : {}) }, body: JSON.stringify(body),
  });
  const text = await r.text();
  if (!r.ok) throw new Error(`${path}: ${r.status} ${text}`);
  return { data: text ? JSON.parse(text) : null, headers: r.headers };
};

// A business that looks lived in: two professionals, categories, extras, a class and reviews.
const signup = await api("/api/auth/signup", { business_name: "Estudio Aurora", full_name: "Rosa Díaz", email: `shots${Date.now()}@example.com`, password: "correct horse battery" });
const cookie = signup.headers.get("set-cookie").split(";")[0];
await api("/api/business", {
  __method: "PATCH",
  description: "Peluquería y estética en Palermo. Cortes, color y tratamientos con turno.",
  address: "Av. Santa Fe 3456, CABA", phone: "+54 11 5555-0100", whatsapp: "+54 9 11 5555-0100", instagram: "estudioaurora",
  announcement: "Del 2 al 6 de enero atendemos de 10 a 16.", brand_color: "#8E24AA",
  faq: [{ question: "¿Puedo ir sin turno?", answer: "Sí, si hay lugar. Con turno no esperás." }, { question: "¿Cómo pago?", answer: "Efectivo, débito, crédito o transferencia. La seña se paga online." }],
}, cookie);
const week = [0, 1, 2, 3, 4, 5].map((d) => ({ weekday: d, starts: "09:00", ends: "19:00" }));
const rosa = (await api("/api/resources", { name: "Rosa", kind: "Colorista", bio: "Más de diez años con color y mechas." }, cookie)).data;
const julian = (await api("/api/resources", { name: "Julián", kind: "Barbero", bio: "Cortes clásicos y barba." }, cookie)).data;
for (const r of [rosa, julian]) await api(`/api/resources/${r.id}/hours`, { __method: "PUT", hours: week }, cookie);
const corte = (await api("/api/services", { name: "Corte y peinado", description: "Lavado, corte y brushing.", duration_minutes: 45, price_minor: 1800000, deposit_kind: "percent", deposit_value: 30, resource_ids: [rosa.id, julian.id], category: "Cortes", color: "#2E7D32" }, cookie)).data;
await api("/api/services", { name: "Barba", duration_minutes: 30, price_minor: 900000, deposit_kind: "none", deposit_value: 0, resource_ids: [julian.id], category: "Cortes" }, cookie);
await api("/api/services", { name: "Color completo", description: "Incluye diagnóstico del cabello.", duration_minutes: 120, price_minor: 4500000, price_from: true, deposit_kind: "fixed", deposit_value: 1000000, resource_ids: [rosa.id], category: "Color", customer_note: "Vení con el pelo sin lavar." }, cookie);
await api("/api/services", { name: "Taller de peinados", duration_minutes: 90, price_minor: 1200000, deposit_kind: "none", deposit_value: 0, resource_ids: [rosa.id], capacity: 8, category: "Talleres" }, cookie);
await api(`/api/services/${corte.id}/extras`, { name: "Hidratación", price_minor: 500000, minutes: 15 }, cookie).catch(() => null);
const slug = (await api("/api/business", undefined, cookie)).data.slug;

// One booking, two days ahead, for its page, the receipt and "my bookings".
const days = [2, 3, 4].map((n) => new Date(Date.now() + n * 86400000).toISOString().slice(0, 10));
let booked = null;
for (const day of days) {
  const slots = (await api(`/api/public/businesses/${slug}/availability?service_id=${corte.id}&day=${day}`)).data.slots;
  if (slots.length) {
    booked = (await api(`/api/public/businesses/${slug}/bookings`, { service_id: corte.id, starts_at: slots[2].starts_at, customer: { full_name: "Ana Gómez", phone: "+54 9 11 5555-0000", email: "ana@example.com" } })).data;
    break;
  }
}
const token = booked.manage_token;

const browser = await chromium.launch();
const sizes = { phone: { width: 390, height: 844 }, desktop: { width: 1280, height: 860 } };
async function shot(name, path, { size = "phone", theme = "light", before, session = false, simple = false } = {}) {
  const context = await browser.newContext({ viewport: sizes[size], deviceScaleFactor: size === "phone" ? 2 : 1, locale: "es-AR", colorScheme: theme });
  if (session) {
    const [cookieName, ...rest] = cookie.split("=");
    await context.addCookies([{ name: cookieName, value: rest.join("="), url: BASE }]);
  }
  await context.addInitScript(([t, tok, simpleMode]) => {
    localStorage.setItem("turnos.lang", "es");
    localStorage.setItem("turnos.theme", t);
    localStorage.setItem("turnos.bookings", JSON.stringify([tok]));
    localStorage.setItem("turnos-simple", simpleMode ? "1" : "0");
  }, [theme, token, simple]);
  const page = await context.newPage();
  await page.goto(BASE + path, { waitUntil: "networkidle" });
  if (before) await before(page);
  await page.waitForTimeout(400);
  await page.screenshot({ path: `${OUT}/${name}-${size}-${theme}.png`, fullPage: true });
  await context.close();
}
// The booking goes in screens: "Continuar" until the one asked for.
const toStep = async (page, step) => {
  for (let i = 0; i < 4; i++) {
    if (await page.locator(`.book-flow[data-at="${step}"]`).count()) break;
    await page.locator(".step-next").click();
    await page.waitForTimeout(250);
  }
};
const pickDay = async (page) => {
  await toStep(page, "horario");
  const dayChips = page.locator(".days .chip");
  await dayChips.nth(2).click();
  await page.waitForTimeout(600);
};

for (const theme of ["light", "dark"]) {
  await shot("01-inicio", "/", { theme });
  await shot("02-negocio", `/${slug}`, { theme });
  await shot("03a-reservar-servicio", `/${slug}/reservar/${corte.id}`, { theme });
  await shot("03p-reservar-profesional", `/${slug}/reservar/${corte.id}`, { theme, before: (page) => toStep(page, "profesional") });
  await shot("03-reservar", `/${slug}/reservar/${corte.id}`, { theme, before: pickDay });
  await shot("03b-reservar-elegido", `/${slug}/reservar/${corte.id}`, { theme, before: async (page) => {
    await pickDay(page);
    await page.locator(".slots .chip").nth(3).click();
    await toStep(page, "confirmar");
    await page.locator("form input:visible").nth(0).fill("Ana Gómez");
    await page.waitForTimeout(300);
  } });
  await shot("04-turno", `/turno/${token}`, { theme });
  await shot("05-mis-turnos", "/mis-turnos", { theme });
  await shot("06-comprobante", `/turno/${token}/comprobante`, { theme });
}
await shot("02-negocio", `/${slug}`, { size: "desktop" });
await shot("03-reservar", `/${slug}/reservar/${corte.id}`, { size: "desktop", before: pickDay });
await shot("05-mis-turnos", "/mis-turnos", { size: "desktop" });
// The business's own panel on the web, on the day of the booking.
const shownBooking = (await api(`/api/public/bookings/${token}`)).data;
const panelDay = new Intl.DateTimeFormat("en-CA", { timeZone: shownBooking.timezone, year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date(shownBooking.starts_at));
await shot("07-panel-ingreso", "/panel");
await shot("09-negocios", "/negocios");
await shot("09-negocios", "/negocios", { size: "desktop" });
await shot("08-panel", `/panel?dia=${panelDay}`, { session: true });
await shot("08-panel", `/panel?dia=${panelDay}`, { size: "desktop", session: true });
await shot("08-panel", `/panel?dia=${panelDay}`, { theme: "dark", session: true });
await shot("08b-panel-clientes", "/panel/clientes", { size: "desktop", session: true });
await shot("08c-panel-reportes", "/panel/reportes", { size: "desktop", session: true });
// Simple mode: what a new business sees with only the basics on screen.
await shot("14-simple-agenda", `/panel?dia=${panelDay}`, { session: true, simple: true });
await shot("14b-simple-negocio", "/panel/negocio", { session: true, simple: true });
await shot("14c-simple-servicios", "/panel/servicios", { session: true, simple: true });
await browser.close();
console.log(`screenshots in ${OUT}`);
