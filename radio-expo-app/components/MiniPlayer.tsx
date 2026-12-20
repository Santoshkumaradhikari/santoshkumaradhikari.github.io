import React from "react";
import { View, Text, Pressable, StyleSheet } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { LinearGradient } from "expo-linear-gradient";
import { useRouter } from "expo-router";
import { colors, type, gradientFor, initials } from "@/constants/theme";
import { usePlayer } from "@/context/PlayerContext";
import { Equalizer } from "./Equalizer";

export function MiniPlayer() {
  const { station, playState, togglePlay, stop, tryingSrc, sources } = usePlayer();
  const router = useRouter();
  if (!station || playState === "idle") return null;
  const failed = playState === "error";

  return (
    <Pressable style={styles.wrap} onPress={() => router.push(`/station/${station.id}`)}>
      <LinearGradient colors={gradientFor(station.name)} style={styles.avatar}>
        <Text style={styles.initials}>{initials(station.name)}</Text>
      </LinearGradient>
      <View style={styles.mid}>
        <Text style={type.name} numberOfLines={1}>{station.name}</Text>
        {playState === "connecting" ? (
          <Text style={type.caption} numberOfLines={1}>Trying source {tryingSrc + 1}/{sources.length}…</Text>
        ) : failed ? (
          <Text style={[type.caption, { color: colors.fail }]} numberOfLines={1}>Station offline — try another</Text>
        ) : (
          <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
            <Equalizer live />
            <Text style={[type.caption, { color: colors.accent }]}>LIVE</Text>
          </View>
        )}
      </View>
      <Pressable hitSlop={10} onPress={togglePlay} style={styles.btn}>
        <Ionicons name={playState === "playing" ? "pause" : "play"} size={22} color={colors.text} />
      </Pressable>
      <Pressable hitSlop={10} onPress={stop} style={styles.btn}>
        <Ionicons name="close" size={20} color={colors.muted} />
      </Pressable>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  wrap: {
    flexDirection: "row", alignItems: "center", backgroundColor: colors.surface2,
    borderRadius: 18, padding: 10, marginHorizontal: 16, marginBottom: 8,
    borderWidth: 1, borderColor: colors.support,
    shadowColor: "#000", shadowOpacity: 0.4, shadowRadius: 12, shadowOffset: { width: 0, height: 4 }, elevation: 8,
  },
  avatar: { width: 42, height: 42, borderRadius: 12, alignItems: "center", justifyContent: "center" },
  initials: { color: "#fff", fontSize: 15, fontWeight: "800" },
  mid: { flex: 1, marginLeft: 10 },
  btn: { padding: 8 },
});
