import socket, re
from urllib.parse import urlsplit
for n, u in [('Triveni Times', 'http://216.55.141.189:8046/;'), ('Birgunj Network', 'http://streaming.softnep.net:8017/;'), ('Bodhi', 'http://216.55.141.189:8721/;'), ('Janata', 'http://live.itech.host:1970/;'), ('ACORAB', 'http://streaming.softnep.net:8009/;')]:
    t = urlsplit(u)
    for path in ('/;', '/7.html', '/stats?json=1', '/index.html'):
        try:
            s = socket.create_connection((t.hostname, t.port), 10); s.settimeout(10)
            s.sendall(f'GET {path} HTTP/1.0\r\nHost: {t.netloc}\r\nUser-Agent: Mozilla/5.0\r\nIcy-MetaData: 1\r\nConnection: close\r\n\r\n'.encode()); d = b''
            while len(d) < (3000 if path == '/;' else 12000):
                c = s.recv(4096)
                if not c: break
                d += c
            s.close(); x = d.decode('latin1')
            if path == '/;': x = ' | '.join(l for l in x.split('\r\n\r\n')[0].split('\r\n') if re.match(r'(ICY|HTTP|icy-)', l))
            else: x = re.sub(r'\s+', ' ', re.sub(r'<[^>]+>', ' ', re.sub(r'<(script|style).*?</\1>', ' ', x.split('\r\n\r\n', 1)[-1], flags=re.S)))
            print('NAME', n, path, x[:420])
        except Exception as e: print('NAME', n, path, type(e).__name__)
