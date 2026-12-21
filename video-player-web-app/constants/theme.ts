export const colors = {
  screen: "#0B0709", // Himalaya night
  surface: "#2A0A14", // crimson-black glass
  surfaceSoft: "rgba(42,10,20,0.62)",
  text: "#FFF4F1",
  muted: "#C9A3AA",
  accent: "#DC143C", // Nepal crimson
  pink: "#F48FB1", // rhododendron pink
  hairline: "rgba(244,143,177,0.22)",
  glow: "rgba(220,20,60,0.35)",
};

export const type = {
  hero: {
    fontSize: 64,
    fontWeight: "900" as const,
    letterSpacing: -2,
    lineHeight: 66,
    color: colors.text,
  },
  title: {
    fontSize: 44,
    fontWeight: "800" as const,
    letterSpacing: -1.2,
    lineHeight: 48,
    color: colors.text,
  },
  heading: {
    fontSize: 22,
    fontWeight: "700" as const,
    letterSpacing: -0.4,
    lineHeight: 28,
    color: colors.text,
  },
  body: { fontSize: 17, lineHeight: 26, color: colors.text },
  small: { fontSize: 14, lineHeight: 21, color: colors.muted },
  label: {
    fontSize: 12,
    fontWeight: "600" as const,
    letterSpacing: 1.2,
    textTransform: "uppercase" as const,
    color: colors.muted,
  },
  button: { fontSize: 16, fontWeight: "700" as const, color: colors.text },
};

export const LINKS = {
  apk64:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/nepal-video-player-v0.8.1-glass-preview/nepal-video-player-0.8.1-glass-arm64-v8a.apk",
  apk32:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/nepal-video-player-v0.8.1-glass-preview/nepal-video-player-0.8.1-glass-armeabi-v7a.apk",
  source081:
    "https://santoshkumaradhikari.com.np/video-player/Nepal-Video-Player-0.8.1-Glass-Source.zip",
  apk64_080:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/nepal-video-player-v0.8.0-nepal-edition-preview/nepal-video-player-0.8.0-nepal-edition-arm64-v8a.apk",
  apk32_080:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/nepal-video-player-v0.8.0-nepal-edition-preview/nepal-video-player-0.8.0-nepal-edition-armeabi-v7a.apk",
  source08:
    "https://santoshkumaradhikari.com.np/video-player/Nepal-Video-Player-0.8.0-Nepal-Edition-Source.zip",
  build:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/workflows/nepal-video-player-glass-preview.yml",
  apk07:
    "https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/nepal-video-player-v0.7.0-library-preview/nepal-video-player-0.7.0-library-preview.apk",
  source07:
    "https://santoshkumaradhikari.com.np/video-player/Nepal-Video-Player-0.7.0-Library-Source.zip",
};

export const SHOTS = {
  vlc: "https://santoshkumaradhikari.com.np/video-player/screens/vlc-player.jpg",
  library:
    "https://santoshkumaradhikari.com.np/video-player/screens/library.jpg",
  android:
    "https://santoshkumaradhikari.com.np/video-player/screens/android-player.jpg",
  settings:
    "https://santoshkumaradhikari.com.np/video-player/screens/settings.jpg",
};
