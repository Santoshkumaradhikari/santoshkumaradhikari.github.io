"""Add the verified 0.2.6 build to the BudBridge page."""
import hashlib
from pathlib import Path
d=Path('budbridge');p=d/'index.html';s=p.read_text()
assert 'id="guided-title"' not in s,'Already published'
sha=hashlib.sha256((d/'BudBridge-0.2.6-Guided-Test.apk').read_bytes()).hexdigest()
a='<a href="#evidence-title"><strong>Latest Samsung / AirPods Evidence Test (0.2.5)</strong></a>';assert s.count(a)==1
s=s.replace(a,'<a href="#guided-title"><strong>Latest Samsung / AirPods test (0.2.6)</strong></a> · <a href="#evidence-title">Earlier 0.2.5 Evidence Test</a>')
i=s.index('id="evidence-title"');i=s.rfind('<section',0,i);assert i>0
block=f'''<section class="panel" aria-labelledby="guided-title">
  <h2 id="guided-title">BudBridge 0.2.6 Guided Test · Android 17 / AirPods</h2>
  <p><strong><a href="/budbridge/BudBridge-0.2.6-Guided-Test.apk" download>Download signed BudBridge 0.2.6 APK</a></strong> · <a href="https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/tag/budbridge-v0.2.6-guided-test">GitHub release</a> · Android 8+</p>
  <p>Separate test installation; stop older BudBridge versions first.</p>
  <ul><li>One earbud’s battery report no longer erases the other’s, and a disconnected earbud is named as such.</li><li>Better recognition of your own case, with other scan methods if the phone hears nothing.</li><li>New switch: lower music when I speak. Press and hold can be set even when the earbuds do not report it.</li><li>The “What works” screen tells you what to do next, and can copy a private-safe diagnostic report.</li></ul>
  <p>Build, unit tests, lint and signing passed. Real earbud behaviour still needs phone testing.</p>
  <p><a href="/budbridge/guided-0.2.6.md">Testing guide and limits</a> · <a href="/budbridge/BudBridge-0.2.6-Guided-Source.zip">Source ZIP</a>. APK SHA-256: <samp class="sha">{sha}</samp>.</p>
</section>

'''
p.write_text(s[:i]+block+s[i:])
