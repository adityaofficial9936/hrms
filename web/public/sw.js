// No authenticated HTML, API responses, form submissions or files enter Cache Storage.
const cacheName = "peoplecore-public-v1";
const files = ["/offline.html", "/icon.svg"];
self.addEventListener("install", (event) =>
  event.waitUntil(caches.open(cacheName).then((cache) => cache.addAll(files))),
);
self.addEventListener("activate", (event) =>
  event.waitUntil(self.clients.claim()),
);
self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;
  if (request.mode === "navigate" && url.pathname === "/")
    event.respondWith(
      fetch(request).catch(() => caches.match("/offline.html")),
    );
  else if (files.includes(url.pathname) && !url.search)
    event.respondWith(
      caches.match(request).then((hit) => hit || fetch(request)),
    );
});
