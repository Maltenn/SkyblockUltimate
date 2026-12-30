package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/** Asks before Quick Craft makes something valuable. Off by default: a dear result is no loss (Marc, 2026-12-30). */
@RegisterFeature(id = "items.quick_craft", enabledByDefault = false)
public final class QuickCraftGuard implements Feature, ItemGuard.Guard, Tooltips.ShiftProvider {
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.quick_craft.min_value",
            100_000, 0, Long.MAX_VALUE);
    public static final Setting<Boolean> UNKNOWN = Setting.toggle("items.quick_craft.unknown", true);
    public static final Setting<String> MIN_RARITY = Setting.choice("items.quick_craft.min_rarity", "rare",
            "off", "common", "uncommon", "rare", "epic", "legendary");
    public static final Setting<String> ALLOW = Setting.text("items.quick_craft.allow", "");
    /** Darkens the suggestions the guard would stop, by the same price, rarity and allow list. */
    public static final Setting<Boolean> DIM = Setting.toggle("items.quick_craft.dim", true);
    private static final int SHADE = 0xB4101018;
    public static final ValueKey<Long> BLOCKED = ValueKey.of("items.quick_craft_blocked", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("items.quick_craft_last", String.class);
    public static final ValueKey<Double> KEPT = ValueKey.of("items.quick_craft_kept_value", Double.class);
    public static final Id STOPPED = Id.of("items.quick_craft_stopped");

    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private Set<String> allowed;
    private ValuePublisher<Long> blocked;
    private ValuePublisher<String> last;
    private ValuePublisher<Double> kept;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;
    private SlotOverlays overlays;
    private Scheduler scheduler;
    private Id owner;
    private Subscription marks;
    private MenuContents contents;
    /** The guarded suggestions of the open menu, by slot. */
    private Map<Integer, SkyblockItem> guarded = Map.of();
    private SkyblockItem armed;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        blocked = context.own(values.publish(BLOCKED));
        last = context.own(values.publish(LAST));
        kept = context.own(values.publish(KEPT));
        session = COUNTS.of(values);
        blocked.set(session.count);
        kept.set(session.coins);
        readAllowList(settings.get(ALLOW));
        owner = context.featureId();
        overlays = context.service(SlotOverlays.class);
        scheduler = context.scheduler();
        context.own(settings.onChange(ALLOW, text -> {
            readAllowList(text);
            recheck();
        }));
        for (var setting : List.of(MIN_VALUE, UNKNOWN, MIN_RARITY, DIM)) {
            context.own(settings.onChange(setting, ignored -> recheck()));
        }
        context.on(PricesUpdated.class, ignored -> recheck());
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) close();
        });
        // No panel of its own: this is where a menu's real items arrive, with their ids.
        context.own(context.service(MenuPanels.class).add(owner, next -> {
            if (!next.equals(contents)) {
                contents = next;
                recheck();
            }
            return Element.EMPTY;
        }));
        context.own(context.service(Tooltips.class).addWithShift(owner, this));
        context.own(this::close);
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    private void close() {
        contents = null;
        armed = null;
        show(Map.of());
    }

    private void recheck() {
        var menu = contents == null ? null : contents.menu().orElse(null);
        if (menu == null || !settings.get(DIM)
                || !menu.type().equals("craft_item") && !menu.type().equals("quick_crafting")) {
            show(Map.of());
            return;
        }
        var real = TradeSlots.assign(menu, contents.items()).placed();
        var next = new HashMap<Integer, SkyblockItem>();
        for (var slot : menu.items()) {
            if (!MenuItemPatterns.suggestion(menu, slot)) continue;
            var item = real.getOrDefault(slot.slot(), icon(slot));
            if (reason(item, Action.CRAFT).isPresent()) next.put(slot.slot(), item);
        }
        show(next);
    }

    private static SkyblockItem icon(MenuItem slot) {
        return new SkyblockItem(ItemGuard.MENU_ICON_ID, Optional.empty(), slot.name(), slot.lore(), slot.count(),
                MenuItemPatterns.rarity(slot.lore()), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of());
    }

    private void show(Map<Integer, SkyblockItem> next) {
        if (guarded.equals(next)) return;
        guarded = Map.copyOf(next);
        redraw();
    }

    /** Registering again drops the answers the overlays cached for this menu. */
    private void redraw() {
        if (marks != null) marks.close();
        marks = guarded.isEmpty() ? null : overlays.addMenuSlots(owner, (slot, menu) -> {
            var item = guarded.get(slot.slot());
            return item == null || !item.name().equals(slot.name()) || same(item, armed) ? Optional.empty()
                    : Optional.of(SlotDecoration.highlight(SHADE));
        });
    }

    private static boolean same(SkyblockItem item, SkyblockItem other) {
        return other != null && item.name().equals(other.name()) && item.count() == other.count();
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        return guarded.containsValue(item) ? hint(item) : List.of();
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        for (var item : guarded.values()) {
            if (item.id().equals(ItemGuard.MENU_ICON_ID) && item.lore().equals(lore)) return hint(item);
        }
        return List.of();
    }

    private List<TooltipLine> hint(SkyblockItem item) {
        String what = same(item, armed) ? "Click again to craft" : "Click twice to craft";
        return List.of(new TooltipLine(what + " \u00b7 " + warning(value(item)), TooltipLine.GRAY));
    }

    private void readAllowList(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        allowed = ItemLocks.parse(lower);
        // Keep complete comma-delimited display names too, including spaces.
        for (String entry : lower.split(",")) {
            if (!entry.isBlank()) {
                allowed.add(entry.strip());
            }
        }
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.CRAFT || allowed.contains(item.name().toLowerCase(Locale.ROOT))
                || allowed.contains(item.id().toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        double value = value(item);
        if (value >= 0) {
            return value >= settings.get(MIN_VALUE) ? Optional.of(warning(value)) : Optional.empty();
        }
        var threshold = Rarity.parse(settings.get(MIN_RARITY));
        if (!settings.get(UNKNOWN) || threshold.isPresent() && item.rarity().isPresent()
                && item.rarity().get().compareTo(threshold.get()) < 0) {
            return Optional.empty();
        }
        return Optional.of(warning(value));
    }

    private double value(SkyblockItem item) {
        OptionalDouble unit = ItemGuard.MENU_ICON_ID.equals(item.id())
                ? prices.idForName(item.name()).map(prices::valueOf).orElse(OptionalDouble.empty())
                : prices.value(item);
        return unit.isPresent() ? unit.getAsDouble() * Math.max(1, item.count()) : -1;
    }

    private static String warning(double value) {
        return value < 0 ? "price unknown" : "worth about " + Format.coins(value) + " coins";
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        SkyblockItem item = items.getFirst();
        double value = value(item);
        double previous = session.coins;
        armed = item;
        redraw();
        scheduler.after(ItemGuard.CONFIRM_SECONDS * 20, () -> {
            if (armed == item) {
                armed = null;
                redraw();
            }
        });
        session.coins += Math.max(0, value);
        blocked.set(++session.count);
        last.set(item.name());
        kept.set(session.coins);
        triggers.fire(STOPPED, Map.of("item", item.name(), "value", value, "reason", warning(value)));
        return () -> {
            session.coins = previous;
            kept.set(session.coins);
        };
    }
}
