
-- Sample conference room data

INSERT INTO locations (name)
VALUES
    ('Edinburgh'),
    ('Glasgow'),
    ('Aberdeen'),
    ('Dundee'),
    ('Inverness')
ON CONFLICT (name) DO NOTHING;

INSERT INTO rooms (location_id, capacity, base_price)
SELECT location_id,
       CASE name
           WHEN 'Edinburgh' THEN 20
           WHEN 'Glasgow' THEN 30
           WHEN 'Aberdeen' THEN 15
           WHEN 'Dundee' THEN 25
           WHEN 'Inverness' THEN 10
       END,
       CASE name
           WHEN 'Edinburgh' THEN 150.00
           WHEN 'Glasgow' THEN 200.00
           WHEN 'Aberdeen' THEN 120.00
           WHEN 'Dundee' THEN 175.00
           WHEN 'Inverness' THEN 100.00
       END
FROM locations
WHERE name IN (
    'Edinburgh', 'Glasgow', 'Aberdeen',
    'Dundee', 'Inverness'
)
AND NOT EXISTS (
    SELECT 1 FROM rooms
    WHERE rooms.location_id = locations.location_id
);
