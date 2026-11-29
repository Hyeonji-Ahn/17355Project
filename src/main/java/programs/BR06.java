package programs;

import project.Probe;

public class BR06 {
    public static void f(int x) {
        int a = 2;
        if (x > 0) {
            a = a + 1;
        } else {
            a = a + 2;
        }
        Probe.observe("q1", a);
    }
}
