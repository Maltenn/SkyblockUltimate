package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerracottaPhase.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TickClock.Source;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.terracotta", islands = {"dungeon"})
public final class Terracotta implements Feature {
    private static final String ID = "dungeons.terracotta";
    private static final int SUMMARY_TICKS = 60;
    // Odin defaults, pending a live check on both difficulties.
    private static final int NORMAL_TICKS = 300, MASTER_TICKS = 240;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<Boolean> ESTIMATE = Setting.toggle(ID + ".estimate", true);
    public static final Setting<Long> F6_TICKS = Setting.wholeNumber(ID + ".f6_ticks", NORMAL_TICKS, 20, 1200);
    public static final Setting<Long> M6_TICKS = Setting.wholeNumber(ID + ".m6_ticks", MASTER_TICKS, 20, 1200);
    public static final Setting<Long> MAX_LABELS = Setting.wholeNumber(ID + ".max_labels", 12, 1, 40).onlyIf(LABELS);
    public static final Setting<Boolean> NEXT_SOUND = Setting.toggle(ID + ".next_sound", false);

    public static final ValueKey<Long> SECONDS = ValueKey.of("dungeon.terracotta_seconds", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terracotta_left", Long.class);
    public static final ValueKey<Long> WAITING = ValueKey.of("dungeon.terracotta_waiting", Long.class);
    public static final ValueKey<Double> NEXT = ValueKey.of("dungeon.terracotta_next", Double.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.terracotta_card", Card.class);

    private final TickClock clock = new TickClock();
    private final TerracottaPhase phase = new TerracottaPhase();
    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private BlockChanges blocks;
    private WorldShapes.Handle labels;
    private List<Shape> shown = List.of();
    private TerracottaLengths lengths;
    private Subscription task, watch, hide;
    private ValuePublisher<Long> seconds, left, waiting;
    private ValuePublisher<Double> next;
    private ValuePublisher<Card> card;
    private Card summary;
    private long anchor, estimate;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        blocks = context.service(BlockChanges.class);
        labels = context.own(context.service(WorldShapes.class).add(List.of()));
        lengths = new TerracottaLengths(context.service(Trackers.class).tracker(context.featureId()));
        var values = context.service(Values.class);
        seconds = context.own(values.publish(SECONDS));
        left = context.own(values.publish(LEFT));
        waiting = context.own(values.publish(WAITING));
        next = context.own(values.publish(NEXT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("F6 Terracottas")
                .placement(Placement.below(Id.of("dungeons.splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(v -> DungeonCard.alone(v, Terracotta::content))
                .preview(CARD, new Card(48, null, 3, "4.2s", false, true)).build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> begin(m.group("boss"))));
        context.own(chat.on(context.featureId(), SplitCues.TERRACOTTAS.cue(), m -> finish()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
            clock.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> clock.accept(beat, time.millis()));
        context.on(BlockChanged.class, event -> {
            if (watch != null) update(event);
        });
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        for (var setting : List.of(HUD, LABELS, ESTIMATE, F6_TICKS, M6_TICKS, MAX_LABELS, NEXT_SOUND)) {
            context.own(settings.onChange(setting, v -> configure()));
        }
    }

    private void begin(String boss) {
        var state = context.service(SkyblockState.class);
        String floor = DungeonText.floor(DungeonText.lines(state.sidebar()))
                .or(() -> context.service(Values.class).get(DungeonRun.FLOOR)).orElse("");
        if (!phase.begin(boss, floor)) return;
        clearSummary();
        anchor = time.millis();
        estimate = lengths.estimate(floor);
        task = context.scheduler().every(1, () -> update(null));
        configure();
        triggers.fire(Id.of("dungeon.terracotta_start"), Map.of("floor", floor));
    }

    private void configure() {
        if (phase.active()) {
            phase.configure(settings.get(F6_TICKS), settings.get(M6_TICKS));
            update(null);
        } else show(summary);
    }

    private void update(BlockChanged event) {
        if (!phase.active()) return;
        if (!blocks.available()) {
            releaseWatch();
            phase.clearPots();
        } else if (watch == null) {
            watch = context.own(blocks.watch(TerracottaPots.IDS));
        }
        var reading = clock.since(anchor, event == null ? time.millis() : event.atMillis());
        double now = reading.ticks();
        while (phase.expireNext(now)) {
            triggers.fire(Id.of("dungeon.terracotta_respawn"), Map.of("waiting", (long) phase.waiting()));
        }
        if (event != null && watch != null) phase.change(event, now);
        if (settings.get(NEXT_SOUND) && phase.warn(now)) {
            context.service(Alerts.class).sound(Alerts.Sound.PING);
        }
        long elapsed = (long) (now / TICKS_PER_SECOND);
        Long remaining = settings.get(ESTIMATE) && estimate > now
                ? (long) Math.ceil((estimate - now) / TICKS_PER_SECOND) : null;
        Double soonest = phase.waiting() == 0 ? null : phase.remaining(phase.pot(0), now) / TICKS_PER_SECOND;
        seconds.set(elapsed);
        waiting.set((long) phase.waiting());
        if (remaining == null) left.clear();
        else left.set(remaining);
        if (soonest == null) next.clear();
        else next.set(soonest);
        show(new Card(elapsed, remaining, phase.waiting(), soonest == null ? "-" : countdown(soonest, reading.source()),
                soonest != null && soonest <= 2, watch != null));
        draw(now, reading.source());
    }

    private static String countdown(double seconds, Source source) {
        int tenths = (int) Math.round(seconds * 10);
        return (source == Source.EXACT || source == Source.SERVER ? "" : "~") + tenths / 10 + "." + tenths % 10 + "s";
    }

    private void draw(double now, Source source) {
        int count = settings.get(LABELS) ? Math.min(phase.waiting(), settings.get(MAX_LABELS).intValue()) : 0;
        var shapes = new ArrayList<Shape>(count);
        for (int i = 0; i < count; i++) {
            var pot = phase.pot(i);
            double delay = phase.remaining(pot, now) / TICKS_PER_SECOND;
            int color = delay > 5 ? 0xFF61E493 : delay > 2 ? 0xFFFFBA48 : 0xFFFF565D;
            shapes.add(new Shape.Label(pot.position().add(.5, 1, .5), countdown(delay, source), color, false, false));
        }
        replace(shapes);
    }

    private void replace(List<Shape> shapes) {
        if (shown.equals(shapes)) return;
        shown = shapes;
        labels.set(shapes);
    }

    private void finish() {
        if (!phase.active()) return;
        var reading = clock.since(anchor, time.millis());
        long ticks = Math.round(reading.ticks());
        long elapsed = (long) (reading.ticks() / TICKS_PER_SECOND);
        String floor = phase.floor();
        long respawns = phase.respawns();
        lengths.save(floor, ticks);
        stop();
        summary = new Card(elapsed, null, 0, null, false, true);
        show(summary);
        hide = context.scheduler().after(SUMMARY_TICKS, this::clearSummary);
        triggers.fire(Id.of("dungeon.terracotta_end"), Map.of("floor", floor, "seconds", elapsed,
                "ticks", ticks, "respawns", respawns, "source", reading.source().name().toLowerCase(Locale.ROOT)));
    }

    private void releaseWatch() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void stop() {
        if (task != null) task.close();
        task = null;
        releaseWatch();
        phase.reset();
        replace(List.of());
        seconds.clear();
        left.clear();
        waiting.clear();
        next.clear();
    }

    private void clearSummary() {
        if (hide != null) hide.close();
        hide = null;
        summary = null;
        card.clear();
    }

    private void reset() {
        stop();
        clearSummary();
        clock.clear();
    }

    private void show(Card value) {
        if (value == null || !settings.get(HUD)) card.clear();
        else card.set(value);
    }

    record Card(long elapsed, Long left, int waiting, String next, boolean warning, boolean available) {}

    static Element content(ValueReader values) {
        return values.get(CARD).map(Terracotta::render).orElse(Element.EMPTY);
    }

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    private static Element render(Card card) {
        String timer = card.left == null ? duration(card.elapsed) + " in" : "~" + duration(card.left) + " left";
        var header = Ui.header("Terracotta", Ui.value(timer));
        if (card.next == null) return Ui.card(header, List.of());
        if (!card.available) return Ui.card(header, List.of(Ui.hint("Cannot tell when they come back")));
        if (card.waiting == 0) return Ui.card(header, List.of());
        return Ui.card(header, List.of(
                Ui.row("Next in", card.next, card.warning ? Tone.WARNING : Tone.NEUTRAL),
                Ui.row("Respawning", Integer.toString(card.waiting), Tone.NEUTRAL)));
    }
}
