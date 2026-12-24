import { STATION_LINKS } from "@/data/links";
import { Station, LinkType } from "./stations";

export type SourceTag = LinkType | "unchecked" | "relay";

// Links that were in the app before the checked catalog. They have not been
// checked, so they are tried only after every checked link has failed.
const KNOWN: Record<string, string[]> = {
  "Radio Kantipur": ["https://radio-broadcast.ekantipur.com/stream"],
  "BBC Nepali": ["https://stream.live.vc.bbcmedia.co.uk/bbc_world_service", "https://as-hls-ww-live.akamaized.net/wwhear/wwhear_1/bbc_world_service.m3u8"],
  "Ujyaalo Radio Network": ["https://stream-151.zeno.fm/hcgzbe4q5qzuv", "https://stream-41.zeno.fm/hcgzbe4q5qzuv"],
  "Hits FM": ["https://streaming.softnep.net:10915/stream", "http://streaming.webhostnepal.com:8012/stream"],
  "Kalika FM": ["https://streaming.softnep.net:10859/stream", "https://kalika.softnep.com:8000/stream"],
  "Kalika FM Musical": ["https://streaming.softnep.net:10871/stream"],
  "Capital FM": ["http://streaming.hamropatro.com:8630/stream", "https://streaming.softnep.net:10929/stream"],
  "Radio Audio": ["http://streaming.hamropatro.com:8214/stream"],
  "Radio Nepalbani": ["https://streaming.softnep.net:10877/stream"],
  "BFM": ["http://streaming.hamropatro.com:8112/stream"],
  "Ganatantra FM": ["http://streaming.hamropatro.com:8024/stream"],
  "Radio Surkhet": ["http://streaming.hamropatro.com:8058/stream"],
  "Image FM": ["http://streaming.hamropatro.com:8234/stream"],
  "Radio Thaha Sanchar FM": ["https://cast1.asurahosting.com/proxy/thahasanch/stream"],
  "BFBS Gurkha Radio": ["https://listen-ssvcbfbs.sharp-stream.com/ssvcbfbs3.mp3"],
  "Radio Annapurna Nepal": ["https://stream-150.zeno.fm/9k4pxm4q5qzuv"],
  "Nagarik FM": ["http://streaming.hamropatro.com:8172/stream"],
  "Radio Sagarmatha": ["http://streaming.hamropatro.com:8006/stream"],
};

/**
 * The stream links for a station: checked links first (official ones on top),
 * then the older unchecked ones. No URLs are guessed: a made-up link cannot play
 * and only adds a 10-second wait before the next one is tried.
 */
export function sourcesFor(st: Station): string[] {
  return sourceEntries(st).map((e) => e.url);
}

export function sourceEntries(st: Station): { url: string; tag: SourceTag }[] {
  const rank: Record<LinkType, number> = { official: 0, directory: 1, "zeno.fm": 2 };
  const checked = [...st.links]
    .sort((a, b) => rank[a[1]] - rank[b[1]])
    .map(([url, tag]) => ({ url, tag: tag as SourceTag }));
  const seen = new Set(checked.map((e) => e.url));
  const unchecked = (KNOWN[st.name] ?? [])
    .filter((u) => !seen.has(u))
    .map((url) => ({ url, tag: "unchecked" as SourceTag }));
  // Hamro Patro's address for the station, always last: tried only after the station's own links.
  const relay = (STATION_LINKS[st.name] ?? [])
    .filter(([name, url]) => name === "Hamro Patro live audio" && !seen.has(url))
    .map(([, url]) => ({ url, tag: "relay" as SourceTag }));
  return [...checked, ...unchecked, ...relay];
}

export const TAG_LABEL: Record<SourceTag, string> = {
  official: "Official",
  directory: "Checked",
  "zeno.fm": "Zeno.fm",
  unchecked: "Not checked",
  relay: "Hamro Patro backup",
};
