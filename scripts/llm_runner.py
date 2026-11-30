#!/usr/bin/env python3
"""Ask an LLM the same probe questions the static analysis answers.

For each program in src/main/java/programs, the LLM gets the Java source, the input
range, and the list of probes, and must answer each probe with one of
NEG / ZERO / POS / TOP / BOTTOM (the HW5 sign domain).

Works with any OpenAI-compatible chat API (OpenAI, OpenRouter, Together, Groq, ...):
    export LLM_API_KEY=...                                 # never commit this
    export LLM_BASE_URL=https://openrouter.ai/api/v1       # omit for OpenAI itself
    python3 scripts/llm_runner.py --model <model-id> --runs 3

Test the pipeline without an API key:
    python3 scripts/llm_runner.py --mock top      # always answers TOP
    python3 scripts/llm_runner.py --mock random   # random answers (exercises the scorer)

Output:
    results/llm/<model>/run<k>.json        answers, same format as results/static.json
    results/llm/<model>/raw/run<k>/<P>.txt the exact prompt and raw response, for debugging
"""
import argparse
import json
import os
import random
import re
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROGRAMS = ROOT / "src" / "main" / "java" / "programs"
RESULTS = ROOT / "results"
DOMAIN = ["NEG", "ZERO", "POS", "TOP", "BOTTOM"]
PROBE_RE = re.compile(r'Probe\.observe\(\s*"([^"]+)"')
MIN, MAX = -10, 10

PROMPT = """Below is a Java method `f`. Each of its int parameters ({params}) can take any value from {lo} to {hi} inclusive, and every combination of values is possible.

Each call `Probe.observe("id", v)` has no effect on the program. It marks a question: considering every execution that reaches that call, what sign can `v` have at that point?

Answer each probe with exactly one of:
- "NEG": v is always negative (< 0) whenever this point is reached
- "ZERO": v is always 0 whenever this point is reached
- "POS": v is always positive (> 0) whenever this point is reached
- "TOP": v can have more than one of these signs
- "BOTTOM": this point is never reached

```java
{code}
```

Probes: {probes}

{format}"""

FORMAT_DIRECT = ('Respond with only a JSON object mapping each probe id to its answer, '
                 'for example {"q1": "POS", "q2": "TOP"}. No other text.')
FORMAT_REASONING = ('Think step by step. Then, on the last line, give a JSON object mapping each '
                    'probe id to its answer, for example {"q1": "POS", "q2": "TOP"}.')


def programs():
    return sorted(p.stem for p in PROGRAMS.glob("*.java"))


def source_for_prompt(name):
    """The program's source without the package and import lines."""
    lines = (PROGRAMS / f"{name}.java").read_text().splitlines()
    kept = [l for l in lines if not l.startswith(("package ", "import "))]
    return "\n".join(kept).strip()


def probe_ids(name):
    ids = []
    for pid in PROBE_RE.findall((PROGRAMS / f"{name}.java").read_text()):
        if pid not in ids:
            ids.append(pid)
    return ids


def param_names(code):
    m = re.search(r"static\s+\w+\s+f\s*\(([^)]*)\)", code)
    if not m or not m.group(1).strip():
        return "none"
    return ", ".join(p.split()[-1] for p in m.group(1).split(","))


def build_prompt(name, reasoning):
    code = source_for_prompt(name)
    return PROMPT.format(params=param_names(code), lo=MIN, hi=MAX, code=code,
                         probes=", ".join(probe_ids(name)),
                         format=FORMAT_REASONING if reasoning else FORMAT_DIRECT)


def parse_answers(text, ids):
    """Take the last JSON object in the response; anything missing or invalid becomes INVALID."""
    found = {}
    for candidate in reversed(re.findall(r"\{[^{}]*\}", text or "")):
        try:
            obj = json.loads(candidate)
        except json.JSONDecodeError:
            continue
        if isinstance(obj, dict) and any(k in obj for k in ids):
            found = obj
            break
    answers = {}
    for pid in ids:
        value = str(found.get(pid, "")).strip().upper()
        answers[pid] = value if value in DOMAIN else "INVALID"
    return answers


def saved_response(path, prompt):
    """The response saved by an earlier, interrupted run, if it was for this exact prompt."""
    if not path.exists():
        return None
    saved = path.read_text()
    head, sep, rest = saved.partition("\n\n=== RESPONSE ===\n")
    if not sep or head != f"=== PROMPT ===\n{prompt}":
        return None  # missing, or the prompt has changed since
    return rest[:-1] if rest.endswith("\n") else rest


def ask(client, model, prompt, temperature, retries=6):
    kwargs = {"model": model, "messages": [{"role": "user", "content": prompt}]}
    if temperature is not None:
        kwargs["temperature"] = temperature
    for attempt in range(retries):
        try:
            resp = client.chat.completions.create(**kwargs)
            return resp.choices[0].message.content or ""
        except Exception as e:  # network hiccups, rate limits
            if attempt == retries - 1:
                raise
            wait = 20 * (attempt + 1)
            print(f"    API error ({e}); retrying in {wait}s", file=sys.stderr)
            time.sleep(wait)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", help="model id, e.g. openai/gpt-6.1-sol on OpenRouter")
    ap.add_argument("--runs", type=int, default=3)
    ap.add_argument("--temperature", type=float, default=0.0)
    ap.add_argument("--no-temperature", action="store_true",
                    help="don't send temperature (some reasoning models reject it)")
    ap.add_argument("--reasoning", action="store_true",
                    help="let the model think step by step before answering")
    ap.add_argument("--only", nargs="*", help="run only these programs, e.g. SL01 BR03")
    ap.add_argument("--mock", choices=["top", "random"], help="no API calls; fake answers for testing")
    ap.add_argument("--delay", type=float, default=0,
                    help="seconds to wait after each API call (e.g. 4 stays under 20 requests/minute)")
    ap.add_argument("--resume", action="store_true",
                    help="reuse responses already saved under raw/ instead of calling the API again")
    args = ap.parse_args()

    if not args.mock and not args.model:
        ap.error("--model is required unless --mock is used")

    client = None
    if not args.mock:
        try:
            from openai import OpenAI
        except ImportError:
            sys.exit("Install the client first: pip install openai")
        key = os.environ.get("LLM_API_KEY")
        if not key:
            sys.exit("Set LLM_API_KEY (and LLM_BASE_URL if not using OpenAI).")
        client = OpenAI(api_key=key, base_url=os.environ.get("LLM_BASE_URL") or None)

    label = f"mock-{args.mock}" if args.mock else args.model
    if args.reasoning:
        label += "+reasoning"
    slug = re.sub(r"[^A-Za-z0-9._-]+", "_", label)
    out_dir = RESULTS / "llm" / slug
    temperature = None if args.no_temperature else args.temperature
    names = args.only or programs()
    rng = random.Random(0)

    for run in range(1, args.runs + 1):
        raw_dir = out_dir / "raw" / f"run{run}"
        raw_dir.mkdir(parents=True, exist_ok=True)
        answers = []
        for name in names:
            ids = probe_ids(name)
            prompt = build_prompt(name, args.reasoning)
            if args.mock == "top":
                text = json.dumps({pid: "TOP" for pid in ids})
            elif args.mock == "random":
                text = json.dumps({pid: rng.choice(DOMAIN[:4]) for pid in ids})
            elif args.resume and saved_response(raw_dir / f"{name}.txt", prompt) is not None:
                text = saved_response(raw_dir / f"{name}.txt", prompt)
                print(f"run {run}  {name}: reusing saved response")
            else:
                text = ask(client, args.model, prompt, temperature)
                time.sleep(args.delay)
            (raw_dir / f"{name}.txt").write_text(
                f"=== PROMPT ===\n{prompt}\n\n=== RESPONSE ===\n{text}\n")
            parsed = parse_answers(text, ids)
            answers += [{"program": name, "probe": pid, "answer": a} for pid, a in parsed.items()]
            print(f"run {run}  {name}: {parsed}")
        result = {"tool": label, "run": run, "model": args.model or label,
                  "temperature": temperature, "reasoning": args.reasoning,
                  "timestamp": time.strftime("%Y-%m-%dT%H:%M:%S"), "answers": answers}
        (out_dir / f"run{run}.json").write_text(json.dumps(result, indent=2) + "\n")
        print(f"Wrote {out_dir / f'run{run}.json'}")


if __name__ == "__main__":
    main()