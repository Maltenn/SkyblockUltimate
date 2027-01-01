package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.*;

/**
 * Display only. Reads held seconds and stacking counts from the stack's own custom data
 * using field names from SkyHanni and Skyblocker. Moby-Duck stays with fishing.moby_duck.
 */
@RegisterFeature(id = "items.evolving")
public final class EvolvingProgress implements Feature {
    private static final String PREFIX = "items.evolving.";
    public static final Setting<Boolean> SLOT = Setting.toggle(PREFIX + "slot", true);
    public static final Setting<Boolean> BAR = Setting.toggle(PREFIX + "bar", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> STACKING = Setting.toggle(PREFIX + "stacking", true);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle(PREFIX + "ready_alert", true);
    public static final Setting<Long> RATE_MINUTES = Setting.wholeNumber(PREFIX + "rate_minutes", 15, 2, 120);

    static final ValueKey<String> HELD_STACKING_ENCHANT = ValueKey.of("items.held_stacking_enchant", String.class);
    static final ValueKey<Long> HELD_STACKING_COUNT = ValueKey.of("items.held_stacking_count", Long.class);
    static final ValueKey<Long> HELD_STACKING_LEFT = ValueKey.of("items.held_stacking_left", Long.class);
    static final ValueKey<Long> HELD_STACKING_PER_HOUR = ValueKey.of("items.held_stacking_per_hour", Long.class);
    static final ValueKey<Long> HELD_STACKING_ETA_SECONDS = ValueKey.of("items.held_stacking_eta_seconds", Long.class);
    static final ValueKey<Long> EVOLVING_ITEMS = ValueKey.of("items.evolving_items", Long.class);
    static final ValueKey<String> EVOLVING_BEST = ValueKey.of("items.evolving_best", String.class);
    static final ValueKey<Double> EVOLVING_BEST_PERCENT = ValueKey.of("items.evolving_best_percent", Double.class);
    static final ValueKey<Long> EVOLVING_BEST_SECONDS_LEFT = ValueKey.of("items.evolving_best_seconds_left", Long.class);

    private ValuePublisher<String> enchant;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<Long> eta;
    private ValuePublisher<Long> items;
    private ValuePublisher<String> best;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Long> seconds;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    private ProgressRate rates;
    private Map<String, StackingProgress.Reading> peaks;
    private Map<String, Boolean> readiness;
    /** A session of one profile: it runs on across warps. */
    private static final class Kept {
        private final ProgressRate rates = new ProgressRate();
        private final Map<String, StackingProgress.Reading> peaks = new HashMap<>();
        private final Map<String, Boolean> readiness = new HashMap<>();
        private String profile;
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private StackingProgress.Reading held;
    private String heldUuid = "";
    private long cachedHeld = -1;
    private long cachedSpan;
    private Optional<SlotDecoration> cached = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        Values values = context.service(Values.class);
        enchant = context.own(values.publish(HELD_STACKING_ENCHANT));
        count = context.own(values.publish(HELD_STACKING_COUNT));
        left = context.own(values.publish(HELD_STACKING_LEFT));
        perHour = context.own(values.publish(HELD_STACKING_PER_HOUR));
        eta = context.own(values.publish(HELD_STACKING_ETA_SECONDS));
        items = context.own(values.publish(EVOLVING_ITEMS));
        best = context.own(values.publish(EVOLVING_BEST));
        percent = context.own(values.publish(EVOLVING_BEST_PERCENT));
        seconds = context.own(values.publish(EVOLVING_BEST_SECONDS_LEFT));
        kept = KEPT.of(values);
        rates = kept.rates;
        peaks = kept.peaks;
        readiness = kept.readiness;
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::heldItem));
        var worn = List.of(SkyblockValues.ARMOR_HELMET, SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS,
                SkyblockValues.ARMOR_BOOTS);
        for (var piece : worn) context.own(values.observe(piece, item -> item.ifPresent(this::sample)));
        heldItem(values.get(SkyblockValues.HELD_ITEM));
        for (var piece : worn) values.get(piece).ifPresent(this::sample);
        context.on(InventorySnapshot.class, this::inventory);
        context.scheduler().every(20, this::refreshRate);
        context.own(settings.onChange(RATE_MINUTES, ignored -> refreshRate()));

        SlotOverlays slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(context.featureId(), (slot, item, surface) ->
                (surface == SlotSurface.INVENTORY || surface == SlotSurface.HOTBAR) && settings.get(SLOT)
                        ? mark(item) : Optional.empty()));
        cachedProvider(context, slots);
        context.own(context.service(Hud.class).add(HudWidget.builder("items.evolving").name("hud.items.evolving")
                .hiddenByDefault().placement(Placement.below(Id.of("items.power_stones"), 4))
                .activity(EVOLVING_BEST_SECONDS_LEFT, HELD_STACKING_LEFT).content(EvolvingProgress::card)
                .preview(EVOLVING_BEST, "DARK_CACAO_TRUFFLE").preview(EVOLVING_BEST_PERCENT, 72.5)
                .preview(EVOLVING_BEST_SECONDS_LEFT, 297_000L).preview(HELD_STACKING_ENCHANT, "compact")
                .preview(HELD_STACKING_LEFT, 12_450L).preview(HELD_STACKING_ETA_SECONDS, 5_400L).build()));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own(() -> {
            if (!settings.get(ENABLED)) reset();
        });
    }

    /** The carried item closest to evolving, and the enchant of the held tool that is still going up. */
    static Element card(ValueReader values) {
        var rows = new ArrayList<Element>();
        values.get(EVOLVING_BEST).ifPresent(id -> {
            long remaining = values.get(EVOLVING_BEST_SECONDS_LEFT).orElse(0L);
            rows.add(remaining == 0 ? Ui.row(Part.name(id), "Ready", Tone.SUCCESS)
                    : Ui.row(Part.name(id), StackingProgress.duration(remaining) + " left"));
            values.get(EVOLVING_BEST_PERCENT).ifPresent(share -> rows.add(Ui.meter(share.floatValue() / 100)));
        });
        values.get(HELD_STACKING_LEFT).ifPresent(remaining -> rows.add(Ui.row(
                Part.name(values.get(HELD_STACKING_ENCHANT).orElse("Enchant")), String.format(Locale.US, "%,d", remaining)
                        + values.get(HELD_STACKING_ETA_SECONDS).map(time -> " \u00B7 " + StackingProgress.duration(time)).orElse("")
                        + " left")));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Evolving items"), rows);
    }

    private void identify(String current) {
        if (kept.profile != null && !kept.profile.equals(current)) reset();
        kept.profile = current;
    }

    private void reset() {
        rates.clear();
        peaks.clear();
        readiness.clear();
        heldItem(Optional.empty());
        clearInventory();
    }

    private void clearInventory() {
        items.clear();
        best.clear();
        percent.clear();
        seconds.clear();
    }

    private void cachedProvider(FeatureContext context, SlotOverlays slots) {
        class Link implements Subscription {
            private Subscription active;

            void refresh() {
                close();
                cachedHeld = -1;
                if (settings.get(BAR)) active = slots.addBar(context.featureId(), item ->
                        EvolvingItems.read(item).map(p -> new ItemBar((float) (p.percent() / 100), color(p))));
            }

            public void close() {
                if (active != null) active.close();
                active = null;
            }
        }
        Link link = context.own(new Link());
        link.refresh();
        for (var toggle : List.of(SLOT, BAR, TOOLTIP, STACKING))
            context.own(settings.onChange(toggle, ignored -> link.refresh()));
    }

    private static int color(EvolvingItems.Progress p) {
        return p.ready() ? TooltipLine.GREEN : TooltipLine.AQUA;
    }

    /** Asked for every slot in every frame, so nothing is allocated for an ordinary stack. */
    private Optional<SlotDecoration> mark(Optional<SkyblockItem> item) {
        if (item.isEmpty()) return Optional.empty();
        var progress = EvolvingItems.read(item.get());
        return progress.isEmpty() ? Optional.empty() : text(progress.get());
    }

    private Optional<SlotDecoration> text(EvolvingItems.Progress p) {
        if (cachedHeld != p.held() || cachedSpan != p.span()) {
            cachedHeld = p.held();
            cachedSpan = p.span();
            cached = Optional.of(SlotDecoration.text(EvolvingItems.label(cachedHeld, cachedSpan), color(p)));
        }
        return cached;
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (settings.get(TOOLTIP)) {
            var p = EvolvingItems.read(item).orElse(null);
            if (p != null) {
                long remaining = p.left();
                String line = p.ready() ? "Ready to evolve" : "Evolves after "
                        + (remaining < 60 ? "1m" : SkyblockCalendar.countdown(remaining / 60 * 60)) + " more held · "
                        + (p.held() * 1000 / p.span()) / 10.0 + "%";
                return List.of(new TooltipLine(line, color(p)));
            }
        }
        if (!settings.get(STACKING)) return List.of();
        var reading = StackingProgress.read(item).orElse(null);
        if (reading == null || reading.left().isEmpty()) return List.of();
        var rate = rate(item.uuid().orElse(""));
        boolean expertise = reading.enchant().equals("expertise");
        if (expertise && rate.isEmpty()) return List.of();
        int next = reading.nextLevel().orElseThrow();
        long remaining = reading.left().orElseThrow();
        String line = Part.name(reading.enchant()) + " " + Format.roman(next);
        if (!expertise) line += ": " + (reading.approximate() ? "~" : "")
                + String.format(Locale.US, "%,d", remaining) + " " + reading.unit() + " left";
        if (rate.isPresent()) {
            double speed = rate.getAsDouble();
            line += (expertise ? " in ~" : " · ~") + StackingProgress.duration(estimate(remaining, speed))
                    + " at " + Format.shortNumber(speed) + "/h";
            if (!expertise && next < 10) line += " · level X in ~"
                    + StackingProgress.duration(estimate(reading.maxTarget() - reading.count(), speed));
        }
        // The enchantment section of the card shows the count already.
        return List.of(new TooltipLine(line, TooltipLine.GRAY).asDetail());
    }

    private static long estimate(long remaining, double speed) {
        return (long) Math.ceil(remaining * 3600.0 / speed);
    }

    private OptionalDouble rate(String uuid) {
        return rates.perHour(uuid, clock.millis(), settings.get(RATE_MINUTES) * 60000);
    }

    private void heldItem(Optional<SkyblockItem> item) {
        held = item.flatMap(this::sample).orElse(null);
        heldUuid = item.flatMap(SkyblockItem::uuid).orElse("");
        if (held == null) {
            enchant.clear();
            count.clear();
        } else {
            enchant.set(held.enchant());
            count.set(held.count());
        }
        if (held != null && held.left().isPresent()) left.set(held.left().getAsLong());
        else left.clear();
        refreshRate();
    }

    private void refreshRate() {
        var speed = held == null ? OptionalDouble.empty() : rate(heldUuid);
        if (speed.isPresent()) perHour.set(Math.round(speed.getAsDouble()));
        else perHour.clear();
        if (speed.isPresent() && held.left().isPresent())
            eta.set(estimate(held.left().getAsLong(), speed.getAsDouble()));
        else eta.clear();
    }

    private Optional<StackingProgress.Reading> sample(SkyblockItem item) {
        var reading = StackingProgress.read(item);
        if (reading.isEmpty() || item.uuid().isEmpty()) return reading;
        String uuid = item.uuid().get();
        var current = reading.get();
        rates.sample(uuid, current.count(), clock.millis());
        var before = peaks.get(uuid);
        if (before == null || !before.enchant().equals(current.enchant())
                || (current.count() == before.count() && current.level() > before.level())) {
            peaks.put(uuid, current);
        } else if (current.count() > before.count()) {
            peaks.put(uuid, current);
            if (before.nextTarget().isEmpty()) return reading;
            int level = before.level();
            for (int target : EnchantTable.MILESTONES.get(current.enchant())) {
                if (target < before.nextTarget().getAsLong()) continue;
                if (target > current.count() || level >= 10) break;
                triggers.fire(Id.of("items.stacking_level_reached"), Map.of("enchant", current.enchant(),
                        "level", ++level, "count", current.count(), "item", item.id()));
            }
        }
        return reading;
    }

    private void inventory(InventorySnapshot snapshot) {
        EvolvingItems.best(snapshot.slots()).ifPresentOrElse(result -> {
            var p = result.progress();
            items.set(result.count());
            best.set(p.id());
            percent.set(Math.round(p.percent() * 10) / 10.0);
            seconds.set(p.left());
        }, this::clearInventory);
        for (var item : snapshot.slots().values()) {
            sample(item);
            item.uuid().ifPresent(uuid -> EvolvingItems.read(item).ifPresent(p -> ready(uuid, p)));
        }
        refreshRate();
    }

    private void ready(String uuid, EvolvingItems.Progress p) {
        Boolean previous = readiness.putIfAbsent(uuid, p.ready());
        if (!Boolean.FALSE.equals(previous) || !p.ready()) return;
        readiness.put(uuid, true);
        triggers.fire(Id.of("items.evolving_ready"), Map.of("item", p.id(), "held", p.held()));
        if (settings.get(READY_ALERT)) {
            alerts.notice("minecraft:nether_star", p.name() + " can evolve", 2);
            alerts.sound(Alerts.Sound.PING);
        }
    }
}
