// Builds the offline Patro file used by app widgets and notifications (patro.txt) from the website's
// own Patro page, so every copy uses the same days, holidays and festival names as /patro/.
// Usage: node tools/build-patro-txt.js <site folder> <out patro.txt> [firstBS=2080] [lastBS=2095]
// Format (read by Patro.java): y0 / AD date of y0-01-01 / month lengths "a,b,..;.." / tithi letters /
// day kinds (h public holiday, p holiday for some groups or places, o observance, 0 none) / "day TAB en TAB ne".
const http = require('http'), fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const [site, out, y0s = '2080', y1s = '2095'] = process.argv.slice(2);
if (!site || !out) { console.error('usage: node tools/build-patro-txt.js <site> <out> [y0] [y1]'); process.exit(2); }
const types = { '.html': 'text/html', '.js': 'text/javascript', '.json': 'application/json', '.css': 'text/css' };
const server = http.createServer((q, r) => {
  const u = decodeURIComponent(new URL(q.url, 'http://x').pathname);
  const root = path.resolve(site); let f = path.join(root, u); if (u.endsWith('/')) f = path.join(f, 'index.html');
  if (!f.startsWith(root) || !fs.existsSync(f)) { r.writeHead(404); return r.end(); }
  r.writeHead(200, { 'content-type': types[path.extname(f)] || 'application/octet-stream' }); fs.createReadStream(f).pipe(r);
}).listen(0, '127.0.0.1', async () => {
  const b = await chromium.launch();
  try {
    const p = await b.newPage();
    await p.route(/^https?:\/\/(?!127\.0\.0\.1)/, r => r.abort());
    await p.goto(`http://127.0.0.1:${server.address().port}/patro/`, { waitUntil: 'load' });
    const txt = await p.evaluate(([y0, y1]) => {
      const first = bsToN(y0, 1, 1), end = bsToN(y1, 12, len(y1, 12)) + 1;
      const ad = nToAd(first).toISOString().slice(0, 10);
      const ml = []; for (let y = y0; y <= y1; y++) { const r = []; for (let m = 1; m <= 12; m++) r.push(len(y, m)); ml.push(r.join(',')); }
      const K = { hol: 'h', part: 'p', obs: 'o', '': '0' };
      let ti = '', kd = ''; const ev = [];
      const keep = LANG;
      for (let n = first; n < end; n++) {
        ti += PD.TI[n]; kd += K[dayKind(n)];
        LANG = 'en'; const en = evNames(n); LANG = 'ne'; const ne = evNames(n);
        if (en.length) ev.push((n - first) + '\t' + en.join(' · ') + '\t' + ne.join(' · '));
      }
      LANG = keep;
      return [String(y0), ad, ml.join(';'), ti, kd, ...ev].join('\n') + '\n';
    }, [+y0s, +y1s]);
    fs.writeFileSync(out, txt);
    console.log(`wrote ${out}: BS ${y0s}-${y1s}, ${txt.split('\n')[3].length} days, ${txt.split('\n').length - 6} event days`);
  } finally { await b.close(); server.close(); }
});
