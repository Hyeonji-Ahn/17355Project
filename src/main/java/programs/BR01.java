package programs;

import project.Probe;

public class BR01 {
    public static void f(int x) {
        int y;
        if (x > 0) {
            y = 1;
        } else {
            y = -1;
        }
        Probe.observe("q1", y);
    }
}
