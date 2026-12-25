package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Dye announcements. The whole server may read them, so compare the player with yourself. */
@Experimental
public final class DyePatterns {
    private DyePatterns() {
    }

    private static final String PLAYER = "(?:\\[[A-Za-z+]+] )?(?<player>\\w{1,16})";
    private static final String DYE = " (?<dye>[A-Za-z][A-Za-z ]* Dye)(?: #(?<serial>\\d[\\d,]*))?!";

    /** Source: Skyblocker DyeSpecialEffects.java, DyeSpecialEffectsTest.java; OBSERVED
     * (general dye pattern only, Treasure Dye examples are ours and need a playtest). */
    public static final TextPattern FOUND = TextPattern.anchored("chat.fishing.dye_drop", "WOW!",
            "^(?:\\p{Co} *)?WOW! " + PLAYER + " found an?" + DYE + "$",
            "WOW! [MVP+] Finch found a Necron Dye #7!",
            "WOW! [MVP+] River_7 found a Wild Strawberry Dye #1,888!",
            "WOW! [MVP+] River_7 found a Necron Dye!", "WOW! [MVP+] Finch found a Cat Dye #1!",
            "WOW! River_7 found an Aquamarine Dye #1!",
            "WOW! [MVP+] Finch found a Treasure Dye #12!", "WOW! Finch found a Treasure Dye!");
    /** Source: Feesh RareDropsPublisher.kt (DYE_LOOTSHARE_PATTERN: article and number are optional); OBSERVED */
    public static final TextPattern SHARED = TextPattern.anchored("chat.drop.dye_lootshared", "SUPER WOW!",
            "(?:\\p{Co} *)?SUPER WOW! " + PLAYER + " lootshared(?: an?)?" + DYE,
            "SUPER WOW! [MVP+] Finch lootshared an Iceberg Dye!", "SUPER WOW! Finch lootshared Iceberg Dye #95!");
}
