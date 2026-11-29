package programs;

import project.Probe;

public class SL01 {
    public static void f(int x) {
        int a = 5;
        int b = a + 3;
        Probe.observe("q1", a);
        Probe.observe("q2", b);
    }
}
