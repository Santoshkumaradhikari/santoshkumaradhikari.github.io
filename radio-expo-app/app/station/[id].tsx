import React, { useEffect, useMemo, useState } from "react";
import { View, Text, Pressable, ScrollView, StyleSheet, Linking } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { Image } from "expo-image";
import { Ionicons } from "@expo/vector-icons";
import { LinearGradient } from "expo-linear-gradient";
import { useLocalSearchParams, useRouter } from "expo-router";
import Animated, { useSharedValue, useAnimatedStyle, withRepeat, withTiming, Easing, cancelAnimation } from "react-native-reanimated";
import { colors, type, gradientFor, initials } from "@/constants/theme";
import { STATIONS } from "@/data/stations";
import { STATION_LINKS } from "@/data/links";
import { usePlayer } from "@/context/PlayerContext";
import { Equalizer } from "@/components/Equalizer";
import { SourceList } from "@/components/SourceList";

const ALL_LINKS_URL = "https://santoshkumaradhikari.com.np/radio/links.html";
const SLEEP_OPTS = [15, 30, 45, 60];

// For the static web build: one page per station, so a shared or reloaded
// station link opens directly instead of showing "not found".
export async function generateStaticParams(): Promise<{ id: string }[]> {
  return STATIONS.map((s) => ({ id: s.id }));
}

export default function StationScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const router = useRouter();
  const {
    station, playState, play, togglePlay, stop, next, prev, volume, setVolume,
    sleepEnd, setSleep, favourites, toggleFav, tryingSrc, sources, activeSrc,
  } = usePlayer();

  const target = useMemo(() => STATIONS.find((s) => s.id === id) ?? STATIONS[0], [id]);
  const isCurrent = station?.id === target.id;
  const live = isCurrent && playState === "playing";
  const connecting = isCurrent && playState === "connecting";
  const failed = isCurrent && playState === "error";
  const fav = favourites.includes(target.id);

  const pulse = useSharedValue(1);
  useEffect(() => {
    if (live) pulse.value = withRepeat(withTiming(1.6, { duration: 900, easing: Easing.inOut(Easing.ease) }), -1, true);
    else { cancelAnimation(pulse); pulse.value = 1; }
  }, [live]);
  const pulseStyle = useAnimatedStyle(() => ({ transform: [{ scale: pulse.value }], opacity: 2 - pulse.value }));

  const [sleepLeft, setSleepLeft] = useState("");
  useEffect(() => {
    if (!sleepEnd) { setSleepLeft(""); return; }
    const t = setInterval(() => {
      const ms = sleepEnd - Date.now();
      if (ms <= 0) { setSleepLeft(""); return; }
      const m = Math.floor(ms / 60000), s = Math.floor((ms % 60000) / 1000);
      setSleepLeft(`${m}:${String(s).padStart(2, "0")}`);
    }, 1000);
    return () => clearInterval(t);
  }, [sleepEnd]);

  const grad = gradientFor(target.name);
  const meta = target.freq === "Online"
    ? `Online${target.city ? " · " + target.city : ""}${target.prov ? " · " + target.prov : ""}`
    : `${target.freq} MHz${target.city ? " · " + target.city : ""}${target.prov ? " · " + target.prov : ""}`;

  return (
    <SafeAreaView style={styles.screen} edges={["top"]}>
      <ScrollView contentContainerStyle={{ paddingBottom: 32 }}>
        <View style={styles.navRow}>
          <Pressable hitSlop={10} onPress={() => router.back()} style={styles.navBtn}>
            <Ionicons name="chevron-down" size={24} color={colors.text} />
          </Pressable>
          <Text style={type.label}>{live ? "Now playing" : "Station details"}</Text>
          <Pressable hitSlop={10} onPress={() => toggleFav(target.id)} style={styles.navBtn}>
            <Ionicons name={fav ? "heart" : "heart-outline"} size={22} color={fav ? colors.accent : colors.text} />
          </Pressable>
        </View>

        <View style={styles.artWrap}>
          <Image source={require("@/assets/images/radio-studio-mic.jpg")} style={StyleSheet.absoluteFill} contentFit="cover" />
          <LinearGradient colors={[grad[0] + "CC", grad[1] + "EE"]} style={StyleSheet.absoluteFill} />
          <Text style={styles.artInitials}>{initials(target.name)}</Text>
          {live && (
            <View style={styles.livePill}>
              <View style={styles.liveDotWrap}>
                <Animated.View style={[styles.pulseRing, pulseStyle]} />
                <View style={styles.liveDot} />
              </View>
              <Text style={styles.liveTxt}>NOW PLAYING</Text>
            </View>
          )}
        </View>

        <View style={{ alignItems: "center", paddingHorizontal: 24 }}>
          <Text style={[type.title, { textAlign: "center" }]}>{target.name}</Text>
          <Text style={[type.caption, { marginTop: 4 }]}>{meta}</Text>
          {target.off && (
            <View style={styles.badge}><Text style={styles.badgeTxt}>Official</Text></View>
          )}
          {!!target.site && (
            <Pressable onPress={() => Linking.openURL(target.site).catch(() => {})} hitSlop={8} style={styles.siteBtn}>
              <Ionicons name="globe-outline" size={14} color={colors.accent} />
              <Text style={[type.caption, { color: colors.accent }]}>Station website</Text>
            </Pressable>
          )}
          <View style={{ height: 10 }} />
          {connecting && (
            <View style={styles.statusRow}>
              <Equalizer live={false} />
              <Text style={[type.caption, { color: colors.accent }]}>Trying source {tryingSrc + 1}/{sources.length}…</Text>
            </View>
          )}
          {live && (
            <View style={styles.statusRow}>
              <Equalizer live />
              <Text style={[type.caption, { color: colors.accent }]}>Playing via source {activeSrc + 1}</Text>
            </View>
          )}
          {failed && (
            <View style={styles.offlineBox}>
              <Ionicons name="cloud-offline-outline" size={18} color={colors.fail} />
              <Text style={[type.caption, { color: colors.fail, flex: 1 }]}>
                This device could not connect to the attempted sources. Try another source or station.
              </Text>
            </View>
          )}

          {!target.links.length && <Text style={type.caption}>No direct stream yet</Text>}
          <View style={styles.controls}>
            <Pressable hitSlop={10} onPress={prev} style={styles.sideBtn}>
              <Ionicons name="play-skip-back" size={26} color={colors.text} />
            </Pressable>
            <Pressable
              disabled={!target.links.length} onPress={() => (isCurrent ? togglePlay() : play(target))}
              style={({ pressed }) => [styles.bigPlay, pressed && { transform: [{ scale: 0.95 }] }]}
            >
              <Ionicons name={live ? "pause" : "play"} size={34} color="#fff" style={live ? {} : { marginLeft: 4 }} />
            </Pressable>
            <Pressable hitSlop={10} onPress={next} style={styles.sideBtn}>
              <Ionicons name="play-skip-forward" size={26} color={colors.text} />
            </Pressable>
          </View>

          {isCurrent && playState !== "idle" && (
            <Pressable onPress={stop} style={({ pressed }) => [styles.stopBtn, pressed && { opacity: 0.8 }]}>
              <Ionicons name="stop" size={14} color={colors.text} />
              <Text style={styles.stopTxt}>Stop</Text>
            </Pressable>
          )}

          <View style={styles.volRow}>
            <Ionicons name="volume-low" size={18} color={colors.muted} />
            <View style={styles.volTrack}>
              <View style={[styles.volFill, { width: `${volume * 100}%` }]} />
              {[0.25, 0.5, 0.75, 1].map((v) => (
                <Pressable key={v} style={StyleSheet.absoluteFill} onPress={(e) => {
                  const x = e.nativeEvent.locationX;
                  setVolume(Math.min(1, Math.max(0, x / 260)));
                }} />
              ))}
            </View>
            <Ionicons name="volume-high" size={18} color={colors.muted} />
          </View>

          <View style={styles.sleepRow}>
            <Ionicons name="moon-outline" size={16} color={colors.muted} />
            {SLEEP_OPTS.map((m) => (
              <Pressable key={m} onPress={() => setSleep(m)} style={[styles.sleepChip, sleepEnd && styles.sleepChipIdle]}>
                <Text style={styles.sleepTxt}>{m}m</Text>
              </Pressable>
            ))}
            {sleepEnd ? (
              <Pressable onPress={() => setSleep(null)} style={[styles.sleepChip, { backgroundColor: colors.accent, borderColor: colors.accent }]}>
                <Text style={[styles.sleepTxt, { color: "#fff" }]}>{sleepLeft} ✕</Text>
              </Pressable>
            ) : null}
          </View>
        </View>

        <View style={{ paddingHorizontal: 16, marginTop: 24 }}>
          <SourceList target={target} />
        </View>

        {!!STATION_LINKS[target.id] && (
          <View style={{ paddingHorizontal: 16, marginTop: 24 }}>
            <Text style={[type.label, { marginBottom: 10 }]}>External station links · {STATION_LINKS[target.id].length}</Text>
            {STATION_LINKS[target.id].map(([name, url]) => (
              <Pressable
                key={url}
                accessibilityRole="link"
                accessibilityLabel={`${name}, opens outside the app`}
                onPress={() => Linking.openURL(url).catch(() => {})}
                style={({ pressed }) => [styles.linkRow, pressed && { opacity: 0.75 }]}
              >
                <View style={{ flex: 1 }}>
                  <Text style={[type.body, { fontSize: 14, fontWeight: "600" }]}>{name}</Text>
                  <Text style={[type.caption, { fontSize: 11 }]} numberOfLines={1}>{url}</Text>
                </View>
                <Ionicons name="open-outline" size={16} color={colors.accent} />
              </Pressable>
            ))}
            <Pressable
              accessibilityRole="link"
              onPress={() => Linking.openURL(ALL_LINKS_URL).catch(() => {})}
              hitSlop={8}
              style={styles.siteBtn}
            >
              <Ionicons name="list-outline" size={16} color={colors.accent} />
              <Text style={[type.caption, { color: colors.accent }]}>Every link for every station</Text>
            </Pressable>
          </View>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  linkRow: {
    flexDirection: "row", alignItems: "center", gap: 12, backgroundColor: colors.surface,
    borderRadius: 14, padding: 12, marginBottom: 8, minHeight: 48,
  },
  siteBtn: { flexDirection: "row", alignItems: "center", gap: 6, marginTop: 8 },
  screen: { flex: 1, backgroundColor: colors.bg },
  navRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", paddingHorizontal: 16, paddingVertical: 8 },
  navBtn: { width: 40, height: 40, borderRadius: 20, backgroundColor: colors.surface, alignItems: "center", justifyContent: "center" },
  artWrap: {
    height: 220, marginHorizontal: 16, borderRadius: 24, overflow: "hidden",
    alignItems: "center", justifyContent: "center", marginTop: 8, marginBottom: 20,
  },
  artInitials: { fontSize: 72, fontWeight: "900", color: "rgba(255,255,255,0.92)", letterSpacing: -2 },
  livePill: {
    position: "absolute", bottom: 14, flexDirection: "row", alignItems: "center", gap: 8,
    backgroundColor: "rgba(10,10,11,0.7)", borderRadius: 16, paddingHorizontal: 12, paddingVertical: 6,
  },
  liveDotWrap: { width: 10, height: 10, alignItems: "center", justifyContent: "center" },
  pulseRing: { position: "absolute", width: 10, height: 10, borderRadius: 5, backgroundColor: colors.accent },
  liveDot: { width: 7, height: 7, borderRadius: 4, backgroundColor: colors.accent },
  liveTxt: { fontSize: 11, fontWeight: "700", letterSpacing: 1.4, color: colors.text },
  badge: { borderWidth: 1, borderColor: colors.support, borderRadius: 8, paddingHorizontal: 8, paddingVertical: 3, marginTop: 8 },
  badgeTxt: { fontSize: 10, fontWeight: "600", letterSpacing: 0.8, color: colors.muted, textTransform: "uppercase" },
  statusRow: { flexDirection: "row", alignItems: "center", gap: 8, marginTop: 4 },
  offlineBox: {
    flexDirection: "row", alignItems: "center", gap: 8, marginTop: 8, paddingHorizontal: 14,
    paddingVertical: 10, borderRadius: 12, backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.fail,
  },
  stopBtn: {
    flexDirection: "row", alignItems: "center", gap: 6, marginTop: 16, paddingHorizontal: 18,
    paddingVertical: 9, borderRadius: 18, backgroundColor: colors.surface2, borderWidth: 1, borderColor: colors.support,
  },
  stopTxt: { fontSize: 13, fontWeight: "700", color: colors.text },
  controls: { flexDirection: "row", alignItems: "center", gap: 28, marginTop: 20 },
  sideBtn: { width: 48, height: 48, borderRadius: 24, backgroundColor: colors.surface, alignItems: "center", justifyContent: "center" },
  bigPlay: {
    width: 76, height: 76, borderRadius: 38, backgroundColor: colors.accent, alignItems: "center", justifyContent: "center",
    shadowColor: colors.accent, shadowOpacity: 0.5, shadowRadius: 18, shadowOffset: { width: 0, height: 6 }, elevation: 10,
  },
  volRow: { flexDirection: "row", alignItems: "center", gap: 12, marginTop: 24, width: "100%", maxWidth: 320 },
  volTrack: { flex: 1, height: 6, borderRadius: 3, backgroundColor: colors.support, overflow: "hidden" },
  volFill: { height: 6, borderRadius: 3, backgroundColor: colors.accent },
  sleepRow: { flexDirection: "row", alignItems: "center", gap: 8, marginTop: 20 },
  sleepChip: {
    paddingHorizontal: 12, paddingVertical: 7, borderRadius: 14, backgroundColor: colors.surface,
    borderWidth: 1, borderColor: colors.support,
  },
  sleepChipIdle: {},
  sleepTxt: { fontSize: 12, fontWeight: "600", color: colors.text },
});
