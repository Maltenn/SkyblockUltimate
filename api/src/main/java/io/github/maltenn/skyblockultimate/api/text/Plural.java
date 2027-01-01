package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** One kill, two kills. Write a counted word with this wherever the number can be 1. */
@Experimental
public final class Plural {
    private Plural() {
    }

    /** The word alone, so that the number keeps its own form: {@code number(n) + " " + Plural.of(n, "kill")}. */
    public static String of(long n, String one) {
        return n == 1 ? one : one + "s";
    }

    /** For words that take more than an s: {@code Plural.of(n, "catch", "catches")}. */
    public static String of(long n, String one, String many) {
        return n == 1 ? one : many;
    }
}
