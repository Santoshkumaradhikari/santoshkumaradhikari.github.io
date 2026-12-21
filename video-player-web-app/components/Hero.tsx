import React, { useEffect } from "react";
import {
  View,
  Text,
  Pressable,
  StyleSheet,
  Linking,
  useWindowDimensions,
} from "react-native";
import { Image } from "expo-image";
import { LinearGradient } from "expo-linear-gradient";
import { Ionicons } from "@expo/vector-icons";
import Svg, { Path } from "react-native-svg";
import Animated, {
  useSharedValue,
  useAnimatedStyle,
  withRepeat,
  withTiming,
  withSequence,
  Easing,
} from "react-native-reanimated";
import { colors, type, LINKS, SHOTS } from "@/constants/theme";
import Reveal from "@/components/Reveal";

const CHIPS = ["Free, no ads", "No account", "VLC engine built in", "No all-files permission"];

function Ridges() {
  return (
    <View style={StyleSheet.absoluteFill} pointerEvents="none">
      <Svg width="100%" height="100%" viewBox="0 0 400 620" preserveAspectRatio="xMidYMax slice">
        <Path
          d="M0,620 L0,430 L60,360 L110,420 L170,330 L230,430 L290,350 L350,440 L400,390 L400,620 Z"
          fill="rgba(220,20,60,0.10)"
        />
        <Path
          d="M0,620 L0,500 L70,430 L130,510 L200,420 L270,520 L330,450 L400,510 L400,620 Z"
          fill="rgba(11,7,9,0.85)"
        />
        <Path
          d="M0,620 L0,560 L90,500 L160,570 L240,500 L320,575 L400,530 L400,620 Z"
          fill="#0B0709"
        />
      </Svg>
    </View>
  );
}

function PhoneMockup() {
  const float = useSharedValue(0);
  const pulse = useSharedValue(0.55);

  useEffect(() => {
    float.value = withRepeat(
      withSequence(
        withTiming(-10, { duration: 2600, easing: Easing.inOut(Easing.sin) }),
        withTiming(0, { duration: 2600, easing: Easing.inOut(Easing.sin) })
      ),
      -1,
      false
    );
    pulse.value = withRepeat(
      withSequence(
        withTiming(0.85, { duration: 2200, easing: Easing.inOut(Easing.sin) }),
        withTiming(0.55, { duration: 2200, easing: Easing.inOut(Easing.sin) })
      ),
      -1,
      false
    );
  }, []);

  const phoneAnim = useAnimatedStyle(() => ({
    transform: [{ translateY: float.value }, { rotate: "6deg" }],
  }));
  const glowAnim = useAnimatedStyle(() => ({ opacity: pulse.value }));

  return (
    <View style={styles.phoneZone}>
      <Animated.View style={[styles.glow, glowAnim]} />
      <Animated.View style={[styles.phone, phoneAnim]}>
        <View style={styles.phoneInner}>
          <Image
            source={{ uri: SHOTS.vlc }}
            style={styles.shot}
            contentFit="cover"
          />
        </View>
        <View style={styles.notch} />
      </Animated.View>
      <View style={[styles.floatChip, { top: 40, left: 0 }]}>
        <Ionicons name="flash" size={13} color={colors.accent} />
        <Text style={styles.floatChipText}>VLC engine</Text>
      </View>
      <View style={[styles.floatChip, { bottom: 60, right: 0 }]}>
        <Ionicons name="logo-android" size={13} color={colors.pink} />
        <Text style={styles.floatChipText}>Android 8+</Text>
      </View>
    </View>
  );
}

export default function Hero({ onNavigate }: { onNavigate: (id: string) => void }) {
  const { width } = useWindowDimensions();
  const wide = width >= 860;

  return (
    <View style={styles.hero}>
      <Image
        source={require("@/assets/images/himalaya-dawn.jpg")}
        style={StyleSheet.absoluteFill}
        contentFit="cover"
      />
      <LinearGradient
        colors={["rgba(11,7,9,0.72)", "rgba(11,7,9,0.9)", colors.screen]}
        style={StyleSheet.absoluteFill}
      />
      <Ridges />

      <View style={[styles.content, wide && styles.contentWide]}>
        <View style={styles.textCol}>
          <Reveal>
            <View style={styles.badge}>
              <View style={styles.badgeDot} />
              <Text style={styles.badgeText} numberOfLines={1}>
                NEW · 0.8.1 · Glass player controls
              </Text>
            </View>
          </Reveal>

          <Reveal delay={100}>
            <Text style={[type.hero, !wide && { fontSize: 46, lineHeight: 48 }]}>
              Nepal{"\n"}Video{" "}
              <Text style={{ color: colors.accent }}>Player</Text>
            </Text>
          </Reveal>

          <Reveal delay={200}>
            <Text style={[type.body, styles.sub]}>
              A dedicated Android player for your own videos and streams, now
              dressed in Nepal crimson. It finds your videos automatically, and
              VLC's engine is built in for the formats your phone can't play on
              its own.
            </Text>
          </Reveal>

          <Reveal delay={300}>
            <Pressable
              onPress={() => Linking.openURL(LINKS.apk64)}
              style={({ pressed }) => [
                styles.cta,
                pressed && { transform: [{ scale: 0.97 }] },
              ]}
            >
              <Text style={styles.ctaText}>Download 0.8.1 APK</Text>
              <View style={styles.ctaIcon}>
                <Ionicons name="arrow-down" size={16} color={colors.accent} />
              </View>
            </Pressable>
            <Text style={[type.small, styles.ctaSub]}>
              31.5 MB · most phones (64-bit) · Android 8+
            </Text>
          </Reveal>

          <Reveal delay={380}>
            <View style={styles.ghostRow}>
              <Pressable
                onPress={() => onNavigate("compare")}
                style={({ pressed }) => [styles.ghost, pressed && { opacity: 0.7 }]}
              >
                <Text style={styles.ghostText}>Compare players</Text>
              </Pressable>
              <Pressable
                onPress={() => onNavigate("versions")}
                style={({ pressed }) => [styles.ghost, pressed && { opacity: 0.7 }]}
              >
                <Text style={styles.ghostText}>All versions</Text>
              </Pressable>
            </View>
            <Pressable onPress={() => Linking.openURL(LINKS.apk32)}>
              <Text style={[type.small, styles.link32]}>
                32-bit phone?{" "}
                <Text style={{ color: colors.pink, textDecorationLine: "underline" }}>
                  Get the armeabi-v7a APK{"\u00A0"}(27.8{"\u00A0"}MB)
                </Text>
              </Text>
            </Pressable>
          </Reveal>

          <Reveal delay={460}>
            <View style={styles.chipsRow}>
              {CHIPS.map((c) => (
                <View key={c} style={styles.chip}>
                  <Ionicons name="checkmark-circle" size={13} color={colors.accent} />
                  <Text style={styles.chipText}>{c}</Text>
                </View>
              ))}
            </View>
          </Reveal>
        </View>

        <Reveal delay={250} style={styles.phoneCol}>
          <PhoneMockup />
        </Reveal>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  hero: { minHeight: 620, overflow: "hidden" },
  content: {
    paddingTop: 104,
    paddingHorizontal: 20,
    paddingBottom: 40,
    gap: 20,
  },
  contentWide: {
    flexDirection: "row",
    alignItems: "center",
    maxWidth: 1100,
    alignSelf: "center",
    width: "100%",
  },
  textCol: { flex: 1.2, maxWidth: 620 },
  phoneCol: { flex: 1 },
  badge: {
    flexDirection: "row",
    alignItems: "center",
    alignSelf: "flex-start",
    gap: 8,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(42,10,20,0.7)",
    paddingHorizontal: 14,
    paddingVertical: 7,
    marginBottom: 16,
  },
  badgeDot: { width: 7, height: 7, borderRadius: 4, backgroundColor: colors.accent },
  badgeText: { ...type.label, fontSize: 10.5, letterSpacing: 0.6, color: colors.pink },
  sub: { color: colors.text, marginTop: 16, maxWidth: 520 },
  cta: {
    flexDirection: "row",
    alignItems: "center",
    alignSelf: "flex-start",
    backgroundColor: colors.accent,
    borderRadius: 999,
    paddingLeft: 24,
    paddingRight: 6,
    paddingVertical: 6,
    marginTop: 22,
    gap: 14,
    shadowColor: colors.accent,
    shadowOpacity: 0.5,
    shadowRadius: 24,
    shadowOffset: { width: 0, height: 8 },
  },
  ctaText: { ...type.button },
  ctaIcon: {
    width: 34,
    height: 34,
    borderRadius: 17,
    backgroundColor: "#fff",
    alignItems: "center",
    justifyContent: "center",
  },
  ctaSub: { marginTop: 10 },
  ghostRow: { flexDirection: "row", gap: 12, marginTop: 16 },
  ghost: {
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    paddingHorizontal: 20,
    paddingVertical: 12,
    backgroundColor: "rgba(42,10,20,0.5)",
  },
  ghostText: { ...type.button, fontSize: 15 },
  link32: { marginTop: 12 },
  chipsRow: { flexDirection: "row", flexWrap: "wrap", gap: 8, marginTop: 18 },
  chip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(42,10,20,0.55)",
    paddingHorizontal: 12,
    paddingVertical: 7,
  },
  chipText: { ...type.small, fontSize: 12.5, color: colors.text },
  phoneZone: {
    height: 480,
    alignItems: "center",
    justifyContent: "center",
  },
  glow: {
    position: "absolute",
    width: 340,
    height: 340,
    borderRadius: 170,
    backgroundColor: colors.accent,
    shadowColor: colors.accent,
    shadowOpacity: 0.9,
    shadowRadius: 120,
    shadowOffset: { width: 0, height: 0 },
    opacity: 0.55,
  },
  phone: {
    width: 230,
    height: 470,
    borderRadius: 34,
    backgroundColor: "#160a0f",
    borderWidth: 2,
    borderColor: "rgba(244,143,177,0.35)",
    padding: 8,
    shadowColor: "#000",
    shadowOpacity: 0.6,
    shadowRadius: 30,
    shadowOffset: { width: 0, height: 18 },
  },
  phoneInner: {
    flex: 1,
    borderRadius: 26,
    overflow: "hidden",
    backgroundColor: "#000",
  },
  shot: { width: "100%", height: "100%" },
  notch: {
    position: "absolute",
    top: 16,
    alignSelf: "center",
    width: 70,
    height: 18,
    borderRadius: 9,
    backgroundColor: "#160a0f",
  },
  floatChip: {
    position: "absolute",
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(42,10,20,0.85)",
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  floatChipText: { ...type.small, fontSize: 12, color: colors.text, fontWeight: "600" },
});
