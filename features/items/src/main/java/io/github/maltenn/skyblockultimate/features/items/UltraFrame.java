package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

record UltraFrame(Phase phase, SortedMap<Integer, Integer> numbers, boolean clash) {
    enum Phase { NONE, WATCH, REPEAT }

    static UltraFrame read(Menu menu) {
        var numbers = new TreeMap<Integer, Integer>();
        boolean watch = false;
        boolean timer = false;
        boolean clash = false;
        for (var item : menu.items()) {
            String name = item.name();
            var match = UltraPatterns.NUMBER.compiled().matcher(name);
            if (match.matches()) {
                int number = Integer.parseInt(match.group("number"));
                Integer prior = numbers.put(number, item.slot());
                if (prior != null && prior != item.slot()) clash = true;
            } else if (ChronomatronPatterns.TIMER.compiled().matcher(name).matches()) {
                timer = true;
            } else if (ChronomatronPatterns.WATCH.compiled().matcher(name).matches()) {
                watch = true;
            }
        }
        return new UltraFrame(timer ? Phase.REPEAT : watch ? Phase.WATCH : Phase.NONE,
                Collections.unmodifiableSortedMap(numbers), clash);
    }
}
