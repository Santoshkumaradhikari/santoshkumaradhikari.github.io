'use strict';
const CACHE='nepal-flight-finder-v17';const FILES=['./','./index.html','./style.css?v=0112-ignav','./airports.js','./core.js?v=019-intelligence','./sources.js','./public-fares.js','./fare-core.js','./fare-ui.js','./offers-core.js?v=019-intelligence','./app.js?v=0111-polish','./offers-ui.js?v=019-intelligence','./studio-core.js?v=019-intelligence','./studio-ui.js?v=019-intelligence','./intelligence-core.js?v=019-alert-coverage','./intelligence-ui.js?v=019-alert-coverage','./polish-ui.js?v=0111-polish','./ignav-ui.js?v=0113-validation','./icon.svg','./manifest.webmanifest'];
self.addEventListener('install',e=>e.waitUntil(caches.open(CACHE).then(c=>c.addAll(FILES))));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k!==CACHE&&k.startsWith('nepal-flight-finder-')).map(k=>caches.delete(k))))));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin||!u.pathname.startsWith(new URL(self.registration.scope).pathname))return;e.respondWith(fetch(e.request).then(r=>{if(r.ok){const copy=r.clone();e.waitUntil(caches.open(CACHE).then(c=>c.put(e.request,copy)))}return r}).catch(()=>caches.match(e.request).then(r=>r||new Response('Offline', {status:503}))))});




