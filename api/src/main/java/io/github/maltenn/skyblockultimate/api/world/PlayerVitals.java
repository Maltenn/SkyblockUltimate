package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Vanilla local health and absorption in half-hearts and air in ticks, independent of SkyBlock stats. */
@Experimental
public record PlayerVitals(float health, float maxHealth, float absorption, int air, int maxAir, boolean underwater,
                           boolean airProtected, long life) {
    /** For providers without breathing effects or a local player replacement counter. */
    public PlayerVitals(float health, float maxHealth, float absorption, int air, int maxAir, boolean underwater) {
        this(health, maxHealth, absorption, air, maxAir, underwater, false, 0);
    }

    public PlayerVitals {
        if (Float.isNaN(health) || Float.isNaN(maxHealth) || Float.isNaN(absorption)) {
            throw new IllegalArgumentException("NaN player vitals");
        }
        if (maxAir > 0) air = Math.clamp(air, 0, maxAir);
    }
}
