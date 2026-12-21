import React from "react";
import { View, Text, Pressable, StyleSheet } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { colors, type } from "@/constants/theme";
import Pennants from "@/components/Pennants";

const LINKS = [
  { label: "What's New", id: "whats-new" },
  { label: "Screens", id: "screens" },
  { label: "Playback", id: "playback" },
  { label: "Compare", id: "compare" },
  { label: "Downloads", id: "versions" },
];

export default function Footer({ onNavigate }: { onNavigate: (id: string) => void }) {
  return (
    <View style={styles.footer}>
      <Pennants count={7} />
      <View style={styles.logoRow}>
        <View style={styles.logoMark}>
          <Ionicons name="play" size={14} color="#fff" />
        </View>
        <Text style={type.heading}>Nepal Video Player</Text>
      </View>
      <Text style={[type.small, styles.tagline]}>
        Free, no ads, no account — just your videos.
      </Text>
      <View style={styles.links}>
        {LINKS.map((l) => (
          <Pressable key={l.id} onPress={() => onNavigate(l.id)}>
            {({ pressed }) => (
              <Text style={[styles.link, pressed && { opacity: 0.6 }]}>{l.label}</Text>
            )}
          </Pressable>
        ))}
      </View>
      <Text style={[type.small, styles.credit]}>
        Made in Nepal by Santosh Kumar Adhikari
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  footer: {
    marginTop: 40,
    paddingTop: 20,
    paddingBottom: 48,
    paddingHorizontal: 20,
    borderTopWidth: 1,
    borderTopColor: colors.hairline,
    alignItems: "center",
  },
  logoRow: { flexDirection: "row", alignItems: "center", gap: 10 },
  logoMark: {
    width: 30,
    height: 30,
    borderRadius: 9,
    backgroundColor: colors.accent,
    alignItems: "center",
    justifyContent: "center",
  },
  tagline: { marginTop: 10 },
  links: { flexDirection: "row", flexWrap: "wrap", gap: 18, marginTop: 20, justifyContent: "center" },
  link: { ...type.small, color: colors.text, fontWeight: "600" },
  credit: { marginTop: 24, fontSize: 12.5 },
});
