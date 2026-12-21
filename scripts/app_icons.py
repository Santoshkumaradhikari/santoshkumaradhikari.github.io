#!/usr/bin/env python3
"""One icon family for every Android app on the site.

Each icon: a deep app colour, a soft Himalayan ridge along the bottom,
a white symbol and one marigold accent. Writes Android adaptive-icon
vectors (background, foreground, monochrome) and plain SVGs, from which
PNG mipmaps are rendered for the Apktool-built apps (see render_pngs).

Run from the repository root: python3 scripts/app_icons.py [--png]
"""
import os, sys

W = "#FFFFFFFF"
GOLD = "#FFF5A524"

def C(cx, cy, r):  # circle as a path
    return f"M{cx - r},{cy}a{r},{r} 0,1 1,{2 * r},0a{r},{r} 0,1 1,{-2 * r},0z"

def RR(x, y, w, h, r):  # rounded rect as a path
    return (f"M{x + r},{y}h{w - 2 * r}a{r},{r} 0,0 1,{r},{r}v{h - 2 * r}"
            f"a{r},{r} 0,0 1,{-r},{r}h{-(w - 2 * r)}a{r},{r} 0,0 1,{-r},{-r}"
            f"v{-(h - 2 * r)}a{r},{r} 0,0 1,{r},{-r}z")

# (fill, path) or ("stroke", colour, width, path). "BG" = the app colour.
# "mono": False leaves the element out of the themed (monochrome) icon.
APPS = {
    "radio": dict(bg="#FFB3122E", ridge="#FF8C0D23", glyph=[
        (GOLD, C(54, 54, 6.5)),
        ("stroke", W, 5.5, "M45,44a14,14 0,0 0,0 20M63,44a14,14 0,0 1,0 20"),
        ("stroke", W, 5.5, "M37,35a27,27 0,0 0,0 38M71,35a27,27 0,0 1,0 38"),
    ]),
    "patro": dict(bg="#FF8E1B3A", ridge="#FF6B1229", glyph=[
        (W, RR(32, 38, 44, 40, 8)),
        (GOLD, "M40,38h28a8,8 0,0 1,8 8v3h-44v-3a8,8 0,0 1,8 -8z"),
        (W, RR(40, 31, 6, 12, 3)), (W, RR(62, 31, 6, 12, 3)),
        ("BG", C(43, 59, 3) + C(54, 59, 3) + C(65, 59, 3) + C(43, 69, 3) + C(54, 69, 3), False),
        (GOLD, C(65, 69, 3.4), False),
    ]),
    "ganana": dict(bg="#FF0E5C61", ridge="#FF08393D", glyph=[
        (GOLD, C(70, 37, 8)),
        (W, RR(32, 42, 42, 36, 8)),
        ("BG", C(42, 54, 3) + C(53, 54, 3) + C(64, 54, 3) + C(42, 65, 3) + C(53, 65, 3), False),
        ("#FFC8102E", C(64, 65, 3.4), False),
    ]),
    "ask": dict(bg="#FF3B2FA0", ridge="#FF2A2178", glyph=[
        (W, "M38,34h32a8,8 0,0 1,8 8v18a8,8 0,0 1,-8 8h-14l-11,9v-9h-7a8,8 0,0 1,-8 -8v-18a8,8 0,0 1,8 -8z"),
        ("stroke", "BG", 4.5, "M48.5,46a5.5,5.5 0,1 1,8 4.9c-1.6,0.9 -2.5,2 -2.5,3.6v0.8", False),
        (GOLD, C(54, 61, 2.8), False),
    ]),
    "browser": dict(bg="#FFB0164F", ridge="#FF84103A", glyph=[
        (W, "M54,29l21,8v15c0,13 -8.5,22 -21,26c-12.5,-4 -21,-13 -21,-26v-15z"),
        ("stroke", "BG", 5, "M45,53l6.5,6.5l12,-12", False),
        (GOLD, C(74, 33, 4.5)),
    ]),
    "battery": dict(bg="#FF05704F", ridge="#FF034F38", glyph=[
        (W, RR(48, 29, 12, 8, 2.5)),
        (W, RR(40, 34, 28, 44, 7)),
        (GOLD, "M57,41l-10,16h7l-2.5,13l10,-17h-7z", False),
    ]),
    "budbridge": dict(bg="#FF5B2BC4", ridge="#FF43209A", glyph=[
        (W, "M42,31a9,9 0,0 1,9 9v6a5,5 0,0 1,-4 4.9v21.1a4,4 0,0 1,-8 0v-32a9,9 0,0 1,3 -9z"),
        (W, "M66,31a9,9 0,0 0,-9 9v6a5,5 0,0 0,4 4.9v21.1a4,4 0,0 0,8 0v-32a9,9 0,0 0,-3 -9z"),
        (GOLD, C(54, 72, 4)),
    ]),
    "ember": dict(bg="#FF1F1A17", ridge="#FF120F0D", glyph=[
        (W, RR(33, 33, 18, 18, 5.5)), (W, RR(57, 33, 18, 18, 5.5)), (W, RR(33, 57, 18, 18, 5.5)),
        ("#FFF04A23", C(66, 66, 9.5)),
        (GOLD, C(66, 66, 3.8)),
    ]),
}

RIDGE = "M0,84l18,-10l12,6l16,-13l14,11l12,-8l14,9l22,-7v36h-108z"
HEAD = ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n')

def norm(el):
    if el[0] == "stroke":
        _, col, w, d, *m = el
        return dict(stroke=col, w=w, d=d, mono=(m[0] if m else True))
    col, d, *m = el
    return dict(fill=col, d=d, mono=(m[0] if m else True))

def vec_path(e, bg, mono=False):
    col = e.get("fill") or e.get("stroke")
    col = bg if col == "BG" else col
    if mono: col = "#FFFFFFFF"
    if "stroke" in e:
        return (f'    <path android:strokeColor="{col}" android:strokeWidth="{e["w"]}" '
                f'android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{e["d"]}" />\n')
    return f'    <path android:fillColor="{col}" android:pathData="{e["d"]}" />\n'

def background_xml(a):
    return (HEAD + f'    <path android:fillColor="{a["bg"]}" android:pathData="M0,0h108v108h-108z" />\n'
            f'    <path android:fillColor="#14FFFFFF" android:pathData="{C(30, 22, 46)}" />\n'
            f'    <path android:fillColor="{a["ridge"]}" android:pathData="{RIDGE}" />\n</vector>\n')

def foreground_xml(a, mono=False):
    out = HEAD
    for el in a["glyph"]:
        e = norm(el)
        if mono and not e["mono"]: continue
        out += vec_path(e, a["bg"], mono)
    return out + "</vector>\n"

def argb_to_css(c):
    c = c.lstrip("#")
    if len(c) == 8:
        a, rgb = int(c[:2], 16) / 255, c[2:]
        return f"#{rgb}", round(a, 3)
    return f"#{c}", 1

def svg(a, size=432, full_bleed=True, bleed=False):
    """Icon SVG: a rounded square (default), a circle (full_bleed=False), or the
    whole 108-unit adaptive canvas with no mask (bleed=True, for maskable PNGs)."""
    bg, _ = argb_to_css(a["bg"]); ridge, _ = argb_to_css(a["ridge"])
    box, clip = ("0 0 108 108", "0") if bleed else ("18 18 72 72", 16 if full_bleed else 36)
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="{box}">'
         f'<defs><clipPath id="m"><rect x="{0 if bleed else 18}" y="{0 if bleed else 18}" width="{108 if bleed else 72}" '
         f'height="{108 if bleed else 72}" rx="{clip}"/></clipPath></defs>'
         f'<g clip-path="url(#m)"><rect width="108" height="108" fill="{bg}"/>'
         f'<path d="{C(30, 22, 46)}" fill="#fff" fill-opacity="0.08"/><path d="{RIDGE}" fill="{ridge}"/>')
    for el in a["glyph"]:
        e = norm(el)
        col = e.get("fill") or e.get("stroke")
        col, op = argb_to_css(a["bg"] if col == "BG" else col)
        if "stroke" in e:
            s += (f'<path d="{e["d"]}" fill="none" stroke="{col}" stroke-opacity="{op}" stroke-width="{e["w"]}" '
                  'stroke-linecap="round" stroke-linejoin="round"/>')
        else:
            s += f'<path d="{e["d"]}" fill="{col}" fill-opacity="{op}"/>'
    return s + "</g></svg>\n"

ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/{bg}" />
    <foreground android:drawable="@drawable/{fg}" />
    <monochrome android:drawable="@drawable/{mono}" />
</adaptive-icon>
"""

# app key -> (res dir, background name, foreground name)
GRADLE = {
    "ask": ("ask-app/app/src/main/res", "ic_bg", "ic_fg"),
    "battery": ("battery-app/app/src/main/res", "ic_bg", "ic_fg"),
    "budbridge": ("airpods-app/app/src/main/res", "ic_bg", "ic_fg"),
    "ember": ("theme-app/app/src/main/res", "ic_launcher_bg", "ember_app_fg"),
    "ganana": ("ganana-app/app/src/main/res", "ic_launcher_bg", "ic_launcher_fg"),
    "browser": ("browser-app/gecko-preview/app/src/main/res", "ic_launcher_bg", "ic_launcher_fg"),
}

def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: f.write(text)

CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
DENS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
# Apktool / TWA apps with PNG mipmaps: app key -> res dir
PNG_APPS = {
    "browser": ["browser-app/app/res", "browser-app/gecko-preview/app/src/main/res"],
    "patro": ["android-app/app/src/main/res"],
    "radio": ["radio-patro-app/res-icon"],
}
# Website download pages: app key -> folder with icon-192.png / icon-512.png
WEB = {"ask": "ask", "battery": "battery", "budbridge": "budbridge", "ember": "ember", "ganana": "ganana"}

def png(svg_text, out, size, tmp):
    """Render an SVG to a transparent PNG with headless Chrome."""
    import subprocess
    src = os.path.join(tmp, "icon.html")
    with open(src, "w") as f:
        f.write('<html><body style="margin:0;background:transparent">'
                + svg_text.replace(f'width="432" height="432"', f'width="{size}" height="{size}"') + "</body></html>")
    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    subprocess.run([CHROME, "--headless", "--disable-gpu", "--hide-scrollbars", "--default-background-color=00000000",
                    f"--window-size={size},{size}", f"--screenshot={os.path.abspath(out)}", "file://" + src],
                   check=True, capture_output=True)

def render_pngs(tmp):
    for key, dirs in PNG_APPS.items():
        a = APPS[key]
        for res in dirs:
            for dens, px in DENS.items():
                png(svg(a), f"{res}/mipmap-{dens}/ic_launcher.png", px, tmp)
                png(svg(a, bleed=True), f"{res}/mipmap-{dens}/ic_maskable.png", round(px * 108 / 72), tmp)
    for key, folder in WEB.items():
        for px in (192, 512):
            png(svg(APPS[key]), f"{folder}/icon-{px}.png", px, tmp)
        write(f"{folder}/icon.svg", svg(APPS[key], size=512))

def main():
    for key, (res, bgn, fgn) in GRADLE.items():
        a = APPS[key]
        write(f"{res}/drawable/{bgn}.xml", background_xml(a))
        write(f"{res}/drawable/{fgn}.xml", foreground_xml(a))
        write(f"{res}/drawable/ic_launcher_mono.xml", foreground_xml(a, mono=True))
        write(f"{res}/mipmap-anydpi-v26/ic_launcher.xml",
              ADAPTIVE.format(bg=bgn, fg=fgn, mono="ic_launcher_mono"))
    os.makedirs("scripts/icons", exist_ok=True)
    for key, a in APPS.items():
        write(f"scripts/icons/{key}.svg", svg(a))
        write(f"scripts/icons/{key}-round.svg", svg(a, full_bleed=False))
    if "--png" in sys.argv:
        import tempfile
        render_pngs(tempfile.mkdtemp())
    print("wrote", ", ".join(APPS))

if __name__ == "__main__":
    main()
