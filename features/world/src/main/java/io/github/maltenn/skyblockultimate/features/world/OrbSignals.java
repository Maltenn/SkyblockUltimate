package io.github.maltenn.skyblockultimate.features.world;

/** Server packet observations from SkyHanni RiftMotesOrb.kt and ParticleEvent.kt.
 * One event per packet, regardless of the particle count. Needs live video confirmation. */
final class OrbSignals {
    static final String EFFECT = "minecraft:entity_effect";
    static final int JOIN = 3;
    static final int MIN_RATE = 60, MAX_RATE = 90;
    static final int SAMPLE_MS = 500, SILENT_MS = 300, FORGET_MS = 2000;
    // SkyHanni's default one-block box starts half a block above the packet.
    static final double CENTER_HEIGHT = 1;

    private OrbSignals() {}
}
