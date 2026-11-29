package programs;

import project.Probe;

public class SL03 {
    public static void f(int x) {
        int y = x * x;
        int z = y + 1;
        Probe.observe("q1", z);
    }
}
