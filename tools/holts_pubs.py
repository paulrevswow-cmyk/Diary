#!/usr/bin/env python3
"""Refresh the app's list of Joseph Holt pubs (app/src/main/assets/holts_pubs.json).

Reads the brewery's own pub finder at joseph-holt.com: the list of pubs, then each pub's page
for its address, phone and map position. Each position is checked against the pub's postcode
(postcodes.io, ONS open data); if the page's map is over half a mile from the postcode, the
postcode's position is used instead. Standard library only. Takes a couple of minutes, as it
waits a second between pages to be polite.

    python3 tools/holts_pubs.py
"""
import datetime
import html
import json
import math
import re
import sys
import time
import urllib.request
from pathlib import Path

SITE = "https://www.joseph-holt.com/pubs"
OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/holts_pubs.json"
UA = {"User-Agent": "MissionLog-Android pub list refresh (personal app)"}
POSTCODE = re.compile(r"([A-Z]{1,2}\d[\dA-Z]?) ?(\d[A-Z]{2})$")


def get(url: str) -> str:
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
        return r.read().decode("utf-8", "replace")


def miles(a: float, b: float, c: float, d: float) -> float:
    p = math.radians
    h = math.sin(p(c - a) / 2) ** 2 + math.cos(p(a)) * math.cos(p(c)) * math.sin(p(d - b) / 2) ** 2
    return 2 * 3958.8 * math.asin(math.sqrt(h))


def pub_list(page: str) -> list[tuple[str, str]]:
    ul = page[page.index('<ul id="pubs-list">'):]
    ul = ul[: ul.index("</ul>")]
    return [(u, html.unescape(n)) for u, n in re.findall(r'<a href="(https://www\.joseph-holt\.com/pubs/[^"]+)">([^<]+)</a>', ul)]


def pub_details(url: str, name: str) -> dict:
    s = get(url)
    addr = re.search(r'<p class="address">.*?</span>\s*(.*?)</p>', s, re.S)
    tel = re.search(r'href="tel:([^"]+)"', s)
    emb = re.search(r"google\.com/maps/embed\?pb=[^\"']*?!2d(-?\d+\.\d+)!3d(-?\d+\.\d+)", s)
    if not addr:
        raise ValueError(f"No address on {url}")
    address = re.sub(r"(\s*,\s*)+", ", ", re.sub(r"\s+", " ", html.unescape(addr.group(1)))).strip(" ,")
    pc = POSTCODE.search(address.upper())
    if not pc:
        raise ValueError(f"No postcode in {address!r} ({url})")
    return {
        "name": name, "address": address, "postcode": f"{pc.group(1)} {pc.group(2)}",
        "phone": tel.group(1) if tel else None,
        "map": (float(emb.group(2)), float(emb.group(1))) if emb else None, "url": url,
    }


def postcode_places(postcodes: list[str]) -> dict:
    found = {}
    for i in range(0, len(postcodes), 100):
        req = urllib.request.Request(
            "https://api.postcodes.io/postcodes", data=json.dumps({"postcodes": postcodes[i:i + 100]}).encode(),
            headers={**UA, "Content-Type": "application/json"},
        )
        with urllib.request.urlopen(req, timeout=60) as r:
            for x in json.load(r)["result"]:
                if x["result"]:
                    found[x["query"]] = (x["result"]["latitude"], x["result"]["longitude"])
    return found


def main() -> int:
    names = pub_list(get(SITE))
    print(f"{len(names)} pubs listed")
    pubs = []
    for url, name in names:
        pubs.append(pub_details(url, name))
        time.sleep(1)
    places = postcode_places([p["postcode"] for p in pubs])
    out = []
    for p in pubs:
        pc = places.get(p["postcode"])
        m = p.pop("map")
        if m and (pc is None or miles(*m, *pc) <= 0.5):
            lat, lon = m
        elif pc:
            lat, lon = pc
            if m:
                print(f"  {p['name']}: map is {miles(*m, *pc):.1f} miles from its postcode, using the postcode")
        else:
            raise ValueError(f"No position for {p['name']}")
        out.append({**{k: p[k] for k in ("name", "address", "postcode", "phone")}, "lat": round(lat, 6), "lon": round(lon, 6), "url": p["url"]})
    out.sort(key=lambda x: x["name"].lower())
    data = {
        "source": SITE, "fetched": datetime.date.today().isoformat(),
        "note": "Joseph Holt pubs. Locations from each pub page's map, checked against its postcode (postcodes.io, ONS open data).",
        "pubs": out,
    }
    OUT.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n")
    print(f"Wrote {len(out)} pubs to {OUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
