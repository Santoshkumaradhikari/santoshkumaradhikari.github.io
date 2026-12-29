export const colors = {
  bg: "#0A0A0B",
  surface: "#17171A",
  surface2: "#1F1F24",
  text: "#F4EFE6",
  muted: "#A29C92",
  accent: "#DC143C",
  support: "#2A2F4A",
  ok: "#3DDC84",
  fail: "#FF5B5B",
};

export const type = {
  title: { fontSize: 30, fontWeight: "800" as const, letterSpacing: -0.8, lineHeight: 36, color: colors.text },
  hero: { fontSize: 44, fontWeight: "900" as const, letterSpacing: -1.5, lineHeight: 48, fontVariant: ["tabular-nums"] as ["tabular-nums"], color: colors.text },
  name: { fontSize: 17, fontWeight: "600" as const, letterSpacing: -0.2, lineHeight: 22, color: colors.text },
  body: { fontSize: 16, fontWeight: "400" as const, lineHeight: 23, color: colors.text },
  caption: { fontSize: 13, lineHeight: 18, color: colors.muted },
  label: { fontSize: 12, fontWeight: "500" as const, letterSpacing: 1.2, textTransform: "uppercase" as const, color: colors.muted },
};

export const radius = { card: 18, row: 16, pill: 999 };

export const PROVINCES = [
  "All", "With streams", "2+ streams", "No stream yet", "Bagmati", "Koshi", "Madhesh", "Gandaki", "Lumbini", "Karnali", "Sudurpashchim", "Online",
] as const;

export const PROVINCE_COLORS: Record<string, string> = {
  Bagmati: "#DC143C",
  Koshi: "#3E7BFA",
  Madhesh: "#F5A623",
  Gandaki: "#3DDC84",
  Lumbini: "#9B59B6",
  Karnali: "#1ABC9C",
  Sudurpashchim: "#E67E22",
  "": "#5A6274",
};

const GRADS: [string, string][] = [
  ["#DC143C", "#7A0B22"], ["#003893", "#2A2F4A"], ["#8E2DE2", "#4A00E0"],
  ["#F5A623", "#B26A00"], ["#1ABC9C", "#0E6E5C"], ["#3E7BFA", "#1B3A8A"],
  ["#E67E22", "#8A4B0F"], ["#9B59B6", "#5B2E6E"], ["#2ECC71", "#14663A"],
  ["#E84393", "#8A1E54"],
];

export function gradientFor(name: string): [string, string] {
  let h = 0;
  for (let i = 0; i < name.length; i++) h = (h * 31 + name.charCodeAt(i)) >>> 0;
  return GRADS[h % GRADS.length];
}

export function initials(name: string): string {
  const w = name.replace(/^Radio\s+/i, "").split(/\s+/).filter(Boolean);
  return ((w[0]?.[0] ?? "N") + (w[1]?.[0] ?? "")).toUpperCase();
}
