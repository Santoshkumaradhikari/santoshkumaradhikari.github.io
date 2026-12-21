import React from "react";
import { View, Text, StyleSheet, ViewStyle } from "react-native";
import { LinearGradient } from "expo-linear-gradient";
import { Ionicons } from "@expo/vector-icons";
import { colors, type } from "@/constants/theme";

export default function GlassCard({
  icon,
  title,
  body,
  glow = "crimson",
  gradientBorder = false,
  style,
  children,
}: {
  icon?: keyof typeof Ionicons.glyphMap;
  title?: string;
  body?: string;
  glow?: "crimson" | "pink";
  gradientBorder?: boolean;
  style?: ViewStyle;
  children?: React.ReactNode;
}) {
  const accentColor = glow === "crimson" ? colors.accent : colors.pink;
  const inner = (
    <View style={styles.inner}>
      {icon && (
        <View style={[styles.iconWrap, { borderColor: accentColor }]}>
          <Ionicons name={icon} size={22} color={accentColor} />
        </View>
      )}
      {title && <Text style={[type.heading, styles.title]}>{title}</Text>}
      {body && <Text style={[type.small, styles.body]}>{body}</Text>}
      {children}
    </View>
  );

  if (gradientBorder) {
    return (
      <LinearGradient
        colors={[colors.accent, colors.pink, "rgba(220,20,60,0.15)"]}
        start={{ x: 0, y: 0 }}
        end={{ x: 1, y: 1 }}
        style={[styles.gradientShell, style]}
      >
        {inner}
      </LinearGradient>
    );
  }
  return <View style={[styles.shell, style]}>{inner}</View>;
}

const styles = StyleSheet.create({
  shell: {
    borderRadius: 24,
    borderWidth: 1,
    borderColor: colors.hairline,
    backgroundColor: colors.surfaceSoft,
    padding: 1.5,
  },
  gradientShell: { borderRadius: 24, padding: 1.5 },
  inner: {
    borderRadius: 22.5,
    backgroundColor: colors.surfaceSoft,
    padding: 22,
  },
  iconWrap: {
    width: 46,
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
    backgroundColor: "rgba(11,7,9,0.5)",
    marginBottom: 14,
  },
  title: { marginBottom: 8 },
  body: {},
});
