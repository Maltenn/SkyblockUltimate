package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class KloonPatterns {
    private KloonPatterns() {}

    /** Source: SkyHanni KloonHacking.kt onInventoryFullyOpened; OBSERVED */
    static final TextPattern HACKING = TextPattern.anchored("menu.rift.kloon_hacking", "Hacking",
            "Hacking(?: \\(As seen on CSI\\))?", "Hacking", "Hacking (As seen on CSI)");

    /** Source: SkyHanni KloonHacking.kt onInventoryFullyOpened; OBSERVED */
    static final TextPattern PICKER = TextPattern.anchored("menu.rift.kloon_color_picker", "Hacked Terminal",
            "Hacked Terminal Color Picker", "Hacked Terminal Color Picker");

    /** Source: SkyHanni KloonHacking.kt rift.area.westvillage.kloon.color and KloonTerminal.kt names; OBSERVED */
    static final TextPattern SET = TextPattern.anchored("chat.rift.kloon_color_set", "color of this terminal",
            "You've set the color of this terminal to (?<color>[A-Z][A-Z_ ]*)!",
            KloonColor.ALL.stream().map(c -> "You've set the color of this terminal to " + c + "!").toArray(String[]::new));

    /** Source: SkyHanni KloonHacking.kt looks for the colour word anywhere in the lore of the picker; OBSERVED, whole lines unknown. */
    static final TextPattern COLOR = TextPattern.of("lore.rift.kloon_color",
            "(?i).*\\b(?<color>red|orange|yellow|green|aqua|blue|purple|pink)\\b.*", "Click to select RED!", "Red");

    static final List<TextPattern> ALL = List.of(HACKING, PICKER, SET, COLOR);
}
