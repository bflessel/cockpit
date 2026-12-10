importScripts("/sw-lib.js");

const BUILD_ID = "__BUILD_ID__";
const CACHE_NAME = "cockpit-" + BUILD_ID;
const SHELL_URL = "/index.html";
const OPTIONAL_PRECACHE = ["/favicon.svg", "/manifest.webmanifest", "/icons/icon-192.png", "/icons/icon-512.png"];
const NAVIGATION_TIMEOUT_MS = 4000;
const NOTIFICATION_ICON = "/icons/icon-192.png";

self.addEventListener("install", (event) => {
  event.waitUntil(precacheShell());
});

self.addEventListener("activate", (event) => {
  event.waitUntil(deleteStaleCachesAndClaim());
});

self.addEventListener("message", (event) => {
  if (event.data && event.data.type === "SKIP_WAITING") self.skipWaiting();
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const strategy = chooseStrategy(request.method, request.url, request.mode, self.location.origin);
  if (strategy === "page") event.respondWith(networkFirstPage(event));
  else if (strategy === "asset") event.respondWith(cacheFirstAsset(request));
  else if (strategy === "network") event.respondWith(networkWithCacheFallback(request));
});

self.addEventListener("push", (event) => {
  const payload = parsePushPayload(event.data ? event.data.text() : "");
  event.waitUntil(
    self.registration.showNotification(payload.title, {
      body: payload.body,
      icon: NOTIFICATION_ICON,
      lang: "fr",
      data: { url: payload.url },
    }),
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const url = sameOriginUrl(event.notification.data && event.notification.data.url, self.location.origin);
  event.waitUntil(focusOrOpenWindow(url));
});

async function precacheShell() {
  const cache = await caches.open(CACHE_NAME);
  const shell = await fetch(SHELL_URL, { cache: "reload" });
  if (!shell.ok) throw new Error("App shell unavailable: HTTP " + shell.status);
  const html = await shell.clone().text();
  await cache.addAll(assetsReferencedBy(html));
  await cache.put(SHELL_URL, shell);
  await Promise.allSettled(OPTIONAL_PRECACHE.map((url) => cache.add(new Request(url, { cache: "reload" }))));
}

async function deleteStaleCachesAndClaim() {
  const names = await caches.keys();
  await Promise.all(staleCacheNames(names, CACHE_NAME).map((name) => caches.delete(name)));
  await self.clients.claim();
}

function isCacheableShell(response) {
  const contentType = response.headers.get("content-type") || "";
  return response.ok && response.type === "basic" && contentType.includes("text/html");
}

async function networkFirstPage(event) {
  const cache = await caches.open(CACHE_NAME);
  const cachedShell = await cache.match(SHELL_URL);
  const fromNetwork = fetch(event.request).then(async (response) => {
    if (isCacheableShell(response)) await cache.put(SHELL_URL, response.clone());
    return response;
  });
  if (!cachedShell) return fromNetwork;
  event.waitUntil(fromNetwork.catch(() => undefined));
  try {
    const response = await rejectAfter(fromNetwork, NAVIGATION_TIMEOUT_MS);
    return response.status >= 500 ? cachedShell : response;
  } catch {
    return cachedShell;
  }
}

function rejectAfter(promise, ms) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("Network timeout")), ms);
    promise.then(
      (value) => { clearTimeout(timer); resolve(value); },
      (error) => { clearTimeout(timer); reject(error); },
    );
  });
}

async function cacheFirstAsset(request) {
  const cache = await caches.open(CACHE_NAME);
  const cached = await cache.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok && response.type === "basic") await cache.put(request, response.clone());
  return response;
}

async function networkWithCacheFallback(request) {
  try {
    return await fetch(request);
  } catch (error) {
    const cached = await caches.match(request);
    if (cached) return cached;
    throw error;
  }
}

async function focusOrOpenWindow(url) {
  const windows = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
  const existing = windows.find((client) => new URL(client.url).origin === self.location.origin);
  if (!existing) return self.clients.openWindow(url);
  const focused = await existing.focus();
  if (focused.url !== url) await focused.navigate(url).catch(() => undefined);
  return focused;
}
