import csv
from pathlib import Path

# Scotland conference room locations
locations = [
    "Edinburgh",
    "Glasgow",
    "Aberdeen",
    "Dundee",
    "Inverness",
    "Perth",
    "Stirling",
    "Dunfermline",
    "St Andrews",
    "Cupar",
    "Kirkcaldy",
    "Glenrothes",
    "Falkirk",
    "Livingston",
    "Paisley",
    "Ayr",
    "Kilmarnock",
    "Dumfries",
    "Galashiels",
    "Oban",
    "Fort William",
    "Elgin",
    "Peterhead",
    "Wick",
    "Thurso",
    "Aviemore",
    "Pitlochry",
    "Montrose",
    "Arbroath",
    "Forfar"
]

# Standard conference room configuration
CAPACITY = 25
BASE_PRICE = 175.00

# Validate dataset
if len(locations) != 30:
    raise ValueError("Expected exactly 30 locations")

if len(set(locations)) != len(locations):
    raise ValueError("Duplicate locations detected")

# Output directory
database_dir = Path(__file__).resolve().parent.parent / "database"
database_dir.mkdir(exist_ok=True)

csv_file = database_dir / "rooms.csv"
sql_file = database_dir / "seed_rooms.sql"

# Generate CSV dataset
with csv_file.open("w", newline="", encoding="utf-8") as file:
    writer = csv.writer(file)

    writer.writerow(["location", "capacity", "base_price"])

    for location in locations:
        writer.writerow([
            location,
            CAPACITY,
            f"{BASE_PRICE:.2f}"
        ])

# Generate SQL values
values = []

for index, location in enumerate(locations, start=1):
    escaped_name = location.replace("'", "''")
    values.append(f"({index}, '{escaped_name}')")

location_values = ",\n".join(values)

# Generate PostgreSQL population script
sql = f"""BEGIN;

CREATE TEMP TABLE room_seed (
    sort_order INTEGER PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE
) ON COMMIT DROP;

INSERT INTO room_seed (sort_order, name)
VALUES
{location_values};

-- Insert missing locations
INSERT INTO locations (name)
SELECT s.name
FROM room_seed s
WHERE NOT EXISTS (
    SELECT 1 FROM locations l
    WHERE l.name = s.name
)
ORDER BY s.sort_order
ON CONFLICT (name) DO NOTHING;

-- Insert missing conference rooms
INSERT INTO rooms (location_id, capacity, base_price)
SELECT l.location_id, {CAPACITY}, {BASE_PRICE:.2f}
FROM locations l
JOIN room_seed s ON s.name = l.name
WHERE NOT EXISTS (
    SELECT 1 FROM rooms r
    WHERE r.location_id = l.location_id
)
ORDER BY s.sort_order
ON CONFLICT (location_id) DO NOTHING;

-- Standardise existing conference rooms
UPDATE rooms r
SET capacity = {CAPACITY},
    base_price = {BASE_PRICE:.2f}
FROM locations l
JOIN room_seed s ON s.name = l.name
WHERE r.location_id = l.location_id
AND (
    r.capacity <> {CAPACITY}
    OR r.base_price <> {BASE_PRICE:.2f}
);

COMMIT;
"""

sql_file.write_text(sql, encoding="utf-8")

# Display generation results
print("=" * 55)
print("CONFERENCE ROOM DATA GENERATION")
print("=" * 55)
print(f"Locations generated: {len(locations)}")
print(f"Rooms generated:     {len(locations)}")
print(f"Room capacity:       {CAPACITY}")
print(f"Base daily price:    £{BASE_PRICE:.2f}")
print(f"Duplicate locations: {len(locations) - len(set(locations))}")
print("=" * 55)
print(f"CSV created: {csv_file.name}")
print(f"SQL created: {sql_file.name}")
print("=" * 55)
print("Data generation completed successfully.")