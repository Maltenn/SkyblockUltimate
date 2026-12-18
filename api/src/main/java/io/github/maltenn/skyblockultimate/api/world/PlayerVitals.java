package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Vanilla local health and absorption in half-hearts and air in ticks, independent of SkyBlock stats. */
@Experimental
public record PlayerVitals(float health, float maxHealth, float absorption, int air, int maxAir, boolean underwater) {
    public PlayerVitals {
        if (Float.isNaN(health) || Float.isNaN(maxHealth) || Float.isNaN(absorption)) {
            throw new IllegalArgumentException("NaN player vitals");
        }
        if (maxAir > 0) air = Math.clamp(air, 0, maxAir);
    }
}
