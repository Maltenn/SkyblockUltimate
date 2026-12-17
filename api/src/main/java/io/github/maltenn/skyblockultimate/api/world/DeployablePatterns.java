package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Visible stand timers from SkyHanni Deployable.kt. The separate possessive owner line is a guess. */
@Experimental
public final class DeployablePatterns {
    private DeployablePatterns() {}

    public static final TextPattern TIMER = TextPattern.of("world.deployable.timer",
            "(?<name>Radiant|Mana Flux|Overflux|Plasmaflux|Umberella|Dwarven Lantern|Mithril Lantern|"
                    + "Titanium Lantern|Glacite Lantern|Will-o'-wisp|Black Hole) (?:(?<m>\\d+)m )?(?<s>\\d+)s",
            "Radiant 29s", "Plasmaflux 1m 5s", "Umberella 298s");
    public static final TextPattern OWNER = TextPattern.of("world.deployable.owner",
            "(?<owner>[A-Za-z0-9_]{1,16})'s", "Alex's");
}
