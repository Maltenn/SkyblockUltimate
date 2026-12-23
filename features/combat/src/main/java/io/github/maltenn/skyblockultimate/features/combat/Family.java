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

    OptionalLong leftToNext() {
        return left(nextAt);
    }

    OptionalLong leftToMax() {
        return left(maxAt);
    }

    private OptionalLong left(OptionalLong target) {
        if (complete || kills < 0 || target.isEmpty()) return OptionalLong.empty();
        return OptionalLong.of(Math.max(0, target.getAsLong() - kills));
    }

    OptionalDouble nextShare() {
        if (leftToNext().isEmpty() || nextAt.getAsLong() == 0) return OptionalDouble.empty();
        return OptionalDouble.of(Math.min(1, (double) kills / nextAt.getAsLong()));
    }
}
