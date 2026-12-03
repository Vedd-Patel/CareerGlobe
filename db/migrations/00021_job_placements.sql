-- +goose Up
-- Where each open job is drawn on the map, in one place so the globe, the company page and the
-- counts agree. A job sits at:
--   1. the company's office in the job's city, else
--   2. its office in the job's state (the state's headquarters; a state-only posting), else
--   3. the company's headquarters (no city or state, a city with no office, or overseas).
-- A remote job always sits at the headquarters. A job in several cities has a row for each place.
CREATE VIEW job_placements AS
SELECT DISTINCT jc.job_id, jc.company_id,
       COALESCE(CASE WHEN jc.remote THEN hq.id END, here.id, in_state.id, hq.id) AS location_id
FROM (
    SELECT j.id AS job_id, j.company_id, j.work_mode = 'remote' AS remote, c AS city
    FROM jobs j
    CROSS JOIN LATERAL unnest(CASE WHEN cardinality(j.cities) = 0 THEN ARRAY[NULL]::text[] ELSE j.cities END) AS c
    WHERE j.status = 'open'
) jc
LEFT JOIN LATERAL (SELECT l.id FROM company_locations l
                   WHERE l.company_id = jc.company_id AND l.geo IS NOT NULL AND lower(l.city) = lower(jc.city)
                   ORDER BY l.id LIMIT 1) here ON true
LEFT JOIN LATERAL (SELECT l.id FROM company_locations l
                   WHERE l.company_id = jc.company_id AND l.geo IS NOT NULL AND lower(l.state) = lower(jc.city)
                   ORDER BY l.is_hq DESC, l.id LIMIT 1) in_state ON true
LEFT JOIN LATERAL (SELECT l.id FROM company_locations l
                   WHERE l.company_id = jc.company_id AND l.geo IS NOT NULL AND l.is_hq
                   ORDER BY l.id LIMIT 1) hq ON true;

-- +goose Down
DROP VIEW job_placements;
