package programs;

import project.Probe;

public class BR03 {
    public static void f(int x) {
        int y;
        if (x < 0) {
            y = -x;
        } else {
            y = x;
        }
        Probe.observe("q1", y);
    }
}
