// Plays stations on the published radio page in Chrome. Needs playwright-core and Chrome.
const { chromium } = require('playwright-core'), fs = require('fs');
(async () => {
  const only = (process.env.ONLY || '').split(' ').filter(Boolean), ids = only.length ? only : [...Object.keys(JSON.parse(fs.readFileSync('radio/http-streams.json'))), 'radio-kantipur-96-1', 'hp-radio-nepal-100', 'hp-galkot-fm-102-4', 'hp-bbc-world-service-english-103', 'radio-nepal-koshi', 'radio-nepal-sudurpaschim', 'himal-radio-bhajans', 'himal-radio-nepali-filmy', 'naya-radio-87-6'];
  const b = await chromium.launch({ channel: 'chrome', args: ['--autoplay-policy=no-user-gesture-required'] }), p = await b.newPage({ viewport: { width: 390, height: 800 } });
  const errs = []; p.on('pageerror', e => errs.push(e.message)); let played = 0;
  await p.goto('https://santoshkumaradhikari.com.np/radio/?t=' + Date.now()); await p.waitForSelector('#list .st');
  const url = p.url(); console.log(await p.textContent('#hInfo'));
  for (const id of ids) {
    await p.click(`.st[data-id="${id}"] .play`);
    const ok = await p.waitForFunction(() => state === 'live' && audio.currentTime > 2, null, { timeout: 35000 }).then(() => 1, () => 0);
    played += ok; console.log(ok ? 'PLAYS' : 'no   ', id, await p.evaluate(() => (cur ? cur.s[src] : '') + ' ' + state));
  }
  // the buttons in the player: a directory's button plays here and opens nothing
  if (ids.includes('radio-kantipur-96-1')) {
    await p.click('.st[data-id="hp-radio-nepal-100"] .play'); await p.click('.st[data-id="radio-kantipur-96-1"] .play'); await p.waitForTimeout(4000);
    for (const b of await p.locator('#plinks button').all()) { await p.evaluate(() => stop()); await b.click(); const ok = await p.waitForFunction(() => state === 'live' && audio.currentTime > 1, null, { timeout: 25000 }).then(() => 1, () => 0); console.log(ok ? 'BUTTON PLAYS' : 'BUTTON no   ', (await b.innerText()).replace('\n', ' ')); }
  }
  console.log('played', played, 'of', ids.length, '| stayed on the page:', p.url() === url && p.context().pages().length === 1, '| page errors:', errs);
  await b.close(); process.exit(played < ids.length * .85 || errs.length || p.url() !== url ? 1 : 0);
})();
