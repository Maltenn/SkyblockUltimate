package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.api.world.ReeledItem;
import io.github.maltenn.skyblockultimate.api.world.ReeledItems;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;

/** Name, amount and worth over the item you just reeled in. Only your own catch. */
@RegisterFeature(id = "fishing.catch_name", enabledByDefault = false)
public final class CatchName implements Feature {
    private static final String PREFIX = "fishing.catch_name.";
    public static final Setting<Long> VALUE_FROM =
            Setting.wholeNumber(PREFIX + "value_from", 10_000, 0, 1_000_000_000).main();
    public static final Setting<Long> SHOW_FROM = Setting.wholeNumber(PREFIX + "show_from", 0, 0, 1_000_000_000);
    private static final double UP = 0.7;
    private static final double LINE = 0.3;

    private Settings settings;
    private Prices prices;
    private ReeledItems reeled;
    private WorldShapes.Handle shapes;
    private GroundItems.Labels labels;
    private List<ReeledItem> shown = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        reeled = context.service(ReeledItems.class);
        shown = List.of();
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(reeled.need());
        labels = context.own(context.service(GroundItems.class).label());
        for (Setting<?> setting : List.of(VALUE_FROM, SHOW_FROM)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> draw()));
        }
        context.scheduler().every(1, () -> {
            List<ReeledItem> now = reeled.current();
            if (now.equals(shown)) return;
            shown = now;
            draw();
        });
    }

    private void draw() {
        List<Shape> tags = new ArrayList<>();
        var named = new HashSet<Integer>();
        for (ReeledItem each : shown) {
            SkyblockItem item = each.item();
            // One bait on its own is the bait you used, not a catch.
            if (item.count() == 1 && BaitReadings.bait(item)) continue;
            OptionalDouble one = prices.worth(item);
            double worth = one.orElse(0) * item.count();
            // An unknown price may be the best catch of the day, so it is never held back.
            if (one.isPresent() && worth < settings.get(SHOW_FROM)) continue;
            named.add(each.id());
            tags.add(new Shape.Tag(each.id(), UP + LINE * tags.size(),
                    text(item, worth, one.isPresent() && worth >= settings.get(VALUE_FROM)),
                    0xFF000000 | item.rarity().orElse(Rarity.COMMON).rgb()));
        }
        shapes.set(tags);
        // Loot on the ground leaves these alone, so a catch has one name.
        labels.set(named);
    }

    private static String text(SkyblockItem item, double worth, boolean value) {
        String name = item.count() > 1 ? item.count() + "x " + item.name() : item.name();
        return value && worth >= 1 ? name + " · " + FishingProfit.compact(Math.round(worth)) : name;
    }
}
