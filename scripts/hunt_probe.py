import sys,os,re,json
sys.path.insert(0,'scripts');sys.argv=[sys.argv[0]]
from radio_check import Site,STREAM,BOT,UA
import requests
def show(u,pats,n=6,w=160):
    b='/'.join(u.split('/')[:3]);s=Site(b);t=s.get(u).replace('\\/','/');print('=====',u,len(t),'robots ok' if s.rp.can_fetch(BOT,u) else 'ROBOTS NO')
    for p in pats:
        m=list(re.finditer(p,t));print(' --',p,len(m))
        for x in m[:n]:print('     ',t[max(0,x.start()-w):x.end()+w].replace('\n',' '))
    return t
show('https://zeno.fm/radio/kirat-awaj/',[r'stream\.zeno',r'stream(?:URL|Url|_url)',r'mount',r'"slug"',r'/radio/[A-Za-z0-9-]+/?"'],3)
show('https://zeno.fm/radio/?lang=nepali',[r'/radio/[A-Za-z0-9-]+/?"'],3)
show('https://radionp.com/',[r'href="[^"]+"',r'https?://[^"\']+(?:stream|;)[^"\']*',r'data-[a-z-]+="[^"]+"'],12,40)
show('https://radionp.com/magar/',[STREAM,r'data-[a-z-]+="[^"]+"',r'<audio[^>]*>',r'\.json'],8,60)
show('https://radio-tune.com/country/nepali/page/2/',[r'href="https://radio-tune\.com/nepali/[^"]+"'],4,20)
show('https://radio-tune.com/nepali/bhairab-radio/',[STREAM,r'<audio[^>]*>',r'source[^>]+src'],5,60)
show('https://onlineradiobox.com/np/',[r'href="[^"]*(?:lang|Nepali)[^"]*"',r'stream="[^"]+"'],8,60)
show('https://onlineradiobox.com/search?q=nepali',[r'stream="[^"]+"'],8,120)
show('https://nepalical.com/radio',[STREAM,r'"stream[^"]*":"[^"]+"'],4,120)
show('https://aajako.com/radio',[STREAM,r'"stream[^"]*":"[^"]+"'],4,120)
show('https://merokalam.com/nepali-radio-online/',[STREAM,r'data-(?:src|stream|url)="[^"]+"'],4,120)
show('https://www.onlineglobalradio.com/',[STREAM,r'data-(?:src|stream|url)="[^"]+"',r'href="[^"]*(?:radio|station)[^"]*"'],4,120)
