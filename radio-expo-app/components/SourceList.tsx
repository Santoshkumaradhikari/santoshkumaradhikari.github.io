import React from "react";
import { View, Text, Pressable, StyleSheet } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { colors, type } from "@/constants/theme";
import { usePlayer, SrcStatus } from "@/context/PlayerContext";
import { sourceEntries, TAG_LABEL } from "@/data/sources";
import type { Station } from "@/data/stations";

const DOT: Record<SrcStatus, string> = { working: colors.ok, failed: colors.fail, untried: colors.support };

export function SourceList({ target }: { target?: Station } = {}) {
  const { station, sources, statuses, activeSrc, tryingSrc, playState, play, forceSource, refreshStatuses } = usePlayer();
  const selected = target ?? station;
  const current = !!selected && selected.id === station?.id;
  const entries = selected ? sourceEntries(selected) : [];
  const listed = current ? sources : entries.map((entry) => entry.url);

  if (!listed.length) {
    return (
      <View style={styles.empty}>
        <Ionicons name="list" size={36} color={colors.support} />
        <Text style={[type.name, { marginTop: 12 }]}>{selected ? "No registered source" : "No station selected"}</Text>
        <Text style={[type.caption, { textAlign: "center", marginTop: 4 }]}>
          Choose a station to see and manage its registered stream sources.
        </Text>
      </View>
    );
  }

  const tags = entries.map((e) => e.tag);

  return (
    <View>
      <View style={styles.headRow}>
        <Text style={type.label}>Stream sources · {listed.length}</Text>
        {current && <Pressable onPress={refreshStatuses} style={({ pressed }) => [styles.refreshBtn, pressed && { opacity: 0.7 }]}>
          <Ionicons name="refresh" size={14} color={colors.text} />
          <Text style={styles.refreshTxt}>Refresh status</Text>
        </Pressable>}
      </View>
      <Text style={[type.caption, { marginBottom: 12 }]}>Choose a source to start listening. Mirrors can share the same broadcast; historical checks do not guarantee current availability.</Text>
      {listed.map((url, i) => {
        const active = current && playState === "playing" && activeSrc === i;
        const trying = current && playState === "connecting" && tryingSrc === i;
        return (
          <Pressable key={i} accessibilityRole="button" accessibilityLabel={`Play source ${i + 1}`} onPress={() => current ? forceSource(i) : selected && play(selected, i)} style={({ pressed }) => [styles.row, pressed && { opacity: 0.75 }]}>
            <View style={[styles.dot, { backgroundColor: DOT[current ? statuses[i] ?? "untried" : "untried"] }]} />
            <View style={{ flex: 1 }}>
              <Text style={[type.body, { fontSize: 14, fontWeight: "600" }]}>
                Source {i + 1}
                {tags[i] ? `  ·  ${TAG_LABEL[tags[i]]}` : ""}
                {active ? "  ·  Playing" : trying ? "  ·  Trying…" : ""}
              </Text>
              <Text style={[type.caption, { fontSize: 11 }]} numberOfLines={1}>{url}</Text>
            </View>
            {(active || trying) && <Ionicons name={active ? "volume-high" : "sync"} size={16} color={colors.accent} />}
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  headRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", marginBottom: 10 },
  refreshBtn: {
    flexDirection: "row", alignItems: "center", gap: 6, backgroundColor: colors.surface2,
    borderRadius: 14, paddingHorizontal: 12, paddingVertical: 7, borderWidth: 1, borderColor: colors.support,
  },
  refreshTxt: { fontSize: 12, fontWeight: "600", color: colors.text },
  row: {
    flexDirection: "row", alignItems: "center", gap: 12, backgroundColor: colors.surface,
    borderRadius: 14, padding: 12, marginBottom: 8,
  },
  dot: { width: 10, height: 10, borderRadius: 5 },
  empty: { alignItems: "center", paddingVertical: 60, paddingHorizontal: 32 },
});
