BEGIN;

CREATE TEMP TABLE room_seed (
    sort_order INTEGER PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE
) ON COMMIT DROP;

INSERT INTO room_seed (sort_order, name)
VALUES
(1, 'Edinburgh'),
(2, 'Glasgow'),
(3, 'Aberdeen'),
(4, 'Dundee'),
(5, 'Inverness'),
(6, 'Perth'),
(7, 'Stirling'),
(8, 'Dunfermline'),
(9, 'St Andrews'),
(10, 'Cupar'),
(11, 'Kirkcaldy'),
(12, 'Glenrothes'),
(13, 'Falkirk'),
(14, 'Livingston'),
(15, 'Paisley'),
(16, 'Ayr'),
(17, 'Kilmarnock'),
(18, 'Dumfries'),
(19, 'Galashiels'),
(20, 'Oban'),
(21, 'Fort William'),
(22, 'Elgin'),
(23, 'Peterhead'),
(24, 'Wick'),
(25, 'Thurso'),
(26, 'Aviemore'),
(27, 'Pitlochry'),
(28, 'Montrose'),
(29, 'Arbroath'),
(30, 'Forfar');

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
SELECT l.location_id, 25, 175.00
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
SET capacity = 25,
    base_price = 175.00
FROM locations l
JOIN room_seed s ON s.name = l.name
WHERE r.location_id = l.location_id
AND (
    r.capacity <> 25
    OR r.base_price <> 175.00
);

COMMIT;
