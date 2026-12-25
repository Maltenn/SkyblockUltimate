package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;

/** Packet geometry and delay need a Wither King recording. */
final class DragonSpawn {
    static final String FLAME = "minecraft:flame";

    /** Flames over the usual spawn, and over one that is eight blocks higher. */
    static final int LOW = 19, HIGH = 27;

    static boolean high(ParticleSent p) { return Math.abs(p.position().y() - HIGH) < .01; }

    static boolean isSpawn(ParticleSent p) {
        if (p.count() != 20 || !FLAME.equals(p.type())) return false;
        if (Math.abs(p.position().y() - LOW) >= .01 && !high(p)) return false;
        var s = p.spread();
        double x = p.position().x(), z = p.position().z();
        return Math.abs(s.x() - 2) < .01 && Math.abs(s.y() - 3) < .01 && Math.abs(s.z() - 2) < .01
                && Math.abs(x - Math.rint(x)) <= 1e-6 && Math.abs(z - Math.rint(z)) <= 1e-6;
    }
}
