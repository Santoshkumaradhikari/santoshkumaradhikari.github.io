import React from "react";
import { View, StyleSheet } from "react-native";
import Svg, { Polygon } from "react-native-svg";
import { colors } from "@/constants/theme";

/** A row of Nepali-flag pennant triangles used as a section divider. */
export default function Pennants({ count = 9 }: { count?: number }) {
  const w = 26;
  const h = 20;
  return (
    <View style={styles.row} pointerEvents="none">
      {Array.from({ length: count }).map((_, i) => (
        <Svg key={i} width={w} height={h} style={{ marginHorizontal: 5 }}>
          <Polygon
            points={`0,0 ${w},0 ${w / 2},${h}`}
            fill={i % 2 === 0 ? colors.accent : colors.pink}
            opacity={i % 2 === 0 ? 0.85 : 0.45}
          />
        </Svg>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: "row",
    justifyContent: "center",
    alignItems: "center",
    paddingVertical: 18,
    flexWrap: "wrap",
  },
});
