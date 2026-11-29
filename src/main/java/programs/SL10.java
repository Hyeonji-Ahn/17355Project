package programs;

import project.Probe;

public class SL10 {
    public static void f(int x) {
        int ten = 10;
        int three = 3;
        int y = ten / three;
        Probe.observe("q1", y);
        int two = 2;
        int five = 5;
        int z = two / five;
        Probe.observe("q2", z);
    }
}
