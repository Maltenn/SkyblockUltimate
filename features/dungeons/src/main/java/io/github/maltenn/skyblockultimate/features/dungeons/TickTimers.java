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
    public static final Setting<Boolean> LIGHTNING = Setting.toggle(ID + ".lightning", true).more();
    public static final Setting<Boolean> PILLAR = Setting.toggle(ID + ".pillar", true).more();
    public static final Setting<Boolean> PILLAR_ALERT = Setting.toggle(ID + ".pillar_alert", true);
    public static final Setting<Boolean> CRUSHES = Setting.toggle(ID + ".crushes", true).more();
    public static final Setting<Boolean> GOLDOR = Setting.toggle(ID + ".goldor", true);
    public static final Setting<Boolean> NECRON = Setting.toggle(ID + ".necron", true);
    public static final Setting<Boolean> START_ALERT = Setting.toggle(ID + ".start_alert", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> CYCLE_SOUND = Setting.toggle(ID + ".cycle_sound", false).more();
    public static final Setting<Boolean> GOLDOR_WARN_SOUND = Setting.toggle(ID + ".goldor_warn_sound", false).more();
    public static final Setting<String> UNIT = Setting.choice(ID + ".unit", "seconds", "ticks", "seconds", "both");
    public static final Setting<Long> WARN_TICKS = Setting.wholeNumber(ID + ".warn_ticks", 0, 0, 40);
    public static final Setting<Long> STORM_CYCLE = Setting.wholeNumber(ID + ".storm_cycle_ticks", 20, 5, 100);
    public static final Setting<Long> LIGHTNING_TICKS = Setting.wholeNumber(ID + ".lightning_ticks", 520, 20, 1200);
    public static final Setting<Long> PILLAR_TICKS = Setting.wholeNumber(ID + ".pillar_ticks", 55, 5, 200);
    public static final Setting<Long> GOLDOR_START = Setting.wholeNumber(ID + ".goldor_start_ticks", 64, 0, 400);
    public static final Setting<Long> GOLDOR_CYCLE = Setting.wholeNumber(ID + ".goldor_cycle_ticks", 60, 5, 200);
    public static final Setting<Long> NECRON_START = Setting.wholeNumber(ID + ".necron_start_ticks", 60, 0, 400);

    public static final ValueKey<String> PHASE = ValueKey.of("dungeon.tick_phase", String.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("dungeon.tick_next", Long.class);
    public static final ValueKey<Long> LIGHTNING_LEFT = ValueKey.of("dungeon.tick_lightning", Long.class);
    public static final ValueKey<Long> PILLAR_LEFT = ValueKey.of("dungeon.tick_pillar", Long.class);
    public static final ValueKey<Long> CRUSHED = ValueKey.of("dungeon.tick_crushes", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("dungeon.tick_count", Long.class);
    public static final ValueKey<Long> CYCLES = ValueKey.of("dungeon.tick_cycles", Long.class);
    public static final ValueKey<Double> LAG = ValueKey.of("dungeon.tick_lag", Double.class);
    public static final ValueKey<Double> LAG_RUN = ValueKey.of("dungeon.tick_lag_run", Double.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("dungeon.tick_source", String.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.tick_card", Card.class);

    private final TickClock clock = new TickClock();
    private final TickPhase phase = new TickPhase();
    private final StormTimers storm = new StormTimers();
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> name, source;
    private ValuePublisher<Long> next, count, cycles, lightning, pillar, crushes;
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
        lightning = context.own(values.publish(LIGHTNING_LEFT));
        pillar = context.own(values.publish(PILLAR_LEFT));
        crushes = context.own(values.publish(CRUSHED));
        lag = context.own(values.publish(LAG));
        run = context.own(values.publish(LAG_RUN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("F7 boss timers")
                .placement(Placement.below(Id.of("dungeons.splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(TickTimers::content)
                .preview(CARD, new Card(Kind.GOLDOR, 14, "both", false, 46f / 60, 10, .4, false, null, Source.EXACT, null, null, null))
                .build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.MAXOR.cue(), m -> begin(Kind.STORM)));
        context.own(chat.on(context.featureId(), TickPatterns.STORM_DEFEATED, m -> begin(Kind.GOLDOR_START)));
        context.own(chat.on(context.featureId(), SplitCues.STORM.cue(), m -> goldor()));
        context.own(chat.on(context.featureId(), TickPatterns.STORM_CHARGE, m -> charge()));
        context.own(chat.on(context.featureId(), TickPatterns.STORM_CRUSHED, m -> crush()));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), m -> {
            if (phase.kind() == Kind.GOLDOR || phase.kind() == Kind.GOLDOR_START) finish();
        }));
        context.own(chat.on(context.featureId(), TickPatterns.NECRON_DROP, m -> begin(Kind.NECRON_START)));
        context.own(chat.on(context.featureId(), SplitCues.GOLDOR.cue(), m -> {
            // Necron talks on for a while before he drops. Goldor is over in any case.
            if (phase.kind() == Kind.GOLDOR || phase.kind() == Kind.GOLDOR_START) finish();
        }));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
            clock.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> clock.accept(beat, time.millis()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        for (var setting : List.of(HUD, STORM, LIGHTNING, PILLAR, CRUSHES, GOLDOR, NECRON, UNIT, WARN_TICKS, STORM_CYCLE,
                LIGHTNING_TICKS, PILLAR_TICKS,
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
        storm.configure(settings.get(LIGHTNING_TICKS), settings.get(PILLAR_TICKS));
        if (task == null) return;
        if (enabled(phase.kind())) tick();
        else stop();
    }

    private void begin(Kind kind) {
        var state = context.service(SkyblockState.class);
        floor = DungeonText.floor(DungeonText.lines(state.sidebar()))
                .or(() -> context.service(Values.class).get(DungeonRun.FLOOR)).orElse("");
        if (!floor.isEmpty() && !floor.equals("F7") && !floor.equals("M7")) return;
        // Ignore repeated dialogue, including the second death line and late fallback greetings.
        if (phase.kind().ordinal() >= kind.ordinal()) return;
        if (task != null) finish();
        if (!enabled(kind)) return;
        phase.start(kind, time.millis(), false);
        if (kind == Kind.STORM) storm.start(floor.equals("M7"));
        started();
        task = context.scheduler().every(1, this::tick);
        tick();
    }

    /** Goldor's cycle runs from this line, whether or not Storm's death started the countdown. */
    private void goldor() {
        if (task == null || phase.kind() != Kind.GOLDOR_START && phase.kind() != Kind.GOLDOR) {
            begin(Kind.GOLDOR);
            return;
        }
        long now = time.millis();
        advance(now);
        phase.greet(clock.since(phase.anchorMillis(), now).ticks());
        tick();
    }

    private void charge() {
        if (task == null || phase.kind() != Kind.STORM) return;
        storm.charge(clock.since(phase.anchorMillis(), time.millis()).ticks());
        tick();
    }

    private void crush() {
        if (task == null || phase.kind() != Kind.STORM
                || !storm.crush(clock.since(phase.anchorMillis(), time.millis()).ticks())) return;
        triggers.fire(Id.of("dungeon.tick_storm"), Map.of("event", "crush"));
        if (storm.last() && settings.get(CRUSHES)) alerts.urgent("Last pillar", 3);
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
        lightning.clear();
        pillar.clear();
        crushes.clear();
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
        boolean storming = phase.kind() == Kind.STORM;
        Long bolt = publish(lightning, storming && settings.get(LIGHTNING) ? storm.lightning() : OptionalLong.empty());
        Long crush = publish(pillar, storming && settings.get(PILLAR) ? storm.pillar() : OptionalLong.empty());
        Long crushed = publish(crushes, storming && settings.get(CRUSHES) && storm.crushes() > 0
                ? OptionalLong.of(storm.crushes()) : OptionalLong.empty());
        long warn = settings.get(WARN_TICKS);
        show(settings.get(HUD) ? new Card(phase.kind(), phase.ticksToNext(), settings.get(UNIT),
                phase.estimated(), phase.progress(), warn == 0 ? 10 : warn, delay,
                summarized, measured ? seconds(runMillis) : null, currentSource, bolt, crush, crushed) : null);
    }

    private static Long publish(ValuePublisher<Long> publisher, OptionalLong left) {
        if (left.isEmpty()) {
            publisher.clear();
            return null;
        }
        publisher.set(left.getAsLong());
        return left.getAsLong();
    }

    private void strike(StormTimers.Edge edge) {
        if (!settings.get(edge == StormTimers.Edge.PILLAR ? PILLAR : LIGHTNING)) return;
        triggers.fire(Id.of("dungeon.tick_storm"), Map.of("event", key(edge)));
        if (edge == StormTimers.Edge.PILLAR && settings.get(PILLAR_ALERT)) announce("Crush Storm");
    }

    private void announce(String text) {
        if (settings.get(TITLE)) alerts.title(text, 1);
        else alerts.urgent(text, 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void advance(long now) {
        var reading = clock.since(phase.anchorMillis(), now);
        currentSource = reading.source();
        if (phase.kind() == Kind.STORM) storm.update(reading.ticks()).forEach(this::strike);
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
                    if (settings.get(START_ALERT)) announce(goldor ? "Terminals open" : "Necron starts");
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
                        long warn, Double lag, boolean summarized, Double run, Source source,
                        Long lightning, Long pillar, Long crushes) {
        String time(long left) {
            String ticks = left + (left == 1 ? " tick" : " ticks");
            String seconds = SplitTime.seconds(left * 50, true) + "s";
            String text = switch (unit) {
                case "ticks" -> ticks;
                case "seconds" -> seconds;
                default -> ticks + " · " + seconds;
            };
            return estimated || source != Source.EXACT ? "~" + text : text;
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(card -> render(card, values.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY);
    }

    private static Element render(Card card, boolean details) {
        String label = switch (card.kind) {
            case STORM -> "Storm pads in";
            case GOLDOR_START -> "Terminals in";
            case GOLDOR -> "Goldor hits in";
            case NECRON_START -> "Necron in";
            default -> "";
        };
        String text = card.time(card.next);
        boolean soon = card.next <= card.warn;
        var body = new ArrayList<Element>();
        body.add(Ui.meter(card.progress, soon ? Tone.WARNING : Tone.ACCENT));
        if (card.pillar != null) body.add(Ui.row("Purple pillar", card.time(card.pillar), Tone.WARNING));
        if (card.lightning != null) {
            body.add(Ui.row("Lightning", card.lightning == 0 ? "any moment" : card.time(card.lightning), card.lightning <= 100 ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (card.crushes != null) {
            boolean last = card.crushes == 2;
            body.add(Ui.row("Crushed", card.crushes + (last ? " · last pillar" : ""), last ? Tone.WARNING : Tone.NEUTRAL));
        }
        // Nobody can act on lag in a fight, and the end of the run names what it cost.
        if (details) {
            lagRow(body, "Server lag", card.lag);
            if (card.summarized) lagRow(body, "Run lag", card.run);
        }
        // An estimate has its "~"; the details say what that means.
        if (details && card.source != Source.EXACT) body.add(Ui.hint("Estimated"));
        return Ui.card(Ui.header(label, Ui.value(text, soon ? Tone.WARNING : Tone.NEUTRAL)), body);
    }

    private static void lagRow(List<Element> body, String label, Double value) {
        if (value == null) return;
        body.add(Ui.row(label, SplitTime.signed(Math.round(value * 10) * 100, false, "−") + "s",
                value >= 1 ? Tone.DANGER : value >= .3 ? Tone.WARNING : Tone.NEUTRAL));
    }
}
