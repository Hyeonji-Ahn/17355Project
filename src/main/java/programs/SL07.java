package programs;

import project.Probe;

public class SL07 {
    public static void f(int x) {
        int zero = 0;
        int a = x * zero;
        int b = a + 4;
        Probe.observe("q1", a);
        Probe.observe("q2", b);
    }
}
