package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.AbilityTimers;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Show item ability recovery on slots. The timers are read in {@link AbilityTimers}, whether or not the card is on. */
@RegisterFeature(id = "items.cooldown_slots")
public final class CooldownSlots implements Feature {
    private static final String PREFIX = "items.cooldown_slots.";
    public static final Setting<Boolean> BAR = Setting.toggle(PREFIX + "bar", true);
    public static final Setting<Boolean> TEXT = Setting.toggle(PREFIX + "text", true);
    public static final Setting<Boolean> TINT = Setting.toggle(PREFIX + "tint", false);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> READY_FLASH = Setting.toggle(PREFIX + "ready_flash", true);
    public static final Setting<Long> MIN_SECONDS = Setting.wholeNumber(PREFIX + "min_seconds", 2, 0, 60);
    public static final Setting<String> COLOR_COOLING = Setting.color(PREFIX + "color_cooling", "FFAA00");
    public static final Setting<String> COLOR_SOON = Setting.color(PREFIX + "color_soon", "FF5555");
    public static final Setting<String> COLOR_READY = Setting.color(PREFIX + "color_ready", "55FF55");

    public static final ValueKey<String> HELD = ValueKey.of("items.held_cooldown", String.class);
    public static final ValueKey<Double> LEFT = ValueKey.of("items.held_cooldown_left", Double.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("items.held_cooldown_ready", Boolean.class);

    private final LinkedHashMap<String, Long> justReady = new LinkedHashMap<>();
    private final Map<String, String> names = new LinkedHashMap<>();
    private List<Entry> previous;
    private AbilityCooldowns observed;
    private AbilityCooldowns current;
    private CooldownView.Options options;
    private InstantSource clock;
    private Values values;
    private Scheduler scheduler;
    private Subscription ticking;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription moving;
    private long nextText;
    private ValuePublisher<String> held;
    private ValuePublisher<Double> left;
    private ValuePublisher<Boolean> ready;

    @Override
    public void activate(FeatureContext context) {
        AbilityTimers.READING.join(context);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        ticking = null;
        moving = null;
        current = null;
        previous = List.of();
        justReady.clear();
        names.clear();
        values = context.service(Values.class);
        held = context.own(values.publish(HELD));
        left = context.own(values.publish(LEFT));
        ready = context.own(values.publish(READY));
        Settings settings = context.service(Settings.class);
        for (Setting<?> setting : List.of(BAR, TEXT, TINT, TOOLTIP, READY_FLASH, MIN_SECONDS,
                COLOR_COOLING, COLOR_SOON, COLOR_READY)) {
            context.own(settings.onChange(setting, ignored -> configure(settings)));
        }
        context.own(() -> {
            if (moving != null) moving.close();
            moving = null;
        });
        configure(settings);
        context.own(values.observe(AbilityCooldowns.COOLDOWNS, ignored -> restart()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        context.own(overlays.add(owner, (item, menu) -> view(item).slot()));
        context.own(context.service(Tooltips.class).add(owner, item -> view(item).tooltip()));
    }

    private void configure(Settings settings) {
        observed = null;
        if (options != null && options.minimum() != settings.get(MIN_SECONDS) * 1000) {
            justReady.clear();
            names.clear();
        }
        options = new CooldownView.Options(settings.get(BAR), settings.get(TEXT), settings.get(TINT),
                settings.get(TOOLTIP), settings.get(READY_FLASH), settings.get(MIN_SECONDS) * 1000,
                rgb(COLOR_COOLING, settings), rgb(COLOR_SOON, settings),
                rgb(COLOR_READY, settings));
        restart();
    }

    /** Timers or settings changed: the slots follow in the next frame. */
    private void restart() {
        nextText = 0;
        refresh();
    }

    private static int rgb(Setting<String> key, Settings settings) {
        return ColorCode.of(settings.get(key), key) & 0xFFFFFF;
    }

    private CooldownView view(SkyblockItem item) {
        AbilityCooldowns state = current;
        if (state == null || (state.entries().isEmpty() && justReady.isEmpty())) return CooldownView.EMPTY;
        return CooldownView.of(state, item.id(), clock.millis(), justReady, names, options);
    }

    private void refresh() {
        long now = clock.millis();
        AbilityCooldowns state = values.get(AbilityCooldowns.COOLDOWNS).orElse(null);
        current = state;
        if (state == null || !options.flash()) {
            observed = null;
            justReady.clear();
            names.clear();
            previous = List.of();
        } else {
            updateFlashes(state, now);
        }
        SkyblockItem item = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        CooldownView view = item == null || state == null ? CooldownView.EMPTY
                : CooldownView.of(state, item.id(), now, justReady, names, options);
        if (view.next() != null) {
            held.set(view.next().ability());
            left.set(Math.round((view.next().readyMillis() - now) / 100.0) / 10.0);
            ready.set(false);
        } else {
            held.clear();
            left.clear();
            if (view.readyName() != null) ready.set(true);
            else ready.clear();
        }
        if (now >= nextText) {
            overlays.refreshMarks();
            nextText = state == null ? Long.MAX_VALUE : CooldownView.nextText(state, now, options);
        }
        // Nothing recovering costs nothing: no ticks and no question per drawn stack.
        boolean busy = nextText != Long.MAX_VALUE || !justReady.isEmpty();
        if (!busy && ticking != null) {
            ticking.close();
            ticking = null;
        } else if (busy && ticking == null) {
            ticking = scheduler.every(2, this::refresh);
        }
        boolean moves = busy && options.bar();
        if (!moves && moving != null) {
            moving.close();
            moving = null;
        } else if (moves && moving == null) {
            moving = overlays.addMovingBar(owner, drawn -> view(drawn).bar());
        }
    }

    private void updateFlashes(AbilityCooldowns state, long now) {
        justReady.values().removeIf(end -> now - end >= CooldownView.READY_MILLIS);
        if (names.size() != justReady.size()) names.keySet().retainAll(justReady.keySet());
        // Between tracker updates only the first eligible deadline can change the result.
        if (state == observed && (previous.isEmpty() || previous.getFirst().readyMillis() > now)) return;
        observed = state;
        // A corrected deadline replaces the same ability, so compare identities, not whole records.
        for (Entry old : previous) {
            if (!options.accepts(old)) continue;
            boolean active = state.entries().stream().anyMatch(entry -> entry.readyMillis() > now
                    && entry.itemId().equals(old.itemId()) && entry.ability().equals(old.ability()));
            if (!active && now - old.readyMillis() < CooldownView.READY_MILLIS) {
                justReady.putLast(old.itemId(), Math.min(now, old.readyMillis()));
                names.put(old.itemId(), old.ability());
            }
        }
        while (justReady.size() > 64) justReady.pollFirstEntry();
        names.keySet().retainAll(justReady.keySet());
        previous = state.entries().stream().filter(entry -> entry.readyMillis() > now && options.accepts(entry))
                .toList();
    }
}
