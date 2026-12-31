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
TRACE_ROWS = 12
MIN_PROBE_MS = 1000
IDLE_FPS = 30
SHIFT_KEYS = ("adjusted", "peakQ", "joinQ")
SELECTION_RESULTS = {
    "waiting": "waiting for idle motion",
    "collecting": "capture in progress",
    "strict": "forward loop selected",
    "relaxed": "fallback forward loop selected",
    "short": "too few consecutive steps",
    "static": "no usable motion",
    "budget": "image budget exceeded",
    "unsafe": "no safe forward loop",
    "error": "capture error",
}


def require(ok):
    if not ok:
        raise ValueError("Invalid battle report")


def number(n):
    require(type(n) is int and 0 <= n < 2**63)
    return n


def readable_picture(archive, info):
    # Early Thor exports can have a valid directory but a corrupt first JPEG
    # stream. Check the ZIP checksum without extracting or decoding the image.
    if info.compress_type not in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED) or not 4 <= info.file_size <= 256 * 1024:
        return False
    try:
        with archive.open(info) as stream:
            data = stream.read(info.file_size + 1)
        return len(data) == info.file_size and data.startswith(b"\xff\xd8") and data.endswith(b"\xff\xd9")
    except (EOFError, OSError, ValueError, RuntimeError, zipfile.BadZipFile, zlib.error):
        return False


def load(path):
    # Never extract entries or trust paths or display strings from the ZIP.
    require(path.is_file() and path.stat().st_size <= LIMIT + 6 * 1024 * 1024)
    with zipfile.ZipFile(path) as archive:
        names = set(archive.namelist())
        require(len(archive.infolist()) == len(names) <= 19)
        info = archive.getinfo("report.json")
        require(info.file_size <= LIMIT and info.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED))
        with archive.open(info) as stream:
            data = stream.read(LIMIT + 1)
        # Each of the 2,400 samples can include a trace array and 12 draw arrays.
        require(len(data) == info.file_size and data.count(b"[") < 50000 + 2400 * (1 + TRACE_ROWS)
                and data.count(b"{") < 100000)
        pictures = {i.filename for i in archive.infolist()
                    if i.filename.startswith("screens/") and i.filename.endswith(".jpg") and readable_picture(archive, i)}
    report = json.loads(data.decode("utf-8"))
    require(report["format"] == "mistfall-battle" and report["schema"] == 1 and report["serial"] == "SCUS-94254")
    require(isinstance(report["samples"], list) and len(report["samples"]) <= 2400)
    return report, pictures


def rows(source, key):
    items = source.get(key, [])
    require(isinstance(items, list) and len(items) <= 8 and all(isinstance(i, dict) for i in items))
    return items


def shift_pair(values):
    if not isinstance(values, dict):
        return None
    shifts = []
    for phase in ("before", "after"):
        data = values.get(phase)
        if not isinstance(data, dict):
            return None
        mean, peak, join = (data.get(key) for key in ("mean", "peak", "join"))
        # Hundredths of a tile pixel. The peak includes the loop wrap and
        # cannot exceed the diagonal between opposite pixel centers.
        if (not all(type(v) is int and v >= 0 for v in (mean, peak, join))
                or max(mean, join) > peak or peak > 17961):
            return None
        shifts.append((mean, peak, join))
    return ", ".join(f"{key} {a / 100:.2f} → {b / 100:.2f} px"
                     for key, a, b in zip(("mean", "peak", "wrap"), *shifts))


def lock_summary(lock, length, edges=False):
    """Return paired measurements from one strip, or None for malformed data."""
    if not isinstance(lock, dict) or type(length) is not int:
        return None
    state = lock.get("state")
    if state in ("pending", "failed"):
        if any(key in lock for key in ("steps", "scaleMilli", "before", "after", "edges")):
            return None
        return f"Portrait lock {state}."
    steps, scale = lock.get("steps"), lock.get("scaleMilli")
    if (state != "locked" or type(steps) is not int or steps != length or not steps
            or type(scale) is not int or not 1 <= scale <= 22000):
        return None
    center = shift_pair(lock)
    if center is None:
        return None
    result = (f"Portrait locked at {scale / 1000:.3f}× for {steps} steps. "
              f"Center shift before → after on the 128 px tile — {center}.")
    if edges:
        edge = shift_pair(lock.get("edges"))
        if edge is None:
            return None
        result += f"\n  Edge shift before → after on the same tile — {edge}."
    return result


def live_timing_summary(timing, drawn, dropped):
    """Measure consecutive live draws within bursts, independently of CSS loop probes."""
    fields = ("intervals", "ms", "maxGapMs", "over50", "over100",
              "late", "overflow", "decode", "cleared", "timeouts")
    if not isinstance(timing, dict):
        return None
    values = [timing.get(field) for field in fields]
    if not all(type(n) is int and 0 <= n < 2**31 for n in values):
        return None
    intervals, ms, peak, over50, over100, late, overflow, decode, cleared, timeouts = values
    if (intervals > max(0, drawn - 1) or peak > ms or (not intervals and ms)
            or not over100 <= over50 <= intervals
            or (peak > 50) != bool(over50) or (peak > 100) != bool(over100)
            or late + overflow + decode + cleared != dropped):
        return None
    if intervals and ms:
        pace = (f"Live pacing — {intervals * 1000 / ms:.1f} draws/s over {ms} ms within live bursts. "
                f"Longest gap {peak} ms. Gaps over 50 ms — {over50}, including {over100} over 100 ms.")
    else:
        pace = "Live pacing unmeasured. No timed draw pairs."
    result = (f"{pace}\n  Live drops — late {late}, queue full {overflow}, decode {decode}, "
              f"cleared {cleared}. Packet timeouts — {timeouts}.")
    if "starved" in timing:
        delayed = timing["starved"]
        if type(delayed) is not int or not 0 <= delayed <= drawn:
            return None
        result += f" Draws delayed waiting for a pose — {delayed}."
    return result


def live_motion_summary(motion, limit):
    """Compare poses within live bursts only. Distances use hundredths of a tile pixel."""
    if not isinstance(motion, dict):
        return None
    values = [motion.get(key) for key in ("pairs", "mean", "peak", "last", "over6")]
    if not all(type(n) is int and 0 <= n < 2**31 for n in values):
        return None
    pairs, mean, peak, last, over = values
    if (not over <= pairs <= limit or not max(mean, last) <= peak <= 17961
            or (peak > 600) != bool(over) or (not pairs and peak)):
        return None
    if not pairs:
        return "Live edge shift unmeasured. No pose pairs."
    return (f"Live edge shift — {pairs} pairs, mean {mean / 100:.2f} px, peak {peak / 100:.2f} px, "
            f"last {last / 100:.2f} px, {over} over 6 px. Includes natural motion.")


def guard_values(guard, drawn, limit):
    """Read cumulative incoming changes separately from measurements of the drawn poses."""
    if not isinstance(guard, dict):
        return None
    fields = ("suspects", "held", "unconfirmed", "scaleJumps", "reframes", "peakScale", "peakFrame")
    values = tuple(guard.get(key) for key in fields)
    if not all(type(n) is int and 0 <= n < 2**31 for n in values):
        return None
    suspects, held, unconfirmed, jumps, reframes, scale, frame = values
    # Thresholds use raw changes. A peak rounded to 150 or 100 per mille
    # can therefore be just below the corresponding threshold.
    if (not held + unconfirmed <= suspects <= limit or jumps > suspects
            or reframes > drawn - held or scale > 63000 or frame > 137000
            or (not limit and scale) or (not drawn and frame)
            or (scale < 150 if jumps else scale > 150)
            or (frame < 100 if reframes else frame > 100)):
        return None
    return values


def guard_summary(values, limit):
    suspects, held, unconfirmed, jumps, reframes, scale, frame = values
    if limit:
        line = (f"Live pose checks — {suspects} flagged, {held} held, {unconfirmed} unconfirmed, "
                f"{suspects - held - unconfirmed} shown as movement. Holds count as draws.\n"
                f"  Incoming span changes ≥15% — {jumps}, peak {scale / 10:.1f}%.")
    else:
        line = "Live pose checks unmeasured. No consecutive draws."
    if limit or frame:
        line += f"\n  Frame expansions ≥10% — {reframes}, peak {frame / 10:.1f}%."
    return line


def capture_summary(capture, issue):
    """Report the latest cumulative counters, independent of any selected strip."""
    def counters(key, *fields):
        group = capture.get(key)
        values = tuple(group.get(field) for field in fields) if isinstance(group, dict) else ()
        if values and all(type(n) is int and 0 <= n < 2**63 for n in values):
            return values
        issue(f"Missing or invalid idle {key} counters")

    lines = []
    source = counters("source", "frames", "pgxp", "subpixel")
    if source:
        frames, pgxp, subpixel = source
        # Live captures can continue past the 120-request search budget.
        # Holds in the selected strip are not additional source frames.
        if not subpixel <= pgxp <= frames or frames < capture["best"]:
            issue("Inconsistent idle source coverage")
        elif frames:
            lines.append(f"Idle captures — PGXP enabled on {pgxp}/{frames} frames. "
                         f"Subpixel coordinates used on {subpixel}/{frames} frames.")
        else:
            lines.append("No idle frames captured.")
        if "missing" in capture["source"] or "partial" in capture["source"]:
            misses = counters("source", "missing", "partial")
            if misses:
                missing, partial = misses
                if partial > frames or max(misses) >= 2**31:
                    issue("Inconsistent source capture misses or partial batches")
                else:
                    lines.append(f"Missed captures — {missing}. Frames discarded from partial batches — {partial}.")

    result = None
    selection = counters("selection", "candidates", "bytes", "jump", "scale", "still")
    if selection:
        result = capture["selection"].get("result")
        candidates, size, jump, scale, still = selection
        rejected = size + jump + scale + still
        # All contiguous 30..90-step windows in at most 120 samples.
        if not isinstance(result, str) or result not in SELECTION_RESULTS:
            issue("Invalid idle loop selection result")
        elif (not rejected <= candidates <= 3721
              or (result in ("strict", "relaxed")) != bool(capture.get("loopSteps"))
              or (result == "strict") != (rejected < candidates)
              or (result == "relaxed" and not candidates)):
            issue("Inconsistent idle loop selection or strict rejection counts")
        else:
            lines.append(f"Loop selection — {result} ({SELECTION_RESULTS[result]}).")
            lines.append(f"Strict checks — {candidates} windows. Rejected for size {size}, "
                         f"jump {jump}, scale {scale}, still {still}.")

    if "live" in capture:
        live = counters("live", "received", "drawn", "dropped")
        if live:
            received, drawn, dropped = live
            if drawn + dropped > received:
                issue("Inconsistent live portrait counters")
            else:
                lines.append(f"Live portrait frames — {received} received, {drawn} drawn, {dropped} dropped. "
                             "Display FPS is unmeasured.")
                limit = max(0, drawn - 1)
                if "timing" in capture["live"]:
                    timing = live_timing_summary(capture["live"]["timing"], drawn, dropped)
                    if timing is None:
                        issue("Invalid live portrait timing counters")
                    else:
                        lines.append(timing)
                        limit = capture["live"]["timing"]["intervals"]
                if "motion" in capture["live"]:
                    motion = live_motion_summary(capture["live"]["motion"], limit)
                    if motion is None:
                        issue("Invalid live edge shift counters")
                    else:
                        lines.append(motion)
                if "guard" in capture["live"]:
                    guard = guard_values(capture["live"]["guard"], drawn, limit)
                    if guard is None:
                        issue("Invalid live pose check counters")
                    else:
                        lines.append(guard_summary(guard, limit))
    return "\n  ".join(lines), result == "waiting"


def recorded_pacing(samples, captures, traces):
    """Subtract consecutive snapshots. A live feed can predate the recording."""
    totals = {}
    previous = None
    for sample, capture, trace in zip(samples, captures, traces):
        before, previous = previous, None
        live = capture.get("live")
        if not isinstance(live, dict) or not sample["battle"] or sample.get("fast") or sample.get("paused"):
            continue
        drawn, dropped, timing = live.get("drawn"), live.get("dropped"), live.get("timing")
        if (not all(type(n) is int and 0 <= n < 2**63 for n in (drawn, dropped))
                or live_timing_summary(timing, drawn, dropped) is None):
            continue
        # The first draw in each burst adds no timed interval. Do not join
        # separate shots or count a reset as a negative number of gaps.
        key = sample["battle"], max(1, drawn - timing["intervals"])
        point = timing["intervals"], timing["ms"], timing["over50"], timing["over100"]
        stream = trace and trace["stream"]
        previous = key, point, stream
        if not before or before[0] != key or (stream and before[2] and stream != before[2]):
            continue
        pairs, ms, gaps, long_gaps = (a - b for a, b in zip(point, before[1]))
        if ms > 0 and pairs > 0 and 0 <= long_gaps <= gaps <= pairs:
            total = totals.setdefault(sample["battle"], Counter())
            total.update(pairs=pairs, ms=ms, gaps=gaps, long_gaps=long_gaps)
    return totals


def draw_trace(capture):
    """Validate the optional bounded snapshot independently of the game readings."""
    live = capture.get("live")
    if not isinstance(live, dict) or "trace" not in live:
        return None
    trace = live["trace"]
    require(isinstance(trace, dict) and number(trace.get("stream")) > 0)
    now, drawn = number(trace.get("now")), number(live.get("drawn"))
    require(number(trace.get("tap", now)) <= now)
    data = trace.get("rows")
    require(isinstance(data, list) and len(data) <= TRACE_ROWS)
    last_draw = last_time = 0
    for row in data:
        require(isinstance(row, list) and len(row) == 9)
        draw, tick, at, gap, raw, output, flags, queue, cost = row
        require(last_draw < number(draw) <= drawn and last_time <= number(at) <= now)
        require(number(flags) <= 7 and (not (flags & 1) or flags & 4) and number(queue) <= 8)
        number(cost)
        for value in (tick, gap):
            if value is not None:
                number(value)
        for value in (raw, output):
            if value is not None:
                require(number(value) <= 17961)
        last_draw, last_time = draw, at
    return trace


def trace_window(samples, traces, index, frames=False):
    """Join overlapping snapshots in the WebView clock, never across burst IDs."""
    mark = traces[index]
    if not mark or samples[index].get("paused") or samples[index].get("fast"):
        return ""
    anchor = mark.get("tap", mark["now"])
    event = "tap" if "tap" in mark else "sample"
    draws = {}
    for direction in (-1, 1):
        j = index
        while 0 <= j < len(traces):
            sample, trace = samples[j], traces[j]
            if (not trace or trace["stream"] != mark["stream"] or sample["battle"] != samples[index]["battle"]
                    or sample.get("paused") or sample.get("fast")):
                break
            for row in trace["rows"]:
                if -1000 <= row[2] - anchor <= 250:
                    if draws.setdefault(row[0], row) != row:
                        return "\n  Conflicting live draw snapshots. Trace unavailable."
            if ((direction < 0 and trace["now"] <= anchor - 1000)
                    or (direction > 0 and trace["now"] >= anchor + 250)):
                break
            j += direction
    if not draws:
        return ""
    data = [draws[n] for n in sorted(draws)]

    def peak(group, col, scale, unit):
        highest = max((row[col] for row in group if row[col] is not None), default=None)
        return "n/a" if highest is None else f"{highest / scale:g} {unit}"

    lines = []
    missing = data[-1][0] - data[0][0] + 1 - len(data)
    if missing:
        lines.append(f"\n  Partial draw trace — {missing} missing rows inside the window.")
    for name, group in (("Before", [r for r in data if r[2] <= anchor]),
                        ("After", [r for r in data if r[2] > anchor])):
        if not group:
            continue
        held = sum(bool(r[6] & 1) for r in group)
        waits = sum(bool(r[6] & 2) for r in group)
        lines.append(f"\n  {name} {event} ({group[0][2]-anchor:+d}…{group[-1][2]-anchor:+d} ms) — "
                     f"{len(group)} draws, {held} held, {waits} waited. Peaks — gap {peak(group, 3, 1, 'ms')}, "
                     f"draw work {peak(group, 8, 10, 'ms')}, input {peak(group, 4, 100, 'px')}, "
                     f"output {peak(group, 5, 100, 'px')}.")
    if frames:
        lines.append(f"\n  ms from {event} | draw | tick | gap ms | input px | output px | queue | work ms | events")
        for draw, tick, at, gap, raw, output, flags, queue, cost in data:
            events = ", ".join(label for bit, label in ((4, "flagged"), (1, "held"), (2, "waited")) if flags & bit)
            cells = (f"{at-anchor:+d}", draw, tick, gap, raw / 100 if raw is not None else None,
                     output / 100 if output is not None else None, queue, cost / 10, events or "-")
            lines.append("\n  " + " | ".join("-" if v is None else str(v) for v in cells))
    return "".join(lines)


def mark_window(samples, index):
    """Show up to one second of progress ending at the mark, without crossing live bursts."""
    mark = samples[index]
    first = last = None
    duration = 0
    for j in range(index, -1, -1):
        row = samples[j]
        elapsed = mark["ms"] - row["ms"]
        if (not 0 <= elapsed <= 1000 or row["battle"] != mark["battle"]
                or row.get("paused") or row.get("fast")):
            break
        capture = (row.get("view") or {}).get("capture") or {}
        if not isinstance(capture, dict) or not isinstance(capture.get("live"), dict):
            break
        live = capture["live"]
        timing = live.get("timing") or {}
        source, motion = capture.get("source") or {}, live.get("motion") or {}
        if not all(isinstance(g, dict) for g in (timing, source, motion)):
            break
        values = {"draws": live.get("drawn"), "gaps over 50 ms": timing.get("over50"),
                  "drops": live.get("dropped"), "missed captures": source.get("missing"),
                  "waiting for pose": timing.get("starved"), "shifts over 6 px": motion.get("over6")}
        values = {k: n for k, n in values.items() if type(n) is int and 0 <= n < 2**31}
        intervals = timing.get("intervals")
        if type(intervals) is not int or not 0 <= intervals < values.get("draws", 0) or "gaps over 50 ms" not in values:
            break
        guard = guard_values(live.get("guard"), values["draws"], intervals)
        if guard:
            values.update(zip(("flagged", "held", "unconfirmed", "span changes ≥15%", "frame expansions ≥10%"),
                              guard[:5]))
        # Each new burst increments drawn without incrementing intervals.
        bursts = values["draws"] - intervals
        if last is None:
            last, session, end_guard = values, bursts, guard
        if (bursts != session or values.keys() != last.keys()
                or (first and any(values[k] > first[k] for k in first))):
            break
        first, duration, start_guard = values, elapsed, guard
    if not first or not duration or first["draws"] == last["draws"]:
        return ""
    delta = ", ".join(f"{label} {n - first[label]}" for label, n in last.items())
    # Subtract event counts only. A cumulative maximum locates an event in
    # this window only when it rose after the starting sample.
    if start_guard and end_guard:
        for label, before, after in zip(("span change", "frame expansion"), start_guard[5:], end_guard[5:]):
            if after > before:
                delta += f", new peak {label} {after / 10:.1f}%"
    return f"\n  Live in preceding {duration} ms — {delta}."


def review(report, files, frames=False):
    counts = Counter()
    examples, moments = [], []
    steps = set()
    version = report.get("version")
    old_loop = version in ("0.5.0-alpha.14", "0.5.0-alpha.14.1")
    # Alpha 14.3 keeps holds and can replay steps in reverse. Earlier
    # strips stored one step per unique image.
    captures = [(s.get("view") or {}).get("capture") or {} for s in report["samples"]]
    traces = []
    for capture in captures:
        try:
            traces.append(draw_trace(capture))
        except ValueError:
            traces.append(False)
    diagnostics = version in ("0.5.0-alpha.14.7", "0.5.0-alpha.14.8", "0.5.0-alpha.14.9",
                              "0.5.0-alpha.14.10", "0.5.0-alpha.14.11") or any(
        "source" in c or "selection" in c for c in captures)
    forward_only = diagnostics or version == "0.5.0-alpha.14.6" or any(
        "pgxpSteps" in c or "subpixelSteps" in c for c in captures)
    lock_reports = forward_only or version == "0.5.0-alpha.14.5" or any("lock" in c for c in captures)
    stabilized = lock_reports or version == "0.5.0-alpha.14.4" or any("peakQ" in c for c in captures)
    adaptive = stabilized or version == "0.5.0-alpha.14.3" or any("loopSteps" in c for c in captures)
    if forward_only:
        min_steps, pose_limit, attempt_limit = 30, 90, 120
    elif adaptive:
        min_steps, pose_limit, attempt_limit = (30 if stabilized else 12), 60, 60
    else:
        min_steps, pose_limit, attempt_limit = (3, 6, 12) if old_loop else (3, 18, 30)
    # Starting with 14.6, capture a larger burst than the strip sent to the UI.
    burst_limit = attempt_limit if forward_only else pose_limit
    loops, locks, summaries = set(), {}, {}
    best_capture = longest_probe = None
    previous = 0
    for index, sample in enumerate(report["samples"]):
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
        if traces[index] is False:
            issue("Invalid live draw trace")
        counts["marks"] += marked
        if marked or sample.get("picture"):
            line = prefix + ("  MARK" if marked else "")
            if sample.get("picture"):
                name = f"screens/{sid}.jpg"
                if sample["picture"] != name or name not in files:
                    issue("Missing, damaged or mismatched game image")
                else:
                    counts["pictures"] += 1
                    line += f"  {name}  lag {number(sample['lagMs'])} ms"
            if len(moments) < 32 or sample.get("picture"):
                if marked and battle:
                    line += mark_window(report["samples"], index)
                    line += trace_window(report["samples"], traces, index, frames)
                moments.append(line)
        if decoded is None:
            if view.get("board") == "victory" and isinstance(view.get("victory"), dict):
                counts["victory"] += 1
            if raw.get("mode") == 21 and raw.get("ready") == 254:
                counts["results"] += 1
            else:
                counts["unreadable" if raw.get("mode") in (3, 21) else "loading"] += 1
            continue

        fighting = decoded["battle"]
        counts["battle" if fighting else "field"] += 1
        if fighting != bool(battle) or raw.get("mode") not in (None, 21 if fighting else 3):
            issue("Mode mismatch")
        heroes = {h["id"]: h for h in rows(raw, "heroes")}
        actors = {a["seat"]: a for a in rows(raw, "actors")}
        arts = view.get("arts")
        if fighting and isinstance(arts, dict):
            counts["turns"] += 1
            if arts.get("boosted"):
                counts["boosted"] += 1
            commands = [h for h in rows(decoded, "party") if h.get("turn") == "command"]
            if commands and commands[0].get("hero") != arts.get("hero") and not (commands[0].get("status", 0) & 0x800):
                issue("Arts hero differs from command owner")
        seats = raw.get("seats", [])
        require(isinstance(seats, list) and len(seats) <= 3)
        visible = view.get("tab") == "party"
        counts["views"] += visible
        poses = view.get("poses") if visible and fighting else None
        if poses is not None:
            require(isinstance(poses, list) and len(poses) <= 8)
            counts["pose_views"] += 1
            counts["max_poses"] = max(counts["max_poses"], max(map(number, poses), default=0))
        capture = view.get("capture") if visible and fighting else None
        if isinstance(capture, dict):
            counts["capture_views"] += 1
            for key in ("attempts", "empty", "repeats", "best"):
                counts[key] = max(counts[key], number(capture[key]))
            if capture["best"] > burst_limit or capture["attempts"] > attempt_limit:
                issue("Idle capture exceeds the lineup budget")
            if all(k in capture for k in ("target", "stride", "spanMs")):
                target, stride, span = (number(capture[k]) for k in ("target", "stride", "spanMs"))
                if (not 1 <= target <= burst_limit or not stride or capture["best"] > target
                        or (adaptive and (target, stride) != (attempt_limit, 2))):
                    issue("Invalid idle capture settings")
                elif capture["best"] and (best_capture is None or capture["best"] > best_capture[0]):
                    best_capture = (capture["best"], target, stride, span)
            elif forward_only:
                issue("Missing idle capture settings")
            if diagnostics:
                summary, waiting = capture_summary(capture, issue)
                # A cleared lineup can send a final waiting sample at KO.
                if summary and (battle not in summaries or not waiting):
                    summaries[battle] = summary
            shifts = ()
            if any(k in capture for k in SHIFT_KEYS):
                adjusted, peak, join = (capture.get(k) for k in SHIFT_KEYS)
                # The peak includes the wrap. A 128 x 128 tile spans at most
                # 719 quarter pixels diagonally, before any correction.
                if ("loopSteps" not in capture or
                        not all(type(v) is int and v >= 0 for v in (adjusted, peak, join)) or
                        adjusted > number(capture["loopSteps"]) or not join <= peak <= 719 or
                        (not capture["loopSteps"] and peak)):
                    issue("Invalid idle portrait shift counters")
                else:
                    shifts = (adjusted, peak, join)
            lock_line = None
            if "lock" in capture or (lock_reports and capture.get("loopSteps")):
                lock_line = lock_summary(capture.get("lock"), capture.get("loopSteps"), forward_only)
                if lock_line is None:
                    issue("Invalid idle portrait lock counters")
            if forward_only:
                length, pgxp, subpixel = (capture.get(key) for key in ("loopSteps", "pgxpSteps", "subpixelSteps"))
                if (not all(type(v) is int for v in (length, pgxp, subpixel))
                        or not 0 <= subpixel <= pgxp <= length):
                    issue("Invalid idle portrait PGXP counters")
                elif length and lock_line:
                    lock_line += (f"\n  PGXP enabled on {pgxp}/{length} steps. "
                                  f"Subpixel coordinates used on {subpixel}/{length} steps.")
            if adaptive and "loopSteps" in capture:
                length, duration, holds = (number(capture[k]) for k in ("loopSteps", "loopMs", "holds"))
                returning = capture.get("returnTrip")
                expected_ms = (length * 1000 + IDLE_FPS // 2) // IDLE_FPS
                if (type(returning) is not bool or (length and not min_steps <= length <= pose_limit)
                        or duration != expected_ms or holds > length or (returning and (not length or forward_only))):
                    issue("Invalid idle loop timing")
                else:
                    if lock_line:
                        # Keep the most recent state, including a pending or failed lock.
                        locks[battle] = lock_line
                    if length:
                        loops.add((battle, length, duration, returning, holds, shifts))
                        if poses is not None and length not in poses:
                            issue("Selected idle loop differs from the displayed step count")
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
                if group == "enemies" and card.get("portrait") in ("model", "gimard", "icon"):
                    counts[card["portrait"]] += 1
                    if poses is not None:
                        n = poses[i] if i < len(poses) else 0
                        if (n > 0) != (card["portrait"] == "model") or 1 < n < min_steps or n > pose_limit:
                            issue(f"{label} inconsistent portrait and pose count")
                        if card.get("poseStep") is not None:
                            step = number(card["poseStep"])
                            if step >= n or n < min_steps or view.get("motion") is not True:
                                issue(f"{label} invalid idle step")
                            else:
                                steps.add(step)
                        # The 4 Hz report samples only a fraction of the animation.
                        # Use one continuous WebView probe, never add repeated counters.
                        probe = card.get("playback")
                        if (isinstance(probe, dict) and min_steps <= n <= pose_limit and view.get("motion")
                                and not (sample.get("paused") or view.get("paused") or unit.get("hp") == 0)):
                            elapsed, changes, distinct, target = (
                                number(probe[k]) for k in ("ms", "changes", "distinct", "target"))
                            gap = number(probe["maxGapMs"]) if "maxGapMs" in probe else None
                            skipped = number(probe["skipped"]) if "skipped" in probe else None
                            if (not target or (adaptive and target != IDLE_FPS) or distinct > min(n, changes + 1)
                                    or (gap is not None and gap > elapsed + 1)):
                                issue(f"{label} invalid idle playback counters")
                            elif longest_probe is None or elapsed > longest_probe[0]:
                                longest_probe = (elapsed, changes, distinct, target, n, gap, skipped)
                    if card["portrait"] == "model" and unit.get("modelSlot") not in range(8):
                        issue(f"{label} model portrait without a texture slot")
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
          f"{counts['results']} result transitions, {counts['loading']} loading, "
          f"{counts['unreadable']} unreadable in field or battle")
    if counts["capture_views"]:
        print(f"Idle capture maxima per lineup — {counts['attempts']} requests, {counts['empty']} empty, "
              f"{counts['repeats']} repeated, {counts['best']} distinct in a burst.")
    if best_capture:
        best, target, stride, span = best_capture
        result = f"{best} distinct poses" if adaptive else f"{best}/{target} poses"
        print(f"Best burst reached {result} in {span} ms, sampling every {stride} emulated frames.")
    recorded = recorded_pacing(report["samples"], captures, traces)
    for battle, summary in sorted(summaries.items())[:16]:
        print(f"Battle {battle} — {summary}")
        if battle in recorded:
            t = recorded[battle]
            print(f"  Within recording — {t['pairs']} live intervals in {t['ms']} ms. "
                  f"Gaps over 50 ms — {t['gaps']}, including {t['long_gaps']} over 100 ms.")
    for battle, length, duration, returning, holds, shifts in sorted(loops)[:16]:
        mode = "forward and back" if returning else "forward"
        print(f"Battle {battle} idle loop — {length} steps in {duration} ms, {mode}, {holds} held step{'s' if holds != 1 else ''}.")
        if shifts:
            adjusted, peak, join = shifts
            print(f"Portrait center before correction moved up to {peak / 4:.2f} px per step "
                  f"and {join / 4:.2f} px at the wrap. Adjusted {adjusted}/{length} steps.")
    for battle, lock_line in sorted(locks.items())[:16]:
        print(f"Battle {battle} — {lock_line}")
    if counts["pose_views"] or counts["victory"]:
        unit = "animation steps" if adaptive else "model poses"
        if diagnostics:
            unit = "stored portrait step" + ("s" if counts['max_poses'] != 1 else "")
        print(f"Up to {counts['max_poses']} {unit}, {len(steps)} distinct idle step{'s' if len(steps) != 1 else ''} observed in report samples, "
              f"{counts['victory']} victory views.")
    if longest_probe and longest_probe[0] >= MIN_PROBE_MS:
        elapsed, changes, distinct, target, n, gap, skipped = longest_probe
        rate, unit = ("steps/s", "steps") if adaptive else ("pose changes/s", "poses")
        detail = ""
        if gap is not None:
            detail += f" Longest gap {gap} ms."
        if skipped is not None:
            detail += f" Probe skipped {skipped} timeline step{'s' if skipped != 1 else ''}."
        probe = "Fallback loop timing probe" if diagnostics else "WebView timing probe"
        print(f"{probe} saw {1000 * changes / elapsed:.1f} {rate} "
              f"(target {target}/s), {distinct}/{n} distinct {unit} over {elapsed} ms.{detail} "
              "Display FPS is unmeasured.")
    elif counts["max_poses"] >= 3:
        label = "Fallback loop playback" if diagnostics else "Playback"
        print(f"{label} rate unmeasured. At least one second of WebView timing is needed.")
    print(f"{counts['views']} Party views, {counts['marks']} marks, {counts['pictures']} images, "
          f"{number(report.get('shotFailures', 0))} failed captures, {number(report.get('dropped', 0))} older samples removed")
    if counts["turns"] or counts["model"] or counts["icon"] or counts["gimard"]:
        print(f"Live Arts in {counts['turns']} samples, {counts['boosted']} with extended gauge. "
              f"Enemy card readings with {counts['model']} models, {counts['gimard']} illustrations, "
              f"{counts['icon']} icons.")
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
    parser.add_argument("--frames", action="store_true", help="List individual live portrait draws around marks.")
    args = parser.parse_args()
    try:
        raise SystemExit(review(*load(args.report), frames=args.frames))
    except (OSError, ValueError, KeyError, TypeError, AttributeError, RuntimeError, zipfile.BadZipFile, zlib.error):
        parser.error("Unreadable, unsupported or oversized Mistfall battle ZIP.")
