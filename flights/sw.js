'use strict';
const CACHE='nepal-flight-finder-v10';const FILES=['./','./index.html','./style.css','./airports.js','./core.js?v=017-direct','./sources.js','./public-fares.js','./fare-core.js','./fare-ui.js','./offers-core.js','./app.js?v=017-direct','./offers-ui.js?v=017-direct','./icon.svg','./manifest.webmanifest'];
self.addEventListener('install',e=>e.waitUntil(caches.open(CACHE).then(c=>c.addAll(FILES))));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k!==CACHE&&k.startsWith('nepal-flight-finder-')).map(k=>caches.delete(k))))));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin||!u.pathname.startsWith(new URL(self.registration.scope).pathname))return;e.respondWith(fetch(e.request).then(r=>{if(r.ok){const copy=r.clone();e.waitUntil(caches.open(CACHE).then(c=>c.put(e.request,copy)))}return r}).catch(()=>caches.match(e.request).then(r=>r||new Response('Offline', {status:503}))))});

