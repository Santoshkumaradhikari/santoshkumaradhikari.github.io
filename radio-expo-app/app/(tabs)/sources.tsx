import React from "react";
import { ScrollView, Text, StyleSheet, View } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { colors, type } from "@/constants/theme";
import { usePlayer } from "@/context/PlayerContext";
import { SourceList } from "@/components/SourceList";
import { MiniPlayer } from "@/components/MiniPlayer";

export default function SourcesScreen() {
  const { station } = usePlayer();
  return (
    <SafeAreaView style={styles.screen} edges={["top"]}>
      <ScrollView contentContainerStyle={{ padding: 16, paddingBottom: 24 }}>
        <Text style={type.title}>Sources</Text>
        <Text style={[type.caption, { marginTop: 2, marginBottom: 20 }]}>
          {station ? `Stream health for ${station.name}` : "Stream health for the current station"}
        </Text>
        <SourceList />
        <View style={{ height: 12 }} />
      </ScrollView>
      <MiniPlayer />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
});
