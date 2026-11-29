package programs;

import project.Probe;

public class BR09 {
    public static void f(int x) {
        if (x >= 0 && x <= 3) {
            int two = 2;
            int ten = 10;
            int y = x * two - ten;
            Probe.observe("q1", y);
        }
    }
}
