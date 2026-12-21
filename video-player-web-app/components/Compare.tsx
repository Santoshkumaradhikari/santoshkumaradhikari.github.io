import React from "react";
import { View, Text, StyleSheet, ScrollView, useWindowDimensions } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { colors, type } from "@/constants/theme";
import GlassCard from "@/components/GlassCard";
import Reveal from "@/components/Reveal";

const HIGHLIGHTS = [
  {
    icon: "leaf-outline" as const,
    title: "Calm and ad-free",
    body: "No ads, no account, no streaming catalogue pushed at you. Just your videos.",
  },
  {
    icon: "shield-checkmark-outline" as const,
    title: "Private by design",
    body: "Reads videos only. On Android 14 and later you can share just the videos you choose.",
  },
  {
    icon: "tv-outline" as const,
    title: "Made for the big screen",
    body: "Google Cast sender, queue and resume, with help for Smart View and wireless display.",
  },
];

const COLS = ["Feature", "Nepal Video Player", "VLC", "MX Player", "Just Player", "mpv-android"];
const ROWS = [
  ["Price and ads", "Free, no ads", "Free, no ads", "Free with ads (Pro paid)", "Free, no ads", "Free, no ads"],
  ["Source code", "Published (Source ZIP for every version)", "Open source", "Closed", "Open source", "Open source"],
  ["Automatic video library", "Yes (grouped by real folder, videos only)", "Yes", "Yes", "No", "No"],
  ["Swipe for seek, brightness, volume", "Yes", "Yes", "Yes", "Yes", "Yes"],
  ["Cast to a TV", "Google Cast + Smart View help", "Chromecast", "Chromecast", "No", "No"],
  ["Plays rare codecs in software", "Yes (bundled libVLC)", "Yes", "Yes", "Partly", "Yes"],
  ["Storage access", "Videos only", "Media or all files", "Media access", "Only what you pick", "Only what you pick"],
  ["Where to get it", "APK on this site (not on Google Play yet)", "Google Play, F-Droid", "Google Play", "Google Play, F-Droid", "Google Play, F-Droid"],
  ["Tested on real phones", "Not yet (emulator and automated checks)", "Years of wide use", "Years of wide use", "Wide use", "Wide use"],
];

const PICK_NVP = [
  "A tidy, videos-only library that fills itself",
  "VLC-level format support without leaving a calm, ad-free app",
  "No broad storage permission, and casting to your TV",
];
const PICK_OTHER = [
  "An app from Google Play or F-Droid with automatic updates",
  "DVD menus, network shares (SMB/NAS) or a music library",
  "A player with years of testing on many devices",
];

function Cell({ text, good, highlight }: { text: string; good?: boolean; highlight?: boolean }) {
  const neg = /^(No|Closed|Free with ads|Not yet|Partly)/.test(text);
  const pos = good ?? (/^(Yes|Free, no ads|Published|Google Cast|Videos only|Open source|Years|Wide)/.test(text));
  return (
    <View style={styles.cellRow}>
      {text.length <= 20 && (
        <Ionicons
          name={pos && !neg ? "checkmark-circle" : neg ? "close-circle" : "ellipse-outline"}
          size={14}
          color={pos && !neg ? (highlight ? colors.pink : colors.muted) : neg ? colors.accent : colors.muted}
          style={{ marginTop: 2 }}
        />
      )}
      <Text style={[styles.cellText, highlight && { color: colors.text }]}>{text}</Text>
    </View>
  );
}

export default function Compare() {
  const { width } = useWindowDimensions();
  const wide = width >= 860;
  const colW = wide ? 0 : 150;

  return (
    <View style={styles.section}>
      <Reveal>
        <Text style={type.label}>COMPARE</Text>
        <Text style={[type.title, styles.h]}>How it compares with other players</Text>
        <Text style={[type.body, styles.lead]}>
          An honest side-by-side with the best-known Android video players,
          including where Nepal Video Player is still behind. From 0.8.0 it
          plays the same range of formats as VLC, because it uses VLC's engine.
        </Text>
      </Reveal>

      <View style={styles.hlRow}>
        {HIGHLIGHTS.map((h, i) => (
          <Reveal key={h.title} delay={i * 80} style={{ flex: wide ? 1 : undefined, width: wide ? undefined : "100%" }}>
            <GlassCard icon={h.icon} title={h.title} body={h.body} glow="pink" />
          </Reveal>
        ))}
      </View>

      <Reveal delay={150}>
        <View style={styles.tableShell}>
          <ScrollView horizontal showsHorizontalScrollIndicator={false}>
            <View>
              <View style={styles.tr}>
                {COLS.map((c, ci) => (
                  <View
                    key={c}
                    style={[
                      styles.th,
                      !wide && { width: colW },
                      ci === 1 && styles.nvpCol,
                    ]}
                  >
                    <Text style={[styles.thText, ci === 1 && { color: colors.pink }]}>{c}</Text>
                  </View>
                ))}
              </View>
              {ROWS.map((r, ri) => (
                <View key={ri} style={[styles.tr, ri % 2 === 1 && styles.trAlt]}>
                  {r.map((cell, ci) => (
                    <View
                      key={ci}
                      style={[styles.td, !wide && { width: colW }, ci === 1 && styles.nvpCol]}
                    >
                      {ci === 0 ? (
                        <Text style={styles.featureText}>{cell}</Text>
                      ) : (
                        <Cell text={cell} highlight={ci === 1} />
                      )}
                    </View>
                  ))}
                </View>
              ))}
            </View>
          </ScrollView>
        </View>
      </Reveal>

      <View style={styles.pickRow}>
        <Reveal delay={100} style={{ flex: wide ? 1 : undefined, width: wide ? undefined : "100%" }}>
          <GlassCard glow="crimson">
            <Text style={[type.heading, { fontSize: 18, marginBottom: 12 }]}>
              Pick Nepal Video Player if you want
            </Text>
            {PICK_NVP.map((p, i) => (
              <View key={i} style={styles.pickItem}>
                <Ionicons name="checkmark-circle" size={16} color={colors.accent} style={{ marginTop: 2 }} />
                <Text style={[type.small, styles.pickText]}>{p}</Text>
              </View>
            ))}
          </GlassCard>
        </Reveal>
        <Reveal delay={180} style={{ flex: wide ? 1 : undefined, width: wide ? undefined : "100%" }}>
          <GlassCard glow="pink">
            <Text style={[type.heading, { fontSize: 18, marginBottom: 12 }]}>
              Pick another player if you need
            </Text>
            {PICK_OTHER.map((p, i) => (
              <View key={i} style={styles.pickItem}>
                <Ionicons name="close-circle" size={16} color={colors.pink} style={{ marginTop: 2 }} />
                <Text style={[type.small, styles.pickText]}>{p}</Text>
              </View>
            ))}
          </GlassCard>
        </Reveal>
      </View>

      <Reveal delay={220}>
        <Text style={[type.small, styles.footnote]}>
          Compared on 21 December 2026 from each app's public description. Other
          apps change often, so check their own pages before you decide.
        </Text>
      </Reveal>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { paddingTop: 60, maxWidth: 1100, alignSelf: "center", width: "100%", paddingHorizontal: 20 },
  h: { marginTop: 12, maxWidth: 720 },
  lead: { color: colors.muted, marginTop: 14, maxWidth: 700 },
  hlRow: { flexDirection: "row", flexWrap: "wrap", gap: 14, marginTop: 26 },
  tableShell: {
    marginTop: 20,
    borderRadius: 24,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: colors.surfaceSoft,
    overflow: "hidden",
  },
  tr: { flexDirection: "row" },
  trAlt: { backgroundColor: "rgba(244,143,177,0.04)" },
  th: {
    flex: 1,
    minWidth: 120,
    paddingVertical: 14,
    paddingHorizontal: 12,
    borderBottomWidth: 1,
    borderBottomColor: colors.hairline,
  },
  thText: { ...type.label, fontSize: 11 },
  td: { flex: 1, minWidth: 120, paddingVertical: 12, paddingHorizontal: 12 },
  nvpCol: { backgroundColor: "rgba(220,20,60,0.14)" },
  featureText: { ...type.small, color: colors.text, fontWeight: "600" },
  cellRow: { flexDirection: "row", gap: 6 },
  cellText: { ...type.small, fontSize: 13, flex: 1 },
  pickRow: { flexDirection: "row", flexWrap: "wrap", gap: 14, marginTop: 20 },
  pickItem: { flexDirection: "row", gap: 10, marginBottom: 10 },
  pickText: { flex: 1, color: colors.text },
  footnote: { marginTop: 18, fontStyle: "italic" },
});
