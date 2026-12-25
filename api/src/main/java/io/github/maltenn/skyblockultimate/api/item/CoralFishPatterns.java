package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Coral's Fish Family menu, without colours. Text from SkyHanni CoralFishHelper.kt. */
@Experimental
public final class CoralFishPatterns {
    private CoralFishPatterns() {}

    /** In the lore of the overview item, slot 4. Source: SkyHanni CoralFishHelper.kt; OBSERVED */
    public static final TextPattern SHOWN = TextPattern.of("lore.coral_fish.shown",
            "Fish Shown: (?<found>\\d+)/(?<total>\\d+)", "Fish Shown: 1/31", "Fish Shown: 15/31");
    /** An item's name. Frog the Fish (GORF_THE_FISH) spells his backwards. Source: SkyHanni CoralFishHelper.kt; OBSERVED */
    public static final TextPattern NAME = TextPattern.of("lore.coral_fish.name",
            "(?<name>\\w+) the Fish|hsiF ehT (?<mirrored>\\w+)",
            "Nope the Fish", "Cluck the Fish", "Herring the Fish", "hsiF ehT gorF");
}
