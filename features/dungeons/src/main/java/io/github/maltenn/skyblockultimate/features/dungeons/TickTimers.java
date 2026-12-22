package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TickClock.Source;
import io.github.maltenn.skyblockultimate.features.dungeons.TickPhase.Kind;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.tick_timers", islands = {"dungeon"})
public final class TickTimers implements Feature {
    private static final String ID = "dungeons.tick_timers";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> STORM = Setting.toggle(ID + ".storm", true);
    public static final Setting<Boolean> GOLDOR = Setting.toggle(ID + ".goldor", true);
    public static final Setting<Boolean> NECRON = Setting.toggle(ID + ".necron", true);
    public static final Setting<Boolean> START_ALERT = Setting.toggle(ID + ".start_alert", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> CYCLE_SOUND = Setting.toggle(ID + ".cycle_sound", false);
    public static final Setting<Boolean> GOLDOR_WARN_SOUND = Setting.toggle(ID + ".goldor_warn_sound", false);
    public static final Setting<String> UNIT = Setting.choice(ID + ".unit", "both", "ticks", "seconds", "both");
    public static final Setting<Long> WARN_TICKS = Setting.wholeNumber(ID + ".warn_ticks", 0, 0, 40);
    public static final Setting<Long> STORM_CYCLE = Setting.wholeNumber(ID + ".storm_cycle_ticks", 20, 5, 100);
    public static final Setting<Long> GOLDOR_START = Setting.wholeNumber(ID + ".goldor_start_ticks", 100, 0, 400);
    public static final Setting<Long> GOLDOR_CYCLE = Setting.wholeNumber(ID + ".goldor_cycle_ticks", 60, 5, 200);
    public static final Setting<Long> NECRON_START = Setting.wholeNumber(ID + ".necron_start_ticks", 60, 0, 400);

    public static final ValueKey<String> PHASE = ValueKey.of("dungeon.tick_phase", String.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("dungeon.tick_next", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("dungeon.tick_count", Long.class);
    public static final ValueKey<Long> CYCLES = ValueKey.of("dungeon.tick_cycles", Long.class);
    public static final ValueKey<Double> LAG = ValueKey.of("dungeon.tick_lag", Double.class);
    public static final ValueKey<Double> LAG_RUN = ValueKey.of("dungeon.tick_lag_run", Double.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("dungeon.tick_source", String.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.tick_card", Card.class);

    private final TickClock clock = new TickClock();
    private final TickPhase phase = new TickPhase();
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> name, source;
    private ValuePublisher<Long> next, count, cycles;
    private ValuePublisher<Double> lag, run;
    private ValuePublisher<Card> card;
    private Card last;
    private Subscription task;
    private long runMillis, hideAt;
    private boolean summarized, measured;
    private Source currentSource;
    private String floor;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        name = context.own(values.publish(PHASE));
        source = context.own(values.publish(SOURCE));
        count = context.own(values.publish(COUNT));
        cycles = context.own(values.publish(CYCLES));
        next = context.own(values.publish(NEXT));
        lag = context.own(values.publish(LAG));
        run = context.own(values.publish(LAG_RUN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Tick timers")
                .placement(Placement.below(Id.of("dungeons.splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(TickTimers::content)
                .preview(CARD, new Card(Kind.GOLDOR, 14, "both", false, 46f / 60, 10, .4, false, null, Source.EXACT))
                .build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.MAXOR.cue(), m -> begin(Kind.STORM, false)));
        context.own(chat.on(context.featureId(), TickPatterns.STORM_DEFEATED, m -> begin(Kind.GOLDOR_START, false)));
        context.own(chat.on(context.featureId(), SplitCues.STORM.cue(), m -> begin(Kind.GOLDOR, true)));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), m -> {
            if (phase.kind() == Kind.GOLDOR || phase.kind() == Kind.GOLDOR_START) finish();
        }));
        context.own(chat.on(context.featureId(), TickPatterns.NECRON_INTRO, m -> begin(Kind.NECRON_START, false)));
        context.own(chat.on(context.featureId(), SplitCues.GOLDOR.cue(), m -> begin(Kind.NECRON_START, true)));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
            clock.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> clock.accept(beat, time.millis()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        for (var setting : List.of(HUD, STORM, GOLDOR, NECRON, UNIT, WARN_TICKS, STORM_CYCLE,
                GOLDOR_START, GOLDOR_CYCLE, NECRON_START)) {
            context.own(settings.onChange(setting, v -> configure()));
        }
        configure();
    }

    private boolean enabled(Kind kind) {
        return switch (kind) {
            case STORM -> settings.get(STORM);
            case GOLDOR_START, GOLDOR -> settings.get(GOLDOR);
            case NECRON_START -> settings.get(NECRON);
            default -> false;
        };
    }

    private void configure() {
        phase.configure(settings.get(STORM_CYCLE), settings.get(GOLDOR_START), settings.get(GOLDOR_CYCLE),
                settings.get(NECRON_START), settings.get(WARN_TICKS));
        if (task == null) return;
        if (enabled(phase.kind())) tick();
        else stop();
    }

    private void begin(Kind kind, boolean estimated) {
        var state = context.service(SkyblockState.class);
        floor = DungeonText.floor(DungeonText.lines(state.sidebar()))
                .or(() -> context.service(Values.class).get(DungeonRun.FLOOR)).orElse("");
        if (!floor.isEmpty() && !floor.equals("F7") && !floor.equals("M7")) return;
        // Ignore repeated dialogue, including the second death line and late fallback greetings.
        if (phase.kind().ordinal() >= kind.ordinal()
                || kind == Kind.GOLDOR && phase.kind() == Kind.GOLDOR_START) return;
        if (task != null) finish();
        if (!enabled(kind)) return;
        phase.start(kind, time.millis(), estimated);
        started();
        task = context.scheduler().every(1, this::tick);
        tick();
    }

    private static String key(Enum<?> item) { return item.name().toLowerCase(Locale.ROOT); }

    private void started() {
        triggers.fire(Id.of("dungeon.tick_phase_start"), Map.of("phase", key(phase.kind()),
                "estimated", phase.estimated(), "floor", floor));
    }

    private void reset() {
        stop();
        phase.start(Kind.IDLE, 0, false);
        clock.clear();
        runMillis = 0;
        summarized = measured = false;
        run.clear();
    }

    private void stop() {
        if (task != null) task.close();
        task = null;
        hideAt = 0;
        phase.end();
        name.clear();
        source.clear();
        next.clear();
        count.clear();
        cycles.clear();
        lag.clear();
        show(null);
    }

    private void finish() {
        advance(time.millis());
        if (hideAt == 0) ended(phase.summary(), currentSource);
        stop();
    }

    private void tick() {
        long now = time.millis();
        if (hideAt != 0 && now >= hideAt) {
            stop();
            return;
        }
        if (hideAt == 0) advance(now);
        var summary = phase.summary();
        name.set(key(phase.kind()));
        source.set(key(currentSource));
        count.set(summary.ticks());
        next.set(phase.ticksToNext());
        cycles.set(phase.cycles());
        Double delay = currentSource == Source.CLIENT ? null : seconds(summary.lagMillis());
        if (delay == null) lag.clear();
        else lag.set(delay);
        long warn = settings.get(WARN_TICKS);
        show(settings.get(HUD) ? new Card(phase.kind(), phase.ticksToNext(), settings.get(UNIT),
                phase.estimated(), phase.progress(), warn == 0 ? 10 : warn, delay,
                summarized, measured ? seconds(runMillis) : null, currentSource) : null);
    }

    private void advance(long now) {
        var reading = clock.since(phase.anchorMillis(), now);
        currentSource = reading.source();
        for (var change : phase.update(reading.ticks(), now - phase.anchorMillis())) {
            switch (change.kind()) {
                case COUNTDOWN_DONE -> {
                    var done = phase.countdown();
                    triggers.fire(Id.of("dungeon.tick_countdown_done"), Map.of("phase", key(done.kind()),
                            "lag", currentSource == Source.CLIENT ? -1.0 : seconds(done.lagMillis())));
                    ended(done, currentSource);
                    boolean goldor = done.kind() == Kind.GOLDOR_START;
                    if (goldor) started();
                    else hideAt = now + 3000;
                    if (settings.get(START_ALERT)) {
                        String text = goldor ? "Goldor ticking" : "Necron";
                        if (settings.get(TITLE)) alerts.title(text, 1);
                        else alerts.line(text, 2);
                        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                    }
                }
                case CYCLE -> {
                    triggers.fire(Id.of("dungeon.tick_cycle"), Map.of("phase", key(phase.kind()),
                            "index", change.index()));
                    if (phase.kind() == Kind.GOLDOR && settings.get(CYCLE_SOUND)) alerts.sound(Alerts.Sound.PING);
                }
                case WARN -> {
                    if (settings.get(GOLDOR_WARN_SOUND)) alerts.sound(Alerts.Sound.PING);
                }
            }
        }
    }

    private static double seconds(long millis) { return Math.round(millis / 100.0) / 10.0; }

    private void ended(TickPhase.Summary summary, Source clockSource) {
        summarized = true;
        if (clockSource != Source.CLIENT) {
            measured = true;
            runMillis += summary.lagMillis();
            run.set(seconds(runMillis));
        }
        triggers.fire(Id.of("dungeon.tick_phase_end"), Map.of("phase", key(summary.kind()),
                "ticks", summary.ticks(), "real_seconds", summary.realMillis() / 1000.0,
                "lag", clockSource == Source.CLIENT ? -1.0 : seconds(summary.lagMillis()), "source", key(clockSource)));
    }

    private void show(Card value) {
        if (Objects.equals(last, value)) return;
        last = value;
        if (value == null) card.clear();
        else card.set(value);
    }

    private record Card(Kind kind, long next, String unit, boolean estimated, float progress,
                        long warn, Double lag, boolean summarized, Double run, Source source) {}

    static Element content(ValueReader values) {
        return values.get(CARD).map(TickTimers::render).orElse(Element.EMPTY);
    }

    private static Element render(Card card) {
        String label = switch (card.kind) {
            case STORM -> "Storm pads in";
            case GOLDOR_START -> "Goldor in";
            case GOLDOR -> "Goldor tick in";
            case NECRON_START -> "Necron in";
            default -> "";
        };
        String ticks = card.next + (card.next == 1 ? " tick" : " ticks");
        String seconds = SplitTime.seconds(card.next * 50, true) + "s";
        String text = switch (card.unit) {
            case "ticks" -> ticks;
            case "seconds" -> seconds;
            default -> ticks + " · " + seconds;
        };
        if (card.estimated || card.source != Source.EXACT) text = "~" + text;
        Tone tone = card.next <= card.warn ? Tone.WARNING : Tone.ACCENT;
        var body = new ArrayList<Element>();
        body.add(Ui.meter(card.progress, tone));
        body.add(lagRow("Server lag", card.lag));
        if (card.summarized) body.add(lagRow("Run lag", card.run));
        body.add(Ui.hint(key(card.source) + " time"));
        return Ui.card(Ui.header(label, Ui.value(text, tone)), body);
    }

    private static Element lagRow(String label, Double value) {
        if (value == null) return Ui.row(label, "?", Tone.NEUTRAL);
        return Ui.row(label, String.format(Locale.ROOT, "%+.1fs", value),
                value >= 1 ? Tone.DANGER : value >= .3 ? Tone.WARNING : Tone.NEUTRAL);
    }
}
