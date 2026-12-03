"""End to end against the local Postgres (docker compose up -d db).

Creates a throwaway database `careerglobe_test`, applies db/migrations, then
runs real crawls night after night against fake ATS servers. Skipped when
DATABASE_URL is unset or the database is not reachable.
"""

import hashlib
import json
import os
from pathlib import Path

import httpx
import psycopg
import pytest
from psycopg.conninfo import make_conninfo

import config
import crawl
import seeds
import store
from fetcher import PoliteClient

pytestmark = pytest.mark.anyio
MIGRATIONS = config.REPO_ROOT / "db" / "migrations"
TEST_DB = "careerglobe_test"


def _base_url():
    from dotenv import load_dotenv

    load_dotenv(config.REPO_ROOT / ".env", override=False)
    return os.environ.get("DATABASE_URL")


def _up_sql(path: Path) -> str:
    text = path.read_text()
    return text.split("-- +goose Up", 1)[1].split("-- +goose Down", 1)[0]


@pytest.fixture
async def db():
    base = _base_url()
    if not base:
        pytest.skip("DATABASE_URL not set")
    try:
        admin = await psycopg.AsyncConnection.connect(base, autocommit=True, connect_timeout=3)
    except psycopg.OperationalError:
        pytest.skip("local Postgres not reachable (docker compose up -d db)")
    async with admin:
        await admin.execute(f"DROP DATABASE IF EXISTS {TEST_DB} WITH (FORCE)")
        await admin.execute(f"CREATE DATABASE {TEST_DB}")
    url = make_conninfo(base, dbname=TEST_DB)
    conn = await store.connect(url)
    for f in sorted(MIGRATIONS.glob("*.sql")):
        await conn.execute(_up_sql(f))
    yield conn
    await conn.close()


class FakeATS:
    """Greenhouse board for "acme" (with ETags) and a Lever board for "down" that is broken."""

    def __init__(self):
        self.jobs = [f"{i}" for i in range(10)]
        self.lever_status = 503

    def body(self):
        return json.dumps({"jobs": [
            {"id": int(i), "title": f"Engineer {i}", "absolute_url": f"https://job-boards.greenhouse.io/acme/jobs/{i}",
             "location": {"name": "Bengaluru, India"}, "first_published": "2026-10-01T10:00:00+05:30",
             "content": "&lt;p&gt;Build things&lt;/p&gt;"}
            for i in self.jobs]}).encode()

    def __call__(self, request: httpx.Request) -> httpx.Response:
        if request.url.path == "/robots.txt":
            return httpx.Response(404)
        if request.url.host == "api.lever.co":
            return httpx.Response(self.lever_status, json=[])
        body = self.body()
        etag = '"' + hashlib.md5(body).hexdigest() + '"'
        if request.headers.get("If-None-Match") == etag:
            return httpx.Response(304, headers={"ETag": etag})
        return httpx.Response(200, content=body, headers={"ETag": etag, "Content-Type": "application/json"})


SEEDS = """name,website,careers_url,city,state,type,ats,note
Acme,https://acme.example,https://boards.greenhouse.io/acme,Bengaluru,Karnataka,product,,
Down Corp,https://down.example,https://jobs.lever.co/down,Pune,Maharashtra,service,,
"""


@pytest.fixture
def env(tmp_path):
    path = tmp_path / "companies.csv"
    path.write_text(SEEDS)
    settings = config.Settings(database_url=None, user_agent="CareerGlobeBot/test", min_gap_seconds=0,
                               max_gap_seconds=0, max_hosts_in_flight=8, stop_at_ist="05:30")
    return path, settings, FakeATS()


async def night(conn, settings, ats, only=None):
    """One full run (or an --only run when `only` is given)."""
    run = None if only else await store.start_run(conn)
    sources = await store.sources(conn, only=only)
    async with PoliteClient("CareerGlobeBot/test", "CareerGlobeBot", 0, 0, backoff=0,
                            transport=httpx.MockTransport(ats)) as client:
        tally = await crawl.crawl(conn, client, settings, run, sources, deadline=None)
    if run:
        await store.finish_run(conn, run)
    return tally


async def jobs(conn):
    cur = await conn.execute("SELECT source_job_id, status, missed_runs, closed_at IS NOT NULL FROM jobs ORDER BY id")
    return {r[0]: r[1:] for r in await cur.fetchall()}


async def source(conn, company):
    cur = await conn.execute(
        """SELECT s.status, s.fail_count, s.etag IS NOT NULL, s.last_error
           FROM careers_sources s JOIN companies c ON c.id = s.company_id WHERE c.name = %s""", (company,))
    return await cur.fetchone()


async def test_seeds_load_companies_locations_and_detect_ats(db, env):
    path, _, _ = env
    assert await seeds.load(db, path) == 2
    assert await seeds.load(db, path) == 2  # idempotent
    cur = await db.execute(
        """SELECT c.name, c.slug, c.type, s.ats_type, s.ats_slug, l.city, l.is_hq
           FROM companies c JOIN careers_sources s ON s.company_id = c.id
           JOIN company_locations l ON l.company_id = c.id ORDER BY c.name""")
    assert await cur.fetchall() == [
        ("Acme", "acme", "product", "greenhouse", "acme", "Bengaluru", True),
        ("Down Corp", "down-corp", "service", "lever", "down", "Pune", True),
    ]


async def test_nights_end_to_end(db, env, tmp_path):
    path, settings, ats = env
    await seeds.load(db, path)

    # Night 1: Acme's 10 jobs arrive; Down Corp's board is erroring.
    t = await night(db, settings, ats)
    assert (t.ok, t.failed, t.new) == (1, 1, 10)
    assert all(v == ("open", 0, False) for v in (await jobs(db)).values())
    assert (await source(db, "Acme"))[:3] == ("active", 0, True)
    assert (await source(db, "Down Corp"))[:2] == ("active", 1)

    # Night 2: nothing changed -> 304, nothing closes.
    t = await night(db, settings, ats)
    assert (t.ok, t.new, t.closed) == (1, 0, 0)
    assert all(v[0] == "open" for v in (await jobs(db)).values())

    # Night 3: job 3 removed -> first miss, still open.
    ats.jobs.remove("3")
    t = await night(db, settings, ats)
    assert (await jobs(db))["3"] == ("open", 1, False)

    # Night 4: unchanged board (304) -> second successful crawl without job 3 -> closed.
    t = await night(db, settings, ats)
    assert t.closed == 1
    assert (await jobs(db))["3"] == ("closed", 2, True)
    # Down Corp has now failed 4 nights in a row -> flagged for review.
    assert (await source(db, "Down Corp"))[:2] == ("review", 4)

    # Night 5: Acme's page breaks and returns 0 jobs -> flagged, nothing closes.
    saved = list(ats.jobs)
    ats.jobs = []
    t = await night(db, settings, ats)
    status, _, _, error = await source(db, "Acme")
    assert status == "broken" and "0 jobs returned; 9 were open" in error
    assert sum(1 for v in (await jobs(db)).values() if v[0] == "open") == 9

    # Night 6: page fixed, job 3 is back -> reopened; Down Corp recovers too.
    ats.jobs = saved + ["3"]
    ats.lever_status = 200
    t = await night(db, settings, ats)
    assert (t.ok, t.failed, t.reopened) == (2, 0, 1)
    assert (await jobs(db))["3"] == ("open", 0, False)
    assert (await source(db, "Acme"))[0] == "active"
    assert (await source(db, "Down Corp"))[:2] == ("active", 0)

    # crawl_runs: one row per night with the right counters.
    cur = await db.execute(
        "SELECT companies_ok, companies_failed, jobs_new, jobs_closed, finished_at IS NOT NULL FROM crawl_runs ORDER BY id")
    assert await cur.fetchall() == [
        (1, 1, 10, 0, True), (1, 1, 0, 0, True), (1, 1, 0, 0, True),
        (1, 1, 0, 1, True), (0, 2, 0, 0, True), (2, 0, 0, 0, True),
    ]


async def test_first_seen_survives_reopen(db, env):
    path, settings, ats = env
    await seeds.load(db, path)
    await night(db, settings, ats)
    cur = await db.execute("SELECT first_seen FROM jobs WHERE source_job_id = '3'")
    first = (await cur.fetchone())[0]
    ats.jobs.remove("3")
    await night(db, settings, ats)
    await night(db, settings, ats)
    ats.jobs.append("3")
    await night(db, settings, ats)
    cur = await db.execute("SELECT first_seen, status FROM jobs WHERE source_job_id = '3'")
    assert await cur.fetchone() == (first, "open")


async def test_only_run_is_not_recorded_in_crawl_runs(db, env):
    path, settings, ats = env
    await seeds.load(db, path)
    t = await night(db, settings, ats, only="acme")
    assert (t.ok, t.new) == (1, 10)
    cur = await db.execute("SELECT count(*) FROM crawl_runs")
    assert (await cur.fetchone())[0] == 0


async def test_resume_skips_companies_already_attempted(db, env, tmp_path):
    path, settings, ats = env
    await seeds.load(db, path)
    run = await store.start_run(db)
    # The run "crashes" after crawling only Acme.
    acme = await store.sources(db, only="Acme")
    async with PoliteClient("CareerGlobeBot/test", "CareerGlobeBot", 0, 0, backoff=0,
                            transport=httpx.MockTransport(ats)) as client:
        await crawl.crawl(db, client, settings, run, acme, deadline=None)

    resumed = await store.unfinished_run(db)
    assert resumed.id == run.id
    left = await store.sources(db, skip_attempted_since=resumed.started_at)
    assert [s.company for s in left] == ["Down Corp"]

    async with PoliteClient("CareerGlobeBot/test", "CareerGlobeBot", 0, 0, backoff=0,
                            transport=httpx.MockTransport(ats)) as client:
        await crawl.crawl(db, client, settings, resumed, left, deadline=None)
    await store.finish_run(db, resumed)
    assert await store.unfinished_run(db) is None

    out = tmp_path / "failed.csv"
    assert await store.write_failed_csv(db, run.started_at, out) == 1
    text = out.read_text()
    assert "Down Corp" in text and "HTTP 503" in text and "Acme" not in text


async def test_robots_block_marks_source_blocked(db, env):
    path, settings, ats = env
    await seeds.load(db, path)

    def blocking(request):
        if request.url.path == "/robots.txt":
            return httpx.Response(200, text="User-agent: *\nDisallow: /\n")
        return ats(request)

    await night(db, settings, blocking, only="Acme")
    status, fails, _, error = await source(db, "Acme")
    assert status == "blocked" and "robots.txt disallows" in error


async def test_custom_page_without_job_data_and_unknown_ats_fail_cleanly(db, env, tmp_path):
    _, settings, ats = env
    path = tmp_path / "custom.csv"
    path.write_text("name,website,careers_url,city,state,type,ats\n"
                    "Zoho,https://www.zoho.com,https://careers.zohocorp.com,Chennai,Tamil Nadu,product,\n"
                    "Unacademy,https://unacademy.com,https://unacademy.darwinbox.in/ms/candidate/careers,"
                    "Bengaluru,Karnataka,product,darwinbox\n")
    await seeds.load(db, path)
    t = await night(db, settings, ats, only="Zoho")
    assert t.failed == 1 and "no JobPosting on the careers page" in t.failures[0]
    t = await night(db, settings, ats, only="Unacademy")
    assert t.failed == 1 and "no adapter for ATS 'darwinbox'" in t.failures[0]


async def test_workday_details_are_kept_when_only_the_list_is_read(db, env, tmp_path):
    from test_workday import FakeWorkday

    _, settings, _ = env
    path = tmp_path / "wd.csv"
    path.write_text("name,website,careers_url,city,state,type,ats\n"
                    "NVIDIA,https://www.nvidia.com,https://nvidia.wd5.myworkdayjobs.com/NVIDIAExternalCareerSite,"
                    "Pune,Maharashtra,product,\n")
    await seeds.load(db, path)
    wd = FakeWorkday(n_india=6)

    t = await night(db, settings, wd)
    assert (t.ok, t.new) == (1, 6) and len(wd.details) == 6

    # Night 2: same list; no detail requests, stored descriptions and cities untouched.
    wd.details.clear()
    wd.ids.remove("R0003")
    t = await night(db, settings, wd)
    assert (t.ok, t.new, t.closed) == (1, 0, 0) and wd.details == []
    cur = await db.execute("SELECT description, cities, work_mode FROM jobs WHERE source_job_id = 'R0000'")
    assert await cur.fetchone() == ("<p>Build</p>", ["Pune", "Bengaluru"], "hybrid")
    assert (await jobs(db))["R0003"] == ("open", 1, False)

    # Night 3: still gone after two successful crawls -> closed; a new job gets its details.
    wd.ids.append("R0100")
    t = await night(db, settings, wd)
    assert (t.new, t.closed) == (1, 1) and wd.details == ["R0100"]
    assert (await jobs(db))["R0003"] == ("closed", 2, True)


async def test_jsonld_sitemap_jobs_across_nights(db, env, tmp_path):
    from test_jsonld import FakeSite

    _, settings, _ = env
    path = tmp_path / "custom.csv"
    path.write_text("name,website,careers_url,city,state,type,ats\nAcme,https://acme.example,"
                    "https://acme.example/careers,Bengaluru,Karnataka,product,\n")
    await seeds.load(db, path)
    site = FakeSite()

    async def titles():
        cur = await db.execute("SELECT title, source_updated, status FROM jobs ORDER BY title")
        return await cur.fetchall()

    t = await night(db, settings, site)
    assert (t.ok, t.new) == (1, 2)
    assert await titles() == [("Backend Engineer", "2026-10-01", "open"), ("SRE", "2026-10-02", "open")]

    # Night 2: sitemap unchanged -> no job page fetched, titles kept (sitemap entries have none).
    site.fetched.clear()
    t = await night(db, settings, site)
    assert t.ok == 1 and not [f for f in site.fetched if "/jobs/" in f]
    assert [r[0] for r in await titles()] == ["Backend Engineer", "SRE"]

    # Night 3: SRE page changed (new lastmod and title) -> fetched and updated.
    site.sitemap = site.sitemap.replace("2026-10-02", "2026-10-15")
    site.job_pages["/careers/jobs/sre-5"] = site.job_pages["/careers/jobs/sre-5"].replace("SRE", "Senior SRE")
    t = await night(db, settings, site)
    assert ("Senior SRE", "2026-10-15", "open") in await titles()


def test_stop_time_is_next_0530_ist():
    from datetime import datetime

    start = datetime(2026, 10, 20, 1, 30, tzinfo=crawl.IST)
    assert crawl.stop_time(start, "05:30") == datetime(2026, 10, 20, 5, 30, tzinfo=crawl.IST)
    later = datetime(2026, 10, 20, 14, 0, tzinfo=crawl.IST)
    assert crawl.stop_time(later, "05:30") == datetime(2026, 10, 21, 5, 30, tzinfo=crawl.IST)


async def test_locations_get_city_centre_pins(db, env):
    import geocode

    path, _, _ = env
    await seeds.load(db, path)
    pinned, missing = await geocode.pin_locations(db)
    assert (pinned, missing) == (2, [])  # Bengaluru, Pune
    cur = await db.execute("""SELECT city, round(ST_Y(geo::geometry)::numeric, 1), geo_approximate
                              FROM company_locations ORDER BY city""")
    assert await cur.fetchall() == [("Bengaluru", 13.0, True), ("Pune", 18.5, True)]
    assert await geocode.pin_locations(db) == (0, [])  # already pinned


async def test_job_cities_become_locations_once(db, env):
    import geocode

    path, _, _ = env
    await seeds.load(db, path)
    cur = await db.execute("SELECT id FROM companies ORDER BY id LIMIT 1")
    company_id = (await cur.fetchone())[0]
    for n, cities in enumerate((["Bengaluru", "Hyderabad"], ["hyderabad", "Atlantis Plaza"], [])):
        await db.execute(
            "INSERT INTO jobs (company_id, job_key, title, apply_url, cities) VALUES (%s, %s, 'Engineer', 'https://x.test/j', %s)",
            (company_id, f"k{n}", cities),
        )
    added = await geocode.add_job_cities(db)
    cur = await db.execute("SELECT city FROM company_locations WHERE company_id = %s ORDER BY city", (company_id,))
    cities = [c for (c,) in await cur.fetchall()]
    lower = [c.lower() for c in cities]
    assert "hyderabad" in lower and "atlantis plaza" not in lower  # unknown places are skipped
    assert lower.count("hyderabad") == 1 and added >= 1  # spelled two ways, stored once
    assert await geocode.add_job_cities(db) == 0  # nothing new the second time
    pinned, _ = await geocode.pin_locations(db)
    assert pinned >= 1


async def test_office_lookup_moves_the_pin_and_is_not_repeated(db, env):
    import geocode
    import locate

    path, _, _ = env
    await seeds.load(db, path)
    await geocode.pin_locations(db)
    calls = []

    def handler(request):
        calls.append(request.url.path)
        if request.url.path == "/robots.txt":
            return httpx.Response(404)
        data = {"elements": [{"type": "node", "lat": 12.99, "lon": 77.60, "tags": {"name": "Gamma Labs HQ", "office": "company"}}]}
        return httpx.Response(200, json=data)

    async with PoliteClient("Bot/1", "Bot", 0, 0, backoff=0, max_attempts=1, transport=httpx.MockTransport(handler)) as c:
        checked, found = await locate.run(db, c, endpoint="https://overpass.test/api/interpreter")
        again = await locate.run(db, c, endpoint="https://overpass.test/api/interpreter")
    assert checked == 2 and again == (0, 0)  # each location is looked at once a month
    cur = await db.execute("""SELECT count(*) FILTER (WHERE NOT geo_approximate), count(*) FILTER (WHERE geo_checked_at IS NOT NULL)
                              FROM company_locations""")
    exact, stamped = await cur.fetchone()
    assert stamped == 2 and exact == found


def test_geocode_aliases():
    import geocode

    coords = geocode.load()
    assert geocode.lookup(coords, "Bangalore") == geocode.lookup(coords, "Bengaluru")
    assert geocode.lookup(coords, "Gurgaon") is not None and geocode.lookup(coords, "Noida") is not None
    assert geocode.lookup(coords, "Atlantis") is None


async def test_seed_file_is_the_source_of_truth(db, env, tmp_path):
    path, _, _ = env
    await seeds.load(db, path)

    async def statuses():
        cur = await db.execute("""SELECT c.name, s.status FROM careers_sources s
                                  JOIN companies c ON c.id = s.company_id ORDER BY c.name""")
        return await cur.fetchall()

    # Down Corp removed from the file -> no longer crawled; an admin company is untouched.
    await db.execute("INSERT INTO companies (name, slug, origin) VALUES ('Admin Co', 'admin-co', 'admin')")
    await db.execute("""INSERT INTO careers_sources (company_id, careers_url)
                        SELECT id, 'https://admin.example/careers' FROM companies WHERE slug = 'admin-co'""")
    only_acme = tmp_path / "acme.csv"
    only_acme.write_text(SEEDS.splitlines()[0] + "\n" + SEEDS.splitlines()[1] + "\n")
    await seeds.load(db, only_acme)
    assert await statuses() == [("Acme", "active"), ("Admin Co", "active"), ("Down Corp", "disabled")]
    assert [s.company for s in await store.sources(db)] == ["Acme", "Admin Co"]

    # Back in the file -> crawled again. Opted out -> disabled.
    await seeds.load(db, path)
    assert ("Down Corp", "active") in await statuses()
    opted_out = tmp_path / "optout.csv"
    opted_out.write_text(SEEDS.replace("Pune,Maharashtra,service,,", "Pune,Maharashtra,service,do-not-crawl,"))
    await seeds.load(db, opted_out)
    assert ("Down Corp", "disabled") in await statuses()


async def test_watchdog_trigger_is_taken_once_and_not_during_a_run(db):
    assert await store.take_trigger(db) is False  # nothing requested
    await db.execute("INSERT INTO crawl_triggers (reason) VALUES ('watchdog')")
    run = await store.start_run(db)  # a crawl is running
    assert await store.take_trigger(db) is False
    await store.finish_run(db, run)
    assert await store.take_trigger(db) is True
    assert await store.take_trigger(db) is False  # already taken


async def test_offices_move_a_location_and_record_precision(db):
    """An office with a tech park becomes an 'area' pin, one with coordinates an 'office' pin, and
    a company that has neither stays at the city centre."""
    import offices as off

    await db.execute("INSERT INTO companies (name, slug) VALUES ('Acme', 'acme-off') ON CONFLICT DO NOTHING")
    area = off.Office("Acme", "Bengaluru", "Block A, Manyata", "Manyata", 13.0475, 77.6203, "area", "https://a.example")
    exact = off.Office("Acme", "Pune", "Baner Road", None, 18.56, 73.78, "office", "https://a.example")
    plain = off.Office("Acme", "Chennai", "Guindy", None, None, None, "city", "https://a.example")
    assert await off.apply(db, [area, exact, plain]) == 3
    cur = await db.execute(
        """SELECT l.city, l.geo_precision, l.geo_approximate, l.address, l.place_name, ST_Y(l.geo::geometry)
           FROM company_locations l JOIN companies c ON c.id = l.company_id WHERE c.slug = 'acme-off' ORDER BY l.city""")
    rows = {r[0]: r[1:] for r in await cur.fetchall()}
    assert rows["Bengaluru"][0] == "area" and rows["Bengaluru"][1] is True and rows["Bengaluru"][3] == "Manyata"
    assert rows["Pune"][0] == "office" and rows["Pune"][1] is False and round(rows["Pune"][4], 2) == 18.56
    assert rows["Chennai"][0] == "city" and rows["Chennai"][2] == "Guindy"


async def test_an_exact_office_is_never_replaced_by_a_coarser_pin(db):
    """seeds/companies.csv positions (precision office) win over a tech-park pin from offices.csv."""
    import offices as off

    await db.execute("INSERT INTO companies (name, slug) VALUES ('Exact', 'exact-off') ON CONFLICT DO NOTHING")
    exact = off.Office("Exact", "Bengaluru", "Tower 1, Exact Park", None, 12.95, 77.70, "office", "https://a.example")
    await off.apply(db, [exact])
    area = off.Office("Exact", "Bengaluru", "Somewhere else", "Bellandur", 12.92, 77.67, "area", "https://b.example")
    await off.apply(db, [area])
    cur = await db.execute(
        """SELECT l.geo_precision, l.address, round(ST_Y(l.geo::geometry)::numeric, 2)::float8, l.place_name
           FROM company_locations l JOIN companies c ON c.id = l.company_id WHERE c.slug = 'exact-off'""")
    assert await cur.fetchall() == [("office", "Tower 1, Exact Park", 12.95, "Bellandur")]


async def test_jobs_are_placed_at_city_then_state_then_headquarters(db):
    """job_placements: a job sits at its city's office, else its state's, else the headquarters;
    a remote job always sits at the headquarters."""
    cur = await db.execute("INSERT INTO companies (name, slug) VALUES ('Placed', 'placed-co') RETURNING id")
    cid = (await cur.fetchone())[0]
    ids = {}
    for city, state, hq in (("Bengaluru", "Karnataka", True), ("Pune", "Maharashtra", False)):
        cur = await db.execute(
            """INSERT INTO company_locations (company_id, city, state, is_hq, geo)
               VALUES (%s, %s, %s, %s, ST_SetSRID(ST_MakePoint(77, 13), 4326)::geography) RETURNING id""",
            (cid, city, state, hq))
        ids[city] = (await cur.fetchone())[0]
    jobs = {
        "pune": (["Pune"], "onsite"), "state-only": (["Maharashtra"], "onsite"),
        "karnataka": (["Karnataka"], "hybrid"), "nowhere": ([], None), "overseas": (["London"], "onsite"),
        "remote-pune": (["Pune"], "remote"), "two": (["Pune", "Chennai"], "onsite"),
    }
    for key, (cities, mode) in jobs.items():
        await db.execute(
            """INSERT INTO jobs (company_id, job_key, title, apply_url, cities, work_mode)
               VALUES (%s, %s, %s, 'https://x.example', %s, %s)""", (cid, key, key, cities, mode))
    cur = await db.execute(
        """SELECT j.title, array_agg(DISTINCT p.location_id ORDER BY p.location_id)
           FROM jobs j JOIN job_placements p ON p.job_id = j.id WHERE j.company_id = %s GROUP BY j.title""", (cid,))
    got = {t: locs for t, locs in await cur.fetchall()}
    blr, pune = ids["Bengaluru"], ids["Pune"]
    assert got == {
        "pune": [pune], "state-only": [pune],  # a state-only job goes to the office in that state
        "karnataka": [blr], "nowhere": [blr], "overseas": [blr],
        "remote-pune": [blr],  # remote: the headquarters, whatever city it names
        "two": sorted([pune, blr]),  # Chennai has no office: that part falls back to the headquarters
    }
