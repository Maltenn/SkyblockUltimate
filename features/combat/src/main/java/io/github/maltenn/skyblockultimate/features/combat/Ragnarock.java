package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Phase;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "combat.ragnarock")
public final class Ragnarock implements Feature {
    private static final String AXE = "RAGNAROCK_AXE";
    private static final String PREFIX = "combat.ragnarock.";
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "auto", "auto", "always", "off");
    public static final Setting<Boolean> CAST_ALERT = Setting.toggle(PREFIX + "cast_alert", true);
    public static final Setting<Boolean> CANCEL_ALERT = Setting.toggle(PREFIX + "cancel_alert", true);
    public static final Setting<Boolean> END_ALERT = Setting.toggle(PREFIX + "end_alert", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Double> CHANNEL_SECONDS = Setting.number(PREFIX + "channel_seconds", 3, .5, 10);
    public static final Setting<Long> BUFF_SECONDS = Setting.wholeNumber(PREFIX + "buff_seconds", 10, 1, 60);
    public static final Setting<Long> COOLDOWN_SECONDS = Setting.wholeNumber(PREFIX + "cooldown_seconds", 20, 1, 120);
    public static final Setting<Long> FALLBACK_PERCENT = Setting.wholeNumber(PREFIX + "fallback_percent", 150, 0, 500);

    public static final ValueKey<String> PHASE = ValueKey.of("combat.ragnarock_phase", String.class);
    public static final ValueKey<Long> STRENGTH = ValueKey.of("combat.ragnarock_strength", Long.class);
    public static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("combat.ragnarock_seconds_left", Long.class);
    public static final ValueKey<Long> READY_SECONDS = ValueKey.of("combat.ragnarock_ready_seconds", Long.class);
    public static final ValueKey<Long> CASTS = ValueKey.of("combat.ragnarock_casts", Long.class);
    public static final ValueKey<Long> CANCELS = ValueKey.of("combat.ragnarock_cancels", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("combat.ragnarock_card", Card.class);

    private final RagnarockCast cast = new RagnarockCast();
    /** Casts and cancels before this island: "this session" runs until the game closes. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[2]);
    private long[] earlier;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Card> card;
    private ValuePublisher<String> phase;
    private ValuePublisher<Long> strength, seconds, ready, casts, cancels;
    private Subscription ticking, refreshReady;
    private String itemId = AXE;
    private RagnarockLore.Reading reading;
    private SkyblockItem lastAxe;
    private boolean estimate, hit;
    private long lastHealth, trackedUntil;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        card = context.own(values.publish(CARD));
        phase = context.own(values.publish(PHASE));
        strength = context.own(values.publish(STRENGTH));
        seconds = context.own(values.publish(SECONDS_LEFT));
        ready = context.own(values.publish(READY_SECONDS));
        casts = context.own(values.publish(CASTS));
        cancels = context.own(values.publish(CANCELS));
        earlier = COUNTS.of(values);
        context.own(this::keepCounts);
        countCasts();
        context.on(AbilityUsed.class, this::used);
        // The bar's own words are the exact edges; the mana line and the timer remain for a bar we cannot read.
        context.on(io.github.maltenn.skyblockultimate.api.skyblock.RagnarockCast.class, event -> bar(event.state()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), RagnarockPatterns.CANCELLED,
                match -> {
                    long now = clock.millis();
                    var changes = cast.cancelled(now);
                    if (!changes.isEmpty()) update(now, changes);
                }));
        context.own(values.observe(SkyblockValues.ISLAND, value -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, value -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, value -> reset()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, value -> {
            held().ifPresent(axe -> lastAxe = axe);
            if (cast.phase() == Phase.IDLE && settings.get(SHOW).equals("always")) refresh();
        }));
        context.own(values.observe(AbilityCooldowns.COOLDOWNS, value -> {
            readCooldown(value);
            refresh();
        }));
        context.own(values.observe(SkyblockValues.HEALTH, value -> {
            if (cast.phase() == Phase.CHANNEL && value.isPresent()) {
                if (value.get() < lastHealth) hit = true;
                lastHealth = value.get();
            }
        }));
        context.own(settings.onChange(CHANNEL_SECONDS, value -> configure()));
        context.own(settings.onChange(BUFF_SECONDS, value -> configure()));
        context.own(settings.onChange(COOLDOWN_SECONDS, value -> refresh()));
        context.own(settings.onChange(SHOW, value -> refresh()));
        context.own(settings.onChange(FALLBACK_PERCENT, value -> {
            if (cast.phase() == Phase.CHANNEL || cast.phase() == Phase.ACTIVE) {
                cast.updateGain(gain());
                refresh();
            }
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.ragnarock").hiddenByDefault()
                .name("hud.combat.ragnarock").placement(Placement.below(Id.of("combat.damage"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(Ragnarock::content)
                .preview(CARD, new Card(Phase.ACTIVE, .3f, 7, "+150", false, "13s", 4, 1)).build()));
        readCooldown(values.get(AbilityCooldowns.COOLDOWNS));
        configure();
    }

    private void keepCounts() {
        earlier[0] += cast.casts();
        earlier[1] += cast.cancels();
        cast.clear();
    }

    private void countCasts() {
        long all = earlier[0] + cast.casts();
        if (all == 0) return;
        casts.set(all);
        cancels.set(earlier[1] + cast.cancels());
    }

    private void reset() {
        keepCounts();
        reading = null;
        lastAxe = held().orElse(null);
        itemId = AXE;
        trackedUntil = 0;
        stopTicking();
        stopReadyRefresh();
        for (var publisher : List.of(card, phase, strength, seconds, ready)) publisher.clear();
    }

    private void configure() {
        cast.configure(Math.round(settings.get(CHANNEL_SECONDS) * 1000), settings.get(BUFF_SECONDS) * 1000, 500);
        tick();
    }

    private Optional<SkyblockItem> held() {
        return values.get(SkyblockValues.HELD_ITEM).filter(item -> item.id().startsWith("RAGNAROCK"));
    }

    private void bar(String state) {
        long now = clock.millis();
        switch (state) {
            case "CASTING IN" -> {
                if (cast.phase() == Phase.ACTIVE && !cast.exact()) return;
                if (cast.phase() != Phase.CHANNEL && lastAxe != null) begin(lastAxe, now);
                if (cast.channelling()) publish(now);
            }
            case "CASTING" -> update(now, cast.completed(now));
            case "CANCELLED" -> {
                var changes = cast.cancelled(now);
                if (!changes.isEmpty()) update(now, changes);
            }
            default -> { }
        }
    }

    private void used(AbilityUsed event) {
        // A late mana line of a cast the bar already completed is not a new cast.
        if (cast.phase() == Phase.CHANNEL || cast.phase() == Phase.ACTIVE && cast.exact()
                || !RagnarockPatterns.ABILITY.compiled().matcher(event.ability()).matches()) return;
        var axe = held();
        if (axe.isEmpty()) return;
        begin(axe.get(), clock.millis());
    }

    private void begin(SkyblockItem axe, long now) {
        itemId = axe.id();
        trackedUntil = 0;
        readCooldown(values.get(AbilityCooldowns.COOLDOWNS));
        hit = false;
        lastHealth = values.get(SkyblockValues.HEALTH).orElse(0L);
        reading = RagnarockLore.parse(axe);
        long previous = cast.strength();
        var changes = cast.cast(now, gain());
        if (!changes.isEmpty()) ended(previous);
        if (ticking == null) ticking = scheduler.every(2, this::tick);
        publish(now);
        triggers.fire(Id.of("combat.ragnarock_cast"), Map.of("strength", cast.strength(), "estimate", estimate,
                "island", values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void stopTicking() {
        if (ticking != null) ticking.close();
        ticking = null;
    }

    private void stopReadyRefresh() {
        if (refreshReady != null) refreshReady.close();
        refreshReady = null;
    }

    private void tick() {
        long now = clock.millis();
        update(now, cast.advance(now));
    }

    private void update(long now, List<RagnarockCast.Change> changes) {
        if (cast.phase() == Phase.IDLE) stopTicking();
        long left = publish(now);
        for (var change : changes) {
            switch (change.kind()) {
                case ACTIVE_STARTED -> {
                    triggers.fire(Id.of("combat.ragnarock_active"),
                            Map.of("strength", cast.strength(), "seconds", settings.get(BUFF_SECONDS)));
                    if (settings.get(CAST_ALERT)) {
                        alert(cast.strength() < 0 ? "Ragnarok active" : "Ragnarok " + gainText() + " Strength",
                                Alerts.Sound.PING);
                    }
                }
                case CANCELLED -> {
                    triggers.fire(Id.of("combat.ragnarock_cancelled"),
                            Map.of("after_seconds", cast.afterSeconds(), "ready_seconds", left > 0 ? left : -1L));
                    if (settings.get(CANCEL_ALERT)) {
                        alert("Ragnarok canceled" + (left > 0 ? " · ready in " + left + "s" : ""), Alerts.Sound.WARNING);
                    }
                }
                case ENDED -> ended(cast.strength());
            }
        }
    }

    private void ended(long gain) {
        triggers.fire(Id.of("combat.ragnarock_ended"), Map.of("strength", gain));
        if (settings.get(END_ALERT)) alerts.urgent("Ragnarok over", 2);
    }

    private void alert(String message, Alerts.Sound sound) {
        if (settings.get(TITLE)) alerts.title(message, 1.5);
        else alerts.urgent(message, 2);
        if (settings.get(SOUND)) alerts.sound(sound);
    }

    private long gain() {
        var gain = reading.gain(settings.get(FALLBACK_PERCENT));
        estimate = gain.map(g -> g.source() == RagnarockLore.Source.ESTIMATE).orElse(false);
        return gain.map(RagnarockLore.Gain::strength).orElse(-1L);
    }

    private String gainText() {
        return cast.strength() < 0 ? "Unknown" : (estimate ? "~+" : "+") + cast.strength();
    }

    private void refresh() {
        publish(clock.millis());
    }

    private void readCooldown(Optional<AbilityCooldowns> cooldowns) {
        // Remember an expired deadline so removal from the shared list cannot revive an estimate.
        var entry = cooldowns.flatMap(state -> state.forItem(itemId)
                .or(() -> state.entries().stream()
                        .filter(e -> RagnarockPatterns.ABILITY.compiled().matcher(e.ability()).matches()).findFirst()));
        if (entry.isPresent()) trackedUntil = entry.get().readyMillis();
        else if (trackedUntil > clock.millis()) trackedUntil = 0;
    }

    private long publish(long now) {
        boolean idle = cast.phase() == Phase.IDLE;
        if (cast.casts() > 0) {
            phase.set(cast.phase().name().toLowerCase(Locale.ROOT));
            countCasts();
            if (cast.strength() < 0) strength.clear();
            else strength.set(cast.strength());
            if (idle) seconds.clear();
            else seconds.set(cast.secondsLeft(now));
        }

        boolean fallback = trackedUntil == 0;
        long deadline = fallback && cast.casts() > 0
                ? cast.castStartMillis() + settings.get(COOLDOWN_SECONDS) * 1000 : trackedUntil;
        long remaining = Math.max(0, deadline - now);
        long left = (remaining + 999) / 1000;
        stopReadyRefresh();
        if (left == 0) ready.clear();
        else {
            ready.set(left);
            // After the phase task stops, wake only when the displayed second changes.
            if (idle) {
                int ticks = (int) ((remaining - (left - 1) * 1000 + 49) / 50);
                refreshReady = scheduler.after(ticks, this::refresh);
            }
        }

        String show = settings.get(SHOW);
        if (show.equals("off") || (idle && left == 0 && !(show.equals("always") && held().isPresent()))) {
            card.clear();
        } else {
            String cooldown = left == 0 ? "" : (fallback ? "~" : "") + left + "s";
            float meter = cast.phase() == Phase.CANCELLED ? 0 : cast.progress(now);
            var next = new Card(cast.phase(), meter, cast.phase() == Phase.ACTIVE ? cast.secondsLeft(now) : 0,
                    gainText(), hit, cooldown,
                    earlier[0] + cast.casts(), earlier[1] + cast.cancels());
            if (!next.equals(values.get(CARD).orElse(null))) card.set(next);
        }
        return left;
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    private record Card(Phase phase, float progress, long seconds, String gain, boolean hit,
                        String cooldown, long casts, long cancels) {
        Element render() {
            var rows = new ArrayList<Element>();
            Element status = switch (phase) {
                case CHANNEL -> {
                    rows.add(Ui.meter(progress));
                    rows.add(Ui.hint(hit ? "Don't get hit · hit taken" : "Don't get hit"));
                    yield Ui.value("Casting");
                }
                case ACTIVE -> {
                    rows.add(Ui.row("Strength", gain, Tone.SUCCESS));
                    rows.add(Ui.meter(1 - progress));
                    yield Ui.value(seconds + "s left");
                }
                case CANCELLED -> Ui.value("Canceled", Tone.DANGER);
                case IDLE -> Ui.value(cooldown.isEmpty() ? "Ready" : "Cooldown", Tone.NEUTRAL);
            };
            if (!cooldown.isEmpty()) rows.add(Ui.row("Ready in", cooldown, Tone.NEUTRAL));
            if (casts > 0) rows.add(Ui.row("This session", casts + (casts == 1 ? " cast · " : " casts · ") + cancels + " canceled", Tone.NEUTRAL));
            return Ui.card(Ui.header("Ragnarok", status), rows);
        }
    }
}
