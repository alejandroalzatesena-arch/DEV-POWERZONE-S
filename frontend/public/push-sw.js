/* Service worker de Web Push (VAPID + payload cifrado RFC 8291):
   muestra el aviso recibido; si no trae datos, usa el cache de la sesion
   activa o un aviso generico del centro. */
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()));

self.addEventListener('push', (event) => {
  event.waitUntil((async () => {
    let payload = { title: 'PowerZone', body: 'Tienes una nueva notificacion', url: '/app/notifications' };
    try {
      if (event.data) {
        const parsed = event.data.json();
        payload = { ...payload, ...parsed };
      } else if (typeof caches !== 'undefined') {
        const cache = await caches.open('pz-push-cache');
        const cached = await cache.match('latest');
        if (cached) {
          payload = { ...payload, ...(await cached.json()) };
        }
      }
    } catch {
      // se conserva el aviso generico
    }
    await self.registration.showNotification(payload.title, {
      body: payload.body,
      icon: 'brand/powerzone-mark.webp',
      data: { url: payload.url || '/app/notifications' },
    });
  })());
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const target = new URL(event.notification.data?.url || '/app/notifications', self.location.origin).href;
  event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clients) => {
    for (const client of clients) {
      if (client.url.startsWith(self.location.origin) && 'focus' in client) {
        void client.navigate(target);
        return client.focus();
      }
    }
    return self.clients.openWindow(target);
  }));
});
