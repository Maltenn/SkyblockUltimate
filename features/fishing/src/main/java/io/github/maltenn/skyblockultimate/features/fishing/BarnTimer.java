package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Local pile clock for any fishing spot. */
@RegisterFeature(id = "fishing.barn_timer")
public final class BarnTimer implements Feature {
    private static final String PREFIX = "fishing.barn_timer.";
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "auto", "auto", "always", "off");
    public static final Setting<Long> SHOW_FROM = Setting.wholeNumber(PREFIX + "show_from", 5, 1, 20);
    public static final Setting<Long> ALERT_SECONDS = Setting.wholeNumber(PREFIX + "alert_seconds", 240, 30, 900).main();
    public static final Setting<Boolean> TIME_ALERT = Setting.toggle(PREFIX + "time_alert", true);
    public static final Setting<Long> OWN_CAP = Setting.wholeNumber(PREFIX + "own_cap", 10, 1, 50).main();
    public static final Setting<Long> TOTAL_CAP = Setting.wholeNumber(PREFIX + "total_cap", 60, 0, 200);
    public static final Setting<Boolean> CAP_ALERT = Setting.toggle(PREFIX + "cap_alert", true);
    public static final Setting<Boolean> NEAR_CAP_ALERT = Setting.toggle(PREFIX + "near_cap_alert", false).more();
    public static final Setting<Boolean> TOTAL_ALERT = Setting.toggle(PREFIX + "total_alert", false).more();
    public static final Setting<Boolean> DESPAWN_ALERT = Setting.toggle(PREFIX + "despawn_alert", false);
    public static final Setting<Long> DESPAWN_WARN_SECONDS = Setting.wholeNumber(PREFIX + "despawn_warn_seconds", 30, 5, 120);
    public static final Setting<Long> FORGET_MINUTES = Setting.wholeNumber(PREFIX + "forget_minutes", 6, 1, 15);
    public static final Setting<Boolean> LEARN_CAP = Setting.toggle(PREFIX + "learn_cap", true).more();
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);

    public static final ValueKey<Long> OWN = ValueKey.of("fishing.barn_own", Long.class);
    public static final ValueKey<Long> NEARBY = ValueKey.of("fishing.barn_nearby", Long.class);
    public static final ValueKey<Long> CAP = ValueKey.of("fishing.barn_cap", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.barn_seconds", Long.class);
    public static final ValueKey<Long> DESPAWN_SECONDS = ValueKey.of("fishing.barn_despawn_seconds", Long.class);
    public static final ValueKey<Long> LAST_CYCLE_SECONDS = ValueKey.of("fishing.barn_last_cycle_seconds", Long.class);
    public static final ValueKey<Long> LAST_CLEARED = ValueKey.of("fishing.barn_last_cleared", Long.class);
    public static final ValueKey<Long> CYCLES = ValueKey.of("fishing.barn_cycles", Long.class);
    public static final ValueKey<Boolean> AT_CAP = ValueKey.of("fishing.barn_at_cap", Boolean.class);
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.barn_card", Card.class);
    private final RareCreatures creatures = new RareCreatures();
    private final SpeciesCounter counter = new SpeciesCounter();
    private final BarnCycle cycle = new BarnCycle();
    private BarnAlarm alarms = new BarnAlarm();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private InstantSource clock;
    private Subscription need;
    private boolean pendingCast;
    private Instant lastCatch;
    private long learned;
    private Card shown;
    private ValuePublisher<Card> card;
    private ValuePublisher<Long> own;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Long> cap;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> despawnSeconds;
    private ValuePublisher<Long> lastCycleSeconds;
    private ValuePublisher<Long> lastCleared;
    private ValuePublisher<Long> cycles;
    private ValuePublisher<Boolean> atCap;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        card = context.own(values.publish(CARD));
        own = context.own(values.publish(OWN));
        nearby = context.own(values.publish(NEARBY));
        cap = context.own(values.publish(CAP));
        seconds = context.own(values.publish(SECONDS));
        despawnSeconds = context.own(values.publish(DESPAWN_SECONDS));
        lastCycleSeconds = context.own(values.publish(LAST_CYCLE_SECONDS));
        lastCleared = context.own(values.publish(LAST_CLEARED));
        cycles = context.own(values.publish(CYCLES));
        atCap = context.own(values.publish(AT_CAP));
        creatures.keepEnds();
        creatures.configure("common", settings.get(FORGET_MINUTES));
        context.own((Subscription) this::release);
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> {
            // The species callback can run before FishingTracker publishes activity.
            pendingCast = active() && !creatures.tracking()
                    && (lastCatch == null || !clock.instant().isBefore(lastCatch.plusMillis(1500)));
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        SeaCreatureSpecies.listen(context, counter, clock, (species, inline) -> {
            if (!allowed()) return;
            Instant now = clock.instant();
            creatures.caught(species, counter.count(now, inline, true), now);
            lastCatch = now;
            pendingCast = false;
            demand();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BarnPatterns.CAP, match -> {
            if (!allowed() || cycle.own() == 0) return;
            if (settings.get(LEARN_CAP) && cycle.own() >= Math.min(PLAYER_CAP, settings.get(OWN_CAP))) learned = cycle.own();
            publish(clock.instant(), true);
        }));
        context.on(MobsUpdated.class, event -> {
            if (need == null && !(active() && allowed())) return;
            Instant now = clock.instant();
            creatures.snapshot(event.mobs(), mobs.player(), now);
            update(now);
        });
        context.on(MobDied.class, event -> {
            if (!creatures.tracking()) return;
            Instant now = clock.instant();
            creatures.died(event.id(), now);
            update(now);
        });
        context.scheduler().every(20, this::tick);
        context.own(settings.onChange(FORGET_MINUTES, minutes -> {
            creatures.configure("common", settings.get(FORGET_MINUTES));
            tick();
        }));
        for (Setting<?> setting : List.of(SHOW, SHOW_FROM, ALERT_SECONDS, TIME_ALERT, OWN_CAP, TOTAL_CAP,
                CAP_ALERT, NEAR_CAP_ALERT, TOTAL_ALERT, DESPAWN_ALERT, DESPAWN_WARN_SECONDS, LEARN_CAP, TITLE, SOUND)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        refresh();
        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.barn_timer").hiddenByDefault()
                .name("hud.fishing.barn_timer").placement(Placement.below(Id.of("fishing.areas"), 4))
                .content(BarnTimer::content).activity(OWN, LAST_CLEARED)
                .preview(OWN, 8L).preview(LAST_CLEARED, 10L)
                .preview(CARD, new Card(8, 10, 15, 60, 205, 240, 155, 30, 231, 10, 224, false, false))
                .build()));
    }

    private boolean allowed() {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "dungeon", "kuudra", "kuudras_hollow" -> false;
            default -> true;
        };
    }

    private void release() {
        Subscription old = need;
        need = null;
        if (old != null) old.close();
    }

    private boolean active() {
        return values.get(FishingTracker.ACTIVE).orElse(false);
    }

    private void demand() {
        // Coalesce transient casts until the next second in Auto. Catches request reads immediately.
        boolean passive = settings.get(SHOW).equals("auto") && pendingCast;
        if (!allowed() || passive || !(creatures.tracking() || active())) release();
        else if (need == null) need = mobs.need();
    }

    private void reset() {
        creatures.clear();
        counter.cancel();
        lastCatch = null;
        pendingCast = false;
        cycle.clear();
        alarms = new BarnAlarm();
        learned = 0;
        shown = null;
        card.clear();
        own.clear();
        nearby.clear();
        cap.clear();
        seconds.clear();
        despawnSeconds.clear();
        lastCycleSeconds.clear();
        lastCleared.clear();
        cycles.clear();
        atCap.clear();
        demand();
    }

    private void refresh() {
        demand();
        if (allowed()) publish(clock.instant(), false);
    }

    private void tick() {
        if (pendingCast) {
            pendingCast = false;
            demand();
        }
        // Grace and the last-clear display can outlive mob demand.
        if (!creatures.tracking() && cycle.since().isEmpty()) {
            if (shown != null && settings.get(SHOW).equals("auto") && cycle.last() != null
                    && !clock.instant().isBefore(cycle.last().end().plusSeconds(60))) {
                shown = null;
                card.clear();
            }
            return;
        }
        Instant now = clock.instant();
        creatures.advance(now);
        update(now);
    }

    private void update(Instant now) {
        creatures.drain();
        long before = cycle.cycles();
        cycle.update(creatures.alive(now), creatures.drainEnded(), now);
        demand();
        publish(now, false);
        if (cycle.cycles() != before) {
            var result = cycle.last();
            triggers.fire(Id.of("fishing.barn_cleared"), Map.of("seconds", result.seconds(),
                    "cleared", result.cleared(), "lost", result.lost(), "peak", result.peak(), "area", area()));
        }
    }

    private static final long GALATEA_CAP = 30;
    /** Of every player since patch 0.24.5. Fewer in sight means a full lobby or creatures too far away, not a lower limit. */
    private static final long PLAYER_CAP = 10;

    /** The lobby of Galatea holds 30 sea creatures, half of what the others do (wiki, Sea Creatures). */
    private long totalCap() {
        long cap = settings.get(TOTAL_CAP);
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("galatea") ? Math.min(cap, GALATEA_CAP) : cap;
    }

    private String area() {
        return values.get(FishingAreas.AREA).orElse("");
    }

    private void publish(Instant now, boolean notice) {
        boolean learnedCap = learned > 0 && settings.get(LEARN_CAP);
        long limit = learnedCap ? learned : settings.get(OWN_CAP);
        // A creature or two left alive is ordinary fishing: the clock speaks up for a pile only.
        boolean pile = cycle.peakTotal() >= settings.get(SHOW_FROM);
        var limits = new BarnAlarm.Limits(limit, totalCap(), settings.get(ALERT_SECONDS),
                settings.get(DESPAWN_WARN_SECONDS), pile && settings.get(TIME_ALERT), settings.get(NEAR_CAP_ALERT),
                settings.get(CAP_ALERT), settings.get(TOTAL_ALERT), settings.get(DESPAWN_ALERT));
        own.set(cycle.own());
        nearby.set(cycle.total());
        cap.set(limit);
        atCap.set(cycle.own() >= limit);
        cycles.set(cycle.cycles());
        cycle.since().ifPresentOrElse(seconds::set, seconds::clear);
        cycle.despawnIn().ifPresentOrElse(despawnSeconds::set, despawnSeconds::clear);
        var last = cycle.last();
        if (last != null) {
            lastCycleSeconds.set(last.seconds());
            lastCleared.set(last.cleared());
        }
        long threshold = settings.get(SHOW_FROM);
        boolean visible = switch (settings.get(SHOW)) {
            case "always" -> active();
            case "auto" -> cycle.since().isPresent() ? cycle.peakTotal() >= threshold
                    : last != null && last.peakTotal() >= threshold && now.isBefore(last.end().plusSeconds(60));
            default -> false;
        };
        if (visible) {
            Card next = new Card(cycle.own(), limit, cycle.total(), limits.total(), cycle.since().orElse(-1),
                    limits.seconds(), cycle.despawnIn().orElse(-1), limits.warn(), last == null ? -1 : last.seconds(),
                    last == null ? 0 : last.cleared(), cycle.cycles() < 2 ? -1 : cycle.average(),
                    cycle.lowerBound(), learnedCap);
            if (!next.equals(shown)) card.set(next);
            shown = next;
        } else if (shown != null) {
            shown = null;
            card.clear();
        }
        for (var alarm : alarms.check(cycle, limits, notice)) {
            boolean quiet = alarm.kind().equals("near_cap");
            if (!quiet && settings.get(TITLE) && alarms.allowTitle(now)) alerts.notice("minecraft:fishing_rod", alarm.text(), 2);
            else alerts.asked(alarm.text(), 3);
            if (!quiet && settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
            triggers.fire(Id.of("fishing.barn_alarm"), Map.of("kind", alarm.kind(), "own", cycle.own(),
                    "nearby", cycle.total(), "seconds", cycle.since().orElse(-1), "area", area()));
        }
    }

    private record Card(long own, long cap, long total, long lobby, long age, long alert, long remaining,
            long warn, long last, long kills, long average, boolean lowerBound, boolean learned) {}

    private static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    static Element content(ValueReader values) {
        Card c = values.get(CARD).orElse(null);
        if (c == null) return Element.EMPTY;
        Tone age = c.age >= c.alert ? Tone.DANGER : c.age * 5 >= c.alert * 4 ? Tone.WARNING : Tone.NEUTRAL;
        Tone count = c.own >= c.cap ? Tone.DANGER : c.own == c.cap - 1 ? Tone.WARNING : Tone.NEUTRAL;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Your creatures", c.own + "/" + c.cap, count));
        rows.add(Ui.meter(Math.min(1f, (float) c.own / c.cap), count));
        if (c.lobby > 0) rows.add(Ui.row("All nearby", c.total + "/" + c.lobby, Tone.NEUTRAL));
        if (c.remaining >= 0) rows.add(Ui.row("Despawns in", time(c.remaining),
                c.remaining <= c.warn ? Tone.WARNING : Tone.NEUTRAL));
        if (c.last >= 0) rows.add(Ui.row("Last clear time", time(c.last) + " · " + c.kills + " killed", Tone.NEUTRAL));
        if (c.average >= 0) rows.add(Ui.row("Avg clear time", time(c.average), Tone.NEUTRAL));
        if (c.lowerBound) rows.add(Ui.hint("Some were here before the timer"));
        if (c.learned) rows.add(Ui.hint("Limit read from chat"));
        return Ui.card(c.age < 0 ? Ui.header("Barn timer") : Ui.header("Barn timer", Ui.value(time(c.age) + " in", age)), rows);
    }
}
