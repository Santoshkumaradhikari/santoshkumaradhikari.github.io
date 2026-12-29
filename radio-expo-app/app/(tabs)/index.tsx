import React, { useMemo, useState, useCallback } from "react";
import { View, Text, FlatList, TextInput, Pressable, StyleSheet, RefreshControl, Linking, ScrollView } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { Ionicons } from "@expo/vector-icons";
import { useRouter } from "expo-router";
import { LinearGradient } from "expo-linear-gradient";
import { colors, type, PROVINCES } from "@/constants/theme";
import { STATIONS, DIRECTORIES, Station } from "@/data/stations";
import { sourcesFor } from "@/data/sources";
import { usePlayer } from "@/context/PlayerContext";
import { StationRow } from "@/components/StationRow";
import { HeroDial } from "@/components/HeroDial";
import { MiniPlayer } from "@/components/MiniPlayer";
import { RecentCard } from "@/components/RecentCard";

export default function StationsScreen() {
  const [query, setQuery] = useState("");
  const [prov, setProv] = useState<string>("All");
  const [refreshing, setRefreshing] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const { recent, favourites } = usePlayer();
  const router = useRouter();

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return STATIONS.filter((s) => {
      if (prov === "Online" && s.freq !== "Online") return false;
      if (prov === "2+ streams" && s.links.length < 2) return false;
      if (prov === "With streams" && !s.links.length) return false;
      if (prov === "No stream yet" && s.links.length) return false;
      if (!["All","Online","2+ streams","With streams","No stream yet"].includes(prov) && s.prov !== prov) return false;
      if (!q) return true;
      return s.name.toLowerCase().includes(q) || s.city.toLowerCase().includes(q) || s.freq.includes(q);
    });
  }, [query, prov]);

  const recentStations = useMemo(
    () => recent.map((id) => STATIONS.find((s) => s.id === id)).filter(Boolean) as Station[],
    [recent]
  );
  const favStations = useMemo(
    () => favourites.map((id) => STATIONS.find((s) => s.id === id)).filter(Boolean) as Station[],
    [favourites]
  );

  const onRefresh = useCallback(() => {
    setRefreshing(true);
    setTimeout(() => setRefreshing(false), 900);
  }, []);

  const openStation = useCallback((s: Station) => router.push(`/station/${s.id}`), [router]);

  const header = (
    <View>
      <View style={styles.headerRow}>
        <View>
          <Text style={type.title}>Nepal FM Radio</Text>
          <Text style={type.caption}>{STATIONS.length} stations · {STATIONS.filter((s) => sourcesFor(s).length > 0).length} with registered sources</Text>
        </View>
        <Pressable hitSlop={10} onPress={() => setSearchOpen((v) => !v)} style={styles.searchIcon}>
          <Ionicons name={searchOpen ? "close" : "search"} size={22} color={colors.text} />
        </Pressable>
      </View>
      {searchOpen && (
        <View style={styles.searchBox}>
          <Ionicons name="search" size={16} color={colors.muted} />
          <TextInput
            value={query} onChangeText={setQuery} placeholder="Search name, city or frequency"
            placeholderTextColor={colors.muted} style={styles.searchInput}
          />
          {query.length > 0 && (
            <Pressable hitSlop={8} onPress={() => setQuery("")}>
              <Ionicons name="close-circle" size={16} color={colors.muted} />
            </Pressable>
          )}
        </View>
      )}
      <View style={{ height: 16 }} />
      <HeroDial />
      <View>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
          {PROVINCES.map((p) => (
            <Pressable key={p} onPress={() => setProv(p)} style={[styles.chip, prov === p && styles.chipActive]}>
              <Text style={[styles.chipTxt, prov === p && { color: "#fff" }]}>{p}</Text>
            </Pressable>
          ))}
        </ScrollView>
        <LinearGradient
          colors={["rgba(10,10,11,0)", colors.bg]}
          start={{ x: 0, y: 0 }} end={{ x: 1, y: 0 }}
          style={styles.chipFade} pointerEvents="none"
        />
      </View>
      {recentStations.length > 0 && (
        <View>
          <Text style={styles.section}>Recently played</Text>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: 16, gap: 10 }}>
            {recentStations.map((s) => <RecentCard key={s.id} station={s} onPress={() => openStation(s)} />)}
          </ScrollView>
        </View>
      )}
      {favStations.length > 0 && (
        <View>
          <Text style={styles.section}>Favourites</Text>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: 16, gap: 10 }}>
            {favStations.map((s) => <RecentCard key={s.id} station={s} onPress={() => openStation(s)} />)}
          </ScrollView>
        </View>
      )}
      <Text style={styles.section}>All stations</Text>
    </View>
  );

  const footer = (
    <View style={{ paddingHorizontal: 16, paddingTop: 8 }}>
      <Text style={styles.section}>Directories</Text>
      {DIRECTORIES.map((d) => (
        <Pressable key={d.url} onPress={() => Linking.openURL(d.url)} style={({ pressed }) => [styles.dirRow, pressed && { opacity: 0.7 }]}>
          <Ionicons name="open-outline" size={16} color={colors.muted} />
          <Text style={[type.body, { flex: 1, marginLeft: 10 }]}>{d.name}</Text>
          <Ionicons name="chevron-forward" size={16} color={colors.support} />
        </Pressable>
      ))}
    </View>
  );

  return (
    <SafeAreaView style={styles.screen} edges={["top"]}>
      <FlatList
        data={filtered}
        keyExtractor={(s) => s.id}
        renderItem={({ item }) => (
          <View style={{ paddingHorizontal: 16 }}>
            <StationRow station={item} onPress={() => openStation(item)} />
          </View>
        )}
        ListHeaderComponent={header}
        ListFooterComponent={footer}
        ListEmptyComponent={
          <View style={styles.empty}>
            <Ionicons name="radio-outline" size={40} color={colors.support} />
            <Text style={[type.name, { marginTop: 12 }]}>No stations found</Text>
            <Text style={type.caption}>Try a different name, city or frequency.</Text>
          </View>
        }
        refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={colors.accent} />}
        contentContainerStyle={{ paddingBottom: 120 }}
        initialNumToRender={14}
        windowSize={9}
      />
      <MiniPlayer />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  headerRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", paddingHorizontal: 16, paddingTop: 8 },
  searchIcon: { width: 40, height: 40, borderRadius: 20, backgroundColor: colors.surface, alignItems: "center", justifyContent: "center" },
  searchBox: {
    flexDirection: "row", alignItems: "center", gap: 8, backgroundColor: colors.surface,
    borderRadius: 14, marginHorizontal: 16, marginTop: 12, paddingHorizontal: 12, height: 44,
    borderWidth: 1, borderColor: colors.support,
  },
  searchInput: { flex: 1, color: colors.text, fontSize: 15 },
  chips: { paddingLeft: 16, paddingRight: 48, gap: 8, paddingVertical: 16 },
  chipFade: { position: "absolute", right: 0, top: 0, bottom: 0, width: 48 },
  chip: {
    paddingHorizontal: 14, height: 34, borderRadius: 17, backgroundColor: colors.surface,
    borderWidth: 1, borderColor: colors.support, justifyContent: "center",
  },
  chipActive: { backgroundColor: colors.accent, borderColor: colors.accent },
  chipTxt: { ...type.label, fontSize: 11 },
  section: { ...type.label, paddingHorizontal: 16, marginTop: 8, marginBottom: 10 },
  empty: { alignItems: "center", paddingVertical: 48 },
  dirRow: {
    flexDirection: "row", alignItems: "center", backgroundColor: colors.surface,
    borderRadius: 14, padding: 14, marginBottom: 8,
  },
});
