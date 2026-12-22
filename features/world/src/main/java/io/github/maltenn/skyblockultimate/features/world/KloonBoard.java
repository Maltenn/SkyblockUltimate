package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.HashMap;
import java.util.Map;

/** The five bits correspond to the five diagonal buttons, top to bottom. */
record KloonBoard(Map<Integer, SlotDecoration> marks, int aligned) {
    static final SlotDecoration GREEN = SlotDecoration.highlight(0x8055E07A);
    static final SlotDecoration ACCENT = SlotDecoration.highlight(0x606C8CFF);

    static KloonBoard read(Menu menu) {
        if (menu.slots() < 54 || !KloonPatterns.HACKING.compiled().matcher(menu.title()).matches())
            return null;
        String[] names = new String[54];
        for (var item : menu.items()) {
            int slot = item.slot();
            if (slot >= 0 && slot < names.length) names[slot] = item.name().strip();
        }
        var marks = new HashMap<Integer, SlotDecoration>();
        int aligned = 0;
        for (int row = 0; row < 5; row++) {
            String target = names[2 + row];
            if (target == null || target.isEmpty()) continue;
            int button = 11 + 10 * row;
            int start = 9 * (row + 1);
            for (int slot = start; slot < start + 9; slot++) {
                if (!target.equals(names[slot])) continue;
                marks.put(slot, slot == button ? GREEN : ACCENT);
                if (slot == button) aligned |= 1 << row;
            }
        }
        return new KloonBoard(Map.copyOf(marks), aligned);
    }

    int newlyAligned(KloonBoard previous) {
        return previous == null ? 0 : aligned & ~previous.aligned;
    }

    static Map<Integer, SlotDecoration> picker(Menu menu, KloonColor target) {
        var marks = new HashMap<Integer, SlotDecoration>();
        for (var item : menu.items()) {
            if (item.slot() < 0 || item.slot() >= 54) continue;
            if (matches(item.name(), target) || item.lore().stream().anyMatch(line -> matches(line, target)))
                marks.put(item.slot(), GREEN);
        }
        return Map.copyOf(marks);
    }

    private static boolean matches(String line, KloonColor target) {
        var match = KloonPatterns.COLOR.compiled().matcher(line);
        return match.matches() && target.name().equalsIgnoreCase(match.group("color"));
    }
}
