import hashlib, threading, time, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
SIZE = 24*1024*1024
DATA = bytes((i*31+7) % 251 for i in range(SIZE))
SHA = hashlib.sha256(DATA).hexdigest().upper()
counts = {}
class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self,*a): pass
    def do_GET(self):
        path, _, q = self.path.partition("?")
        counts[path] = counts.get(path,0)+1
        n = counts[path]
        if path == "/sha": 
            b=SHA.encode(); self.send_response(200); self.send_header("Content-Length",str(len(b))); self.end_headers(); self.wfile.write(b); return
        if path == "/expire" and "token=fresh" not in q:
            self.send_response(403); self.send_header("Content-Length","0"); self.end_headers(); return
        rng = self.headers.get("Range")
        start = 0
        status = 200
        if rng and path != "/norange":
            start = int(rng.split("=")[1].split("-")[0]); status = 206
        body = DATA[start:]
        self.send_response(status)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("ETag", '"abc123"')
        if status == 206: self.send_header("Content-Range", f"bytes {start}-{SIZE-1}/{SIZE}")
        self.end_headers()
        chunk = 256*1024; sent = 0
        try:
            while sent < len(body):
                if path == "/flaky" and n == 1 and sent >= 9*1024*1024:
                    self.connection.close(); return
                if path == "/stall" and n == 1 and sent >= 3*1024*1024:
                    time.sleep(8); return
                self.wfile.write(body[sent:sent+chunk]); sent += chunk
                if path == "/slow": time.sleep(0.05)
        except Exception: pass
ThreadingHTTPServer(("127.0.0.1", 8765), H).serve_forever()
