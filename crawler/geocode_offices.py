"""Look up latitude and longitude for the addresses in seeds/offices.csv. You run this, not the nightly crawl.

    python geocode_offices.py --provider nominatim --contact you@example.com     # free, 1 request a second
    python geocode_offices.py --provider google --key-env GOOGLE_GEOCODING_KEY    # paid, your own key
    python geocode_offices.py --provider mapbox --key-env MAPBOX_TOKEN            # paid, your own token

It reads every office that has an address but no lat/lon and writes seeds/offices_geocoded.csv with
what each provider answered and how far it is from the city centre. Nothing is applied automatically:
open the file, delete the rows you do not trust, then copy the rest into seeds/offices.csv (fill lat and
lon) and run `python offices.py`.

Use a geocoder whose terms allow it. Nominatim's policy allows light, identified use (one request a
second, a real contact address, results cached) and not bulk jobs, so run it in small batches
(--limit 100) or use a provider you have an account with. Keys come from the environment, never a file.
"""

import argparse
import csv
import logging
import os
import sys
import time
from pathlib import Path
from urllib.parse import quote

import httpx

import config
import geocode
from offices import MAX_KM, OFFICES, km

log = logging.getLogger(__name__)
OUT = config.REPO_ROOT / "seeds" / "offices_geocoded.csv"
FIELDS = ["company", "city", "address", "lat", "lon", "provider", "matched", "km_from_city", "verdict"]


def query_for(address: str, city: str) -> str:
    """The address as a search string, with the city and country added when the address lacks them."""
    q = address.strip().rstrip(",")
    if city.lower() not in q.lower():
        q += f", {city}"
    return q + ", India"


def nominatim(client: httpx.Client, q: str, contact: str) -> tuple[float, float, str] | None:
    r = client.get("https://nominatim.openstreetmap.org/search",
                   params={"q": q, "format": "jsonv2", "limit": 1, "countrycodes": "in"},
                   headers={"User-Agent": f"CareerGlobe-office-geocoder ({contact})"})
    r.raise_for_status()
    hit = (r.json() or [None])[0]
    return (float(hit["lat"]), float(hit["lon"]), hit.get("display_name", "")) if hit else None


def google(client: httpx.Client, q: str, key: str) -> tuple[float, float, str] | None:
    r = client.get("https://maps.googleapis.com/maps/api/geocode/json", params={"address": q, "region": "in", "key": key})
    r.raise_for_status()
    res = (r.json().get("results") or [None])[0]
    if not res:
        return None
    loc = res["geometry"]["location"]
    return loc["lat"], loc["lng"], res.get("formatted_address", "")


def mapbox(client: httpx.Client, q: str, token: str) -> tuple[float, float, str] | None:
    r = client.get("https://api.mapbox.com/geocoding/v5/mapbox.places/" + quote(q, safe="") + ".json",
                   params={"country": "in", "limit": 1, "access_token": token})
    r.raise_for_status()
    f = (r.json().get("features") or [None])[0]
    return (f["center"][1], f["center"][0], f.get("place_name", "")) if f else None


def verdict(distance: float | None) -> str:
    if distance is None:
        return "no match"
    return "ok" if distance <= MAX_KM else f"too far from the city ({distance:.0f} km): check"


def todo(path: Path = OFFICES) -> list[dict]:
    with path.open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(line for line in f if not line.startswith("#")))
    return [r for r in rows if (r.get("address") or "").strip() and not (r.get("lat") or "").strip()]


def run(rows: list[dict], lookup, cities: dict, pause: float = 1.0, provider: str = "") -> list[dict]:
    out = []
    for r in rows:
        try:
            hit = lookup(query_for(r["address"], r["city"]))
        except httpx.HTTPError as e:
            log.warning("%s / %s: %s", r["company"], r["city"], e)
            hit = None
        centre = geocode.lookup(cities, r["city"])
        d = km(centre, (hit[0], hit[1])) if hit and centre else None
        out.append({"company": r["company"], "city": r["city"], "address": r["address"],
                    "lat": f"{hit[0]:.6f}" if hit else "", "lon": f"{hit[1]:.6f}" if hit else "",
                    "provider": provider, "matched": hit[2] if hit else "",
                    "km_from_city": f"{d:.1f}" if d is not None else "", "verdict": verdict(d)})
        time.sleep(pause)
    return out


def main(argv=None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--provider", choices=["nominatim", "google", "mapbox"], required=True)
    p.add_argument("--contact", help="your email, sent to Nominatim as required by its policy")
    p.add_argument("--key-env", help="name of the environment variable holding the Google key or Mapbox token")
    p.add_argument("--limit", type=int, default=100, help="most offices to look up in one run (default 100)")
    args = p.parse_args(argv)
    logging.basicConfig(level=logging.INFO, format="%(message)s")

    rows = todo()[: args.limit]
    if not rows:
        log.info("every office with an address already has coordinates")
        return 0
    client = httpx.Client(timeout=20)
    if args.provider == "nominatim":
        if not args.contact:
            p.error("--contact is required for nominatim (its usage policy asks for a real address)")
        lookup, pause = (lambda q: nominatim(client, q, args.contact)), 1.1
    else:
        key = os.environ.get(args.key_env or "")
        if not key:
            p.error(f"set the environment variable named by --key-env ({args.key_env}) to your key")
        fn = google if args.provider == "google" else mapbox
        lookup, pause = (lambda q: fn(client, q, key)), 0.1
    results = run(rows, lookup, geocode.load(), pause, args.provider)
    with OUT.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, FIELDS)
        w.writeheader()
        w.writerows(results)
    ok = sum(1 for r in results if r["verdict"] == "ok")
    log.info("%d offices looked up, %d plausible; review %s before copying lat/lon into seeds/offices.csv", len(results), ok, OUT)
    return 0


if __name__ == "__main__":
    sys.exit(main())
