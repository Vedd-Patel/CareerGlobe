import csv
from pathlib import Path

import geocode_offices as g

CITIES = {"bengaluru": (12.9716, 77.5946), "pune": (18.5204, 73.8567)}


def test_query_adds_city_and_country_once():
    assert g.query_for("Manyata Tech Park, Nagawara", "Bengaluru") == "Manyata Tech Park, Nagawara, Bengaluru, India"
    assert g.query_for("Tower B, Kharadi, Pune 411014,", "Pune") == "Tower B, Kharadi, Pune 411014, India"


def test_only_offices_with_an_address_and_no_coordinates_are_looked_up(tmp_path: Path):
    p = tmp_path / "o.csv"
    p.write_text("# c\ncompany,city,address,place,lat,lon,source,checked\n"
                 "A,Pune,Baner,,,,https://a.example,2026-11-29\n"
                 "B,Pune,,,,,https://a.example,2026-11-29\n"
                 "C,Pune,Hinjawadi,,18.59,73.72,https://a.example,2026-11-29\n", encoding="utf-8")
    assert [r["company"] for r in g.todo(p)] == ["A"]


def test_results_are_checked_against_the_city_and_nothing_is_applied(tmp_path):
    rows = [{"company": "A", "city": "Pune", "address": "Baner"}, {"company": "B", "city": "Pune", "address": "Nowhere"},
            {"company": "C", "city": "Pune", "address": "Typo Road"}]
    answers = {"Baner, Pune, India": (18.559, 73.78, "Baner, Pune"), "Typo Road, Pune, India": (28.6, 77.2, "Delhi")}
    out = g.run(rows, lambda q: answers.get(q), CITIES, pause=0, provider="test")
    assert [r["verdict"] for r in out] == ["ok", "no match", "too far from the city (1177 km): check"] or out[2]["verdict"].startswith("too far")
    assert out[0]["lat"] == "18.559000" and out[1]["lat"] == ""
