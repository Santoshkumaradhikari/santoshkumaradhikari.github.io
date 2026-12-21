import React, { useState } from "react";
import {
  View,
  Text,
  Pressable,
  StyleSheet,
  Linking,
  useWindowDimensions,
} from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { colors, type, LINKS } from "@/constants/theme";

const NAV = [
  { label: "What's New", id: "whats-new" },
  { label: "Screens", id: "screens" },
  { label: "Playback", id: "playback" },
  { label: "Compare", id: "compare" },
  { label: "Downloads", id: "versions" },
];

export default function Navbar({
  onNavigate,
}: {
  onNavigate: (id: string) => void;
}) {
  const insets = useSafeAreaInsets();
  const { width } = useWindowDimensions();
  const wide = width >= 860;
  const [open, setOpen] = useState(false);

  const go = (id: string) => {
    setOpen(false);
    onNavigate(id);
  };

  return (
    <View style={[styles.wrap, { paddingTop: insets.top + 10 }]}>
      <View style={styles.bar}>
        <View style={styles.logoRow}>
          <View style={styles.logoMark}>
            <Ionicons name="play" size={14} color="#fff" />
          </View>
          <Text style={styles.logoText} numberOfLines={1}>
            {wide ? "Nepal Video Player" : "Nepal Video"}
          </Text>
        </View>

        {wide ? (
          <View style={styles.links}>
            {NAV.map((n) => (
              <Pressable key={n.id} onPress={() => go(n.id)}>
                {({ pressed }) => (
                  <Text style={[styles.link, pressed && { opacity: 0.6 }]}>
                    {n.label}
                  </Text>
                )}
              </Pressable>
            ))}
          </View>
        ) : (
          <Pressable
            onPress={() => setOpen(!open)}
            hitSlop={10}
            style={styles.menuBtn}
          >
            <Ionicons
              name={open ? "close" : "menu"}
              size={24}
              color={colors.text}
            />
          </Pressable>
        )}

        <Pressable
          onPress={() => Linking.openURL(LINKS.apk64)}
          style={({ pressed }) => [
            styles.dlBtn,
            pressed && { transform: [{ scale: 0.97 }] },
          ]}
        >
          <Ionicons name="download-outline" size={15} color="#fff" />
          <Text style={styles.dlText}>Download</Text>
        </Pressable>
      </View>

      {open && !wide && (
        <View style={styles.dropdown}>
          {NAV.map((n) => (
            <Pressable
              key={n.id}
              onPress={() => go(n.id)}
              style={({ pressed }) => [
                styles.dropItem,
                pressed && { opacity: 0.6 },
              ]}
            >
              <Text style={styles.dropText}>{n.label}</Text>
              <Ionicons name="chevron-forward" size={14} color={colors.muted} />
            </Pressable>
          ))}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: {
    position: "absolute",
    top: 0,
    left: 0,
    right: 0,
    zIndex: 50,
    paddingHorizontal: 16,
  },
  bar: {
    flexDirection: "row",
    alignItems: "center",
    backgroundColor: "rgba(42,10,20,0.72)",
    borderWidth: 1,
    borderColor: colors.hairline,
    borderRadius: 999,
    paddingVertical: 8,
    paddingLeft: 14,
    paddingRight: 8,
    gap: 10,
  },
  logoRow: { flexDirection: "row", alignItems: "center", flex: 1, gap: 8 },
  logoMark: {
    width: 26,
    height: 26,
    borderRadius: 8,
    backgroundColor: colors.accent,
    alignItems: "center",
    justifyContent: "center",
  },
  logoText: { ...type.button, fontSize: 15, flexShrink: 1 },
  links: { flexDirection: "row", gap: 18 },
  link: { ...type.small, color: colors.text, fontWeight: "600" },
  menuBtn: { padding: 6 },
  dlBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    backgroundColor: colors.accent,
    borderRadius: 999,
    paddingHorizontal: 16,
    paddingVertical: 9,
  },
  dlText: { ...type.button, fontSize: 14 },
  dropdown: {
    marginTop: 8,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: "rgba(42,10,20,0.95)",
    overflow: "hidden",
  },
  dropItem: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: 15,
    paddingHorizontal: 18,
    borderBottomWidth: 1,
    borderBottomColor: "rgba(244,143,177,0.1)",
  },
  dropText: { ...type.body, fontWeight: "600" },
});
