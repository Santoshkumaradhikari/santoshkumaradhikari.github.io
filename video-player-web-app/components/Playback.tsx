import React from "react";
import { View, Text, StyleSheet, useWindowDimensions } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { colors, type } from "@/constants/theme";
import GlassCard from "@/components/GlassCard";
import Reveal from "@/components/Reveal";

const FEATURES: {
  icon: keyof typeof Ionicons.glyphMap;
  title: string;
  body: string;
}[] = [
  {
    icon: "play-skip-forward-outline",
    title: "Skip and scrub",
    body: "Tap or drag the timeline. Double-tap left or right to move 10 seconds, or hold a side to keep seeking.",
  },
  {
    icon: "sunny-outline",
    title: "Brightness and volume",
    body: "Swipe up or down on the left for screen brightness, or on the right for media volume.",
  },
  {
    icon: "speedometer-outline",
    title: "Picture, speed and tracks",
    body: "Fit, crop or stretch the picture, change speed, and pick audio, caption and quality tracks when the source has them.",
  },
  {
    icon: "bookmark-outline",
    title: "Resume, favourites, queue",
    body: "Pick up where you left off, keep favourites and play through a folder with next and previous.",
  },
  {
    icon: "tv-outline",
    title: "Cast to your TV",
    body: "Google Cast sender (Focus and TV Studio) and help with Android wireless display or Samsung Smart View.",
  },
  {
    icon: "infinite-outline",
    title: "Plays almost any format",
    body: "VLC's engine is built in for WMV, AC3, DTS, FLV, MPEG-2 and more. Lock, A–B repeat and frame capture are in Tools.",
  },
];

export default function Playback() {
  const { width } = useWindowDimensions();
  const wide = width >= 860;
  const cardW = wide ? (Math.min(width, 1100) - 40 - 32) / 3 : width - 40;

  return (
    <View style={styles.section}>
      <Reveal>
        <Text style={type.label}>PLAYBACK</Text>
        <Text style={[type.title, styles.h]}>Controls that stay out of the way</Text>
        <Text style={[type.body, styles.lead]}>
          Everything you need while watching, one tap or swipe away.
        </Text>
      </Reveal>
      <View style={styles.grid}>
        {FEATURES.map((f, i) => (
          <Reveal key={f.title} delay={i * 70} style={{ width: cardW }}>
            <GlassCard icon={f.icon} title={f.title} body={f.body} glow="crimson" />
          </Reveal>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { paddingTop: 60, maxWidth: 1100, alignSelf: "center", width: "100%", paddingHorizontal: 20 },
  h: { marginTop: 12, maxWidth: 700 },
  lead: { color: colors.muted, marginTop: 12 },
  grid: { flexDirection: "row", flexWrap: "wrap", gap: 16, marginTop: 26 },
});
