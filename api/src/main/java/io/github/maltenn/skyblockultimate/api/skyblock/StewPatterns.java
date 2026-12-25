package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Lore in the Witches Stew menu. Source: SkyHanni StewHelper.kt, event.year-of-the-witch; OBSERVED. */
@Experimental
public final class StewPatterns {
    /** The type of the menu titled "Witches Stew". */
    public static final String MENU = "witches_stew";
    /** The line before the ingredients. Source: SkyHanni StewHelper.kt; OBSERVED */
    public static final TextPattern REQUIRES = TextPattern.of("lore.witches_stew.requires", "Requires:", "Requires:");
    public static final TextPattern ITEM = TextPattern.of("lore.witches_stew.item",
            "(?<item>\\S.*?) x(?<amount>\\d{1,3}(?:,\\d{3})+|\\d+)", "Warmed Flakes x64");
    /** Last line of a stew that was eaten. Source: SkyHanni StewHelper.kt; OBSERVED */
    public static final TextPattern EATEN = TextPattern.of("lore.witches_stew.eaten",
            "You've already eaten this stew!", "You've already eaten this stew!");
    /** Last line of a stew whose ingredients can be handed in. Source: SkyHanni StewHelper.kt; OBSERVED */
    public static final TextPattern READY = TextPattern.of("lore.witches_stew.ready",
            "Click to give ingredients!", "Click to give ingredients!");

    private StewPatterns() {}
}
