import React from "react";
import { View, Text, StyleSheet, FlatList, useWindowDimensions } from "react-native";
import { Image } from "expo-image";
import { colors, type, SHOTS } from "@/constants/theme";
import Reveal from "@/components/Reveal";

const ITEMS = [
  { title: "Library", caption: "Cards with duration and quality badges", uri: SHOTS.library },
  { title: "Android engine", caption: "Smooth hardware playback", uri: SHOTS.android },
  { title: "VLC engine", caption: "Took over for AC3 audio", uri: SHOTS.vlc },
  { title: "Settings", caption: "Themes and engine choice", uri: SHOTS.settings },
];

function ShotCard({ item, width }: { item: (typeof ITEMS)[0]; width: number }) {
  return (
    <View style={[styles.card, { width }]}>
      <View style={styles.frame}>
        <Image source={{ uri: item.uri }} style={styles.img} contentFit="cover" />
      </View>
      <Text style={[type.heading, { fontSize: 18, marginTop: 14 }]}>{item.title}</Text>
      <Text style={[type.small, { marginTop: 4 }]}>{item.caption}</Text>
    </View>
  );
}

export default function Screens() {
  const { width } = useWindowDimensions();
  const wide = width >= 860;
  const cardW = wide ? (Math.min(width, 1100) - 40 - 36) / 4 : 220;

  return (
    <View style={styles.section}>
      <Reveal>
        <Text style={type.label}>SCREENS</Text>
        <Text style={[type.title, styles.h]}>Inside the app</Text>
        <Text style={[type.body, styles.lead]}>
          Real screenshots from the 0.8 previews, taken on an Android emulator.
        </Text>
      </Reveal>
      <Reveal delay={120}>
        <FlatList
          data={ITEMS}
          keyExtractor={(i) => i.title}
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={{ gap: 12, paddingVertical: 10 }}
          renderItem={({ item }) => <ShotCard item={item} width={cardW} />}
        />
      </Reveal>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { paddingTop: 60, maxWidth: 1100, alignSelf: "center", width: "100%", paddingHorizontal: 20 },
  h: { marginTop: 12 },
  lead: { color: colors.muted, marginTop: 12, marginBottom: 18 },
  card: {
    borderRadius: 24,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: colors.surfaceSoft,
    padding: 14,
  },
  frame: {
    borderRadius: 18,
    overflow: "hidden",
    borderWidth: 1,
    borderColor: "rgba(244,143,177,0.3)",
    backgroundColor: "#000",
    aspectRatio: 0.5,
  },
  img: { width: "100%", height: "100%" },
});
