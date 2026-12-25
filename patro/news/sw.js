self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',event=>event.waitUntil(self.clients.claim()));
self.addEventListener('notificationclick',event=>{event.notification.close();const data=event.notification.data||{};const u=new URL('/patro/news/',self.location.origin);if(typeof data.story==='string'&&/^[a-f0-9]{24}$/.test(data.story))u.searchParams.set('story',data.story);event.waitUntil(self.clients.openWindow(u.href));});
// No Push subscription or background polling implemented. Alerts are delivered by the open page.
