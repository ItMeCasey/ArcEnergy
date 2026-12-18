"""Texture chooser: shows every candidate for each part, saves picks and redo notes to candidates/choices.json.
Run: python scripts/choose_site/server.py   (127.0.0.1:8791 only)"""
import json, os, re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "docs", "reference"))
CAND = os.path.join(ROOT, "candidates"); CH = os.path.join(CAND, "choices.json")
PLATE = os.path.join(ROOT, "textures", "plate.png")
PAGE = os.path.join(os.path.dirname(__file__), "index.html")

def parts():
    out = {}
    for f in sorted(os.listdir(CAND)):
        m = re.fullmatch(r"(.+)_(\d+)\.png", f)
        if m: out.setdefault(m.group(1), []).append(f)
    return out

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, code, body, ctype):
        self.send_response(code); self.send_header("Content-Type", ctype); self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store"); self.end_headers(); self.wfile.write(body)
    def do_GET(self):
        p = self.path.split("?")[0]
        if p == "/": return self.send(200, open(PAGE, "rb").read(), "text/html; charset=utf-8")
        if p == "/api/parts":
            ch = json.load(open(CH)) if os.path.exists(CH) else {}
            return self.send(200, json.dumps({"parts": parts(), "choices": ch}).encode(), "application/json")
        if p == "/plate.png": return self.send(200, open(PLATE, "rb").read(), "image/png")
        m = re.fullmatch(r"/img/([\w\-]+\.png)", p)
        if m and os.path.exists(os.path.join(CAND, m.group(1))):
            return self.send(200, open(os.path.join(CAND, m.group(1)), "rb").read(), "image/png")
        self.send(404, b"not found", "text/plain")
    def do_POST(self):
        if self.path != "/api/save": return self.send(404, b"", "text/plain")
        data = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        json.dump(data, open(CH, "w"), indent=1)
        self.send(200, b"{}", "application/json")

if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 8791), H).serve_forever()
