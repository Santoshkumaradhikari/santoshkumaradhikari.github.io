'use strict';
// deamp.js in a real browser: AMP pages go to their canonical page once; normal pages, frames and loops stay.
const { chromium, firefox } = require('playwright-core');
const http = require('node:http');
const { readFileSync } = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const code = readFileSync(path.join(__dirname, '../gecko-preview/app/src/main/assets/nbext/deamp.js'), 'utf8');
let checks = 0;
const eq = (a, b) => { assert.deepEqual(a, b); checks++; };
const amp = canon => `<!doctype html><html amp><head><link rel="canonical" href="${canon}"><title>amp</title></head><body>AMP</body></html>`;
const pages = {
  '/amp': amp('/real'), '/real': '<!doctype html><html><head><title>real</title></head><body>Real</body></html>',
  '/self': amp('/self'), '/loopA': amp('/loopB'), '/loopB': amp('/loopA'),
  '/js': amp('javascript:alert(1)'), '/plain': '<!doctype html><html><head><link rel="canonical" href="/real"><title>plain</title></head><body>x</body></html>',
  '/bolt': '<!doctype html><html \u26a1><head><link rel="canonical" href="/real"><title>bolt</title></head><body>x</body></html>',
  '/framehost': '<!doctype html><html><head><title>host</title></head><body><iframe src="/amp"></iframe></body></html>',
};
const server = http.createServer((q, r) => { const b = pages[q.url.split('?')[0]]; r.writeHead(b ? 200 : 404, { 'content-type': 'text/html; charset=utf-8' }); r.end(b || 'nf'); });
(async () => {
  await new Promise(r => server.listen(0, '127.0.0.1', r));
  const base = 'http://127.0.0.1:' + server.address().port;
  const engine = process.env.GECKO ? firefox : chromium;
  const browser = await engine.launch({ ...(!process.env.GECKO && process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {}), headless: true });
  try {
    const ctx = await browser.newContext();
    await ctx.addInitScript(c => { document.addEventListener('DOMContentLoaded', () => { (0, eval)(c); }); }, code);
    const page = await ctx.newPage();
    const visit = async p => { await page.goto(base + p); await page.waitForTimeout(400); await page.waitForLoadState(); return new URL(page.url()).pathname; };
    eq(await visit('/amp'), '/real');
    eq(await visit('/bolt'), '/real');
    eq(await visit('/self'), '/self');
    eq(await visit('/plain'), '/plain');
    eq(await visit('/js'), '/js');
    const end = await visit('/loopA');
    eq(['/loopA', '/loopB'].includes(end), true);
    eq(await visit('/framehost'), '/framehost');
    eq(await page.frames()[1].evaluate(() => location.pathname), '/amp');
  } finally { await browser.close(); server.close(); }
  console.log(checks + ' De-AMP page checks passed (' + (process.env.GECKO ? 'Firefox' : 'Chromium') + ').');
})().catch(e => { console.error(e); server.close(); process.exit(1); });
