import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { Audio } from "expo-av";
import { STATIONS, Station } from "@/data/stations";
import { sourcesFor } from "@/data/sources";

export type SrcStatus = "untried" | "working" | "failed";
export type PlayState = "idle" | "connecting" | "playing" | "error";

interface PlayerCtx {
  station: Station | null;
  playState: PlayState;
  sources: string[];
  statuses: SrcStatus[];
  activeSrc: number;
  tryingSrc: number;
  volume: number;
  sleepEnd: number | null;
  favourites: string[];
  recent: string[];
  play: (st: Station, srcIndex?: number) => void;
  togglePlay: () => void;
  stop: () => void;
  next: () => void;
  prev: () => void;
  setVolume: (v: number) => void;
  setSleep: (mins: number | null) => void;
  toggleFav: (id: string) => void;
  forceSource: (i: number) => void;
  refreshStatuses: () => void;
}

const Ctx = createContext<PlayerCtx | null>(null);
export const usePlayer = () => useContext(Ctx)!;

const CONNECT_TIMEOUT_MS = 10000;
const PROBE_TIMEOUT_MS = 6000;

function withTimeout<T>(p: Promise<T>, ms: number): Promise<T> {
  return new Promise<T>((resolve, reject) => {
    const t = setTimeout(() => reject(new Error("timeout")), ms);
    p.then(
      (v) => { clearTimeout(t); resolve(v); },
      (e) => { clearTimeout(t); reject(e); }
    );
  });
}

export function PlayerProvider({ children }: { children: React.ReactNode }) {
  const [station, setStation] = useState<Station | null>(null);
  const [playState, setPlayState] = useState<PlayState>("idle");
  const [sources, setSources] = useState<string[]>([]);
  const [statuses, setStatuses] = useState<SrcStatus[]>([]);
  const [activeSrc, setActiveSrc] = useState(0);
  const [tryingSrc, setTryingSrc] = useState(0);
  const [volume, setVolumeState] = useState(0.8);
  const [sleepEnd, setSleepEnd] = useState<number | null>(null);
  const [favourites, setFavourites] = useState<string[]>([]);
  const [recent, setRecent] = useState<string[]>([]);
  const sound = useRef<Audio.Sound | null>(null);
  const sleepTimer = useRef<ReturnType<typeof setInterval> | null>(null);
  const attempt = useRef(0);
  const volumeRef = useRef(0.8);

  // Configure audio mode once: background playback + lock-screen controls.
  useEffect(() => {
    Audio.setAudioModeAsync({
      staysActiveInBackground: true,
      playsInSilentModeIOS: true,
      shouldDuckAndroid: true,
      playThroughEarpieceAndroid: false,
    }).catch(() => {});
    return () => {
      attempt.current++;
      sound.current?.unloadAsync().catch(() => {});
    };
  }, []);

  useEffect(() => {
    (async () => {
      try {
        const f = await AsyncStorage.getItem("favs");
        const r = await AsyncStorage.getItem("recent");
        if (f) setFavourites(JSON.parse(f));
        if (r) setRecent(JSON.parse(r));
      } catch {}
    })();
  }, []);

  const persist = (k: string, v: string[]) => AsyncStorage.setItem(k, JSON.stringify(v)).catch(() => {});

  const unloadCurrent = useCallback(async () => {
    const s = sound.current;
    sound.current = null;
    if (s) {
      try { await s.stopAsync(); } catch {}
      try { await s.unloadAsync(); } catch {}
    }
  }, []);

  const markStatus = useCallback((idx: number, st: SrcStatus) => {
    setStatuses((prev) => {
      const n = [...prev];
      n[idx] = st;
      return n;
    });
  }, []);

  // Real streaming attempt with auto-fallback.
  const attemptSource = useCallback(async (list: string[], idx: number, st: Station) => {
    const myAttempt = ++attempt.current;
    await unloadCurrent();
    if (attempt.current !== myAttempt) return;

    if (idx >= list.length) {
      setPlayState("error");
      return;
    }
    setTryingSrc(idx);
    setPlayState("connecting");

    const newSound = new Audio.Sound();
    try {
      await withTimeout(
        newSound.loadAsync(
          { uri: list[idx] },
          { shouldPlay: true, volume: volumeRef.current },
          false
        ),
        CONNECT_TIMEOUT_MS
      );
      if (attempt.current !== myAttempt) {
        newSound.unloadAsync().catch(() => {});
        return;
      }
      sound.current = newSound;
      markStatus(idx, "working");
      setActiveSrc(idx);
      setPlayState("playing");
    } catch {
      newSound.unloadAsync().catch(() => {});
      if (attempt.current !== myAttempt) return;
      markStatus(idx, "failed");
      attemptSource(list, idx + 1, st);
    }
  }, [unloadCurrent, markStatus]);

  const play = useCallback((st: Station, srcIndex = 0) => {
    const list = sourcesFor(st);
    if (!list.length) return;
    setStation(st);
    setSources(list);
    setStatuses(list.map(() => "untried"));
    setActiveSrc(srcIndex);
    setRecent((r) => {
      const n = [st.id, ...r.filter((x) => x !== st.id)].slice(0, 12);
      persist("recent", n);
      return n;
    });
    attemptSource(list, srcIndex, st);
  }, [attemptSource]);

  const stop = useCallback(() => {
    attempt.current++;
    unloadCurrent();
    setPlayState("idle");
    setSleepEnd(null);
    if (sleepTimer.current) { clearInterval(sleepTimer.current); sleepTimer.current = null; }
  }, [unloadCurrent]);

  const togglePlay = useCallback(() => {
    if (!station) return;
    if (playState === "playing") {
      sound.current?.pauseAsync().catch(() => {});
      setPlayState("idle");
    } else if (playState === "idle" && sound.current) {
      sound.current.playAsync().then(() => setPlayState("playing")).catch(() => play(station, activeSrc));
    } else {
      play(station, activeSrc);
    }
  }, [station, playState, activeSrc, play]);

  const step = useCallback((dir: 1 | -1) => {
    if (!station) return;
    const idx = STATIONS.findIndex((s) => s.id === station.id);
    for(let d=1;d<=STATIONS.length;d++){
      const nxt=STATIONS[(idx+dir*d+STATIONS.length)%STATIONS.length];
      if(nxt.links.length){play(nxt);return}
    }
  }, [station, play]);

  const next = useCallback(() => step(1), [step]);
  const prev = useCallback(() => step(-1), [step]);

  const setVolume = useCallback((v: number) => {
    const clamped = Math.min(1, Math.max(0, v));
    volumeRef.current = clamped;
    setVolumeState(clamped);
    sound.current?.setVolumeAsync(clamped).catch(() => {});
  }, []);

  const toggleFav = useCallback((id: string) => {
    setFavourites((f) => {
      const n = f.includes(id) ? f.filter((x) => x !== id) : [id, ...f];
      persist("favs", n);
      return n;
    });
  }, []);

  const forceSource = useCallback((i: number) => {
    if (!station || !sources.length) return;
    attemptSource(sources, i, station);
  }, [station, sources, attemptSource]);

  // Real probe: try loading each source briefly, then unload.
  const refreshStatuses = useCallback(() => {
    if (!sources.length) return;
    setStatuses(sources.map(() => "untried"));
    const myAttempt = attempt.current;
    sources.forEach((url, i) => {
      (async () => {
        // stagger probes to avoid opening 18 sockets at once
        await new Promise((r) => setTimeout(r, i * 400));
        if (attempt.current !== myAttempt) return;
        const probe = new Audio.Sound();
        try {
          await withTimeout(probe.loadAsync({ uri: url }, { shouldPlay: false }, false), PROBE_TIMEOUT_MS);
          if (attempt.current !== myAttempt) return;
          setStatuses((prev) => {
            if (prev[i] !== "untried") return prev;
            const n = [...prev]; n[i] = "working"; return n;
          });
        } catch {
          if (attempt.current !== myAttempt) return;
          setStatuses((prev) => {
            if (prev[i] !== "untried") return prev;
            const n = [...prev]; n[i] = "failed"; return n;
          });
        } finally {
          probe.unloadAsync().catch(() => {});
        }
      })();
    });
  }, [sources]);

  const setSleep = useCallback((mins: number | null) => {
    if (sleepTimer.current) { clearInterval(sleepTimer.current); sleepTimer.current = null; }
    if (!mins) { setSleepEnd(null); return; }
    const end = Date.now() + mins * 60000;
    setSleepEnd(end);
    sleepTimer.current = setInterval(() => {
      if (Date.now() >= end) { stop(); if (sleepTimer.current) clearInterval(sleepTimer.current); }
    }, 1000);
  }, [stop]);

  const value = useMemo(() => ({
    station, playState, sources, statuses, activeSrc, tryingSrc, volume, sleepEnd,
    favourites, recent, play, togglePlay, stop, next, prev, setVolume, setSleep,
    toggleFav, forceSource, refreshStatuses,
  }), [station, playState, sources, statuses, activeSrc, tryingSrc, volume, sleepEnd,
    favourites, recent, play, togglePlay, stop, next, prev, setVolume, setSleep, toggleFav, forceSource, refreshStatuses]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
