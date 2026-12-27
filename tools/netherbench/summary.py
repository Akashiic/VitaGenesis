#!/usr/bin/env python3
"""summary.py <output dir> <scenario> [scenario ...]

Puts the runs of tools/netherbench.sh together: summary.csv (one row per scenario and measure, and the spread between
the seeds) and summary.md (the same as tables). Percentiles are taken over the samples of all seeds together.
"""
import csv
import glob
import math
import os
import re
import sys

STAGES = ("TERRAIN", "POPULATE", "MODS")
PHASES = ("EMPTY", "STILL", "NOMOBS", "MOBS", "NOMOBS2", "FLY1", "FLY10", "FLY20")
COLUMNS = ("mean", "p50", "p95", "p99", "max", "samples", "seed_min", "seed_max")


def rows(path):
    with open(path, encoding="utf-8") as f:
        return list(csv.DictReader(f))


def stats(seeds):
    """seeds: one list of values per run."""
    seeds = [s for s in seeds if s]
    if not seeds:
        return None
    values = sorted(v for s in seeds for v in s)
    at = lambda q: values[max(0, math.ceil(q * len(values)) - 1)]
    means = [sum(s) / len(s) for s in seeds]
    return (sum(values) / len(values), at(.5), at(.95), at(.99), values[-1], len(values), min(means), max(means))


def scenario(out, name):
    """measure -> statistics, in the order of the report"""
    chunks, ticks, made, wall, each, cascades = [], [], {}, [], [], []
    for run in sorted(glob.glob(os.path.join(glob.escape(out), name, "*", ""))):
        text = ""
        if os.path.exists(run + "summary.txt"):
            with open(run + "summary.txt", encoding="utf-8") as f:
                text = f.read()
        if "\nRESULT OK" not in text:
            print("skipped, not finished:", run, file=sys.stderr)
            continue
        chunks.append(rows(run + "chunks.csv"))
        ticks.append(rows(run + "ticks.csv"))
        n, ms = re.search(r"^GEN (\d+) chunks asked, ([\d.]+) ms each", text, re.M).groups()
        wall.append([float(ms)])
        each.append([float(ms) * int(n) / sum(r["stage"] == "TERRAIN" for r in chunks[-1])])
        cascades.append([int(re.search(r"^CASCADES (\d+)", text, re.M).group(1)) * 100 / int(n)])
        for phase, c, m in re.findall(r"^TICK (\w+) .*?; (\d+) chunks made .*?, (\d+) mobs", text, re.M):
            made.setdefault(phase, []).append((int(c), int(m)))
    result = {"wait per chunk asked for, ms": stats(wall), "whole cost per chunk made, ms": stats(each)}
    for s in STAGES:
        of = [[r for r in run if r["stage"] == s] for run in chunks]
        result[s.lower() + ", ms"] = stats([[float(r["own_ms"]) for r in run] for run in of])
        result[s.lower() + " with what it set off, ms"] = stats([[float(r["total_ms"]) for r in run] for run in of])
        result[s.lower() + ", KB"] = stats([[float(r["kb"]) for r in run] for run in of])
    result["cascades per 100 chunks"] = stats(cascades)
    for biome in sorted({r["biome"] for run in chunks for r in run}):
        for s in STAGES[:2]:
            result[f"{s.lower()} in {biome}, ms"] = stats(
                [[float(r["own_ms"]) for r in run if r["stage"] == s and r["biome"] == biome] for run in chunks])
    for p in PHASES:
        for column in ("server", "nether"):
            result[f"tick {p} {column}, ms"] = stats(
                [[float(r[column + "_ms"]) for r in run if r["phase"] == p] for run in ticks])
        result[f"tick {p} chunks made"] = stats([[c] for c, _ in made.get(p, [])])
        result[f"tick {p} mobs"] = stats([[m] for _, m in made.get(p, [])])
    return {k: v for k, v in result.items() if v}


def main(out, *names):
    data = {n: scenario(out, n) for n in names}
    data = {n: d for n, d in data.items() if len(d) > 1}
    if not data:
        sys.exit("no finished run")
    with open(os.path.join(out, "summary.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(("scenario", "measure") + COLUMNS)
        for n, d in data.items():
            for measure, s in d.items():
                w.writerow([n, measure] + [f"{v:.3f}" if isinstance(v, float) else v for v in s])

    lines = []
    with open(os.path.join(out, "machine.txt"), encoding="utf-8") as f:
        lines += ["- " + line.strip() for line in f] + [""]

    def table(title, measures):
        lines.extend([f"## {title}", "", "| measure | scenario | mean | p50 | p95 | p99 | max | mean of each seed |",
                      "|---|---|---|---|---|---|---|---|"])
        for m in measures:
            for n, d in data.items():
                if m in d:
                    mean, p50, p95, p99, top, count, low, high = d[m]
                    if count <= 5:  # one value per seed: percentiles would say nothing
                        lines.append(f"| {m} | {n} | {mean:.2f} | | | | | {low:.2f} to {high:.2f} |")
                    else:
                        lines.append(f"| {m} | {n} | {mean:.2f} | {p50:.2f} | {p95:.2f} | {p99:.2f} | {top:.2f} "
                                     f"| {low:.2f} to {high:.2f} |")
        lines.append("")

    every = list(dict.fromkeys(m for d in data.values() for m in d))
    table("Generation", [m for m in every if not m.startswith("tick")])
    table("Ticks", [m for m in every if m.startswith("tick")])
    text = "\n".join(lines)
    with open(os.path.join(out, "summary.md"), "w", encoding="utf-8") as f:
        f.write(text)
    print(text)


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    main(*sys.argv[1:])
