package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class ButtonPatterns {
    private ButtonPatterns() {}

    /** Source: SkyHanni WoodenButtonsHelper.kt rift.area.dreadfarm.buttons.hit; OBSERVED */
    public static final TextPattern HIT = TextPattern.anchored("chat.rift.button_hit", "wooden buttons",
            "\\s*You have hit (?<hit>\\d{1,3})/(?<total>\\d{1,3}) of the wooden buttons!\\s*",
            "You have hit 1/56 of the wooden buttons!", "You have hit 10/56 of the wooden buttons!");
    /** Source: SkyHanni WoodenButtonsHelper.kt, compared as a whole line there; OBSERVED */
    public static final TextPattern ALL_HIT = TextPattern.anchored("chat.rift.button_all", "wooden buttons",
            "\\s*You['’]ve hit all (?<total>\\d{1,3}) wooden buttons!\\s*", "You've hit all 56 wooden buttons!");

    public static final List<TextPattern> ALL = List.of(HIT, ALL_HIT);
}
