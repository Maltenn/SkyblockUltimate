package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.CoralFishPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What Coral's menu says.
 *
 * @param missing fish still to show, in menu order
 * @param unlisted fish the count says are missing but no slot shows
 */
record CoralFishReading(int shown, int total, List<Fish> missing, int unlisted) {
    static final String MENU = "coral_fish";
    private static final String MISSING = "minecraft:gray_dye";

    /** @param label the name without "the Fish" */
    record Fish(String name, String label, Optional<String> id) {}

    /** Empty until the contents arrive. */
    static Optional<CoralFishReading> read(Menu menu) {
        if (!menu.type().equals(MENU)) return Optional.empty();
        var missing = new ArrayList<Fish>();
        int listed = 0;
        int[] count = null;
        for (var item : menu.items()) {
            if (item.slot() == 4) count = count(item.lore());
            String name = item.name().strip();
            var match = CoralFishPatterns.NAME.compiled().matcher(name);
            if (!match.matches()) continue;
            listed++;
            if (!item.itemId().equals(MISSING)) continue;
            String label = match.group("name");
            if (label == null) {
                label = new StringBuilder(match.group("mirrored").toLowerCase(Locale.ROOT)).reverse().toString();
                label = Character.toUpperCase(label.charAt(0)) + label.substring(1);
            }
            missing.add(new Fish(name, label, item.skyblockId()));
        }
        if (count == null) return Optional.empty();
        int total = count[1];
        // The slots change at once when a fish is shown; the overview may lag behind.
        int shown = listed >= total ? total - missing.size() : count[0];
        return Optional.of(new CoralFishReading(shown, total, List.copyOf(missing),
                Math.max(0, total - shown - missing.size())));
    }

    private static int[] count(List<String> lore) {
        for (String line : lore) {
            var match = CoralFishPatterns.SHOWN.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            try {
                int found = Integer.parseInt(match.group("found"));
                int total = Integer.parseInt(match.group("total"));
                return total > 0 && found <= total ? new int[] {found, total} : null;
            } catch (NumberFormatException tooLong) {
                return null;
            }
        }
        return null;
    }
}
