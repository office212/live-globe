# The site folder over http; at first the 1080p segments crawl, so playback starts at 360p and must switch up while playing.
import http.server, socketserver, time
T0 = [None]
class H(http.server.SimpleHTTPRequestHandler):
    def do_GET(self):
        if self.path.endswith('.ts'):
            if T0[0] is None: T0[0] = time.time()
            if time.time() - T0[0] < 25:
                data = open(self.path.lstrip('/'), 'rb').read(); self.send_response(200); self.send_header('Content-Length', str(len(data))); self.end_headers()
                try:
                    for i in range(0, len(data), 4000): self.wfile.write(data[i:i + 4000]); time.sleep(.06)
                except Exception: pass
                return
        super().do_GET()
    def log_message(self, *a): pass
class S(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True
S(('0.0.0.0', 8000), H).serve_forever()
