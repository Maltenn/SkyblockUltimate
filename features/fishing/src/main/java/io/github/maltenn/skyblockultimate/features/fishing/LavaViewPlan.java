package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import java.util.Set;

/** Immutable history. Start the grace period when the last signal disappears. */
record LavaViewPlan(String island, boolean fishing, long until, Lava lava) {
    /**
     * Where a rod catches something in lava. Galatea has the Stridersurfer (Feesh SeaCreatures.kt), and a Stranded
     * private island the Golden Fish (SkyHanni GoldenFishTimer.kt).
     */
    private static final Set<String> ISLANDS = Set.of("crimson_isle", "crystal_hollows", "galatea", "private_island");
    static final LavaViewPlan OFF = new LavaViewPlan("", false, 0, Lava.NONE);

    LavaViewPlan next(long now, String id, String when, RodKind.Kind held, String liquid, Lava look) {
        if (!ISLANDS.contains(id)) return OFF;
        if (when.equals("island")) return new LavaViewPlan(id, false, 0, look);
        boolean signal = held == RodKind.Kind.LAVA_ROD || liquid.equals("lava");
        long expiry = signal || !id.equals(island) ? 0 : fishing ? now + 30_000 : until;
        if (now >= expiry) expiry = 0;
        return new LavaViewPlan(id, signal, expiry, signal || now < expiry ? look : Lava.NONE);
    }
}
