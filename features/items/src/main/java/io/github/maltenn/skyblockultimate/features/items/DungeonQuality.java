package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.items.DungeonQualityReading.Quality;
import java.util.List;
import java.util.Optional;

@RegisterFeature(id = "items.dungeon_quality")
public final class DungeonQuality implements Feature {
    private static final String PREFIX = "items.dungeon_quality.";
    private static final int NEAR_MAX = 40;
    private static final int WHITE = 0xFFFFFF;
    private static final Optional<SlotDecoration> SOUGHT_MARK = Optional.of(SlotDecoration.corner("M7", TooltipLine.GOLD));

    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> TIER = Setting.toggle(PREFIX + "tier", true).onlyIf(TOOLTIP);
    public static final Setting<Boolean> SLOT = Setting.toggle(PREFIX + "slot", true);
    public static final Setting<Long> SLOT_MIN = Setting.wholeNumber(PREFIX + "slot_min", 0, 0, DungeonQualityReading.MAX).onlyIf(SLOT);
    public static final Setting<Boolean> SOUGHT = Setting.toggle(PREFIX + "sought", false);

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(),
                (item, shift) -> tooltip(item, shift, settings)));
        context.own(context.service(SlotOverlays.class).add(context.featureId(),
                (item, menu) -> slot(item, settings)));
        // Asked first and only a corner, so stars and every other number keep their place.
        context.own(context.service(SlotOverlays.class).addFirst(context.featureId(),
                (item, menu) -> sought(item, settings)));
    }

    static List<TooltipLine> tooltip(SkyblockItem item, boolean shift, Settings settings) {
        if (!settings.get(TOOLTIP)) {
            return List.of();
        }
        Optional<Quality> reading = DungeonQualityReading.read(item);
        if (reading.isEmpty()) {
            return List.of();
        }
        Quality quality = reading.get();
        String text = "Quality " + quality.percent() + "/" + DungeonQualityReading.MAX;
        if (settings.get(TIER) && quality.tier().isPresent()) {
            int tier = quality.tier().getAsInt();
            text += " · Tier " + tier + DungeonQualityReading.floors(tier).map(f -> " (" + f + ")").orElse("");
        }
        if (quality.shiny()) {
            text += " · Shiny";
        }
        TooltipLine summary = new TooltipLine(text, color(quality, TooltipLine.GRAY));
        if (shift && quality.stars() > 0) {
            String sign = quality.percent() < 0 ? "−" : "+";
            return List.of(summary, new TooltipLine("Stars are upgrades; quality is the drop roll ("
                    + sign + Math.abs(quality.percent()) + "% base stats)", TooltipLine.GRAY));
        }
        return List.of(summary);
    }

    static Optional<SlotDecoration> slot(SkyblockItem item, Settings settings) {
        // Reserve starred slots for SlotText regardless of provider order.
        if (item.stars() > 0 || !settings.get(SLOT)) {
            return Optional.empty();
        }
        return DungeonQualityReading.read(item)
                .filter(q -> q.percent() >= settings.get(SLOT_MIN))
                .map(q -> SlotDecoration.text(Integer.toString(q.percent()), color(q, WHITE)));
    }

    static Optional<SlotDecoration> sought(SkyblockItem item, Settings settings) {
        return settings.get(SOUGHT) && DungeonQualityReading.sought(item) ? SOUGHT_MARK : Optional.empty();
    }

    private static int color(Quality quality, int fallback) {
        if (quality.max()) {
            return TooltipLine.GOLD;
        }
        return quality.percent() >= NEAR_MAX && quality.percent() < DungeonQualityReading.MAX
                ? TooltipLine.GREEN : fallback;
    }
}
