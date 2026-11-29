package project;

import java.util.Collection;

/** The sign domain shared by ground truth, the analysis, and the LLM: NEG, ZERO, POS, TOP, BOTTOM. */
public final class Signs {
    private Signs() {
    }

    /** Most precise sign describing every value in the set (the abstraction function alpha). */
    public static String alpha(Collection<Integer> values) {
        boolean neg = false;
        boolean zero = false;
        boolean pos = false;
        for (int v : values) {
            if (v < 0) {
                neg = true;
            } else if (v == 0) {
                zero = true;
            } else {
                pos = true;
            }
        }
        int kinds = (neg ? 1 : 0) + (zero ? 1 : 0) + (pos ? 1 : 0);
        if (kinds == 0) {
            return "BOTTOM";
        }
        if (kinds > 1) {
            return "TOP";
        }
        return neg ? "NEG" : zero ? "ZERO" : "POS";
    }
}
