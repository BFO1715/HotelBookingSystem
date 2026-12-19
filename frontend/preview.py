"""Local ConFab preview for Codespaces. Room enquiries, authenticated reservations and history."""
import json
import math
from datetime import date
from http.client import HTTPException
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
    "/tests/layout.html": "text/html",
    "/js/booking.js": "text/javascript",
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

    def booking_auth(self):
        auth = self.headers.get("Authorization", "")
        if re.fullmatch(r"Bearer [A-Za-z0-9_-]+[.][A-Za-z0-9_-]+[.][A-Za-z0-9_-]+", auth):
            return auth
        return None

    def proxy(self, request):
        try:
            with build_opener(NoRedirect).open(request, timeout=15) as response:
                data = response.read(1024 * 1024)
                json.loads(data)
                status = response.status
        except HTTPError as exc:
            # Forward only the conflict detail needed to distinguish a taken room.
            status = exc.code if 400 <= exc.code < 600 else 502
            data = b'{}'
            if status == 409:
                try:
                    error = json.loads(exc.read(4096))
                    if isinstance(error, dict) and error.get("message") == "Room is already booked for the selected date":
                        data = json.dumps({"message": error["message"]}).encode()
                except (ValueError, OSError, HTTPException):
                    pass
            exc.close()
        except (URLError, OSError, ValueError, HTTPException):
            status, data = 502, b'{}'
        return self.reply(status, data, "application/json")

    def do_POST(self):
        if self.path != "/api/bookings":
            return self.reply(404, b'{}', 'application/json')
        auth = self.booking_auth()
        if not auth:
            return self.reply(401, b'{}', 'application/json')
        if self.headers.get_content_type() != 'application/json':
            return self.reply(415, b'{}', 'application/json')
        try:
            size = int(self.headers.get('Content-Length', '0'))
            if not 0 < size <= 2048 or self.headers.get('Transfer-Encoding'):
                raise ValueError
            payload = json.loads(self.rfile.read(size))
            if not isinstance(payload, dict) or set(payload) != {'roomId', 'bookingDate', 'quotedPrice'}:
                raise ValueError
            room, day, price = payload['roomId'], payload['bookingDate'], payload['quotedPrice']
            if type(room) is not int or room <= 0 or type(day) is not str or date.fromisoformat(day).isoformat() != day:
                raise ValueError
            if type(price) not in (int, float) or not math.isfinite(price) or price <= 0:
                raise ValueError
        except (ValueError, OverflowError, RecursionError):
            return self.reply(400, b'{}', 'application/json')
        # The deployed Booking Service validates the token, price, date and availability.
        return self.proxy(Request(BOOKING + "/api/bookings", method="POST",
                                  headers={"Authorization": auth, "Content-Type": "application/json"},
                                  data=json.dumps(payload, allow_nan=False).encode()))

    def do_GET(self):
        try:
            parsed = urlsplit(self.path)
        except ValueError:
            return self.send_error(400)
        path = "/index.html" if parsed.path == "/" else parsed.path
        url = public_url(path, parsed.query)
        if path == "/api/bookings" and not parsed.query:
            auth = self.booking_auth()
            if not auth:
                return self.reply(401, b'{}', 'application/json')
            url = Request(BOOKING + "/api/bookings", headers={"Authorization": auth})
        if url:
            return self.proxy(url)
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
