import React, { useEffect } from "react";
import { View, StyleSheet } from "react-native";
import Animated, { useSharedValue, useAnimatedStyle, withRepeat, withTiming, Easing } from "react-native-reanimated";
import { colors } from "@/constants/theme";

function Bar({ delay, live }: { delay: number; live: boolean }) {
  const h = useSharedValue(4);
  useEffect(() => {
    h.value = withRepeat(
      withTiming(live ? 16 : 10, { duration: live ? 320 : 500, easing: Easing.inOut(Easing.ease) }),
      -1, true
    );
  }, [live]);
  const style = useAnimatedStyle(() => ({ height: h.value }));
  return <Animated.View style={[styles.bar, style, { opacity: 1 }]} />;
}

export function Equalizer({ live }: { live: boolean }) {
  return (
    <View style={styles.wrap}>
      <Bar delay={0} live={live} />
      <Bar delay={120} live={live} />
      <Bar delay={240} live={live} />
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flexDirection: "row", alignItems: "flex-end", gap: 3, height: 18 },
  bar: { width: 3.5, borderRadius: 2, backgroundColor: colors.accent },
});
