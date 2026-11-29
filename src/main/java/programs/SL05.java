package programs;

import project.Probe;

public class SL05 {
    public static void f(int x) {
        int a = 7;
        int b = -3;
        int c = a * b;
        int two = 2;
        int d = c / two;
        Probe.observe("q1", c);
        Probe.observe("q2", d);
    }
}
