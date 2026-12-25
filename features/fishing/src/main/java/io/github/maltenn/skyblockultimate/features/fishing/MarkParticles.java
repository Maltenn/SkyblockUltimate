package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.Set;

/** One independently owned limit per feature, updated with its world shapes. */
final class MarkParticles {
    private final RenderLimits.Handle handle;
    private final Set<Spot> next = new HashSet<>();
    private Set<Spot> shown = Set.of();

    MarkParticles(FeatureContext context) {
        handle = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
    }

    void rim(Vec3 centre, double radius, Set<String> types) {
        rim(centre, radius, types, -1);
    }

    /** @param color RGB the dust must have, -1 for any */
    void rim(Vec3 centre, double radius, Set<String> types, int color) {
        // Half-block radius bins allow .25 error. Keep just .10 more for scatter.
        next.add(new Spot(centre, .35, types, radius, color));
    }

    void totem(Vec3 centre) {
        next.add(new Spot(centre, 2, Set.of("minecraft:witch")));
    }

    /** Smoke rising from a geyser. */
    void plume(Vec3 centre) {
        next.add(new Spot(centre.add(0, 3, 0), 5, Set.of("minecraft:cloud")));
    }

    void publish() {
        if (!shown.equals(next)) {
            shown = Set.copyOf(next);
            handle.set(shown.isEmpty() ? Limits.NONE : Limits.of(Local.particles(shown)));
        }
        next.clear();
    }
}
