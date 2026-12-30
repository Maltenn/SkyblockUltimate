package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Shows armor stacks with their decay and Ferocity with its temporary bonus from what
 * the game shows. Nothing is clicked or sent. */
@RegisterFeature(id = "combat.stacks")
public final class ArmorStacks implements Feature {
    private static final String PREFIX = "combat.stacks.";
    public static final Setting<Boolean> SHOW_STACKS = Setting.toggle(PREFIX + "stacks", true);
    public static final Setting<Boolean> SHOW_FEROCITY = Setting.toggle(PREFIX + "ferocity", true);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(PREFIX + "full_alert", false);
    public static final Setting<Boolean> DROPPING_ALERT = Setting.toggle(PREFIX + "dropping_alert", false);
    public static final Setting<Boolean> LOST_ALERT = Setting.toggle(PREFIX + "lost_alert", false).more();
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(FULL_ALERT);
    public static final Setting<Double> WARN_SECONDS = Setting.number(PREFIX + "warn_seconds", 1.5, .5, 4).more();
    public static final Setting<Long> BASELINE_SECONDS = Setting.wholeNumber(PREFIX + "baseline_seconds", 30, 5, 300).more();

    public static final ValueKey<Long> STACKS = ValueKey.of("combat.stacks", Long.class);
    public static final ValueKey<Long> STACKS_MAX = ValueKey.of("combat.stacks_max", Long.class);
    public static final ValueKey<String> STACKS_SET = ValueKey.of("combat.stacks_set", String.class);
    public static final ValueKey<String> STACKS_SYMBOL = ValueKey.of("combat.stacks_symbol", String.class);
    public static final ValueKey<Long> STACKS_DECAY_TENTHS = ValueKey.of("combat.stacks_decay_tenths", Long.class);
    public static final ValueKey<Long> STACKS_PEAK = ValueKey.of("combat.stacks_peak", Long.class);
    public static final ValueKey<Long> STACKS_FULL_SECONDS = ValueKey.of("combat.stacks_full_seconds", Long.class);
    public static final ValueKey<Double> FEROCITY = ValueKey.of("combat.ferocity", Double.class);
    public static final ValueKey<Double> FEROCITY_BASE = ValueKey.of("combat.ferocity_base", Double.class);
    public static final ValueKey<Double> FEROCITY_BONUS = ValueKey.of("combat.ferocity_bonus", Double.class);

    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private final Map<String, StackClock> clocks = new HashMap<>();
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Subscription ticking, settle;
    private ValuePublisher<Long> count, max, decay, peak, held;
    private ValuePublisher<String> name, symbol;
    private ValuePublisher<Double> ferocity, base, bonus;
    private ValuePublisher<StackCard.View> card;
    private StackSets.SetInfo set;
    private StackClock clock;
    private FerocityBaseline baseline;
    private Double reading;
    private boolean warned, missingLine, hinted, hint;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        count = context.own(values.publish(STACKS));
        max = context.own(values.publish(STACKS_MAX));
        name = context.own(values.publish(STACKS_SET));
        symbol = context.own(values.publish(STACKS_SYMBOL));
        decay = context.own(values.publish(STACKS_DECAY_TENTHS));
        peak = context.own(values.publish(STACKS_PEAK));
        held = context.own(values.publish(STACKS_FULL_SECONDS));
        ferocity = context.own(values.publish(FEROCITY));
        base = context.own(values.publish(FEROCITY_BASE));
        bonus = context.own(values.publish(FEROCITY_BONUS));
        card = context.own(values.publish(StackCard.CARD));
        baseline = new FerocityBaseline(settings.get(BASELINE_SECONDS));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.stacks").hiddenByDefault().name("hud.combat.stacks")
                .placement(Placement.below(Id.of("combat.fire_freeze"), 4)).show(Show.WHEN_ACTIVE)
                .activity(StackCard.CARD).happening(v -> v.get(StackCard.CARD).isPresent())
                .content(StackCard::content).preview(StackCard.CARD, StackCard.PREVIEW).build()));

        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER)) {
            context.own(values.observe(key, ignored -> reset()));
        }
        WarpMemory.onProfile(context, () -> { }, this::reset);
        for (var key : ARMOR) context.own(values.observe(key, ignored -> {
            if (active()) {
                configure(set.symbol());
                tick();
            }
        }));
        // The domain publishes symbol first. Wait for the paired count on a same-count set swap.
        context.own(values.observe(SkyblockValues.ARMOR_STACK_SYMBOL, next -> {
            if (next.isPresent() && active()) {
                context.scheduler().after(1, () -> {
                    if (active() && !set.symbol().equals(next.get())) stacks();
                });
            }
        }));
        context.own(values.observe(SkyblockValues.ARMOR_STACKS, ignored -> stacks()));
        // In dungeons the stats sit under "Skills: Catacombs ..." (SkyHanni TabWidget DUNGEON_SKILLS_AND_STATS).
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats") || event.name().equals("Skills") && hasFerocity(event.widget())) {
                tab(event.widget());
            }
        });
        context.own(settings.onChange(SHOW_STACKS, ignored -> render()));
        context.own(settings.onChange(SHOW_FEROCITY, ignored -> render()));
        context.own(settings.onChange(BASELINE_SECONDS, ignored -> {
            baseline = new FerocityBaseline(settings.get(BASELINE_SECONDS));
            updateBaseline();
        }));
        stacks();
        tab(context.service(SkyblockState.class).tabList().widget("Stats"));
    }

    private boolean active() { return clock != null && clock.count() > 0; }

    private void reset() {
        if (clock != null) clock.clear();
        if (ticking != null) ticking.close();
        if (settle != null) settle.close();
        ticking = settle = null;
        clock = null;
        set = null;
        reading = null;
        missingLine = hint = warned = false;
        baseline = new FerocityBaseline(settings.get(BASELINE_SECONDS));
        for (var p : List.of(count, max, name, symbol, decay, peak, held, ferocity, base, bonus, card)) p.clear();
    }

    private void configure(String glyph) {
        var lore = ARMOR.stream().map(values::get).flatMap(Optional::stream).map(SkyblockItem::lore).toList();
        set = StackSets.fromLore(lore, glyph).orElseGet(() -> StackSets.fallback(glyph));
        clock = clocks.computeIfAbsent(glyph, ignored -> new StackClock(set.max(), set.decaySeconds()));
        clock.configure(set.max(), set.decaySeconds(), time.millis());
        if (!clock.full()) warned = false;
        name.set(set.name());
        symbol.set(glyph);
        max.set((long) set.max());
    }

    private void stacks() {
        long next = values.get(SkyblockValues.ARMOR_STACKS).orElse(0L);
        String glyph = values.get(SkyblockValues.ARMOR_STACK_SYMBOL).orElse("");
        if (next > 0 && !glyph.isEmpty() && (!active() || !set.symbol().equals(glyph))) {
            if (clock != null) clock.clear();
            warned = false;
            configure(glyph);
        }
        if (clock == null) return;
        long previous = clock.count();
        var change = clock.accept(next, time.millis());
        count.set(next);
        peak.set(clock.peak());
        if (!clock.full()) warned = false;
        if (active()) {
            if (ticking == null) ticking = context.scheduler().every(2, this::tick);
        } else {
            if (ticking != null) ticking.close();
            ticking = null;
            decay.clear();
            held.set(0L);
            hint = false;
        }
        if ((previous == 0) != (next == 0)) updateBaseline();
        if (change == StackClock.Change.FULL) {
            triggers.fire(Id.of("combat.stacks_full"), Map.of("set", set.name(), "max", (long) set.max()));
            if (settings.get(FULL_ALERT)) {
                alerts.asked(set.name() + " stacks full", 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        } else if (change == StackClock.Change.EMPTY && previous >= 3) {
            triggers.fire(Id.of("combat.stacks_lost"), Map.of("set", set.name(), "from", previous));
            if (settings.get(LOST_ALERT)) alerts.urgent(set.name() + " stacks lost", 2);
        }
        tick();
    }

    private void tick() {
        if (active()) {
            long now = time.millis();
            long remaining = clock.nextLossMillis(now);
            decay.set((remaining + 99) / 100);
            held.set(clock.millisAtMax(now) / 1000);
            if (clock.full() && !warned && remaining <= settings.get(WARN_SECONDS) * 1000) {
                warned = true;
                triggers.fire(Id.of("combat.stacks_dropping"), Map.of("set", set.name(), "seconds", remaining / 1000.0));
                if (settings.get(DROPPING_ALERT)) alerts.urgent(set.name() + " stacks dropping", 2);
            }
        }
        render();
    }

    private static boolean hasFerocity(Optional<TabWidget> widget) {
        return widget.isPresent() && widget.get().lines().stream()
                .anyMatch(line -> StackPatterns.FEROCITY.compiled().matcher(line).matches());
    }

    private void tab(Optional<TabWidget> widget) {
        Double next = null;
        if (widget.isPresent()) {
            for (String line : widget.get().lines()) {
                var match = StackPatterns.FEROCITY.compiled().matcher(line);
                if (match.matches()) {
                    next = Double.valueOf(match.group("value").replace(",", ""));
                    break;
                }
            }
        }
        missingLine = widget.isPresent() && next == null;
        if (!missingLine) hint = false;
        if (!java.util.Objects.equals(next, reading)) {
            reading = next;
            updateBaseline();
        } else render();
    }

    private void updateBaseline() {
        if (settle != null) settle.close();
        settle = null;
        if (reading == null) {
            baseline = new FerocityBaseline(settings.get(BASELINE_SECONDS));
            ferocity.clear();
            base.clear();
            bonus.clear();
        } else {
            long now = time.millis();
            baseline.accept(reading, active(), now);
            ferocity.set(reading);
            baseline.baseline().ifPresentOrElse(base::set, base::clear);
            bonus.set(baseline.bonus());
            if (!active() && baseline.baseline().orElse(-1) != reading) {
                int ticks = (int) Math.max(1, (baseline.remainingMillis(now) + 49) / 50);
                settle = context.scheduler().after(ticks, this::updateBaseline);
            }
        }
        render();
    }

    private void render() {
        boolean stacks = active() && settings.get(SHOW_STACKS);
        boolean show = settings.get(SHOW_FEROCITY);
        if (!stacks && !(show && baseline.bonus() > 0)) {
            card.clear();
            return;
        }
        if (show && stacks && missingLine && !hinted) hinted = hint = true;
        card.set(new StackCard.View(stacks ? set : null, stacks ? clock.count() : 0,
                values.get(STACKS_DECAY_TENTHS).orElse(0L), stacks && clock.decaying(),
                stacks ? clock.peak() : 0, values.get(STACKS_FULL_SECONDS).orElse(0L),
                show ? reading : null, baseline.bonus(), show && hint));
    }
}
