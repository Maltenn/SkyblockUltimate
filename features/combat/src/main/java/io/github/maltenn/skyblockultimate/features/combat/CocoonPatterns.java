package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CocoonPatterns {
    /**
     * Source: SkyHanni CocoonAPI.kt combat.cocoon.spawn and SBO DianaMobDetect.kt cocoonedMobRegex; OBSERVED
     * Apostrophes are allowed by SBO but absent from the reference examples.
     */
    static final TextPattern CAUGHT = TextPattern.anchored("chat.combat.cocoon_caught", "CAUGHT!",
            "CAUGHT!.*?You cocooned an? (?<name>.+?)!",
            "CAUGHT! You cocooned a Crypt Ghoul!", "CAUGHT! You cocooned a Enderman!",
            "CAUGHT! You cocooned an Enderman!");

    /** Source: SkyHanni SlayerApi.kt cocooned.colorless and Skyblocker SlayerManager.java; OBSERVED */
    static final TextPattern SLAYER = TextPattern.anchored("chat.combat.cocoon_slayer", "YOU COCOONED",
            " *YOU COCOONED YOUR SLAYER BOSS *",
            "  YOU COCOONED YOUR SLAYER BOSS", "YOU COCOONED YOUR SLAYER BOSS");

    static final List<TextPattern> ALL = List.of(CAUGHT, SLAYER);

    private CocoonPatterns() {}
}
