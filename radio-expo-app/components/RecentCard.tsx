import React from "react";
import { Text, Pressable, StyleSheet } from "react-native";
import { LinearGradient } from "expo-linear-gradient";
import { colors, type, gradientFor, initials } from "@/constants/theme";
import { Station } from "@/data/stations";

export function RecentCard({ station, onPress }: { station: Station; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} style={({ pressed }) => [styles.card, pressed && { transform: [{ scale: 0.96 }] }]}>
      <LinearGradient colors={gradientFor(station.name)} style={styles.avatar}>
        <Text style={styles.initials}>{initials(station.name)}</Text>
      </LinearGradient>
      <Text style={[type.name, { fontSize: 14, marginTop: 8 }]} numberOfLines={1}>{station.name}</Text>
      <Text style={type.caption} numberOfLines={1}>{station.freq === "Online" ? "Online" : `${station.freq} MHz`}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: { width: 118, backgroundColor: colors.surface, borderRadius: 16, padding: 12 },
  avatar: { width: 44, height: 44, borderRadius: 12, alignItems: "center", justifyContent: "center" },
  initials: { color: "#fff", fontSize: 15, fontWeight: "800" },
});
