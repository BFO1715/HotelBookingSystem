"""Local ConFab preview for Codespaces. Read-only enquiries and authenticated booking history."""
import json
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import parse_qs, urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener

ROOT = Path(__file__).resolve().parent
ROOMS = "https://ro-2e899ff193b64a20995e1f2678535be8.ecs.eu-north-1.on.aws"
BOOKING = "https://bo-f78b04eab6784e79a3ccb30df1b7313d.ecs.eu-north-1.on.aws"
ASSETS = {
    "/index.html": "text/html", "/css/styles.css": "text/css",
    "/js/app.js": "text/javascript", "/js/api.js": "text/javascript",
    "/js/auth.js": "text/javascript", "/js/account.js": "text/javascript",
}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def public_url(path, query):
    if path == "/api/rooms" and not query:
        return ROOMS + path
    if path not in ("/api/bookings/availability", "/api/bookings/quote"):
        return None
    values = parse_qs(query, keep_blank_values=True)
    if set(values) != {"roomId", "date"} or any(len(v) != 1 for v in values.values()):
        return None
    if not re.fullmatch(r"[1-9][0-9]{0,8}", values["roomId"][0]):
        return None
    if not re.fullmatch(r"[0-9]{4}-[0-9]{2}-[0-9]{2}", values["date"][0]):
        return None
    return BOOKING + path + "?" + urlencode(values, doseq=True)


class Handler(BaseHTTPRequestHandler):
    def reply(self, code, data, content_type):
        self.send_response(code)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        try:
            parsed = urlsplit(self.path)
        except ValueError:
            return self.send_error(400)
        path = "/index.html" if parsed.path == "/" else parsed.path
        url = public_url(path, parsed.query)
        if path == "/api/bookings" and not parsed.query:
            # Only pass a Cognito access token to the fixed history endpoint.
            auth = self.headers.get("Authorization", "")
            if not re.fullmatch(r"Bearer [A-Za-z0-9_-]+[.][A-Za-z0-9_-]+[.][A-Za-z0-9_-]+", auth):
                return self.reply(401, b'{}', 'application/json')
            url = Request(BOOKING + "/api/bookings", headers={"Authorization": auth})
        if url:
            try:
                with build_opener(NoRedirect).open(url, timeout=10) as response:
                    data = response.read(1024 * 1024)
                    json.loads(data)
            except HTTPError as exc:
                return self.reply(exc.code if exc.code >= 400 else 502, b'{}', 'application/json')
            except (URLError, OSError, ValueError):
                return self.reply(502, b'{}', 'application/json')
            return self.reply(200, data, "application/json")
        kind = ASSETS.get(path)
        if re.fullmatch(r"/images/[a-z0-9-]+[.]png", path):
            kind = "image/png"
        asset = (ROOT / path.lstrip("/")).resolve()
        if not kind or ROOT not in asset.parents or not asset.is_file():
            return self.send_error(404)
        self.reply(200, asset.read_bytes(), kind)


if __name__ == "__main__":
    print("ConFab preview on http://127.0.0.1:5500   Press Ctrl+C to stop.", flush=True)
    ThreadingHTTPServer(("127.0.0.1", 5500), Handler).serve_forever()
