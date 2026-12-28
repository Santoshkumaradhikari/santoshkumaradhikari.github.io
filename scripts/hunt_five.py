import sys, re, html
sys.path.insert(0, 'scripts'); sys.argv = [sys.argv[0]]
from radio_check import Site
t = Site('https://acorab.org.np').get('/member/radio-members'); x = html.unescape(re.sub(r'<script.*?</script>|<style.*?</style>', ' ', t, flags=re.S)); x = re.sub(r'<(?:/?(?:tr|li|div|p|h\d|a|br|td)[^>]*)>', '\n', x); x = re.sub(r'<[^>]+>', ' ', x)
for l in x.split('\n'):
    l = re.sub(r'\s+', ' ', l).strip()
    if l: print('L5', l[:160])
