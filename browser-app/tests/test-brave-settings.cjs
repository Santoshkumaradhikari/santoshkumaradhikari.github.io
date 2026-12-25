'use strict';
// Brave-style settings in the GeckoView panel: switches, selectors and the per-site "Forget me" switch,
// with the real generated panel and a mock Android bridge; plus source checks that the app handles each call.
const { chromium } = require('playwright-core');
const { readFileSync } = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const root = path.resolve(__dirname, '..');
const html = readFileSync(path.join(root, 'gecko-preview/app/src/main/assets/ui/panel.html'), 'utf8');
const java = readFileSync(path.join(root, 'gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java'), 'utf8');
const bg = readFileSync(path.join(root, 'gecko-preview/app/src/main/assets/nbext/background.js'), 'utf8');
let checks = 0;
const eq = (a, b) => { assert.deepEqual(a, b); checks++; };
const ok = a => { assert.ok(a); checks++; };
const KEYS = ['amp_redirect', 'debounce', 'forget_all', 'allow_fb', 'allow_x', 'allow_linkedin', 'adblock_only'];
for (const k of KEYS) ok(java.includes('"' + k + '"'));
for (const m of ['public void siteForget(boolean', 'public void setHistoryDays(int', 'public void setWebrtc(String']) ok(java.includes(m));
ok(bg.includes('webRTCIPHandlingPolicy') && bg.includes('"deamp.js"'));
// historyDays and webrtc are top-level state (after the "set" object closes), where paintBrave reads them.
ok(java.indexOf('",\\"historyDays\\":"') > java.indexOf("speedName())).append('}');"));
(async () => {
  const browser = await chromium.launch({ ...(process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {}), headless: true, args: ['--no-sandbox'] });
  try {
    for (const width of [320, 412]) {
      const page = await browser.newPage({ viewport: { width, height: 820 } });
      const errors = [];
      page.on('pageerror', e => errors.push(e.message));
      await page.route(/^https?:/, r => r.abort());
      await page.addInitScript(() => {
        window.calls = [];
        window.testState = { level: 3, version: 'Brave test', home: false, host: 'news.example', siteOn: true, siteForget: true,
          historyDays: 30, webrtc: 'disable_non_proxied_udp',
          set: { amp_redirect: true, debounce: false, forget_all: false, allow_fb: true, allow_x: false, allow_linkedin: false, adblock_only: false, strict_privacy: true },
          lists: { items: [] } };
        window.NB = new Proxy({ state: () => JSON.stringify(testState) }, { get: (o, k) => k in o ? o[k] : (...args) => { window.calls.push([k, ...args]); return '[]'; } });
      });
      await page.goto('data:text/html;base64,' + Buffer.from(html).toString('base64'));
      await page.evaluate(() => { UI.show('settings'); });
      // Settings opens on its home list; the Brave-style protections row opens the page.
      await page.locator('#settings [data-sp="brave"]').click();
      ok(await page.getByRole('heading', { name: 'Brave-style protections', exact: true }).isVisible());
      for (const [k, v] of [['amp_redirect', true], ['debounce', false], ['allow_x', false], ['adblock_only', false]])
        eq(await page.locator(`[data-set="${k}"]`).isChecked(), v);
      eq(await page.locator('#historyDays').inputValue(), '30');
      eq(await page.locator('#webrtcPolicy').inputValue(), 'disable_non_proxied_udp');
      await page.evaluate(() => { window.calls = []; });
      await page.locator('[data-set="debounce"]').evaluate(e => e.scrollIntoView());
      await page.locator('label.row', { has: page.locator('[data-set="debounce"]') }).click();
      ok((await page.evaluate(() => window.calls)).some(c => c[0] === 'set' && c[1] === 'debounce' && c[2] === true));
      await page.locator('#historyDays').selectOption('7');
      ok((await page.evaluate(() => window.calls)).some(c => c[0] === 'setHistoryDays' && c[1] === 7));
      await page.locator('#webrtcPolicy').selectOption('default');
      ok((await page.evaluate(() => window.calls)).some(c => c[0] === 'setWebrtc' && c[1] === 'default'));
      // Nothing in the new section is wider than the screen.
      eq(await page.evaluate(() => [...document.querySelectorAll('#settings-brave ~ .card:first-of-type *, #settings-brave')].filter(e => e.getBoundingClientRect().right > innerWidth + 1).length), 0);
      // Per-site switch in the Shields panel
      await page.evaluate(() => { UI.show('shields'); window.calls = []; });
      eq(await page.locator('#shForget').isChecked(), true);
      eq(await page.locator('#shForget').isDisabled(), false);
      await page.locator('label.row', { has: page.locator('#shForget') }).click();
      ok((await page.evaluate(() => window.calls)).some(c => c[0] === 'siteForget' && c[1] === false));
      eq(await page.evaluate(() => document.getElementById('nbSiteProfile').textContent), 'Strict configured');
      await page.evaluate(() => { testState.set.adblock_only = true; UI.refresh(); });
      eq(await page.evaluate(() => document.getElementById('nbSiteProfile').textContent), 'Adblock-only mode (reduced privacy protections)');
      eq(await page.evaluate(() => document.getElementById('nbSiteCookie').textContent), 'All cookies allowed (Adblock-only mode)');
      eq(await page.locator('#tabCookies').textContent(), 'Cookie protection off (Adblock-only)');
      eq(await page.locator('#tabCookies').isDisabled(), true);
      await page.evaluate(() => { testState.priv = true; UI.refresh(); });
      eq(await page.locator('#nbSiteCookie').textContent(), 'Private-tab isolation (configured)');
      eq(await page.locator('#shForget').isDisabled(), true);
      eq(errors, []);
      await page.close();
    }
  } finally { await browser.close(); }
  console.log(checks + ' Brave-style settings checks passed (generated panel, mock bridge, source contract).');
})().catch(e => { console.error(e); process.exit(1); });
