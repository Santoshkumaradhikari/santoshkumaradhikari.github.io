import React, { useRef, useCallback } from "react";
import { ScrollView, View, StyleSheet, StatusBar } from "react-native";
import Navbar from "@/components/Navbar";
import Hero from "@/components/Hero";
import WhatsNew from "@/components/WhatsNew";
import Screens from "@/components/Screens";
import Playback from "@/components/Playback";
import Compare from "@/components/Compare";
import Downloads from "@/components/Downloads";
import Footer from "@/components/Footer";
import Pennants from "@/components/Pennants";
import { colors } from "@/constants/theme";

export default function Home() {
  const scrollRef = useRef<ScrollView>(null);
  const positions = useRef<Record<string, number>>({});

  const onNavigate = useCallback((id: string) => {
    const y = positions.current[id];
    if (y != null) scrollRef.current?.scrollTo({ y: Math.max(y - 90, 0), animated: true });
  }, []);

  const mark = (id: string) => ({
    onLayout: (e: any) => {
      positions.current[id] = e.nativeEvent.layout.y;
    },
  });

  return (
    <View style={styles.root}>
      <StatusBar barStyle="light-content" />
      <Navbar onNavigate={onNavigate} />
      <ScrollView ref={scrollRef} showsVerticalScrollIndicator={false}>
        <Hero onNavigate={onNavigate} />
        <View {...mark("whats-new")}>
          <Pennants />
          <WhatsNew />
        </View>
        <View {...mark("screens")}>
          <Screens />
        </View>
        <View {...mark("playback")}>
          <Pennants />
          <Playback />
        </View>
        <View {...mark("compare")}>
          <Compare />
        </View>
        <View {...mark("versions")}>
          <Downloads />
        </View>
        <Footer onNavigate={onNavigate} />
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: colors.screen },
});
