"""Point the scanner page at the verified 0.8.1 build. Usage: script.py <apk> <source zip>"""
import hashlib,re,sys
from pathlib import Path
apk,src=(Path(a) for a in sys.argv[1:3]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
page=Path('scanner/index.html');s=page.read_text()
if 'id="scan-081"' in s:sys.exit('Already published')
def one(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a[:80]);s=s.replace(a,b)
rel='https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/';dl=rel+'download/nepal-scan-v0.8.1-clean-scan-test/'+apk.name
one('Latest Android test · 0.8.0','Latest Android test · 0.8.1')
old='<a class="btn" href="'+rel+'download/nepal-scan-v0.8.0-camera-studio-test/Nepal-Scan-0.8.0-Camera-Studio-Test.apk">Download 0.8.0 Camera Studio APK</a><a class="btn outline" href="#scan-080">What’s new</a>'
one(old,f'<a class="btn" href="{dl}">Download 0.8.1 Clean Scan APK</a><a class="btn outline" href="#scan-081">What’s new</a><a class="btn outline" href="#scan-080">Earlier 0.8.0 APK</a>')
one('href="Nepal-Scan-0.8.0-Camera-Studio-Source.zip" download>0.8.0 source code<',f'href="{src.name}" download>0.8.1 source code<')
m=re.search(r'<section[^>]*\bid="scan-080"[^>]*>',s);assert m
sec=re.sub(r'scan-080','scan-081',m.group(0))+f'''
<span class="pill">Clean Scan Test · 0.8.1</span><h2 id="scan-081-title">Shadows out, words left in</h2>
<div class="grid"><div class="card"><h3>Shadow removal</h3><p>Auto clean, White paper, B&amp;W and B&amp;W+ now remove soft shadows and yellow light, and keep coloured banners, stamps and photos in the colour filters.</p></div><div class="card"><h3>Automatic crop</h3><p>New photos are cropped when four clear page edges are found, even if the page is tilted. If the app is unsure, it leaves the photo alone. You can always move the corners.</p></div><div class="card"><h3>Good to know</h3><p>A very sharp-edged shadow stays grey in colour filters. Photos look best in Original or Colour. Always check numbers before sending a scan.</p></div></div>
<p>Tested on simulated pages, not yet on a real phone camera. Android 9 or later. Installs as a separate app; export your files before removing an older version.</p>
<div class="actions"><a class="btn" href="{dl}">Download signed APK</a><a class="btn" href="{src.name}" download>Source and test checklist</a></div>
<details><summary>Download verification</summary><p>APK SHA-256</p><code>{sha(apk)}</code><p>Source SHA-256</p><code>{sha(src)}</code><p><a href="{rel}tag/nepal-scan-v0.8.1-clean-scan-test">GitHub release</a></p></details>
</section>
'''
s=s[:m.start()]+sec+s[m.start():];page.write_text(s)
