package programs;

import project.Probe;

public class SL09 {
    public static void f(int x) {
        int a = 3;
        int five = 5;
        int b = a - five;
        Probe.observe("q1", b);
        int c = b * b;
        Probe.observe("q2", c);
    }
}
