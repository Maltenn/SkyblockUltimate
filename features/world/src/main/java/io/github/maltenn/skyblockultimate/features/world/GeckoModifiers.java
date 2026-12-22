package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.skyblock.ComboBar.GeckoPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import java.util.*;

enum GeckoModifiers {
    REVIVAL, COMBO_MANIC, TIME_SLICED, BUFFANTICS, COLLECTIVE, BRAND_NEW_DANCE, CULMINATION;

    static Set<GeckoModifiers> menu(Menu menu) {
        var found = EnumSet.noneOf(GeckoModifiers.class);
        for (var item : menu.items()) {
            if (item.slot() >= 19 && item.slot() <= 25 && item.itemId().equals("minecraft:lime_stained_glass"))
                found.add(values()[item.slot() - 19]);
        }
        return Set.copyOf(found);
    }

    static final class Block {
        private final Set<GeckoModifiers> found = EnumSet.noneOf(GeckoModifiers.class);
        private int remaining;
        private long until;

        Set<GeckoModifiers> expire(long now) {
            return remaining > 0 && now >= until ? close() : null;
        }

        private Set<GeckoModifiers> close() {
            remaining = 0;
            return Set.copyOf(found);
        }

        Set<GeckoModifiers> read(SkyblockState state, String line, long now) {
            var expired = expire(now);
            if (state.compiled(HEADER).matcher(line).matches()) {
                remaining = 12;
                until = now + 2000;
                found.clear();
            } else if (remaining > 0) {
                if (state.compiled(DIVIDER).matcher(line).matches()) return close();
                var match = state.compiled(MODIFIER).matcher(line);
                if (match.matches()) {
                    String name = match.group("name");
                    found.add(name.equals("Combo Maniac") ? COMBO_MANIC
                            : valueOf(name.toUpperCase(Locale.ROOT).replace(' ', '_')));
                }
                if (--remaining == 0) return close();
            }
            return expired;
        }
    }
}
