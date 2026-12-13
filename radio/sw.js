// Retire the former Radio PWA. Leave all unrelated site caches alone.
self.addEventListener('install', event => event.waitUntil(self.skipWaiting()));
self.addEventListener('activate', event => event.waitUntil((async () => {
  const names = await caches.keys();
  await Promise.all(names.filter(n => /^nfm-app-v[0-9]+$/.test(n)).map(n => caches.delete(n)));
  await self.clients.claim();
  const windows = await self.clients.matchAll({type: 'window'});
  for (const w of windows) {
    if (w.url.startsWith(self.registration.scope)) {
      await w.navigate(self.registration.scope).catch(() => {});
    }
  }
  await self.registration.unregister();
})()));
