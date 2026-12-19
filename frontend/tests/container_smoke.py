"""Read-only checks for the running ConFab Docker image on the Codespaces loopback."""
import argparse
from datetime import datetime, timedelta
from decimal import Decimal
from http.client import HTTPConnection, HTTPException
import json
from pathlib import Path
import re
import sys
import time
from zoneinfo import ZoneInfo

ROOT = Path(__file__).resolve().parents[1]


def require(ok, message):
    if not ok:
        raise ValueError(message)


def get(path, expected=200, *, head=False):
    connection = HTTPConnection("127.0.0.1", PORT, timeout=24)
    try:
        connection.request("HEAD" if head else "GET", path)
        response = connection.getresponse()
        data = response.read()
        require(response.status == expected, f"{path} expected HTTP {expected}, got {response.status}")
        return data, response.headers
    finally:
        connection.close()


def check_site():
    for attempt in range(20):
        try:
            data, _ = get("/health")
            break
        except (ConnectionError, HTTPException):
            if attempt == 19:
                raise
            time.sleep(0.25)
    require(data.strip() == b"ok", "Unexpected health response")
    print("PASS  Nginx health endpoint")

    paths = ["index.html", "css/styles.css", "js/app.js", "js/api.js",
             "js/booking.js", "js/account.js", "js/auth.js"]
    for name in paths:
        data, headers = get("/" if name == "index.html" else "/" + name)
        require(data == (ROOT / name).read_bytes(), name + " differs from the current frontend")
        media = headers.get_content_type()
        expected = {".html": {"text/html"}, ".css": {"text/css"},
                    ".js": {"text/javascript", "application/javascript"}}
        require(media in expected[Path(name).suffix], f"{name} served as {media}")
        require(headers.get("X-Content-Type-Options") == "nosniff", "Missing nosniff header")
    print("PASS  Current HTML, stylesheet and five JavaScript modules")

    app = (ROOT / "js/app.js").read_text(encoding="utf-8")
    locations = app.split("const locations = [", 1)[1].split("];", 1)[0]
    maps = {city.lower().replace(" ", "-") for city in re.findall(r"'([^']+)'", locations)}
    require(len(maps) == 30, "Expected 30 distinct location names")
    for name in sorted(maps | {"confab-hero"}):
        _, headers = get(f"/images/{name}.png", head=True)
        require(headers.get_content_type() == "image/png" and int(headers.get("Content-Length", 0)) > 0,
                f"Missing or empty PNG for {name}")
    print("PASS  Hero and 30 location image responses")

    for path in ("/preview.py", "/tests/layout.html", "/tests/container_smoke.py",
                 "/nginx.conf", "/.env", "/Dockerfile", "/api/unknown"):
        get(path, 404)
    print("PASS  Development files and unrecognised routes excluded")
    get("/api/bookings", 401)
    get("/api/bookings/quote?roomId=4", 400)
    get("/api/bookings/availability?date=2027-01-16&roomId=4&roomId=4", 400)
    print("PASS  Anonymous history and malformed search requests rejected")


def api(path):
    return json.loads(get(path)[0], parse_float=Decimal)


def check_services():
    rooms = api("/api/rooms")
    require(isinstance(rooms, list), "Room Search did not return a list")
    room = next((r for r in rooms if r.get("location", {}).get("name") == "Dundee"), None)
    require(room and room.get("roomId") == 4, "Dundee room 4 not found")
    print("PASS  Room Search via Nginx (Dundee room 4)")
    today = datetime.now(ZoneInfo("Europe/London")).date()
    for offset in range(1, 8):
        day = (today + timedelta(days=offset)).isoformat()
        query = f"?roomId=4&date={day}"
        result = api("/api/bookings/availability" + query)
        require(result.get("roomId") == 4 and result.get("bookingDate") == day
                and type(result.get("available")) is bool, "Unexpected availability response")
        if result["available"]:
            break
    else:
        raise ValueError("No available Dundee date in the next week to check a quote")
    print("PASS  Booking availability via Nginx for", day)
    quote = api("/api/bookings/quote" + query)
    require(quote.get("roomId") == 4 and quote.get("bookingDate") == day
            and quote.get("location") == "Dundee", "Mismatched quote")
    temp = quote.get("forecastTemperature")
    require(type(temp) is int, "Missing forecast temperature")
    difference = abs(20 - temp)
    rate = next((pct for maximum, pct in [(2, 0), (5, 10), (10, 20), (20, 30)]
                 if difference <= maximum), 50)
    total = Decimal("175.00") * (100 + rate) / 100
    require(quote.get("basePrice") == 175 and quote.get("surchargePercentage") == rate
            and quote.get("finalPrice") == total, "Unexpected Dundee price or surcharge")
    print(f"PASS  Dundee forecast {temp}°C, surcharge {rate}%, total £{total:.2f}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=5501)
    parser.add_argument("--live", action="store_true", help="also check public AWS reads via Nginx")
    args = parser.parse_args()
    PORT = args.port
    try:
        check_site()
        if args.live:
            check_services()
    except (OSError, HTTPException, ValueError, KeyError, TypeError, IndexError, AttributeError) as error:
        sys.exit(f"FAIL  {error}")
    print("All requested checks passed. No bookings submitted.")
