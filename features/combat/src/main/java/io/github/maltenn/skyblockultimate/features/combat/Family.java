package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

record Family(String key, String name, String area, OptionalInt tier, long kills, boolean exact,
              OptionalLong nextAt, OptionalLong maxAt, OptionalInt cap, OptionalLong magicFind,
              boolean complete, boolean locked, long readAt) {
    // -1 means no count was supplied (for instance the first tab line is MAX).
    static String key(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        var key = new StringBuilder(lower.length());
        boolean gap = false;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                if (gap && !key.isEmpty()) key.append('_');
                gap = false;
                key.append(c);
            } else gap = true;
        }
        return key.toString();
    }

    Family readAt(long time) {
        return new Family(key, name, area, tier, kills, exact, nextAt, maxAt, cap, magicFind, complete, locked, time);
    }

    OptionalLong leftToNext() {
        return left(nextAt);
    }

    OptionalLong leftToMax() {
        return left(maxAt);
    }

    /** {@link #leftToNext}, or -1 when it is not known. For work over all families. */
    long toNext() {
        return to(nextAt);
    }

    /** {@link #leftToMax}, or -1 when it is not known. */
    long toMax() {
        return to(maxAt);
    }

    private OptionalLong left(OptionalLong target) {
        long left = to(target);
        return left < 0 ? OptionalLong.empty() : OptionalLong.of(left);
    }

    private long to(OptionalLong target) {
        return complete || kills < 0 || target.isEmpty() ? -1 : Math.max(0, target.getAsLong() - kills);
    }

    OptionalDouble nextShare() {
        if (leftToNext().isEmpty() || nextAt.getAsLong() == 0) return OptionalDouble.empty();
        return OptionalDouble.of(Math.min(1, (double) kills / nextAt.getAsLong()));
    }
}
