package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import java.util.Set;

final class WormholeSignals {
    private WormholeSignals() {}

    private static final String ENCHANT = "minecraft:enchant", PORTAL = "minecraft:portal";
    static final Set<String> TYPES = Set.of(ENCHANT, PORTAL);

    // Server packet signatures observed by SkyOcean WormholeAPI.
    static boolean accepts(ParticleSent packet) {
        return switch (packet.type()) {
            case ENCHANT -> packet.count() == 4 && Math.abs(packet.speed() + 1.2) <= .001;
            case PORTAL -> packet.count() == 5 && Math.abs(packet.speed() - .25) <= .001;
            default -> false;
        };
    }
}
