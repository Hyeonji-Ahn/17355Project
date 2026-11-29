package project;

import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Marks a "question" in a test program: what sign(s) can this value have here?
 *
 * The call does nothing that affects the program. At runtime it records every
 * value seen at each probe, which gives us the ground truth. The static analysis
 * treats it as an ordinary void call (IntraSignAnalysis.flowThrough skips it), and
 * the LLM is asked about each probe id.
 */
public final class Probe {
    private static final Map<String, TreeSet<Integer>> SEEN = new TreeMap<>();

    private Probe() {
    }

    public static void observe(String id, int value) {
        SEEN.computeIfAbsent(id, k -> new TreeSet<>()).add(value);
    }

    public static void reset() {
        SEEN.clear();
    }

    public static Map<String, TreeSet<Integer>> results() {
        return SEEN;
    }
}
