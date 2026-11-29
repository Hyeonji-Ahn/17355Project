package programs;

import project.Probe;

public class BR07 {
    public static void f(int x) {
        int y;
        if (x > 0) {
            if (x < 0) {
                y = -1;
            } else {
                y = 1;
            }
        } else {
            y = 2;
        }
        Probe.observe("q1", y);
    }
}
