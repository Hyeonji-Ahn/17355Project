package programs;

import project.Probe;

public class BR10 {
    public static void f(int x) {
        int y = x * x;
        if (y == 0) {
            y = 1;
        }
        Probe.observe("q1", y);
    }
}
