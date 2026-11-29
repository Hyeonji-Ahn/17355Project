package programs;

import project.Probe;

public class BR08 {
    public static void f(int x, int y) {
        int d;
        if (x > y) {
            d = x - y;
        } else {
            d = y - x;
        }
        Probe.observe("q1", d);
    }
}
