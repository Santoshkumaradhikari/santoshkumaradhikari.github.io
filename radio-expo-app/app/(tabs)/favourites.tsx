import React, { useMemo } from "react";
import { View, Text, FlatList, StyleSheet } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { Image } from "expo-image";
import { useRouter } from "expo-router";
import { colors, type } from "@/constants/theme";
import { STATIONS, Station } from "@/data/stations";
import { usePlayer } from "@/context/PlayerContext";
import { StationRow } from "@/components/StationRow";
import { MiniPlayer } from "@/components/MiniPlayer";

export default function FavouritesScreen() {
  const { favourites, recent } = usePlayer();
  const router = useRouter();

  const favStations = useMemo(
    () => favourites.map((id) => STATIONS.find((s) => s.id === id)).filter(Boolean) as Station[],
    [favourites]
  );
  const recentStations = useMemo(
    () => recent.map((id) => STATIONS.find((s) => s.id === id)).filter(Boolean) as Station[],
    [recent]
  );

  const open = (s: Station) => router.push(`/station/${s.id}`);

  return (
    <SafeAreaView style={styles.screen} edges={["top"]}>
      <FlatList
        data={favStations}
        keyExtractor={(s) => s.id}
        renderItem={({ item }) => (
          <View style={{ paddingHorizontal: 16 }}>
            <StationRow station={item} onPress={() => open(item)} />
          </View>
        )}
        ListHeaderComponent={
          <View style={{ paddingHorizontal: 16, paddingTop: 8 }}>
            <Text style={type.title}>Favourites</Text>
            <Text style={[type.caption, { marginBottom: 16 }]}>{favStations.length} saved · {recentStations.length} recently played</Text>
            {favStations.length > 0 && <Text style={[type.label, { marginBottom: 10 }]}>Saved stations</Text>}
          </View>
        }
        ListEmptyComponent={
          <View style={styles.empty}>
            <Image source={require("@/assets/images/vintage-radio-dial.jpg")} style={styles.emptyImg} contentFit="cover" />
            <Text style={[type.name, { marginTop: 16 }]}>No favourites yet</Text>
            <Text style={[type.caption, { textAlign: "center", marginTop: 4, paddingHorizontal: 32 }]}>
              Tap the heart on any station to keep it here.
            </Text>
          </View>
        }
        ListFooterComponent={
          recentStations.length > 0 ? (
            <View style={{ paddingHorizontal: 16, marginTop: 16 }}>
              <Text style={[type.label, { marginBottom: 10 }]}>Recently played</Text>
              {recentStations.map((s) => <StationRow key={s.id} station={s} onPress={() => open(s)} />)}
            </View>
          ) : null
        }
        contentContainerStyle={{ paddingBottom: 24 }}
      />
      <MiniPlayer />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  empty: { alignItems: "center", paddingTop: 32 },
  emptyImg: { width: 180, height: 180, borderRadius: 24 },
});
