package programs;

import project.Probe;

public class BR05 {
    public static void f(int x) {
        int y = 0;
        if (x > 5) {
            y = 3;
        }
        Probe.observe("q1", y);
    }
}
