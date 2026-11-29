package programs;

import project.Probe;

public class SL08 {
    public static void f(int x, int y) {
        int z = x * y;
        Probe.observe("q1", z);
        int w = z - z;
        Probe.observe("q2", w);
    }
}
