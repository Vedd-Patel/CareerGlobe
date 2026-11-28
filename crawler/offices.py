"""Office addresses per company and city, from seeds/offices.csv and seeds/landmarks.csv.

    python offices.py            # apply both files to the database
    python offices.py --check    # validate the files without touching the database

The addresses were found by hand from public pages and every row cites its source. A row moves the
matching company location (or a new one) to the office:
  lat/lon given          -> pin at the building, precision "office"
  place in landmarks.csv -> pin at that tech park, precision "area"
  neither                -> pin stays at the city centre, precision "city"; only the address is shown
Coordinates must be inside India and within MAX_KM of the city's centre, which catches typos.
"""

import argparse
import asyncio
import csv
import logging
import math
import sys
from dataclasses import dataclass
from pathlib import Path

import config
import geocode

log = logging.getLogger(__name__)
OFFICES = config.REPO_ROOT / "seeds" / "offices.csv"
LANDMARKS = config.REPO_ROOT / "seeds" / "landmarks.csv"
MAX_KM = 60.0  # an office further than this from its city's centre is almost certainly a typo


@dataclass
class Landmark:
    name: str
    city: str
    lat: float
    lon: float
    source: str


@dataclass
class Office:
    company: str
    city: str
    address: str | None
    place: str | None
    lat: float | None
    lon: float | None
    precision: str
    source: str


def _rows(path: Path):
    with path.open(newline="", encoding="utf-8") as f:
        yield from enumerate(csv.DictReader(line for line in f if not line.startswith("#")), start=2)


def km(a: tuple[float, float], b: tuple[float, float]) -> float:
    (la1, lo1), (la2, lo2) = a, b
    p = math.pi / 180
    h = math.sin((la2 - la1) * p / 2) ** 2 + math.cos(la1 * p) * math.cos(la2 * p) * math.sin((lo2 - lo1) * p / 2) ** 2
    return 12742 * math.asin(math.sqrt(h))


def _coords(raw_lat: str, raw_lon: str) -> tuple[float, float] | None:
    if not raw_lat.strip() and not raw_lon.strip():
        return None
    lat, lon = float(raw_lat), float(raw_lon)
    if not (6.0 <= lat <= 38.0 and 67.0 <= lon <= 98.0):
        raise ValueError(f"{lat},{lon} is outside India")
    return lat, lon


def _near_city(cities: dict, city: str, pos: tuple[float, float]) -> None:
    centre = geocode.lookup(cities, city)
    if centre and km(centre, pos) > MAX_KM:
        raise ValueError(f"{pos[0]},{pos[1]} is {km(centre, pos):.0f} km from {city}'s centre")


def read_landmarks(path: Path = LANDMARKS, cities: dict | None = None) -> tuple[dict[str, Landmark], list[str]]:
    cities = cities if cities is not None else geocode.load()
    out, errors = {}, []
    for n, r in _rows(path):
        name, city, source = (r.get("name") or "").strip(), (r.get("city") or "").strip(), (r.get("source") or "").strip()
        try:
            if not name or not city or not source:
                raise ValueError("name, city and source are required")
            pos = _coords(r.get("lat") or "", r.get("lon") or "")
            if pos is None:
                raise ValueError("lat and lon are required")
            _near_city(cities, city, pos)
            if name.lower() in out:
                raise ValueError(f"duplicate landmark {name!r}")
            out[name.lower()] = Landmark(name, city, pos[0], pos[1], source)
        except ValueError as e:
            errors.append(f"landmarks.csv line {n}: {e}")
    return out, errors


def read_offices(path: Path = OFFICES, landmarks: dict[str, Landmark] | None = None,
                 cities: dict | None = None, companies: set[str] | None = None) -> tuple[list[Office], list[str]]:
    cities = cities if cities is not None else geocode.load()
    landmarks = landmarks or {}
    out, errors, seen = [], [], set()
    for n, r in _rows(path):
        company, city = (r.get("company") or "").strip(), (r.get("city") or "").strip()
        address, place = (r.get("address") or "").strip()[:300] or None, (r.get("place") or "").strip() or None
        source = (r.get("source") or "").strip()
        try:
            if not company or not city:
                raise ValueError("company and city are required")
            if not source.startswith(("http://", "https://")):
                raise ValueError("source must be the URL the address came from")
            if companies is not None and company.lower() not in companies:
                raise ValueError(f"company {company!r} is not in seeds/companies.csv")
            if geocode.lookup(cities, city) is None:
                raise ValueError(f"city {city!r} is not in seeds/india_cities.csv")
            key = (company.lower(), city.lower())
            if key in seen:
                raise ValueError(f"second office for {company} in {city}; keep one per city")
            seen.add(key)
            pos = _coords(r.get("lat") or "", r.get("lon") or "")
            lm = landmarks.get(place.lower()) if place else None
            if place and lm is None:
                raise ValueError(f"place {place!r} is not in seeds/landmarks.csv")
            if pos:
                _near_city(cities, city, pos)
                precision = "office"
            elif lm:
                pos, precision = (lm.lat, lm.lon), "area"
            else:
                precision = "city"
            if precision == "city" and not address:
                raise ValueError("a row needs an address, a place or coordinates")
            out.append(Office(company, city, address, lm.name if lm else place, pos[0] if pos else None,
                              pos[1] if pos else None, precision, source))
        except ValueError as e:
            errors.append(f"offices.csv line {n}: {e}")
    return out, errors


async def apply(conn, offices: list[Office]) -> int:
    """Move each company's location in that city to its office. Returns the number of rows changed."""
    changed = 0
    async with conn.transaction():
        for o in offices:
            cur = await conn.execute("SELECT id FROM companies WHERE lower(name) = lower(%s)", (o.company,))
            row = await cur.fetchone()
            if row is None:
                log.warning("office for unknown company %r skipped (load the seeds first)", o.company)
                continue
            company_id = row[0]
            await conn.execute(
                """INSERT INTO company_locations (company_id, city, is_hq)
                   SELECT %(c)s, %(city)s, false
                   WHERE NOT EXISTS (SELECT 1 FROM company_locations WHERE company_id = %(c)s AND lower(city) = lower(%(city)s))""",
                {"c": company_id, "city": o.city},
            )
            # An exact office position (from the seed file or a cited source) is never replaced by a
            # coarser one; the address is only filled in when that office has none yet.
            if o.lat is not None:
                res = await conn.execute(
                    """UPDATE company_locations
                       SET address = CASE WHEN geo_precision = 'office' AND %(prec)s <> 'office' THEN COALESCE(address, %(addr)s) ELSE %(addr)s END,
                           place_name = %(place)s, address_source = %(src)s,
                           geo = CASE WHEN geo_precision = 'office' AND %(prec)s <> 'office' THEN geo
                                      ELSE ST_SetSRID(ST_MakePoint(%(lon)s, %(lat)s), 4326)::geography END,
                           geo_approximate = CASE WHEN geo_precision = 'office' AND %(prec)s <> 'office' THEN geo_approximate
                                                  ELSE %(prec)s <> 'office' END,
                           geo_precision = CASE WHEN geo_precision = 'office' AND %(prec)s <> 'office' THEN 'office' ELSE %(prec)s END
                       WHERE company_id = %(c)s AND lower(city) = lower(%(city)s)""",
                    {"addr": o.address, "place": o.place, "src": o.source, "prec": o.precision, "lon": o.lon, "lat": o.lat,
                     "c": company_id, "city": o.city},
                )
            else:
                res = await conn.execute(
                    """UPDATE company_locations
                       SET address = CASE WHEN geo_precision = 'office' THEN COALESCE(address, %s) ELSE %s END,
                           place_name = %s, address_source = %s
                       WHERE company_id = %s AND lower(city) = lower(%s)""",
                    (o.address, o.address, o.place, o.source, company_id, o.city),
                )
            changed += res.rowcount
    return changed


def check(companies_csv: Path | None = None) -> tuple[list[Office], list[str]]:
    cities = geocode.load()
    names = None
    if companies_csv and companies_csv.exists():
        with companies_csv.open(newline="", encoding="utf-8") as f:
            names = {(r.get("name") or "").strip().lower() for r in csv.DictReader(f)}
    landmarks, errors = read_landmarks(cities=cities)
    offices, more = read_offices(landmarks=landmarks, cities=cities, companies=names)
    return offices, errors + more


async def main(argv=None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--check", action="store_true", help="validate the files only")
    args = p.parse_args(argv)
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    offices, errors = check(config.REPO_ROOT / "seeds" / "companies.csv")
    for e in errors:
        log.error(e)
    counts = {k: sum(1 for o in offices if o.precision == k) for k in ("office", "area", "city")}
    log.info("%d offices: %d at the building, %d at a tech park, %d with an address only",
             len(offices), counts["office"], counts["area"], counts["city"])
    if errors:
        return 1
    if args.check:
        return 0
    settings = config.load()
    import store
    conn = await store.connect(settings.database_url)
    async with conn:
        n = await apply(conn, offices)
    log.info("%d company locations updated", n)
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
