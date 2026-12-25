package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Worn Frog Mask lore after item formatting has been stripped. */
@Experimental
public final class FrogMaskPatterns {
    private FrogMaskPatterns() {}

    /** Source: SkyHanni FrogMaskFeatures.kt; OBSERVED */
    public static final TextPattern REGION = TextPattern.of("item.foraging.frog_mask_region",
            "Today's region: (?<region>[\\p{L}][\\p{L} '\\-’]{0,63})",
            "Today's region: Dark Thicket", "Today's region: Jungle Island");
}
