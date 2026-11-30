package project;

import hw5.IntraSignAnalysis;
import hw5.Sigma;
import soot.Body;
import soot.G;
import soot.Local;
import soot.Scene;
import soot.SootClass;
import soot.SootMethod;
import soot.Unit;
import soot.Value;
import soot.jimple.IntConstant;
import soot.jimple.InvokeExpr;
import soot.jimple.Stmt;
import soot.jimple.StringConstant;
import soot.options.Options;
import soot.toolkits.graph.ExceptionalUnitGraph;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs the HW5 sign analysis on every test program and records its answer at each probe.
 * Usage: ./gradlew staticAnalysis   (writes results/static.json)
 */
public class StaticRunner {
    public static void main(String[] args) throws Exception {
        Path out = Paths.get(args.length > 0 ? args[0] : "results/static.json");
        List<String> programs = Programs.list();

        // Same Soot setup as the HW5 tests (AnalysisTest.initTest), pointed at the main classes.
        G.reset();
        String sep = System.getProperty("file.separator");
        Options.v().set_soot_classpath("build" + sep + "classes" + sep + "java" + sep + "main");
        Options.v().set_prepend_classpath(true);
        Options.v().set_keep_line_number(true);
        Options.v().set_allow_phantom_refs(true);
        Options.v().setPhaseOption("jb", "use-original-names:true");

        Map<String, SootClass> classes = new LinkedHashMap<>();
        for (String name : programs) {
            SootClass c = Scene.v().loadClassAndSupport("programs." + name);
            c.setApplicationClass();
            classes.put(name, c);
        }
        Scene.v().loadNecessaryClasses();

        StringBuilder json = new StringBuilder("{\n  \"tool\": \"hw5-sign\",\n  \"answers\": [\n");
        boolean first = true;

        for (Map.Entry<String, SootClass> entry : classes.entrySet()) {
            String name = entry.getKey();
            SootMethod f = entry.getValue().getMethodByName("f");
            Body body = f.retrieveActiveBody();

            // Entry state: parameters TOP, every other local BOTTOM.
            //parameter starts at TOP, becuase we know that it is value from -10 to 10.
            Sigma entrySigma = new Sigma(body.getLocals(), Sigma.L.Bottom);
            for (int i = 0; i < f.getParameterCount(); i++) {
                entrySigma.map.put(body.getParameterLocal(i), Sigma.L.Top);
            }

            IntraSignAnalysis analysis = new IntraSignAnalysis(new ExceptionalUnitGraph(body), null, entrySigma);
            analysis.run();

            System.out.println("=== " + name + " ===");
            for (Unit u : body.getUnits()) {
                Stmt s = (Stmt) u;
                System.out.printf("  %-60s %s%n", s, analysis.getFlowBefore(u));
                if (!isProbe(s)) {
                    continue;
                }
                InvokeExpr call = s.getInvokeExpr();
                String probe = ((StringConstant) call.getArg(0)).value;
                String answer = toDomain(signOf(call.getArg(1), analysis.getFlowBefore(u)));

                if (!first) {
                    json.append(",\n");
                }
                first = false;
                json.append("    {\"program\": \"").append(name)
                        .append("\", \"probe\": \"").append(probe)
                        .append("\", \"answer\": \"").append(answer)
                        .append("\", \"line\": ").append(s.getJavaSourceStartLineNumber())
                        .append("}");
            }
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

    private static boolean isProbe(Stmt s) {
        if (!s.containsInvokeExpr()) {
            return false;
        }
        SootMethod m = s.getInvokeExpr().getMethod();
        return m.getName().equals("observe")
                && m.getDeclaringClass().getName().equals(Probe.class.getName());
    }

    private static Sigma.L signOf(Value v, Sigma sigma) {
        if (v instanceof IntConstant) {
            return Sigma.signOfInt(((IntConstant) v).value);
        }
        if (v instanceof Local) {
            Sigma.L sign = sigma.map.get(v);
            return sign == null ? Sigma.L.Top : sign;
        }
        return Sigma.L.Top;
    }

    private static String toDomain(Sigma.L sign) {
        switch (sign) {
            case N: return "NEG";
            case Z: return "ZERO";
            case P: return "POS";
            case Bottom: return "BOTTOM";
            default: return "TOP";
        }
    }
}
