package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;

/** Shows the way to Odger while spare Trophy Fish are carried and the fishing is over. */
final class OdgerMark {
    /** Position: SkyHanni-REPO constants/Garden.json (MIT), as in SkyHanni OdgerWaypoint.kt. Not checked live. */
    private static final Vec3 ODGER = new Vec3(-373.5, 207, -810.5);
    private static final int COLOR = 0xFF7AA2F7;
    /** Between two casts, or with a weapon out for a sea creature, he is of no use. */
    static final long QUIET_MILLIS = 30_000;

    private final Values values;
    private final InstantSource clock;
    private final WorldShapes.Handle shapes;
    private long fished;
    private boolean shown;

    OdgerMark(FeatureContext context, Values values, InstantSource clock) {
        this.values = values;
        this.clock = clock;
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        fished = clock.millis();
    }

    void update(boolean wanted, long spare) {
        boolean isle = wanted && "crimson_isle".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
        if (isle && (values.get(SkyblockValues.BOBBER_TENTHS).isPresent()
                || RodKind.of(values.get(SkyblockValues.HELD_ITEM), p -> p.compiled()) == RodKind.Kind.LAVA_ROD)) {
            fished = clock.millis();
        }
        boolean show = isle && spare > 0 && clock.millis() - fished >= QUIET_MILLIS;
        if (show == shown) return;
        shown = show;
        shapes.set(show ? List.of(new Shape.Beam(ODGER, COLOR),
                new Shape.Label(ODGER.add(0, 2.6, 0), "Odger", COLOR, true, true)) : List.of());
    }
}
