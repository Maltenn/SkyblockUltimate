package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

final class KuudraBody {
    static final String TYPE = "minecraft:magma_cube";
    // Kuudra is a size 30 magma cube (Skyblocker Kuudra.java, Odin KuudraUtils.kt), about 15.6 blocks
    // wide; the cut-off leaves room for a smaller hitbox report and skips the arena's normal cubes.
    static final double MIN_WIDTH = 8;

    private KuudraBody() {}

    static double width(BodySeen body) {
        return body.box().max().x() - body.box().min().x();
    }

    /** Input is nearest first, so a tie keeps the earlier candidate. */
    static Optional<BodySeen> pick(List<BodySeen> bodies, OptionalInt lastId) {
        BodySeen best = null;
        for (var body : bodies) {
            if (!TYPE.equals(body.type()) || width(body) < MIN_WIDTH) continue;
            if (lastId.isPresent() && body.id() == lastId.getAsInt()) return Optional.of(body);
            if (best == null || width(body) > width(best)) best = body;
        }
        return Optional.ofNullable(best);
    }
}
