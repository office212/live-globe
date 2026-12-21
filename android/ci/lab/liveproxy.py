# Two sources over http for the TV lab: the generated pattern (folder "site"), and real live channels passed through with a
# speed that keeps changing (fast / slow, 70 s each, longer than the player's 50 s buffer), as a phone moving between good and bad reception.
import http.server, socketserver, time, urllib.parse as U, urllib.request as Q, os
T0 = time.time()
def slow(): return int((time.time() - T0) / 70) % 2 == 1
class H(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def do_GET(self):
        try:
            if self.path.startswith('/live?u='):
                src = U.unquote(self.path[8:])
                r = Q.urlopen(Q.Request(src, headers={'User-Agent': 'LiveGlobe-Android/1.0'}), timeout=15)
                base = r.geturl(); data = r.read(); kind = r.headers.get('Content-Type', '')
                if data[:7] == b'#EXTM3U':
                    out = []
                    for l in data.decode().splitlines():
                        if l and not l.startswith('#'): l = '/live?u=' + U.quote(U.urljoin(base, l), safe='')
                        elif 'URI="' in l:
                            a, b = l.split('URI="', 1); u, c = b.split('"', 1); l = a + 'URI="/live?u=' + U.quote(U.urljoin(base, u), safe='') + '"' + c
                        out.append(l)
                    return self.send(('\n'.join(out) + '\n').encode(), 'application/vnd.apple.mpegurl', False)
                return self.send(data, kind, True)
            f = 'site' + self.path.split('?')[0]
            data = open(f, 'rb').read()
            self.send(data, 'application/vnd.apple.mpegurl' if f.endswith('m3u8') else 'video/mp2t', f.endswith('.ts'))
        except Exception as e:
            print('PROXY', type(e).__name__, str(e)[:90], self.path[-70:], flush=True)
            try: self.send_error(502, str(e)[:80])
            except Exception: pass
    def send(self, data, kind, media):
        self.send_response(200); self.send_header('Content-Type', kind); self.send_header('Content-Length', str(len(data))); self.end_headers()
        i = 0
        while i < len(data):
            if media and slow(): self.wfile.write(data[i:i + 8000]); i += 8000; time.sleep(.055)  # about 1.1 Mbit/s
            else: self.wfile.write(data[i:i + 65536]); i += 65536
    def log_message(self, *a): pass
class S(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True
S(('0.0.0.0', 8000), H).serve_forever()
