"""Add the page title, description and canonical link to the web build.

Run after `npx expo export --platform web`:  python3 scripts/web-head.py dist/index.html
(The single-page web build has no +html.tsx, so the head is set here.)
"""
import sys

p = sys.argv[1]
s = open(p, encoding="utf-8").read()
s = s.replace("<title>Nepal Video Player</title>", """<title>Nepal Video Player 0.8.1 · Glass controls</title>
    <meta name="description" content="Nepal Video Player for Android: a free video player with a bundled VLC engine and glass player controls. Download the 0.8.1 APK." />
    <meta name="theme-color" content="#0B0709" />
    <link rel="canonical" href="https://santoshkumaradhikari.com.np/video-player/" />""", 1)
s = s.replace('httpEquiv="X-UA-Compatible"', 'http-equiv="X-UA-Compatible"', 1)
assert "Glass controls</title>" in s
open(p, "w", encoding="utf-8").write(s)
