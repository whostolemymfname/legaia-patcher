#!/usr/bin/env python3
"""Compare a Mistfall battle ZIP's counters, decoded readings and displayed values offline."""
import argparse
from collections import Counter
import json
from pathlib import Path
import zipfile
import zlib


HEROES = ("Vahn", "Noa", "Gala")
VITALS = {"hp": "current", "maxHp": "maximum", "mp": "magic", "maxMp": "cap", "ap": "ap"}
LIMIT = 20 * 1024 * 1024


def require(ok):
    if not ok:
        raise ValueError("Invalid battle report")


def number(n):
    require(type(n) is int and 0 <= n < 2**63)
    return n


def load(path):
    # Never extract, open pictures, or trust paths or display strings from the ZIP.
    require(path.is_file() and path.stat().st_size <= LIMIT + 6 * 1024 * 1024)
    with zipfile.ZipFile(path) as archive:
        names = set(archive.namelist())
        require(len(archive.infolist()) == len(names) <= 19)
        info = archive.getinfo("report.json")
        require(info.file_size <= LIMIT and info.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED))
        with archive.open(info) as stream:
            data = stream.read(LIMIT + 1)
        require(len(data) == info.file_size and data.count(b"[") < 50000 and data.count(b"{") < 100000)
    report = json.loads(data.decode("utf-8"))
    require(report["format"] == "mistfall-battle" and report["schema"] == 1 and report["serial"] == "SCUS-94254")
    require(isinstance(report["samples"], list) and len(report["samples"]) <= 2400)
    return report, names


def rows(source, key):
    items = source.get(key, [])
    require(isinstance(items, list) and len(items) <= 8 and all(isinstance(i, dict) for i in items))
    return items


def review(report, files):
    counts = Counter()
    examples, moments = [], []
    previous = 0
    for sample in report["samples"]:
        sid, ms = number(sample["id"]), number(sample["ms"])
        require(sid > previous)
        previous = sid
        raw = sample.get("evidence") or {}
        decoded = sample["readings"]
        view = sample.get("view") or {}
        battle = number(sample["battle"])
        prefix = f"#{sid}  {ms} ms  " + (f"battle {battle}" if battle else "field" if decoded else "loading")

        def issue(text):
            counts["issues"] += 1
            if len(examples) < 16:
                examples.append(f"{prefix}  {text}")

        marked = sample.get("mark") is True
        counts["marks"] += marked
        if marked or sample.get("picture"):
            line = prefix + ("  MARK" if marked else "")
            if sample.get("picture"):
                name = f"screens/{sid}.jpg"
                if sample["picture"] != name or name not in files:
                    issue("Missing or mismatched image")
                else:
                    counts["pictures"] += 1
                    line += f"  {name}  lag {number(sample['lagMs'])} ms"
            if len(moments) < 32 or sample.get("picture"):
                moments.append(line)
        if decoded is None:
            counts["unreadable" if raw.get("mode") in (3, 21) else "loading"] += 1
            continue

        fighting = decoded["battle"]
        counts["battle" if fighting else "field"] += 1
        if fighting != bool(battle) or raw.get("mode") not in (None, 21 if fighting else 3):
            issue("Mode mismatch")
        heroes = {h["id"]: h for h in rows(raw, "heroes")}
        actors = {a["seat"]: a for a in rows(raw, "actors")}
        seats = raw.get("seats", [])
        require(isinstance(seats, list) and len(seats) <= 3)
        visible = view.get("tab") == "party"
        counts["views"] += visible
        for group in ("party", "enemies"):
            units = rows(decoded, group)
            shown = rows(view, group) if visible else []
            if visible and group in view and len(shown) != len(units):
                issue(group + " card count mismatch")
            for i, unit in enumerate(units):
                # Hero records use zero-based IDs, battle seats use one-based IDs.
                # The reader skips guests and empty slots. Foes always start at seat 3.
                if group == "party":
                    hero = HEROES.index(unit["hero"])
                    label = HEROES[hero]
                    source = heroes.get(hero, {})
                    if fighting:
                        source = actors.get(seats.index(hero + 1), {}) if hero + 1 in seats else {}
                else:
                    label, source = f"Foe {i+1}", actors.get(3 + i, {})
                card = shown[i] if i < len(shown) else {}
                for key, display in VITALS.items():
                    if unit.get(key) is None:
                        continue
                    value = number(unit[key])
                    if source.get(key) is not None:
                        counts["raw"] += 1
                        actual = number(source[key])
                        if actual != value:
                            issue(f"{label} {key} raw {actual}, decoded {value}")
                    if card.get(display) is not None:
                        counts["display"] += 1
                        expected = f"{value} AP" if key == "ap" else f"{value:,}"
                        if card[display] != expected:
                            issue(f"{label} {key} display differs from {expected}")

    print(f"{len(report['samples'])} samples, {counts['battle']} battle, {counts['field']} field, "
          f"{counts['loading']} loading, {counts['unreadable']} unreadable in field or battle")
    print(f"{counts['views']} Party views, {counts['marks']} marks, {counts['pictures']} images, "
          f"{number(report.get('shotFailures', 0))} failed captures, {number(report.get('dropped', 0))} older samples removed")
    for line in moments:
        print(line)
    print(f"Compared {counts['raw']} raw and {counts['display']} displayed values. "
          f"{counts['issues']} discrepancies. Missing values skipped.")
    for line in examples:
        print(line)
    print("Check the game images manually. Consistent readings alone cannot verify the game values.")
    return int(counts["issues"] > 0)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    try:
        raise SystemExit(review(*load(parser.parse_args().report)))
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RuntimeError, zipfile.BadZipFile, zlib.error):
        parser.error("Unreadable, unsupported or oversized Mistfall battle ZIP.")
