#!/usr/bin/env python3
"""Score the static analysis and every LLM run against the ground truth.

    python3 scripts/score.py

Reads  results/ground_truth.json, results/static.json (if present), results/llm/*/run*.json
Writes results/scores.csv   one row per (tool, run, program, probe)
       results/summary.md   per tool and difficulty group: % sound, % exact, invalid answers,
                            and, for LLMs, whether all runs agreed

Definitions (HW5 sign lattice: BOTTOM < NEG, ZERO, POS < TOP):
  sound  the answer covers the true sign: answer == TOP, or answer == truth, or truth == BOTTOM
  exact  the answer equals the true sign (the most precise sound answer)
"""
import csv
import json
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESULTS = ROOT / "results"
GROUP_ORDER = ["straight-line", "branches", "loops", "calls", "fields-aliasing", "other"]


def sound(answer, truth):
    if answer == "INVALID":
        return False
    return truth == "BOTTOM" or answer == "TOP" or answer == truth


def load_answers(path):
    data = json.loads(path.read_text())
    return data.get("tool", path.stem), data.get("run", 1), {
        (a["program"], a["probe"]): a["answer"] for a in data["answers"]}


def pct(n, d):
    return f"{100 * n / d:.0f}%" if d else "-"


def main():
    truth_data = json.loads((RESULTS / "ground_truth.json").read_text())
    truth = {(p["program"], p["probe"]): p for p in truth_data["probes"]}

    sources = []
    if (RESULTS / "static.json").exists():
        sources.append(RESULTS / "static.json")
    sources += sorted((RESULTS / "llm").glob("*/run*.json"))
    if not sources:
        raise SystemExit("No answers found. Run the static analysis and/or scripts/llm_runner.py first.")

    rows = []
    for path in sources:
        tool, run, answers = load_answers(path)
        for key, t in truth.items():
            answer = answers.get(key, "MISSING")
            rows.append({"tool": tool, "run": run, "program": key[0], "probe": key[1],
                         "group": t["group"], "truth": t["sign"], "answer": answer,
                         "sound": sound(answer, t["sign"]), "exact": answer == t["sign"]})

    with (RESULTS / "scores.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)

    # Aggregate per tool and group (all runs pooled).
    stats = defaultdict(lambda: {"n": 0, "sound": 0, "exact": 0, "invalid": 0})
    per_probe = defaultdict(set)  # (tool, program, probe) -> answers across runs
    runs_per_tool = defaultdict(set)
    for r in rows:
        for g in (r["group"], "all"):
            s = stats[(r["tool"], g)]
            s["n"] += 1
            s["sound"] += r["sound"]
            s["exact"] += r["exact"]
            s["invalid"] += r["answer"] in ("INVALID", "MISSING")
        per_probe[(r["tool"], r["program"], r["probe"], r["group"])].add(r["answer"])
        runs_per_tool[r["tool"]].add(r["run"])

    tools = list(dict.fromkeys(r["tool"] for r in rows))
    groups = [g for g in GROUP_ORDER if any(t["group"] == g for t in truth.values())] + ["all"]

    lines = ["# Results", "",
             f"Ground truth: every input in [{truth_data['range'][0]}, {truth_data['range'][1]}], "
             f"{len(truth)} probes in {len({k[0] for k in truth})} programs.", "",
             "| Tool | Group | Answers | Sound | Exact | Invalid | Runs agree |",
             "|---|---|---|---|---|---|---|"]
    for tool in tools:
        multi_run = len(runs_per_tool[tool]) > 1
        for g in groups:
            s = stats[(tool, g)]
            if not s["n"]:
                continue
            agree = "-"
            if multi_run:
                probes = [v for k, v in per_probe.items() if k[0] == tool and (g == "all" or k[3] == g)]
                agree = pct(sum(len(v) == 1 for v in probes), len(probes))
            lines.append(f"| {tool} | {g} | {s['n']} | {pct(s['sound'], s['n'])} | "
                         f"{pct(s['exact'], s['n'])} | {s['invalid']} | {agree} |")

    # Per-probe comparison table: truth vs each tool (first run for LLMs, all runs if they differ).
    lines += ["", "## Per probe", "",
              "| Program | Probe | Truth | " + " | ".join(tools) + " |",
              "|---|---|---|" + "---|" * len(tools)]
    for (prog, probe), t in sorted(truth.items()):
        cells = []
        for tool in tools:
            answers = sorted({r["answer"] for r in rows
                              if r["tool"] == tool and r["program"] == prog and r["probe"] == probe})
            cell = "/".join(answers)
            if not all(sound(a, t["sign"]) for a in answers):
                cell += " ✗"  # at least one unsound answer
            cells.append(cell)
        lines.append(f"| {prog} | {probe} | {t['sign']} | " + " | ".join(cells) + " |")
    lines += ["", "✗ = at least one run gave an unsound answer (missed a sign that actually occurs)."]

    (RESULTS / "summary.md").write_text("\n".join(lines) + "\n")
    print("\n".join(lines[:len(lines)]))
    print(f"\nWrote {RESULTS / 'scores.csv'} and {RESULTS / 'summary.md'}")


if __name__ == "__main__":
    main()
