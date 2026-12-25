package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@Experimental
public final class PickobulusPatterns {
    private PickobulusPatterns() {}

    /** Source: SkyHanni data/MiningApi.kt pickobulus.fail; OBSERVED. */
    public static final TextPattern NONE = TextPattern.anchored("chat.mining.pickobulus_none",
            "Your Pickobulus didn't", "Your Pickobulus didn't destroy any blocks!",
            "Your Pickobulus didn't destroy any blocks!");

    /** Source: Skyblocker utils/ItemAbility.java and ItemUtilsTest.java, live recording 2026-12-17; OBSERVED. */
    public static final TextPattern HEADER = TextPattern.of("item.mining.ability_header",
            "(?:[⦾\\p{Co}] *)?(?:Pickaxe )?Ability: +(?<name>.+?)(?: {1,2}(?:SNEAK )?(?:LEFT|RIGHT) CLICK)?",
            "Ability: Mining Speed Boost  RIGHT CLICK", "Ability: Wither Impact  RIGHT CLICK", "⦾ Ability: Pickobulus RIGHT CLICK");
}
