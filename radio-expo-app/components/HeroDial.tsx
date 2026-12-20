import React, { useEffect, useMemo } from "react";
import { View, Text, Pressable, StyleSheet, Dimensions } from "react-native";
import { Image } from "expo-image";
import { Ionicons } from "@expo/vector-icons";
import Svg, { Line, Rect } from "react-native-svg";
import Animated, { useSharedValue, useAnimatedStyle, withSpring } from "react-native-reanimated";
import { Gesture, GestureDetector } from "react-native-gesture-handler";
import { colors, type } from "@/constants/theme";
import { STATIONS } from "@/data/stations";
import { usePlayer } from "@/context/PlayerContext";
import { Equalizer } from "./Equalizer";

const W = Dimensions.get("window").width - 32;
const TICKS = 60;

export function HeroDial() {
  const { station, playState, play, togglePlay, next, prev, tryingSrc, sources, activeSrc } = usePlayer();
  const current = station ?? STATIONS[0];
  const idx = Math.max(0, STATIONS.findIndex((s) => s.id === current.id));
  const needleX = useSharedValue(20);

  useEffect(() => {
    needleX.value = withSpring(20 + (idx / (STATIONS.length - 1)) * (W - 40), { damping: 18, stiffness: 120 });
  }, [idx]);

  const needleStyle = useAnimatedStyle(() => ({ transform: [{ translateX: needleX.value }] }));

  const pan = useMemo(() => Gesture.Pan().onEnd((e) => {
    if (e.translationX > 30) prev();
    else if (e.translationX < -30) next();
  }).runOnJS(true), [next, prev]);

  const ticks = useMemo(() => Array.from({ length: TICKS }, (_, i) => i), []);
  const live = playState === "playing";
  const connecting = playState === "connecting";

  return (
    <GestureDetector gesture={pan}>
      <View style={styles.card}>
        <Image source={require("@/assets/images/kathmandu-skyline-dusk.jpg")} style={StyleSheet.absoluteFill} contentFit="cover" />
        <View style={styles.dim} />
        <View style={styles.dimBottom} />
        <View style={styles.topRow}>
          <View style={styles.liveRow}>
            <View style={[styles.dot, { backgroundColor: live ? colors.accent : colors.muted }]} />
            <Text style={styles.liveTxt}>{live ? "LIVE" : connecting ? "CONNECTING" : "READY"}</Text>
          </View>
          {live && <Equalizer live />}
        </View>
        <Text style={type.hero}>{current.freq === "Online" ? "Online" : current.freq}</Text>
        <Text style={styles.stName} numberOfLines={1}>{current.name}</Text>
        <Text style={type.caption} numberOfLines={1}>
          {connecting
            ? `Trying source ${tryingSrc + 1}/${sources.length}…`
            : live
            ? `Playing via source ${activeSrc + 1} · ${current.city || "Nepal"}`
            : `${current.city || "Nepal"}${current.prov ? " · " + current.prov : ""}`}
        </Text>
        <View style={styles.rulerWrap}>
          <Svg width={W} height={52}>
            {ticks.map((i) => {
              const x = 20 + (i / (TICKS - 1)) * (W - 40);
              const major = i % 5 === 0;
              return <Line key={i} x1={x} y1={major ? 8 : 22} x2={x} y2={44} stroke={major ? colors.text : colors.muted} strokeWidth={major ? 2 : 1} opacity={major ? 0.9 : 0.45} />;
            })}
            <Rect x={0} y={50} width={W} height={1} fill={colors.support} />
          </Svg>
          <View style={styles.freqRow}>
            {["87", "92", "97", "102", "107"].map((f) => <Text key={f} style={styles.freqTxt}>{f}</Text>)}
          </View>
          <Animated.View style={[styles.needle, needleStyle]} />
        </View>
        <Pressable onPress={() => (station ? togglePlay() : play(STATIONS[0]))} style={({ pressed }) => [styles.playBtn, pressed && { transform: [{ scale: 0.94 }] }]}>
          <Ionicons name={live ? "pause" : "play"} size={26} color="#fff" style={live ? {} : { marginLeft: 3 }} />
        </Pressable>
      </View>
    </GestureDetector>
  );
}

const styles = StyleSheet.create({
  card: { height: 200, borderRadius: 20, overflow: "hidden", marginHorizontal: 16, padding: 16, justifyContent: "flex-start" },
  dim: { ...StyleSheet.absoluteFillObject, backgroundColor: "rgba(10,10,11,0.62)" },
  dimBottom: { position: "absolute", left: 0, right: 0, bottom: 0, height: 90, backgroundColor: "rgba(10,10,11,0.45)" },
  topRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  liveRow: { flexDirection: "row", alignItems: "center", gap: 6 },
  dot: { width: 8, height: 8, borderRadius: 4 },
  liveTxt: { ...type.label, color: colors.text, fontSize: 11 },
  stName: { ...type.name, fontSize: 18, marginTop: 2 },
  rulerWrap: { position: "absolute", bottom: 12, left: 16, right: 16 },
  freqRow: { flexDirection: "row", justifyContent: "space-between", paddingHorizontal: 12, marginTop: 2 },
  freqTxt: { fontSize: 10, fontWeight: "600", letterSpacing: 0.5, color: colors.muted, fontVariant: ["tabular-nums"] },
  needle: { position: "absolute", top: 2, width: 4, height: 48, backgroundColor: colors.accent, borderRadius: 2, shadowColor: colors.accent, shadowOpacity: 0.9, shadowRadius: 6, shadowOffset: { width: 0, height: 0 } },
  playBtn: {
    position: "absolute", right: 16, top: 56, width: 56, height: 56, borderRadius: 28,
    backgroundColor: colors.accent, alignItems: "center", justifyContent: "center",
    shadowColor: colors.accent, shadowOpacity: 0.5, shadowRadius: 14, shadowOffset: { width: 0, height: 4 }, elevation: 8,
  },
});
