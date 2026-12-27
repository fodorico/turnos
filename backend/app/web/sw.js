// The booking web's service worker: it keeps the page, its script and styles, and the last
// bookings and businesses seen, so the web opens and shows them without a connection.
// The server writes the version in, so a new release starts a new cache.
const VERSION = "__VERSION__";
const CACHE = `turnos-${VERSION}`;
const SHELL = ["/", `/static/app.js?v=${VERSION}`, `/static/style.css?v=${VERSION}`, "/static/icon.svg", "/manifest.webmanifest"];

self.addEventListener("install", (event) => {
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (event) => {
  event.waitUntil(caches.keys()
    .then((keys) => Promise.all(keys.filter((key) => key.startsWith("turnos-") && key !== CACHE).map((key) => caches.delete(key))))
    .then(() => self.clients.claim()));
});

// What a customer reads: their bookings and the businesses' pages. Never what changes things.
const READABLE = /^\/api\/public\/(bookings\/[A-Za-z0-9_-]+|businesses\/[a-z0-9-]+)$/;

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;
  // Pages: the network first, the kept page when there's none (every page is the same one).
  if (request.mode === "navigate") {
    event.respondWith(fetch(request).catch(() => caches.match("/")));
    return;
  }
  // The script and styles by version never change: the kept copy first.
  if (url.pathname.startsWith("/static/") || url.pathname === "/manifest.webmanifest") {
    event.respondWith(caches.match(request).then((hit) => hit || fetch(request).then((response) => {
      if (response.ok && url.search.includes("v=")) {
        const copy = response.clone();
        caches.open(CACHE).then((cache) => cache.put(request, copy));
      }
      return response;
    })));
    return;
  }
  // A booking or a business: the network first, keeping a copy for when there's none.
  if (READABLE.test(url.pathname)) {
    event.respondWith(fetch(request).then((response) => {
      if (response.ok) {
        const copy = response.clone();
        caches.open(CACHE).then((cache) => cache.put(request, copy));
      }
      return response;
    }).catch(() => caches.match(request).then((hit) => hit || Response.error())));
  }
});
