import React from "react";
import { View, Text, Pressable, StyleSheet, Linking } from "react-native";
import { Image } from "expo-image";
import { Ionicons } from "@expo/vector-icons";
import { colors, type, LINKS } from "@/constants/theme";
import GlassCard from "@/components/GlassCard";
import Reveal from "@/components/Reveal";

const GLANCE = [
  "Glass player controls on both engines, with a first-launch VLC setup indicator",
  "New look in Nepal crimson, rhododendron pink or Himalaya night",
  "VLC engine takes over automatically; or choose it for everything",
  "Hardware decoding with software fallback, or software only",
  "Tested on an Android 15 emulator: AC3 MKV and WMV switched to VLC and played with sound",
  "134 automated checks; compiled, linted and signed by GitHub Actions",
];

const BTNS = [
  { label: "APK · 64-bit", url: LINKS.apk64, icon: "download-outline" as const },
  { label: "APK · 32-bit", url: LINKS.apk32, icon: "download-outline" as const },
  { label: "Source code", url: LINKS.source081, icon: "code-slash-outline" as const },
  { label: "Build status", url: LINKS.build, icon: "pulse-outline" as const },
];

export default function WhatsNew() {
  return (
    <View style={styles.section}>
      <Reveal>
        <Text style={type.label}>WHAT'S NEW</Text>
        <Text style={[type.title, styles.h]}>
          Glass controls, and the files other phones give up on
        </Text>
        <Text style={[type.body, styles.lead]}>
          0.8.1 gives both player screens frosted-glass controls: a floating top
          bar, glass buttons around a glowing crimson play button, and a glass
          dock with a thicker timeline. VLC now starts without freezing the
          screen. Since 0.8 the app also has a Nepal crimson design and a second
          playback engine. Android's
          own engine plays most videos smoothly and saves battery. When it
          can't decode a file or one of its tracks, the app switches to VLC's
          engine at the same spot, without asking.
        </Text>
      </Reveal>

      <Reveal delay={120}>
        <GlassCard gradientBorder style={styles.feature}>
          <Image
            source={require("@/assets/images/rhododendron-bloom.jpg")}
            style={styles.featureImg}
            contentFit="cover"
          />
          <View style={styles.featureHead}>
            <Ionicons name="sparkles" size={20} color={colors.pink} />
            <Text style={type.heading}>Nepal Edition Preview</Text>
          </View>
          <Text style={[type.small, styles.featureBody]}>
            The bundled VLC engine is libVLC 3.7.8 from VideoLAN, the same core
            VLC uses. It handles formats such as WMV, AC3 and DTS audio, FLV,
            MPEG-2, VOB and RMVB, with hardware decoding first and software
            decoding as a fallback. The VLC screen has the same gestures and
            look: double-tap to skip, swipe for brightness and volume, previous
            and next in the folder, speed from 0.25× to 4×, audio tracks,
            embedded and external subtitles, picture sizes, lock, resume and
            picture-in-picture.
          </Text>
          <View style={styles.btnRow}>
            {BTNS.map((b) => (
              <Pressable
                key={b.label}
                onPress={() => Linking.openURL(b.url)}
                style={({ pressed }) => [
                  styles.btn,
                  pressed && { transform: [{ scale: 0.97 }] },
                ]}
              >
                <Ionicons name={b.icon} size={14} color={colors.text} />
                <Text style={styles.btnText}>{b.label}</Text>
              </Pressable>
            ))}
          </View>
        </GlassCard>
      </Reveal>

      <Reveal delay={200}>
        <GlassCard glow="pink" style={styles.glance}>
          <Text style={[type.label, { color: colors.pink, marginBottom: 14 }]}>
            AT A GLANCE
          </Text>
          {GLANCE.map((g, i) => (
            <View key={i} style={styles.glanceRow}>
              <Ionicons
                name="checkmark-circle"
                size={17}
                color={colors.accent}
                style={{ marginTop: 2 }}
              />
              <Text style={[type.small, styles.glanceText]}>{g}</Text>
            </View>
          ))}
        </GlassCard>
      </Reveal>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { paddingHorizontal: 20, paddingTop: 40, maxWidth: 1100, alignSelf: "center", width: "100%" },
  h: { marginTop: 12, maxWidth: 720 },
  lead: { color: colors.muted, marginTop: 16, maxWidth: 680 },
  feature: { marginTop: 28 },
  featureImg: { width: "100%", height: 150, borderRadius: 16, marginBottom: 18 },
  featureHead: { flexDirection: "row", alignItems: "center", gap: 10, marginBottom: 10 },
  featureBody: { lineHeight: 22 },
  btnRow: { flexDirection: "row", flexWrap: "wrap", gap: 10, marginTop: 18 },
  btn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 7,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(220,20,60,0.16)",
    paddingHorizontal: 16,
    paddingVertical: 10,
  },
  btnText: { ...type.button, fontSize: 14 },
  glance: { marginTop: 16 },
  glanceRow: { flexDirection: "row", gap: 10, marginBottom: 10 },
  glanceText: { flex: 1, color: colors.text },
});
