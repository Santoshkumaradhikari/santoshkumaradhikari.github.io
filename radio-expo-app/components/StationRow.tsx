import React from "react";
import { View, Text, Pressable, StyleSheet } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { LinearGradient } from "expo-linear-gradient";
import { colors, type, gradientFor, initials, PROVINCE_COLORS } from "@/constants/theme";
import { Station } from "@/data/stations";
import { usePlayer } from "@/context/PlayerContext";

interface Props {
  station: Station;
  onPress: () => void;
}

function StationRowInner({ station, onPress }: Props) {
  const { favourites, toggleFav, play, station: cur, playState } = usePlayer();
  const fav = favourites.includes(station.id);
  const isLive = cur?.id === station.id && playState === "playing";
  const stripe = PROVINCE_COLORS[station.prov] ?? PROVINCE_COLORS[""];
  const online = station.freq === "Online";
  const meta = online
    ? `Online${station.city ? " · " + station.city : ""}`
    : `${station.freq} MHz${station.city ? " · " + station.city : ""}`;

  return (
    <Pressable onPress={onPress} style={({ pressed }) => [styles.row, pressed && { transform: [{ scale: 0.97 }] }]}>
      <View style={[styles.stripe, { backgroundColor: stripe }]} />
      <LinearGradient colors={gradientFor(station.name)} style={styles.avatar}>
        <Text style={styles.initials}>{initials(station.name)}</Text>
      </LinearGradient>
      <View style={styles.mid}>
        <View style={styles.nameRow}>
          <Text style={type.name} numberOfLines={1}>{station.name}</Text>
          {online && <Ionicons name="globe-outline" size={13} color={colors.muted} style={{ marginLeft: 5 }} />}
        </View>
        <Text style={type.caption} numberOfLines={1}>{meta}</Text>
        <View style={styles.tagRow}>
          {!!station.prov && (
            <View style={[styles.provChip, { borderColor: stripe }]}>
              <Text style={[styles.provTxt, { color: stripe }]}>{station.prov}</Text>
            </View>
          )}
          {!station.links.length && <Text style={type.caption}>No stream yet</Text>}{station.off && (
            <View style={styles.badge}><Text style={styles.badgeTxt}>Official</Text></View>
          )}
        </View>
      </View>
      <Pressable hitSlop={10} onPress={() => toggleFav(station.id)} style={styles.iconBtn}>
        <Ionicons name={fav ? "heart" : "heart-outline"} size={20} color={fav ? colors.accent : colors.muted} />
      </Pressable>
      <Pressable hitSlop={8} onPress={() => station.links.length ? play(station) : onPress()} style={[styles.playBtn, isLive && { backgroundColor: colors.accent }]}>
        <Ionicons name={!station.links.length ? "information-circle-outline" : isLive ? "volume-high" : "play"} size={16} color={isLive ? "#fff" : colors.accent} style={isLive ? {} : { marginLeft: 2 }} />
      </Pressable>
    </Pressable>
  );
}

export const StationRow = React.memo(StationRowInner);

const styles = StyleSheet.create({
  row: {
    flexDirection: "row", alignItems: "center", backgroundColor: colors.surface,
    borderRadius: 16, padding: 12, marginBottom: 10, overflow: "hidden",
  },
  stripe: { position: "absolute", left: 0, top: 0, bottom: 0, width: 3 },
  avatar: { width: 52, height: 52, borderRadius: 14, alignItems: "center", justifyContent: "center", marginLeft: 6 },
  initials: { color: "#fff", fontSize: 18, fontWeight: "800", letterSpacing: 0.5 },
  mid: { flex: 1, marginLeft: 12, marginRight: 8 },
  nameRow: { flexDirection: "row", alignItems: "center" },
  tagRow: { flexDirection: "row", alignItems: "center", gap: 6, marginTop: 4 },
  provChip: { borderWidth: 1, borderRadius: 6, paddingHorizontal: 6, paddingVertical: 2 },
  provTxt: { fontSize: 10, fontWeight: "600", letterSpacing: 0.6, textTransform: "uppercase" },
  badge: {
    alignSelf: "flex-start", borderWidth: 1, borderColor: colors.support, borderRadius: 6,
    paddingHorizontal: 6, paddingVertical: 2,
  },
  badgeTxt: { fontSize: 10, fontWeight: "600", letterSpacing: 0.6, color: colors.muted, textTransform: "uppercase" },
  iconBtn: { padding: 6 },
  playBtn: {
    width: 36, height: 36, borderRadius: 18, borderWidth: 1.5, borderColor: colors.accent,
    alignItems: "center", justifyContent: "center", marginLeft: 4,
  },
});
