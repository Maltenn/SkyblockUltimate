package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Visible stand timers. The separate possessive owner line is a guess. */
@Experimental
public final class DeployablePatterns {
    private DeployablePatterns() {}

    /**
     * Both references and the live capture of 2026-12-17 show seconds only; the minute form has no
     * reference. Feesh also lists a Golemheart Lantern, not covered yet.
     * Source: SkyHanni Deployable.kt, Feesh DeployablesTimer.kt; OBSERVED
     */
    public static final TextPattern TIMER = TextPattern.of("world.deployable.timer",
            "(?<name>Radiant|Mana Flux|Overflux|Plasmaflux|Umberella|Dwarven Lantern|Mithril Lantern|"
                    + "Titanium Lantern|Glacite Lantern|Will-o'-wisp|Black Hole) (?:(?<m>\\d+)m )?(?<s>\\d+)s",
            "Radiant 29s", "Plasmaflux 1m 5s", "Umberella 298s", "Umberella 300s", "Umberella 600s",
            // Name tags captured live on 2026-12-17.
            "Radiant 4s", "Radiant 37s", "Mana Flux 10s", "Overflux 60s", "Plasmaflux 58s");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern OWNER = TextPattern.of("world.deployable.owner",
            "(?<owner>[A-Za-z0-9_]{1,16})'s", "Alex's");
}
