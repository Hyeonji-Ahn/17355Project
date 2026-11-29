package programs;

import project.Probe;

public class SL02 {
    public static void f(int x) {
        int y = x * x;
        Probe.observe("q1", y);
    }
}
