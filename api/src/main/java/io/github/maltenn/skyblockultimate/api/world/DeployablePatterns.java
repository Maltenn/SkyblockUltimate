package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** What the stands of orbs, lanterns, Umberellas and Black Holes say. Only a Black Hole says whose it is. */
@Experimental
public final class DeployablePatterns {
    private DeployablePatterns() {}

    /**
     * Both references and the live capture of 2026-12-17 show seconds only; the minute form has no
     * reference. Golemheart is the Dwarven Lantern's name since patch 0.28 (Feesh reads both).
     * A Black Hole has no time in its first second.
     * Source: SkyHanni Deployable.kt, Feesh DeployablesTimer.kt; OBSERVED
     */
    public static final TextPattern TIMER = TextPattern.of("world.deployable.timer",
            "(?<name>Black Hole$|(?:Radiant|Mana Flux|Overflux|Plasmaflux|Umberella|Golemheart Lantern|Dwarven Lantern|Mithril Lantern|"
                    + "Titanium Lantern|Glacite Lantern|Will-o'-wisp|Black Hole)(?= ))(?: (?:(?<m>\\d+)m )?(?<s>\\d+)s)?",
            "Radiant 29s", "Plasmaflux 1m 5s", "Umberella 298s", "Umberella 300s", "Umberella 600s",
            "Golemheart Lantern 298s", "Dwarven Lantern 298s",
            // Name tags captured live on 2026-12-17.
            "Radiant 4s", "Radiant 37s", "Mana Flux 10s", "Overflux 60s", "Plasmaflux 58s", "Mana Flux 60s",
            "Radiant 32s", "Black Hole", "Black Hole 179s");
    /**
     * The line under a Black Hole's timer. A slayer boss has the same words over its body: use {@link #ownerGap}.
     * Source: Feesh DeployablesTimer.kt trackBlackHoleStatus, live capture of 2026-12-17; OBSERVED
     */
    public static final TextPattern OWNER = TextPattern.of("world.deployable.owner",
            "Spawned by: (?<owner>\\w{1,16})", "Spawned by: Alex", "Spawned by: Some_Name12");
    /**
     * The server's answer to a click it did not accept. No reference mod reads one for too little mana.
     * Source: Skyblocker AbilityFilter.java, SkyHanni DungeonChatFilter.kt; OBSERVED
     */
    public static final TextPattern REFUSED = TextPattern.of("chat.deployable.refused",
            "This ability is on cooldown for \\d+(?:\\.\\d+)?s\\.",
            "This ability is on cooldown for 3s.", "This ability is on cooldown for 42s.");

    /**
     * How far a line is from where a Black Hole's owner line hangs, half a block under its timer; infinite when it is
     * not that line. The nearest is the owner's: a boss right under the hole has its own.
     */
    public static double ownerGap(Vec3 timer, Vec3 line) {
        double side = Math.hypot(timer.x() - line.x(), timer.z() - line.z());
        double off = Math.abs(timer.y() - line.y() - .5);
        return side <= .2 && off <= .2 ? side + off : Double.POSITIVE_INFINITY;
    }
}
