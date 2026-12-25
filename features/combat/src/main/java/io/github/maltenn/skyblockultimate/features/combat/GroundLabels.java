package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.GroundDrop;
import io.github.maltenn.skyblockultimate.api.world.GroundDrops;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Owned by combat.slayer_profit: name and worth above the drops on the ground that are worth picking up. */
final class GroundLabels {
    private static final double RANGE = 15;
    private static final int MOST = 8;
    private static final int GOLD = 0xFFFFC857;

    GroundLabels(FeatureContext context, Settings settings, Prices prices, BooleanSupplier wanted) {
        var drops = context.service(GroundDrops.class);
        var layer = context.own(context.service(WorldShapes.class).add(List.of()));
        boolean[] shown = {false};
        context.scheduler().every(3, () -> {
            List<Shape> labels = settings.get(SlayerProfit.GROUND_LABELS) && wanted.getAsBoolean()
                    ? labels(drops.near(RANGE), prices, settings.get(SlayerProfit.GROUND_MIN)) : List.of();
            if (labels.isEmpty() && !shown[0]) return;
            shown[0] = !labels.isEmpty();
            layer.set(labels);
        });
    }

    static List<Shape> labels(List<GroundDrop> drops, Prices prices, long least) {
        List<Shape> labels = new ArrayList<>();
        for (var drop : drops) {
            if (labels.size() == MOST) break;
            var item = drop.item();
            double worth = prices.worth(item).orElse(0) * item.count();
            if (worth < Math.max(1, least)) continue;
            var at = drop.position();
            labels.add(new Shape.Label(new Vec3(at.x(), at.y() + .7, at.z()),
                    (item.count() > 1 ? item.count() + "x " : "") + item.name() + " " + SlayerProfit.compact(Math.round(worth)),
                    GOLD, false, false));
        }
        return labels;
    }
}
