-- Keep V2-V4 unchanged: Flyway may already have applied and checksummed them.
-- V4 needs the original Russian hub names when migrating legacy deliveries.
-- This migration makes stored cities match CityCode and @Enumerated(STRING).
CREATE TEMP TABLE migration_city_codes (
    source_city TEXT PRIMARY KEY,
    code VARCHAR(120) NOT NULL
) ON COMMIT DROP;

INSERT INTO migration_city_codes (source_city, code) VALUES
    ('москва', 'MOSCOW'),
    ('moscow', 'MOSCOW'),
    ('самара', 'SAMARA'),
    ('samara', 'SAMARA'),
    ('санкт-петербург', 'SAINT_PETERSBURG'),
    ('saint_petersburg', 'SAINT_PETERSBURG'),
    ('екатеринбург', 'YEKATERINBURG'),
    ('yekaterinburg', 'YEKATERINBURG'),
    ('казань', 'KAZAN'),
    ('kazan', 'KAZAN'),
    ('владивосток', 'VLADIVOSTOK'),
    ('vladivostok', 'VLADIVOSTOK');

-- Do not guess a CityCode for an unknown legacy seller or recipient city.
-- PostgreSQL/Flyway rolls the migration back, leaving those values unchanged.
DO $$
DECLARE
    unsupported_city TEXT;
BEGIN
    SELECT existing.city INTO unsupported_city
    FROM (
        SELECT city FROM hubs
        UNION ALL SELECT pickup_city AS city FROM deliveries
        UNION ALL SELECT delivery_city AS city FROM deliveries
    ) AS existing
    LEFT JOIN migration_city_codes AS mapping
        ON mapping.source_city = replace(lower(btrim(existing.city)), 'ё', 'е')
    WHERE mapping.code IS NULL
    LIMIT 1;

    IF unsupported_city IS NOT NULL THEN
        RAISE EXCEPTION
            'V5 cannot convert city "%" to CityCode; review legacy data before migration',
            unsupported_city;
    END IF;
END $$;

-- The V2 constraint expects the Russian word "москва"; replace it before updating.
ALTER TABLE hubs DROP CONSTRAINT chk_hubs_type_city;

UPDATE hubs AS h
SET city = mapping.code
FROM migration_city_codes AS mapping
WHERE mapping.source_city = replace(lower(btrim(h.city)), 'ё', 'е')
  AND h.city IS DISTINCT FROM mapping.code;

UPDATE deliveries AS d
SET pickup_city = mapping.code
FROM migration_city_codes AS mapping
WHERE mapping.source_city = replace(lower(btrim(d.pickup_city)), 'ё', 'е')
  AND d.pickup_city IS DISTINCT FROM mapping.code;

UPDATE deliveries AS d
SET delivery_city = mapping.code
FROM migration_city_codes AS mapping
WHERE mapping.source_city = replace(lower(btrim(d.delivery_city)), 'ё', 'е')
  AND d.delivery_city IS DISTINCT FROM mapping.code;

ALTER TABLE hubs
    ADD CONSTRAINT chk_hubs_city_code CHECK (city IN (
        'MOSCOW', 'SAMARA', 'SAINT_PETERSBURG',
        'YEKATERINBURG', 'KAZAN', 'VLADIVOSTOK'
    )),
    ADD CONSTRAINT chk_hubs_type_city CHECK (
        (type = 'MAIN_MOSCOW' AND city = 'MOSCOW')
        OR
        (type = 'REGIONAL' AND city <> 'MOSCOW')
    );

ALTER TABLE deliveries
    ADD CONSTRAINT chk_deliveries_pickup_city_code CHECK (pickup_city IN (
        'MOSCOW', 'SAMARA', 'SAINT_PETERSBURG',
        'YEKATERINBURG', 'KAZAN', 'VLADIVOSTOK'
    )),
    ADD CONSTRAINT chk_deliveries_delivery_city_code CHECK (delivery_city IN (
        'MOSCOW', 'SAMARA', 'SAINT_PETERSBURG',
        'YEKATERINBURG', 'KAZAN', 'VLADIVOSTOK'
    ));