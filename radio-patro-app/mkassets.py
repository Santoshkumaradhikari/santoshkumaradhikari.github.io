# Copies the website pages the app keeps for offline use into app/assets/site/ and writes files.txt.
import os, shutil, glob, sys
SITE = sys.argv[1]; OUT = 'app/assets/site'
files = ['analytics.js', 'app/index.html', 'app/inapp.js', 'app/dl.js', 'app/icon-192.png',
         'radio/index.html', 'radio/auth.js', 'radio/config.js', 'radio/manifest.webmanifest', 'radio/sw.js',
         'radio/icons/apple-180.png', 'radio/icons/icon-192.png', 'radio/icons/icon-512.png',
         'patro/index.html', 'patro/data.js', 'patro/sait.json', 'patro/festivals/index.html', 'credits/index.html']
files += sorted(os.path.relpath(f, SITE) for f in glob.glob(SITE + '/patro/festival/*/index.html'))
shutil.rmtree(OUT, ignore_errors=True)
total = 0
for f in files:
    src = os.path.join(SITE, f); dst = os.path.join(OUT, f)
    os.makedirs(os.path.dirname(dst), exist_ok=True); shutil.copy(src, dst); total += os.path.getsize(src)
open(OUT + '/files.txt', 'w').write('\n'.join(files) + '\n')
print(len(files), 'files,', total // 1024, 'KB')
