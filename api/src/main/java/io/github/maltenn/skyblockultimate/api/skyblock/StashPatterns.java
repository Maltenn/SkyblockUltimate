package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** SkyHanni StashCompact.kt examples after the capture layer removes legacy colours. */
@Experimental
public final class StashPatterns {
    private StashPatterns() {}

    private static final String NUMBER = "(?<amount>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)";
    private static final String KIND = "(?<kind>material|item)s?";
    /** Source: SkyHanni StashCompact.kt; OBSERVED */
    public static final TextPattern COUNT = TextPattern.anchored("chat.stash.count", "stashed away!",
            " *You have " + NUMBER + " " + KIND + " stashed away! *",
            "                 You have 226 materials stashed away!",
            "                 You have 22 materials stashed away!",
            "                 You have 1,000 items stashed away!",
            "                     You have 2 items stashed away!",
            "                   You have 109 items stashed away!");
    /** Source: SkyHanni StashCompact.kt; OBSERVED */
    public static final TextPattern TYPES = TextPattern.anchored("chat.stash.types", "This totals",
            " *\\(This totals " + NUMBER + " types? of " + KIND + " stashed!\\) *",
            "               (This totals 1 type of material stashed!)",
            "               (This totals 2 types of items stashed!)",
            "               (This totals 3 types of materials stashed!)",
            "               (This totals 4 types of items stashed!)",
            "              (This totals 8 types of materials stashed!)");
    /** Source: SkyHanni StashCompact.kt; OBSERVED */
    public static final TextPattern PICKUP = TextPattern.anchored("chat.stash.pickup", "CLICK HERE",
            " *>>> CLICK HERE to pick (?:it|them) up! <<< *",
            "                >>> CLICK HERE to pick them up! <<<",
            "                >>> CLICK HERE to pick it up! <<<");
    /** Source: SkyHanni StashCompact.kt; OBSERVED */
    public static final TextPattern ADDED = TextPattern.anchored("chat.stash.added", "didn't fit",
            "One or more " + KIND + " didn't fit in your inventory and were added to your \\k<kind> stash! Click here to pick them up!",
            "One or more items didn't fit in your inventory and were added to your item stash! Click here to pick them up!",
            "One or more materials didn't fit in your inventory and were added to your material stash! Click here to pick them up!");

    /** One line per item when the stash is picked up. SkyHanni PlayerChatManager.kt has both examples. */
    public static final TextPattern FROM = TextPattern.anchored("chat.stash.from", "From stash: ",
            "From stash: (?<item>.+?)(?: x[\\d,]+)?",
            "From stash: Pufferfish",
            "From stash: Wheat");
}
