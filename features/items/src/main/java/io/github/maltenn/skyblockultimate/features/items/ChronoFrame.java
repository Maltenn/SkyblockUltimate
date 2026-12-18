package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

record ChronoFrame(Phase phase, OptionalInt round, OptionalInt seconds, Set<ChronoColor> lit) {
    enum Phase { NONE, WATCH, REPEAT }

    static ChronoFrame read(Menu menu) { return read(menu, new ChronoMarks()); }

    static ChronoFrame read(Menu menu, ChronoMarks buttons) {
        var lit = EnumSet.noneOf(ChronoColor.class);
        var round = OptionalInt.empty();
        var seconds = OptionalInt.empty();
        boolean watch = false;
        for (var item : menu.items()) {
            var color = ChronoColor.of(item.itemId());
            if (color.isPresent()) {
                buttons.index(item, color.get());
                if (item.glint() || ChronoColor.terracotta(item.itemId())) lit.add(color.get());
                continue;
            }
            String name = item.name();
            watch |= ChronomatronPatterns.WATCH.compiled().matcher(name).matches();
            var timer = ChronomatronPatterns.TIMER.compiled().matcher(name);
            var number = ChronomatronPatterns.ROUND.compiled().matcher(name);
            if (timer.matches()) seconds = number(timer.group("seconds"));
            if (number.matches()) round = number(number.group("round"));
        }
        return new ChronoFrame(seconds.isPresent() ? Phase.REPEAT : watch ? Phase.WATCH : Phase.NONE,
                round, seconds, Set.copyOf(lit));
    }

    static OptionalInt number(String digits) {
        try {
            return OptionalInt.of(Integer.parseInt(digits));
        } catch (NumberFormatException ignored) {
            return OptionalInt.empty();
        }
    }
}
