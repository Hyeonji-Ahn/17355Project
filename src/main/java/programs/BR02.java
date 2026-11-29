package programs;

import project.Probe;

public class BR02 {
    public static void f(int x) {
        int y;
        if (x > 0) {
            y = x;
        } else {
            y = 1;
        }
        Probe.observe("q1", y);
    }
}
