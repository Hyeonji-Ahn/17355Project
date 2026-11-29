package programs;

import project.Probe;

public class SL06 {
    public static void f(int x) {
        int y = x + 20;
        Probe.observe("q1", y);
    }
}
