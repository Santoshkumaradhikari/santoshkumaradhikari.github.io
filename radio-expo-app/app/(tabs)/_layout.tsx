import React from "react";
import { Tabs } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { colors } from "@/constants/theme";

export default function TabLayout() {
  const insets = useSafeAreaInsets();
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.accent,
        tabBarInactiveTintColor: colors.muted,
        tabBarStyle: {
          backgroundColor: colors.surface, borderTopColor: colors.support, borderTopWidth: 1,
          height: 74 + insets.bottom, paddingTop: 8, paddingBottom: 10 + insets.bottom,
        },
        tabBarLabelStyle: { fontSize: 11, fontWeight: "600" },
        sceneStyle: { backgroundColor: colors.bg },
      }}
    >
      <Tabs.Screen name="index" options={{ title: "Stations", tabBarIcon: ({ color, size }) => <Ionicons name="radio" color={color} size={size} /> }} />
      <Tabs.Screen name="favourites" options={{ title: "Favourites", tabBarIcon: ({ color, size }) => <Ionicons name="heart" color={color} size={size} /> }} />
      <Tabs.Screen name="sources" options={{ title: "Sources", tabBarIcon: ({ color, size }) => <Ionicons name="list" color={color} size={size} /> }} />
    </Tabs>
  );
}
