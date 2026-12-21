package io.github.maltenn.skyblockultimate.features.world;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

enum DianaMagicReward {
    // OBSERVED reward names and book levels from SBO RareDrops.kt.
    CHIMERA("chimera", "Chimera"),
    LOOTING("looting", "Looting 7"),
    STICK("stick", "Daedalus Stick"),
    RELIC("relic", "Minos Relic"),
    WOOL("wool", "Shimmering Wool"),
    CORE("core", "Manti-core"),
    STINGER("stinger", "Fateful Stinger"),
    FOOD("food", "Brain Food"),
    GREED("greed", "Crown of Greed"),
    HILT("hilt", "Hilt of Revelations");

    final String key;
    final String title;

    DianaMagicReward(String key, String title) {
        this.key = key;
        this.title = title;
    }

    static Optional<DianaMagicReward> match(String item) {
        String name = item.strip().toLowerCase(Locale.ROOT);
        String prefix = "enchanted book (";
        if (name.startsWith(prefix) && name.endsWith(")")) {
            name = name.substring(prefix.length(), name.length() - 1);
            if (name.equals("looting 7") || name.equals("looting vii")) return Optional.of(LOOTING);
        } else {
            for (var reward : values())
                if (reward != LOOTING && reward.title.equalsIgnoreCase(name)) return Optional.of(reward);
        }
        if (name.equals("chimera")) return Optional.of(CHIMERA);
        if (name.startsWith("chimera ") && level(name.substring(8))) return Optional.of(CHIMERA);
        return Optional.empty();
    }

    private static boolean level(String suffix) {
        if (suffix.isEmpty()) return false;
        if (suffix.chars().allMatch(c -> c >= '0' && c <= '9')) return true;
        // Each Roman place is a subtractive pair or an optional five followed by up to three ones.
        int pos = 0;
        while (pos < 3 && suffix.startsWith("m", pos)) pos++;
        for (String place : List.of("cdm", "xlc", "ivx")) {
            String one = place.substring(0, 1);
            String five = place.substring(1, 2);
            if (suffix.startsWith(one + five, pos) || suffix.startsWith(one + place.charAt(2), pos)) {
                pos += 2;
            } else {
                if (suffix.startsWith(five, pos)) pos++;
                for (int i = 0; i < 3 && suffix.startsWith(one, pos); i++) pos++;
            }
        }
        return pos == suffix.length();
    }
}
