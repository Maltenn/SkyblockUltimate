package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** A match still needs an item from the current area's table. */
public final class AreaPatterns {
    private AreaPatterns() {}

    /** Source: Skyblocker RareDropSpecialEffects.java, SkyHanni RareDropMessages.kt, GhostTracker.kt; OBSERVED */
    public static final TextPattern DROP = TextPattern.anchored("chat.fishing.area_drop", "DROP!",
            "^(?:\\p{Co} *)?(?<kind>(?:(?:VERY|CRAZY) )?RARE|INSANE|PET) DROP! +"
                    + "(?:[\\[(] *)?(?:(?<count>[1-9][0-9,]{0,11})x +)?(?:[\\[(] *)?"
                    + "(?<item>[^:()\\[\\]]+?)(?: *[\\])])?"
                    + "(?: +[\\[(]\\+[0-9,]+(?:\\.[0-9]+)?%? *(?:(?:[✯\\p{Co}] )?Magic Find|[☘\\p{Co}])[\\])])?$",
            "RARE DROP! Thunder Shard", "VERY RARE DROP! (2x Radioactive Vial)",
            "CRAZY RARE DROP! [Brimstone Handle] (+140% ✯ Magic Find)", "PET DROP! Baby Yeti",
            "PET DROP! Baby Yeti (+168% ✯ Magic Find)", "PET DROP! Baby Yeti (+168 ✯ Magic Find)",
            "PET DROP! Slug (+1300☘)", "PET DROP! Rat", "RARE DROP! Enchanted Book",
            "RARE DROP! Enchanted Book (+208% ✯ Magic Find)", "RARE DROP! Enchanted Book (+208 ✯ Magic Find)",
            "RARE DROP! Sorrow (+210% \uE01A Magic Find)", "RARE DROP! Sorrow (+210 \uE01A Magic Find)",
            "RARE DROP! Sorrow (+183\uE01A Magic Find)", "RARE DROP! Plasma (+183\uE01A Magic Find)");
    public static final List<TextPattern> ALL = List.of(DROP);
}
