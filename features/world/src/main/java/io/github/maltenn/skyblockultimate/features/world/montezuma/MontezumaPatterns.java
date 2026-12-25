package io.github.maltenn.skyblockultimate.features.world.montezuma;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class MontezumaPatterns {
    private MontezumaPatterns() {}

    /** Source: VolcAddons MontezumaSouls.js, compared as a whole line there; OBSERVED */
    public static final TextPattern FOUND = TextPattern.anchored("chat.rift.montezuma_found", "Montezuma",
            "\\s*You found a piece of Montezuma['’]s soul!\\s*", "You found a piece of Montezuma's soul!");
    /** Source: VolcAddons MontezumaSouls.js, compared as a whole line there; OBSERVED */
    public static final TextPattern ALREADY = TextPattern.anchored("chat.rift.montezuma_already", "Montezuma",
            "\\s*You have already found this Montezuma soul piece!\\s*",
            "You have already found this Montezuma soul piece!");
    /** Source: NotEnoughUpdates-REPO items/DEAD_CAT_DETECTOR.json; OBSERVED */
    public static final TextPattern COUNT = TextPattern.of("lore.rift.montezuma_count",
            "Found: (?<found>\\d)/(?<total>\\d) Soul Pieces", "Found: 9/9 Soul Pieces", "Found: 6/9 Soul Pieces");

    public static final List<TextPattern> ALL = List.of(FOUND, ALREADY, COUNT);
}
