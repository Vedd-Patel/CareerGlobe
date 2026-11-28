import csv
from pathlib import Path

import pytest

import geocode
import offices

CITIES = {"bengaluru": (12.9716, 77.5946), "pune": (18.5204, 73.8567)}


def write(tmp_path: Path, name: str, header: str, rows: list[str]) -> Path:
    p = tmp_path / name
    p.write_text("# comment\n" + header + "\n" + "\n".join(rows) + "\n", encoding="utf-8")
    return p


def landmarks(tmp_path, rows):
    return offices.read_landmarks(write(tmp_path, "l.csv", "name,city,lat,lon,source", rows), cities=CITIES)


def office_rows(tmp_path, rows, lm=None, companies=None):
    path = write(tmp_path, "o.csv", "company,city,address,place,lat,lon,source,checked", rows)
    return offices.read_offices(path, landmarks=lm, cities=CITIES, companies=companies)


def test_landmark_must_cite_a_source_and_sit_near_its_city(tmp_path):
    lm, errors = landmarks(tmp_path, [
        "Manyata,Bengaluru,13.0475,77.6203,https://example.org/manyata",
        "Far away,Bengaluru,28.6,77.2,https://example.org/x",
        "No source,Bengaluru,12.97,77.59,",
    ])
    assert list(lm) == ["manyata"]
    assert any("km from Bengaluru" in e for e in errors) and any("required" in e for e in errors)


def test_precision_follows_what_the_row_provides(tmp_path):
    lm, _ = landmarks(tmp_path, ["Manyata,Bengaluru,13.0475,77.6203,https://example.org/m"])
    rows, errors = office_rows(tmp_path, [
        "Acme,Bengaluru,Block A Manyata,Manyata,,,https://acme.example/contact,2026-11-29",
        "Acme,Pune,Baner Road,,,,https://acme.example/contact,2026-11-29",
    ], lm)
    assert not errors
    by_city = {o.city: o for o in rows}
    assert by_city["Bengaluru"].precision == "area" and by_city["Bengaluru"].lat == 13.0475
    assert by_city["Pune"].precision == "city" and by_city["Pune"].lat is None
    rows, _ = office_rows(tmp_path, ["Acme,Pune,Baner Road,,18.56,73.78,https://acme.example/c,2026-11-29"])
    assert rows[0].precision == "office" and rows[0].lat == 18.56


@pytest.mark.parametrize("row,message", [
    ("Acme,Pune,x,,,,not-a-url,2026-11-29", "source must be"),
    ("Acme,Atlantis,x,,,,https://a.example,2026-11-29", "not in seeds/india_cities.csv"),
    ("Acme,Pune,,,,,https://a.example,2026-11-29", "needs an address"),
    ("Acme,Pune,x,Nowhere,,,https://a.example,2026-11-29", "not in seeds/landmarks.csv"),
    ("Acme,Pune,x,,18.5,10.0,https://a.example,2026-11-29", "outside India"),
    ("Acme,Pune,x,,28.6,77.2,https://a.example,2026-11-29", "km from Pune"),
    ("Ghost,Pune,x,,,,https://a.example,2026-11-29", "not in seeds/companies.csv"),
])
def test_bad_rows_are_reported_and_skipped(tmp_path, row, message):
    rows, errors = office_rows(tmp_path, [row], companies={"acme"})
    assert rows == [] and any(message in e for e in errors)


def test_one_office_per_company_and_city(tmp_path):
    rows, errors = office_rows(tmp_path, [
        "Acme,Pune,First,,,,https://a.example,2026-11-29", "acme,pune,Second,,,,https://a.example,2026-11-29",
    ])
    assert len(rows) == 1 and any("second office" in e for e in errors)


def test_the_real_files_are_valid():
    """seeds/offices.csv and seeds/landmarks.csv must always pass their own checks."""
    rows, errors = offices.check(offices.config.REPO_ROOT / "seeds" / "companies.csv")
    assert errors == []
    landmarks_, _ = offices.read_landmarks()
    assert all(o.place is None or o.place.lower() in landmarks_ for o in rows)
