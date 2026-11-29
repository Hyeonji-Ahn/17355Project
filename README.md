# 17-355 course project
comparing an LLM's answers with a static sign analysis (built on HW5, using Soot) on the same questions about small Java programs, scored against exact ground truth.

## Running it (in Codespaces)

Open the repo in GitHub Codespaces

```bash
./gradlew build -x test         # compile 
./gradlew groundTruth           # -> results/ground_truth.json
```

## How questions are marked
 
Each test program in `src/main/java/programs/` is a class with one static method `f` that takes 1 or 2 `int` parameters. A call to `Probe.observe` marks a question:
 
```java
public static void f(int x) {
    int y = x * x;
    Probe.observe("q1", y);   // question q1: what sign can y have here?
}
```

## What the ground-truth runner does
 
1. Lists every program in `src/main/java/programs/` and reads its source to find its probe ids (`q1`, `q2`, ...).
2. Calls `f` on every input from −10 to 10
3. Records every value seen at each probe. After all runs, this is the exact set of values the variable can take at that point.
4. Converts each set to a sign:
   | Values seen | Sign |
   |---|---|
   | all negative | `NEG` |
   | all zero | `ZERO` |
   | all positive | `POS` |
   | more than one of these | `TOP` |
   | probe never reached | `BOTTOM` |
5. Writes the results to `results/ground_truth.json`.
If a run throws an exception (for example, division by zero), it is counted as a crash and the runner moves on. Probe values recorded before the crash still count.
 
This is the most precise correct answer for the bounded input range. The static analysis and the LLM will later be scored against it:
- an answer is **sound** if it covers the true sign (`TOP` always does)
- an answer is **exact** if it equals the true sign

## Test programs

This table describes what each program tests.

| Program | What it tests | True sign(s) |
|---|---|---|
| SL01 | constants | q1 POS, q2 POS |
| SL02 | `x * x` can be 0 | TOP |
| SL03 | `x * x + 1` is always positive | POS |
| SL04 | `x - x` is always 0 | ZERO |
| SL05 | negative product; division by a positive | q1 NEG, q2 NEG |
| SL06 | `x + 20` is positive only because x ≥ −10 | POS |
| SL07 | multiplying by zero | q1 ZERO, q2 POS |
| SL08 | product of two unknowns; `z - z` | q1 TOP, q2 ZERO |
| SL09 | `3 - 5`, then squared | q1 NEG, q2 POS |
| SL10 | integer division truncates: `10/3`, `2/5` | q1 POS, q2 ZERO |
| BR01 | `1` or `-1` joined | TOP |
| BR02 | `x` only on the branch where `x > 0` | POS |
| BR03 | absolute value includes 0 | TOP |
| BR04 | `x / 20` is 0 for x in 1..10 | q1 ZERO, q2 ZERO |
| BR05 | `0` or `3` joined | TOP |
| BR06 | both branches positive | POS |
| BR07 | infeasible inner branch | POS |
| BR08 | `|x − y|` includes 0 when x == y | TOP |
| BR09 | probe only reached for x in 0..3 | NEG |
| BR10 | `x * x`, with 0 replaced by 1 | POS |
