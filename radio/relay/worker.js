/*
  Nepal Radio: HTTPS relay (Cloudflare Worker)

  Some stations stream only over plain http://, which browsers refuse inside a secure page.
  This passes the station's own live sound on over https. Nothing is stored.

  It is not an open proxy: the address is /<station id>/<number>, and only the streams
  listed here (from radio/http-streams.json) can be reached. Other websites are refused.
*/
import { connect } from "cloudflare:sockets";

/* streams:start */
const STREAMS = {
  "hp-radio-bharosa-online": ["http://216.55.141.189:8268/;"],
  "hp-sindhu-fm-102-8": ["http://streaming.softnep.net:8041/;"],
  "hp-syangja-radio-online": ["http://live.itechnepal.com:8886/stream"],
  "hp-colors-fm-102-4": ["http://stream.orangictech.com.np:8050/colorsfm.mp3"],
  "hp-hamro-fm-94": ["http://216.55.141.189:8114/;"],
  "hp-kalika-f-m-95-2": ["http://kalika-stream.softnep.com:7740/;"],
  "hp-metro-fm-94-6": ["http://216.55.141.189:8134/;"],
  "hp-nuwakot-fm-106-8": ["http://216.55.141.189:8669/;"],
  "hp-radio-chaudandigadhi-fm-94-4": ["http://chaudandigadhi.online.org.np:8098/;"],
  "hp-radio-jugal-98-1": ["http://live.itechnepal.com:2160/stream"],
  "hp-radio-palpa-97-1": ["http://216.55.141.189:8467/;stream/1"],
  "hp-radio-rastriya-89-8": ["http://centova1.toofancom.com:4753/;"],
  "radio-sailung-92-7": ["http://live.itech.host:9174/stream", "http://live.itech.host:9174/live"],
  "hp-radio-sangeet-92-4": ["http://streaming.softnep.net:8047/;"],
  "saipal-fm-100-6": ["http://streaming.softnep.net:8165/;"],
  "hp-khulaasa-news-online": ["http://streaming.softnep.net:8341/;"],
  "hp-khozee-radio-online": ["http://216.55.141.189:8060/stream/1/"],
  "hp-radio-nagarik-chaso-online": ["http://streaming.softnep.net:8357/;"],
  "radio-arun-97-6": ["http://live.itech.host:7076/stream", "http://live.itech.host:7076/live"],
  "radio-taplejung-94": ["http://live.itech.host:9012/stream"],
  "hp-amurta-fm-92-6": ["http://192.190.84.25:9974/;stream"],
  "hp-birgunj-network-fm-online": ["http://streaming.softnep.net:8017/;"],
  "hp-community-radio-banganga-90-6": ["http://streaming.softnep.net:8121/;"],
  "hp-janaknandani-f-m-95-5": ["http://rserver.domaininnepal.com:8014/janaknandani"],
  "hp-machhapuchhre-fm-91": ["http://167.114.131.90:5037/stream?type=.mp3/;stream.mp3", "http://167.114.131.90:5037/stream"],
  "hp-myagdikali-fm-88-2-mhz-88-2": ["http://streaming.softnep.net:8141/;"],
  "hp-nepalbodh-online": ["http://streaming.softnep.net:8241/;"],
  "hp-radio-amurta-91-6": ["http://95.217.153.73:8004/;", "http://95.217.153.73:8004/;stream.mp3", "http://192.190.84.25:9974/;stream"],
  "hp-radio-bajura-104": ["http://streaming.softnep.net:8105/;"],
  "hp-radio-chitwan-94-6": ["http://148.66.135.69:9914/;"],
  "hp-radio-darpan-88-4": ["http://streaming.softnep.net:8297/;stream"],
  "hp-radio-shepherd-dhulikhel--89-2": ["http://74.86.4.155:8072/;"],
  "hp-radio-terai-107": ["http://streaming.softnep.net:8031/;"],
  "hp-sunakhari-radio-live-91-4": ["http://streaming.softnep.net:8011/;"],
  "gujaramai-fm-99-7": ["http://216.55.141.189:8082/;"],
  "heart-beat-fm-91-3": ["http://216.55.141.189:8737/;"],
  "himal-radio-nepali-pop": ["http://144.76.110.138:9910/"],
  "radio-janakpur": ["http://216.55.141.189:9380/;"],
  "radio-nayan": ["http://streaming.softnep.net:8331/;"],
  "radio-tribeni-fm-94-4": ["http://streaming.softnep.net:8031/;"],
  "hp-bodhi-fm-online": ["http://216.55.141.189:8721/;"],
  "hp-janata-radio-online": ["http://live.itech.host:1970/;"],
  "hp-radio-dhangadhi-90-5": ["http://216.55.141.189:8713/;"],
  "hp-acorab-online": ["http://streaming.softnep.net:8009/;"],
  "ichchhakamana-fm-102-4": ["http://streaming.softnep.net:8139/;"],
  "hp-radio-koseli-fm-97": ["http://streaming.softnep.net:8149/;"],
  "hp-radio-aafno-fm-rukum--90-4": ["http://streaming.softnep.net:8063/;"],
  "hp-radio-seven-star-99-2": ["http://streaming.softnep.net:8177/;"],
  "hp-radio-barahi-99-2": ["http://streaming.softnep.net:8083/;"],
  "hp-swarnim-fm-96-3": ["http://216.55.141.189:8419/;"],
  "hp-radio-chankheli-98-8": ["http://streaming.softnep.net:8071/;"],
  "hp-triveni-times-fm-100-6-100-6": ["http://216.55.141.189:8046/;"],
  "hp-radio-karnali-fm-jumla-105-2": ["http://216.55.141.189:8773/;"],
  "hp-radio-lipulek-99-6": ["http://216.55.141.189:8321/;"],
  "hp-smart-fm-106-5": ["http://216.55.141.189:8066/;"],
  "moksh-revolution-radio": ["http://streaming.softnep.net:8073/;"],
  "radio-seti": ["http://streaming.softnep.net:8007/;"],
  "radio-sanket-93": ["http://216.55.141.189:8523/;"],
  "bhanu-fm-106-9": ["http://streaming.softnep.net:8211/;"],
  "radio-rapti-98-4": ["http://streaming.softnep.net:10902/;"],
  "happy-fm-103-8": ["http://streaming.softnep.net:8263/;"],
  "kochila-fm-91-5": ["http://streaming.softnep.net:8307/;"],
  "radio-jhurjhure-90-6": ["http://216.55.141.189:1084/;"],
  "pokhara-fm-95-8": ["http://streaming.softnep.net:8107/;"]
};
/* streams:end */
const SITES = ["https://santoshkumaradhikari.com.np", "https://santoshkumaradhikari.github.io"];

function site(v) { try { return new URL(v).origin; } catch (e) { return ""; } }

export default {
  async fetch(request) {
    const head = { "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff" };
    const path = new URL(request.url).pathname;
    if (request.method !== "GET") return new Response("Only GET", { status: 405, headers: head });
    if (path === "/") return new Response("Nepal Radio relay is running.", { headers: head });
    const from = request.headers.get("Origin") || request.headers.get("Referer");
    if (from && !SITES.includes(site(from))) return new Response("Not allowed from this site", { status: 403, headers: head });
    const m = /^\/([a-z0-9-]+)\/(\d)$/.exec(path);
    const target = m && Object.hasOwn(STREAMS, m[1]) && STREAMS[m[1]][Number(m[2])];
    if (!target) return new Response("Not on the station list", { status: 404, headers: head });
    try { return await relayOverSocket(new URL(target), head); }
    catch (e) { return new Response("The station did not answer", { status: 502, headers: head }); }
  },
};

/* Workers' fetch() cannot reach raw IP addresses or many unusual ports,
   so the relay opens a plain TCP connection and speaks HTTP itself.
   Old SHOUTcast servers answer "ICY 200 OK"; this handles that too. */
async function relayOverSocket(t, cors, hops = 0) {
  const port = Number(t.port || 80);
  const socket = connect({ hostname: t.hostname, port });
  const writer = socket.writable.getWriter();
  const path = (t.pathname || "/") + (t.search || "");
  const req = ["GET " + path + " HTTP/1.0", "Host: " + t.host, "User-Agent: Mozilla/5.0 (NepalRadio relay)",
    "Accept: */*", "Icy-MetaData: 0", "Connection: close", "", ""].join("\r\n");
  await writer.write(new TextEncoder().encode(req));
  writer.releaseLock();

  // Read until the end of the response headers.
  const reader = socket.readable.getReader();
  const slow = setTimeout(() => socket.close(), 10000);
  let buf = new Uint8Array(0);
  let headerEnd = -1;
  const started = Date.now();
  while (headerEnd < 0) {
    const { value, done } = await reader.read();
    if (done) throw new Error("closed before headers");
    const next = new Uint8Array(buf.length + value.length);
    next.set(buf); next.set(value, buf.length); buf = next;
    headerEnd = findHeaderEnd(buf);
    if (buf.length > 16384 || Date.now() - started > 10000) throw new Error("no headers");
  }
  clearTimeout(slow);
  const head = new TextDecoder("latin1").decode(buf.subarray(0, headerEnd));
  const rest = buf.subarray(headerEnd + 4);
  const lines = head.split("\r\n");
  const status = Number((lines[0].match(/^(?:HTTP\/\d\.\d|ICY)\s+(\d{3})/) || [])[1] || 0);
  const headers = {};
  for (const l of lines.slice(1)) {
    const i = l.indexOf(":");
    if (i > 0) headers[l.slice(0, i).trim().toLowerCase()] = l.slice(i + 1).trim();
  }

  if ([301, 302, 303, 307, 308].includes(status) && headers.location && hops < 3) {
    reader.releaseLock(); socket.close();
    const nt = new URL(headers.location, t);
    if (nt.protocol !== "http:" || nt.hostname !== t.hostname) throw new Error("redirect to an unknown host");
    return relayOverSocket(nt, cors, hops + 1);
  }
  if (status !== 200) { reader.releaseLock(); socket.close(); throw new Error("status " + status); }

  // Hand the audio on: first the bytes already read, then the live stream.
  const { readable, writable } = new IdentityTransformStream();
  reader.releaseLock();
  (async () => {   // not awaited: a write only finishes once the listener reads it
    const w = writable.getWriter();
    if (rest.length) await w.write(rest);
    w.releaseLock();
    await socket.readable.pipeTo(writable);
  })().catch(() => socket.close());

  const type = headers["content-type"] && /audio|mpeg|aac|ogg/i.test(headers["content-type"])
    ? headers["content-type"] : "audio/mpeg";
  return new Response(readable, { status: 200, headers: { ...cors, "Content-Type": type } });
}

function findHeaderEnd(b) {
  for (let i = 0; i + 3 < b.length; i++) {
    if (b[i] === 13 && b[i + 1] === 10 && b[i + 2] === 13 && b[i + 3] === 10) return i;
  }
  return -1;
}
