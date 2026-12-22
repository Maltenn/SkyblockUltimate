package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;

/** Packet geometry and delay need a Wither King recording. */
final class DragonSpawn {
    static final String FLAME = "minecraft:flame";

    static boolean isSpawn(ParticleSent p) {
        if (p.count() != 20 || Math.abs(p.position().y() - 19) >= .01 || !FLAME.equals(p.type())) return false;
        var s = p.spread();
        double x = p.position().x(), z = p.position().z();
        return Math.abs(s.x() - 2) < .01 && Math.abs(s.y() - 3) < .01 && Math.abs(s.z() - 2) < .01
                && Math.abs(x - Math.rint(x)) <= 1e-6 && Math.abs(z - Math.rint(z)) <= 1e-6;
    }
}
