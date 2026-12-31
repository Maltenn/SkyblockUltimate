package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Kind;
import io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Rules;
import io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Verdict;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

@RegisterFeature(id = "items.dungeon_salvage")
public final class DungeonSalvage implements Feature, ItemGuard.Guard {
    private static final TitleMatch TITLE = new TitleMatch(SalvagePatterns.OPHELIA);
    private static final String PREFIX = "items.dungeon_salvage.";
    private static final int SAFE_COLOR = 0x6055FF55;
    private static final int KEEP_COLOR = 0x60FF5555;
    private static final SlotDecoration SAFE = SlotDecoration.highlight(SAFE_COLOR);
    /** A letter as well, so the two are not told apart by colour alone. */
    private static final SlotDecoration KEEP = SlotDecoration.highlight(KEEP_COLOR).withCorner("K", TooltipLine.GOLD);

    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "marks", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    /** Off by default: the K says it, SkyBlock has its own Confirm Salvage, and a bad sale is {@link ItemProtection}'s. */
    public static final Setting<Boolean> GUARD = Setting.toggle(PREFIX + "guard", false);
    public static final Setting<Long> SAFE_VALUE = Setting.wholeNumber(PREFIX + "safe_value", 100_000, 0, Long.MAX_VALUE);
    public static final Setting<Long> KEEP_QUALITY = Setting.wholeNumber(PREFIX + "keep_quality", 50, 0, 50);
    public static final Setting<Boolean> KEEP_STARRED = Setting.toggle(PREFIX + "keep_starred", true);
    public static final Setting<Boolean> KEEP_SHINY = Setting.toggle(PREFIX + "keep_shiny", true);
    public static final Setting<Boolean> KEEP_MUSEUM = Setting.toggle(PREFIX + "keep_museum", true);
    public static final ValueKey<Long> BLOCKED = ValueKey.of("dungeon_salvage.blocked", Long.class);
    public static final Id BLOCKED_TRIGGER = Id.of("dungeon_salvage.blocked");

    private Settings settings;
    private Values values;
    private Triggers triggers;
    private ValuePublisher<Long> blocked;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;

    @Override
    public void activate(FeatureContext context) {
        MuseumReading.READING.join(context);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        Prices prices = context.service(Prices.class);
        values = context.service(Values.class);
        blocked = context.own(values.publish(BLOCKED));
        session = COUNTS.of(values);
        blocked.set(session.count);
        context.own(context.service(SlotOverlays.class).addFirst(context.featureId(),
                (item, menu) -> menu.flatMap(open -> slot(item, open, prices))));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(),
                (item, shift) -> tooltip(item, settings, prices, museum(item))));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    static Rules rules(Settings settings) {
        return new Rules(settings.get(KEEP_QUALITY).intValue(), settings.get(SAFE_VALUE),
                settings.get(KEEP_STARRED), settings.get(KEEP_SHINY));
    }

    private boolean museum(SkyblockItem item) {
        return settings.get(KEEP_MUSEUM) && values.get(MuseumNeeds.KEY).filter(needs -> needs.wants(item)).isPresent();
    }

    private static Optional<Verdict> verdict(SkyblockItem item, Settings settings, Prices prices, boolean museum) {
        if (!SalvageVerdict.gear(item) && !SalvageVerdict.junk(item)) {
            return Optional.empty();
        }
        var unit = prices.value(item);
        var value = unit.isPresent() ? OptionalDouble.of(unit.getAsDouble() * Math.max(1, item.count()))
                : OptionalDouble.empty();
        return SalvageVerdict.judge(item, value, rules(settings), museum);
    }

    private Optional<SlotDecoration> slot(SkyblockItem item, Menu menu, Prices prices) {
        if (!settings.get(MARKS)) {
            return Optional.empty();
        }
        if (menu.type().equals("salvage")) {
            if (SalvageVerdict.junk(item)) {
                return Optional.empty();
            }
        } else if (!menu.type().equals("booster_cookie")
                && !TITLE.test(menu.title())) {
            return Optional.empty();
        }
        return verdict(item, settings, prices, museum(item)).map(v -> {
            if (v.kind() == Kind.SAFE) {
                return SAFE;
            }
            return item.stars() > 0 ? new SlotDecoration(Optional.of(String.valueOf(item.stars())),
                    TooltipLine.GOLD, OptionalInt.of(KEEP_COLOR)).withCorner("K", TooltipLine.GOLD) : KEEP;
        });
    }

    static List<TooltipLine> tooltip(SkyblockItem item, Settings settings, Prices prices, boolean museum) {
        if (!settings.get(TOOLTIP)) {
            return List.of();
        }
        return verdict(item, settings, prices, museum).map(v -> {
            if (v.kind() == Kind.KEEP) {
                return List.of(new TooltipLine("Keep: " + v.reason(), TooltipLine.GOLD).asDetail());
            }
            String text = SalvageVerdict.junk(item) ? "Safe to sell" : "Safe to salvage, worth " + v.reason();
            return List.of(new TooltipLine(text, TooltipLine.GREEN));
        }).orElseGet(List::of);
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if ((action != Action.SALVAGE && action != Action.SELL) || !settings.get(GUARD)) {
            return Optional.empty();
        }
        return keeper(item).map(reason -> "dungeon drop: " + reason);
    }

    /** Missing in the Museum is a hint and a mark, no reason to stop a click: the next run drops another one. */
    private Optional<String> keeper(SkyblockItem item) {
        return SalvageVerdict.judge(item, OptionalDouble.empty(), rules(settings), false)
                .filter(v -> v.kind() == Kind.KEEP).map(Verdict::reason);
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        blocked.set(++session.count);
        for (var item : items) {
            keeper(item).ifPresent(reason -> triggers.fire(BLOCKED_TRIGGER, Map.of(
                    "item", item.name(), "reason", reason, "action", action.name().toLowerCase(Locale.ROOT))));
        }
        return () -> { };
    }
}
