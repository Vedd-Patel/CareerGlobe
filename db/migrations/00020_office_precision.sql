-- +goose Up
-- How exactly a location's pin is placed, so the apps never show an approximate pin as an office:
--   office  the building itself (coordinates from a cited source)
--   area    the tech park or locality the office is in (seeds/landmarks.csv)
--   city    the city centre (no address found)
-- place_name is the tech park or building ("Embassy Tech Village") and address_source the page the
-- address came from (seeds/offices.csv).
ALTER TABLE company_locations
    ADD COLUMN geo_precision text NOT NULL DEFAULT 'city' CHECK (geo_precision IN ('office', 'area', 'city')),
    ADD COLUMN place_name text,
    ADD COLUMN address_source text;
UPDATE company_locations SET geo_precision = 'office' WHERE geo IS NOT NULL AND NOT geo_approximate;

-- +goose Down
ALTER TABLE company_locations DROP COLUMN geo_precision, DROP COLUMN place_name, DROP COLUMN address_source;
