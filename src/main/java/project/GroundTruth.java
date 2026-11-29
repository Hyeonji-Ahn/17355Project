package project;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Computes the ground truth for every test program: runs f(...) on every input
 * in [MIN, MAX] (all combinations, for one or two int parameters) and records the
 * exact set of values seen at each probe. This is the "optimal" answer (OPT,
 * textbook Ch. 6.3) for the bounded input range.
 *
 * Usage: ./gradlew groundTruth   (writes results/ground_truth.json)
 */
public class GroundTruth {
    public static final int MIN = -10;
    public static final int MAX = 10;

    public static void main(String[] args) throws Exception {
        Path out = Paths.get(args.length > 0 ? args[0] : "results/ground_truth.json");
        List<String> programs = Programs.list();

        StringBuilder json = new StringBuilder();
        json.append("{\n  \"range\": [").append(MIN).append(", ").append(MAX).append("],\n");
        json.append("  \"probes\": [\n");
        boolean first = true;

        for (String name : programs) {
            Method f = findF(Class.forName("programs." + name));
            int arity = f.getParameterCount();
            Probe.reset();
            int runs = 0;
            int crashes = 0;

            for (int[] input : inputs(arity)) {
                Object[] boxed = new Object[arity];
                for (int i = 0; i < arity; i++) {
                    boxed[i] = input[i];
                }
                runs++;
                try {
                    f.invoke(null, boxed);
                } catch (InvocationTargetException e) {
                    // e.g. division by zero; probes reached before the crash still count
                    crashes++;
                }
            }

            Map<String, TreeSet<Integer>> seen = Probe.results();
            for (String probe : Programs.probeIds(name)) {
                TreeSet<Integer> values = seen.getOrDefault(probe, new TreeSet<>());
                if (!first) {
                    json.append(",\n");
                }
                first = false;
                json.append("    {\"program\": \"").append(name)
                        .append("\", \"group\": \"").append(Programs.group(name))
                        .append("\", \"probe\": \"").append(probe)
                        .append("\", \"sign\": \"").append(Signs.alpha(values))
                        .append("\", \"runs\": ").append(runs)
                        .append(", \"crashes\": ").append(crashes)
                        .append(", \"values\": ").append(values.toString())
                        .append("}");
            }
            System.out.printf("%-6s %d inputs, %d crashed, probes %s%n",
                    name, runs, crashes, Programs.probeIds(name));
        }
        json.append("\n  ]\n}\n");

        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out, StandardCharsets.UTF_8))) {
            w.print(json);
        }
        System.out.println("Wrote " + out);
    }

    static Method findF(Class<?> c) {
        for (Method m : c.getDeclaredMethods()) {
            if (m.getName().equals("f") && Modifier.isStatic(m.getModifiers())) {
                for (Class<?> p : m.getParameterTypes()) {
                    if (p != int.class) {
                        throw new IllegalArgumentException(c.getName() + ".f must take only int parameters");
                    }
                }
                return m;
            }
        }
        throw new IllegalArgumentException(c.getName() + " has no static method f");
    }

    /** All input tuples of the given arity with each entry in [MIN, MAX]. */
    static List<int[]> inputs(int arity) {
        List<int[]> result = new ArrayList<>();
        result.add(new int[0]);
        for (int i = 0; i < arity; i++) {
            List<int[]> next = new ArrayList<>();
            for (int[] prefix : result) {
                for (int v = MIN; v <= MAX; v++) {
                    int[] t = java.util.Arrays.copyOf(prefix, prefix.length + 1);
                    t[prefix.length] = v;
                    next.add(t);
                }
            }
            result = next;
        }
        return result;
    }
}
