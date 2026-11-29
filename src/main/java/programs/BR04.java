package programs;

import project.Probe;

public class BR04 {
    public static void f(int x) {
        int y = 0;
        if (x > 0) {
            int twenty = 20;
            y = x / twenty;
            Probe.observe("q1", y);
        }
        Probe.observe("q2", y);
    }
}
