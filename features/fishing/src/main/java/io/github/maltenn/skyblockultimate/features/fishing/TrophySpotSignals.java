package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;

final class TrophySpotSignals {
    private TrophySpotSignals() {}

    // SkyHanni SulphurSkitterBox.kt and OreBlock.kt, Crimson Isle only.
    static final String ORE = "minecraft:sponge";
    static final int REACH = 4;

    /** Source: SkyHanni DiscordLocationKey.kt and GeyserFishing.kt, Skysoft SkyBlockLocationCatalog.kt; OBSERVED */
    static final TextPattern VOLCANO = TextPattern.of("area.fishing.blazing_volcano",
            "^Blazing Volcano$", "Blazing Volcano");

    // SkyHanni GeyserFishing.kt. A circle fits inside the reference square.
    static final String CLOUD = "minecraft:cloud";
    static final double RADIUS = 2;
    static final double LAVA = 118;

    static boolean geyser(ParticleSent packet) {
        var spread = packet.spread();
        return CLOUD.equals(packet.type()) && packet.count() == 15
                && Math.abs(spread.x() - .1) <= .001 && Math.abs(spread.y() - .6) <= .001
                && Math.abs(spread.z() - .1) <= .001
                && (Float.isNaN(packet.speed()) || Math.abs(packet.speed() - .05) <= .001);
    }
}
