import React, { useState } from "react";
import { View, Text, Pressable, StyleSheet, Linking } from "react-native";
import { Image } from "expo-image";
import { LinearGradient } from "expo-linear-gradient";
import { Ionicons } from "@expo/vector-icons";
import { colors, type, LINKS } from "@/constants/theme";
import GlassCard from "@/components/GlassCard";
import Reveal from "@/components/Reveal";

function DlButton({
  label,
  url,
  primary = false,
}: {
  label: string;
  url: string;
  primary?: boolean;
}) {
  return (
    <Pressable
      onPress={() => Linking.openURL(url)}
      style={({ pressed }) => [
        styles.btn,
        primary && styles.btnPrimary,
        pressed && { transform: [{ scale: 0.97 }] },
      ]}
    >
      <Ionicons
        name={label === "Source" ? "code-slash-outline" : "download-outline"}
        size={14}
        color="#fff"
      />
      <Text style={styles.btnText}>{label}</Text>
    </Pressable>
  );
}

function Details({ children }: { children: React.ReactNode }) {
  const [open, setOpen] = useState(false);
  return (
    <View style={{ marginTop: 14 }}>
      <Pressable onPress={() => setOpen(!open)} style={styles.detailsHead}>
        <Text style={styles.detailsTitle}>Checksums and notes</Text>
        <Ionicons name={open ? "chevron-up" : "chevron-down"} size={16} color={colors.muted} />
      </Pressable>
      {open && <View style={styles.detailsBody}>{children}</View>}
    </View>
  );
}

function Hash({ label, value }: { label: string; value: string }) {
  return (
    <View style={{ marginBottom: 10 }}>
      <Text style={[type.label, { fontSize: 11, marginBottom: 4 }]}>{label}</Text>
      <Text style={styles.hash} numberOfLines={2} selectable>
        {value}
      </Text>
    </View>
  );
}

export default function Downloads() {
  return (
    <View style={styles.section}>
      <Image
        source={require("@/assets/images/kathmandu-night.jpg")}
        style={styles.bg}
        contentFit="cover"
      />
      <LinearGradient
        colors={["rgba(11,7,9,0.9)", "rgba(11,7,9,0.78)", colors.screen]}
        style={StyleSheet.absoluteFill}
      />
      <View style={styles.inner}>
        <Reveal>
          <Text style={type.label}>DOWNLOADS</Text>
          <Text style={[type.title, styles.h]}>Choose a version</Text>
          <Text style={[type.body, styles.lead]}>
            Every preview installs separately, so you can keep more than one.
            Most people should take 0.8.1.
          </Text>
        </Reveal>

        <Reveal delay={120}>
          <GlassCard gradientBorder style={styles.card}>
            <View style={styles.cardHead}>
              <Text style={type.heading}>0.8.1 · Glass controls</Text>
              <View style={styles.recBadge}>
                <Text style={styles.recText}>Recommended</Text>
              </View>
            </View>
            <Text style={[type.small, { marginTop: 6 }]}>
              Frosted-glass player controls on both engines, and VLC starts
              without freezing the screen. Includes everything in 0.8.0.
            </Text>
            <View style={styles.btnRow}>
              <DlButton label="APK 64-bit · 31.5 MB" url={LINKS.apk64} primary />
              <DlButton label="32-bit · 27.8 MB" url={LINKS.apk32} />
              <DlButton label="Source" url={LINKS.source081} />
            </View>
            <Details>
              <Hash label="arm64-v8a SHA-256" value="2d126b0a890582479467729087aeda50fc43a2d461aa0a6d06493206f4ef2533" />
              <Hash label="armeabi-v7a SHA-256" value="2c6030e6b9eccdbdd47a72a61f7d5d32c1e7e038fbb4f21cd3fcfcdd8c638f3c" />
              <Text style={[type.small, { lineHeight: 20 }]}>
                The VLC engine is libVLC 3.7.8 by VideoLAN, used unmodified
                under the LGPL 2.1 or later; this app is not made or endorsed by
                VideoLAN. If 0.8.0 is installed, uninstall it first: each preview is
                signed with its own key, so one cannot install over the other. Checked on an
                Android 15 emulator; physical phone and TV testing is pending.
              </Text>
            </Details>
          </GlassCard>
        </Reveal>

        <Reveal delay={160}>
          <GlassCard glow="pink" style={styles.card}>
            <View style={styles.cardHead}>
              <Text style={type.heading}>0.8.0 · Nepal Edition</Text>
            </View>
            <Text style={[type.small, { marginTop: 6 }]}>
              Nepal crimson redesign and the bundled VLC engine for formats the
              phone can't decode.
            </Text>
            <View style={styles.btnRow}>
              <DlButton label="APK 64-bit · 31.5 MB" url={LINKS.apk64_080} primary />
              <DlButton label="32-bit · 27.8 MB" url={LINKS.apk32_080} />
              <DlButton label="Source" url={LINKS.source08} />
            </View>
            <Details>
              <Hash label="arm64-v8a SHA-256" value="71240998ae98a0b10f652946a39ec712d2d98a648dcf94e5843af06f480bd9b1" />
              <Hash label="armeabi-v7a SHA-256" value="e3ec2d876284886ea51ff7a0a542bbfb8221c3f097874dc11ffb3a9d78fd38fa" />
              <Text style={[type.small, { lineHeight: 20 }]}>
                The VLC engine is libVLC 3.7.8 by VideoLAN, used unmodified
                under the LGPL 2.1 or later; this app is not made or endorsed by
                VideoLAN. Separate install from earlier previews. Checked on an
                Android 15 emulator; physical phone and TV testing is pending.
              </Text>
            </Details>
          </GlassCard>
        </Reveal>

        <Reveal delay={200}>
          <GlassCard glow="pink" style={styles.card}>
            <Text style={type.heading}>0.7 · Video Library</Text>
            <Text style={[type.small, { marginTop: 6 }]}>
              Automatic video library, folder counts, list or grid,
              selected-video access.
            </Text>
            <View style={styles.btnRow}>
              <DlButton label="APK · 7.1 MB" url={LINKS.apk07} primary />
              <DlButton label="Source" url={LINKS.source07} />
            </View>
            <Details>
              <Hash label="APK SHA-256" value="18bf9a9935dae5975165a70a0ed7c911b84457ff16da07988a3b52253db7847e" />
            </Details>
          </GlassCard>
        </Reveal>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { marginTop: 60, overflow: "hidden" },
  bg: { ...StyleSheet.absoluteFillObject, opacity: 0.5 },
  inner: { paddingHorizontal: 20, paddingVertical: 60, maxWidth: 1100, alignSelf: "center", width: "100%" },
  h: { marginTop: 12 },
  lead: { color: colors.muted, marginTop: 12, maxWidth: 620 },
  card: { marginTop: 24 },
  cardHead: { flexDirection: "row", alignItems: "center", gap: 12, flexWrap: "wrap" },
  recBadge: {
    borderRadius: 999,
    backgroundColor: colors.accent,
    paddingHorizontal: 12,
    paddingVertical: 5,
  },
  recText: { ...type.label, color: "#fff", fontSize: 11 },
  btnRow: { flexDirection: "row", flexWrap: "wrap", gap: 10, marginTop: 16 },
  btn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 7,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(42,10,20,0.7)",
    paddingHorizontal: 16,
    paddingVertical: 11,
  },
  btnPrimary: { backgroundColor: colors.accent, borderColor: colors.accent },
  btnText: { ...type.button, fontSize: 14 },
  detailsHead: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: 10,
    borderTopWidth: 1,
    borderTopColor: "rgba(244,143,177,0.12)",
  },
  detailsTitle: { ...type.small, fontWeight: "600", color: colors.text },
  detailsBody: { paddingTop: 6 },
  hash: { ...type.small, fontSize: 12, fontVariant: ["tabular-nums"], color: colors.pink },
});
