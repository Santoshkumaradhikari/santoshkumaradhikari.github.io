/*
  Nepal FM Radio – HTTPS relay (Cloudflare Worker)

  Why this exists
  ---------------
  About 6 in 10 Nepali stations stream only over old "http://" links.
  Browsers refuse to play those inside a secure "https://" page.
  This small relay fetches the http stream and hands the same audio
  back over https, so the station plays on the radio page with no pop-up.

  Safety
  ------
  - It only relays hosts in ALLOWED_HOSTS below. It is not an open proxy.
  - Only GET requests. No cookies are passed on.
  - Each listener uses about 16 KB per second of the Worker's bandwidth.

  How to use: see radio/relay/README.md
*/

import { connect } from "cloudflare:sockets";

const ALLOWED_HOSTS = ["144.76.110.138", "216.55.141.189", "95.217.153.73", "centova1.toofancom.com", "chaudandigadhi.online.org.np", "kalika-stream.softnep.com", "live.itech.host", "live.itechnepal.com", "stream.orangictech.com.np", "streaming.hamropatro.com", "streaming.softnep.net"];

const ALLOWED_ORIGINS = [
  "https://santoshkumaradhikari.com.np",
  "https://santoshkumaradhikari.github.io",
];

export default {
  async fetch(request) {
    const url = new URL(request.url);
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Cache-Control": "no-store",
    };
    if (request.method !== "GET" && request.method !== "HEAD") {
      return new Response("Only GET", { status: 405, headers: cors });
    }
    if (url.pathname === "/" || url.pathname === "/health") {
      return new Response("Nepal FM Radio relay is running.", { headers: cors });
    }
    // Path: /s?u=<encoded http stream address>
    const target = url.searchParams.get("u");
    let t;
    try { t = new URL(target); } catch (e) { return new Response("Bad address", { status: 400, headers: cors }); }
    if (t.protocol !== "http:" || !ALLOWED_HOSTS.includes(t.hostname)) {
      return new Response("This address is not on the station list", { status: 403, headers: cors });
    }
    const port = Number(t.port || 80);
    if ([22, 25, 3306, 5432, 6379].includes(port)) {
      return new Response("Port not allowed", { status: 403, headers: cors });
    }
    // Optional: only answer requests coming from the radio page.
    const ref = request.headers.get("Origin") || "";
    if (ref && !ALLOWED_ORIGINS.includes(ref)) {
      return new Response("Not allowed from this site", { status: 403, headers: cors });
    }

    try {
      return await relayOverSocket(t, cors);
    } catch (e) {
      return new Response("Station did not answer: " + e.message, { status: 502, headers: cors });
    }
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
  const req =
    `GET ${path} HTTP/1.0\r\n` +
    `Host: ${t.host}\r\n` +
    `User-Agent: Mozilla/5.0 (NepalFMRadio relay)\r\n` +
    `Accept: */*\r\n` +
    `Icy-MetaData: 0\r\n` +
    `Connection: close\r\n\r\n`;
  await writer.write(new TextEncoder().encode(req));
  writer.releaseLock();

  // Read until the end of the response headers.
  const reader = socket.readable.getReader();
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
    if (nt.protocol === "https:") return Response.redirect(nt.toString(), 302);
    if (!ALLOWED_HOSTS.includes(nt.hostname)) throw new Error("redirect to an unknown host");
    return relayOverSocket(nt, cors, hops + 1);
  }
  if (status !== 200) { reader.releaseLock(); socket.close(); throw new Error("status " + status); }

  // Hand the audio on: first the bytes already read, then the live stream.
  const { readable, writable } = new IdentityTransformStream();
  const w = writable.getWriter();
  if (rest.length) await w.write(rest);
  w.releaseLock();
  reader.releaseLock();
  socket.readable.pipeTo(writable).catch(() => {});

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
