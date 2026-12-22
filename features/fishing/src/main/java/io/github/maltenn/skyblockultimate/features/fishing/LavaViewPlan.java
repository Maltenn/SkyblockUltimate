package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;

/** Immutable history. Start the grace period when the last signal disappears. */
record LavaViewPlan(String island, boolean fishing, long until, Lava lava) {
    static final LavaViewPlan OFF = new LavaViewPlan("", false, 0, Lava.NONE);

    LavaViewPlan next(long now, String id, String when, RodKind.Kind held, String liquid, Lava look) {
        if (!id.equals("crimson_isle") && !id.equals("crystal_hollows")) return OFF;
        if (when.equals("island")) return new LavaViewPlan(id, false, 0, look);
        boolean signal = held == RodKind.Kind.LAVA_ROD || liquid.equals("lava");
        long expiry = signal || !id.equals(island) ? 0 : fishing ? now + 30_000 : until;
        if (now >= expiry) expiry = 0;
        return new LavaViewPlan(id, signal, expiry, signal || now < expiry ? look : Lava.NONE);
    }
}
