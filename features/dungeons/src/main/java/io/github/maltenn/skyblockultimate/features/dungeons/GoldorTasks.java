package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@RegisterFeature(id = "dungeons.terminal_hud", islands = {"dungeon"})
public final class GoldorTasks implements Feature {
    private static final String ID = "dungeons.terminal_hud";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> COMPACT = Setting.toggle(ID + ".compact", false).more().onlyIf(HUD);
    public static final Setting<Boolean> TALLY = Setting.toggle(ID + ".tally", true).more();
    public static final Setting<Boolean> MELODY = Setting.toggle(ID + ".melody", true);
    public static final Setting<Boolean> SHOW_NEAREST = Setting.toggle(ID + ".nearest", true).more();
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> MARK_TERMINALS = Setting.toggle(ID + ".mark_terminals", true).onlyIf(MARKS);
    public static final Setting<Boolean> MARK_LEVERS = Setting.toggle(ID + ".mark_levers", true).onlyIf(MARKS);
    public static final Setting<Boolean> MARK_DEVICES = Setting.toggle(ID + ".mark_devices", true).onlyIf(MARKS);
    public static final Setting<Boolean> ALERT_LAST = Setting.toggle(ID + ".alert_last", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(ID + ".max_marks", 6, 1, 16).more().onlyIf(MARKS);

    public static final ValueKey<Long> SECTION = ValueKey.of("dungeon.p3_section", Long.class);
    public static final ValueKey<Long> DONE = ValueKey.of("dungeon.p3_done", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.p3_total", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.p3_left", Long.class);
    public static final ValueKey<Long> TERMINALS_LEFT = ValueKey.of("dungeon.p3_terminals_left", Long.class);
    public static final ValueKey<Long> LEVERS_LEFT = ValueKey.of("dungeon.p3_levers_left", Long.class);
    public static final ValueKey<Boolean> DEVICE_DONE = ValueKey.of("dungeon.p3_device_done", Boolean.class);
    public static final ValueKey<String> GATE = ValueKey.of("dungeon.p3_gate", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.p3_state", String.class);
    public static final ValueKey<String> NEAREST = ValueKey.of("dungeon.p3_nearest", String.class);
    /** With the terminal's number where it is known. */
    public static final ValueKey<String> NEAREST_NAME = ValueKey.of("dungeon.p3_nearest_name", String.class);
    public static final ValueKey<Double> NEAREST_DISTANCE = ValueKey.of("dungeon.p3_nearest_distance", Double.class);
    /** The middle of the task {@link #NEAREST} is about. */
    static final ValueKey<Vec3> NEAREST_AT = ValueKey.of("dungeons.p3_nearest_at", Vec3.class);
    static final ValueKey<GoldorCard> CARD = ValueKey.of("dungeon.p3_card", GoldorCard.class);

    /** The phase in progress. It waits out a disconnect. */
    private static final class Phase {
        private GoldorBoard board;
        private boolean core;
    }

    private static final KeptRun<Phase> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private Phase phase = new Phase();
    /** What chat said after a rejoin, before the sidebar told which run this is. */
    private final List<Consumer<GoldorBoard>> early = new ArrayList<>();
    private Values values;
    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private Mobs mobs;
    private InstantSource time;
    private WorldShapes.Handle shapes;
    private Set<GoldorSpots.Mark> shown = Set.of();
    private int shownSection;
    private Subscription demand, hide;
    private GoldorSpots spots;
    private String self = "";
    private final MelodyCalls melody = new MelodyCalls();
    private Output<GoldorCard> card;
    private Output<Long> section;
    private Output<Long> done;
    private Output<Long> total;
    private Output<Long> left;
    private Output<Long> terminalsLeft;
    private Output<Long> leversLeft;
    private Output<Boolean> deviceDone;
    private Output<String> gate;
    private Output<String> state;
    private Output<String> nearest;
    private Output<String> nearestName;
    private Output<Vec3> nearestAt;
    private Output<Double> nearestDistance;
    private Output<BossJobs.Tasks> tasks;

    private final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T previous;

        Output(ValueKey<T> key) {
            publisher = context.own(values.publish(key));
        }

        void update(T next) {
            if (Objects.equals(previous, next)) return;
            previous = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        RUN.open(context);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        time = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        card = new Output<>(CARD);
        section = new Output<>(SECTION);
        done = new Output<>(DONE);
        total = new Output<>(TOTAL);
        left = new Output<>(LEFT);
        terminalsLeft = new Output<>(TERMINALS_LEFT);
        leversLeft = new Output<>(LEVERS_LEFT);
        deviceDone = new Output<>(DEVICE_DONE);
        gate = new Output<>(GATE);
        state = new Output<>(STATE);
        nearest = new Output<>(NEAREST);
        nearestName = new Output<>(NEAREST_NAME);
        nearestAt = new Output<>(NEAREST_AT);
        nearestDistance = new Output<>(NEAREST_DISTANCE);
        tasks = new Output<>(BossJobs.Tasks.KEY);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Goldor tasks")
                .placement(Placement.below(Id.of("dungeons.term_times"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(v -> DungeonCard.alone(v, GoldorTasks::content))
                .preview(CARD, GoldorCard.preview()).build()));
        for (var setting : List.of(HUD, COMPACT, TALLY, MELODY, SHOW_NEAREST, MARKS, MARK_TERMINALS,
                MARK_LEVERS, MARK_DEVICES, MAX_MARKS, ALERT_LAST, SOUND)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, SplitCues.ENTRY, m -> reset()));
        context.own(chat.on(id, SplitCues.END, m -> reset()));
        context.own(chat.on(id, TickPatterns.STORM_DEFEATED, m -> begin(true)));
        context.own(chat.on(id, SplitCues.STORM.cue(), m -> begin(true)));
        context.own(chat.on(id, SimonPatterns.PROGRESS, this::progress));
        context.own(chat.on(id, MelodyCalls.CALL, m -> {
            if (demand == null || m.group("player").equalsIgnoreCase(self)) return;
            melody.heard(m.group("player"), MelodyCalls.progress(m.group("done"), m.group("total"), m.group("percent")), time.millis());
            refresh();
        }));
        context.own(chat.on(id, DungeonCallouts.DEATH, m -> melody.done(m.group("text").strip().split(" ", 2)[0])));
        context.own(chat.on(id, GoldorPatterns.GATE, m -> gateDestroyed()));
        context.own(chat.on(id, SplitCues.TERMS.cue(), m -> finish()));
        context.own(chat.on(id, SplitCues.GOLDOR.cue(), m -> {
            // Only after a rejoin that missed the Core opening.
            if (demand != null) over();
        }));
        context.on(ProfileChanged.class, e -> {
            // The first profile line after a rejoin is not a switch.
            if (e.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.SERVER, v -> travel()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> travel()));
        context.on(SidebarChanged.class, e -> sidebar());
        context.own((Subscription) this::release);
        context.on(MobsUpdated.class, e -> {
            if (demand == null) return;
            if (!e.self().isEmpty()) self = e.self();
            mobs.player().ifPresent(p -> spots.read(mobs.nameTags(), p, time.millis()));
            if (phase.board.unsure() && !spots.inSight(phase.board.section().number()).isEmpty()) phase.board.confirm();
            refresh();
        });
        sidebar();
    }

    /** On the dungeon card the tasks take one line, and the mark in the world shows the nearest. */
    static Element part(ValueReader values) {
        return values.get(CARD).map(c -> c.small().render(values.get(HudWidget.EXPANDED).orElse(false)))
                .orElse(Element.EMPTY);
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(c -> c.render(values.get(HudWidget.EXPANDED).orElse(false)))
                .orElse(Element.EMPTY);
    }

    private void sidebar() {
        boolean known = run.floor() != null;
        if (run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar())) && known) reset();
        var fresh = phase;
        phase = RUN.sync(values, run, time.millis(), phase);
        if (phase != fresh) resume(fresh);
        if (run.started()) early.clear();
    }

    /** Goes on where the disconnect cut in, with what was heard since. */
    private void resume(Phase fresh) {
        if (phase.core || fresh.core) {
            over();
            return;
        }
        if (phase.board == null) {
            phase.board = fresh.board;
            return;
        }
        phase.board.resume();
        early.forEach(heard -> heard.accept(phase.board));
        if (spots == null) spots = new GoldorSpots();
        if (demand == null) demand = mobs.need();
        refresh();
    }

    private void hear(Consumer<GoldorBoard> heard) {
        if (!run.started()) early.add(heard);
    }

    private void begin(boolean known) {
        if (phase.board != null || phase.core || !Set.of("", "F7", "M7").contains(Objects.requireNonNullElse(run.floor(), ""))) return;
        phase.board = new GoldorBoard(known);
        spots = new GoldorSpots();
        demand = mobs.need();
        if (known) refresh();
    }

    private void release() {
        if (demand != null) demand.close();
        if (hide != null) hide.close();
        demand = hide = null;
    }

    /** Another server or a rejoin: the kept phase stays as it is. */
    private void travel() {
        phase = new Phase();
        reset();
    }

    /** Empties the phase that a rejoin would find, too. */
    private void reset() {
        clear();
        phase.core = false;
        early.clear();
        self = "";
    }

    private void over() {
        phase.core = true;
        clear();
    }

    private void clear() {
        release();
        melody.clear();
        phase.board = null;
        spots = null;
        refresh();
    }

    private void finish() {
        if (phase.core) return;
        phase.core = true;
        var board = phase.board;
        if (board == null) return;
        release();
        if (!board.ended() && board.section().left() == 0) completed(board.finish(self));
        triggers.fire(Id.of("dungeon.p3_phase_done"), Map.of("tasks", (long) board.tasks(), "mine", (long) board.mine(self)));
        spots = null;
        refresh();
        hide = context.scheduler().after(160, () -> {
            phase.board = null;
            refresh();
        });
    }

    private void progress(TextMatch match) {
        begin(false);
        if (demand == null || phase.board.ended()) return;
        String name = match.group("name");
        Kind kind = switch (match.group("kind")) {
            case "activated a terminal" -> Kind.TERMINAL;
            case "activated a lever" -> Kind.LEVER;
            default -> Kind.DEVICE;
        };
        if (kind == Kind.TERMINAL) melody.done(name);
        int count = Integer.parseInt(match.group("done")), size = Integer.parseInt(match.group("total"));
        hear(board -> board.progress(name, kind, count, size, self));
        var change = phase.board.progress(name, kind, count, size, self);
        if (change == null) return;
        var s = change.current();
        triggers.fire(Id.of("dungeon.p3_task_done"), Map.of("kind", kind.id(), "player", name,
                "by_you", name.equalsIgnoreCase(self), "early", change.early(), "section", (long) s.number(),
                "done", (long) s.done(), "total", (long) s.total()));
        if (change.last()) {
            String what = s.remaining(), task = last(s.number(), what, kind);
            triggers.fire(Id.of("dungeon.p3_last_task"), Map.of("section", (long) s.number(), "kind", what,
                    "task", task));
            if (settings.get(ALERT_LAST)) {
                var alerts = context.service(Alerts.class);
                alerts.urgent((what.equals("unknown") ? "One task left" : "Last task: " + (task.isEmpty() ? what
                        : task.toLowerCase(Locale.ROOT))), 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        }
        completed(change);
        refresh();
    }

    /**
     * Its name when exactly one tag of this section is in sight and is of that kind, else empty. Chat comes before the tag
     * of the task just done goes, so where both are of one kind the tag can be either.
     */
    private String last(int section, String what, Kind done) {
        var open = spots.inSight(section);
        return open.size() == 1 && !what.equals(done.id()) && open.getFirst().kind().id().equals(what)
                ? open.getFirst().name(section) : "";
    }

    private void gateDestroyed() {
        hear(board -> board.destroy(self));
        if (demand == null) return;
        var change = phase.board.destroy(self);
        if (change == null) return;
        triggers.fire(Id.of("dungeon.p3_gate_destroyed"), Map.of("section", (long) change.current().number(),
                "early", change.early()));
        completed(change);
        refresh();
    }

    private void completed(Change change) {
        var s = change.finished();
        if (s != null) triggers.fire(Id.of("dungeon.p3_section_done"), Map.of("section", (long) s.number(),
                "terminals", (long) s.terminals(), "levers", (long) s.levers(), "device", s.device(),
                "unassigned", (long) s.unknown(), "mine", (long) change.mine()));
    }

    private void refresh() {
        var board = phase.board;
        Section s = demand == null ? null : board.section();
        section.update(s == null || s.number() == 0 ? null : (long) s.number());
        done.update(s == null ? null : (long) s.done());
        total.update(s == null ? null : (long) s.total());
        left.update(s == null ? null : (long) s.left());
        terminalsLeft.update(s == null ? null : (long) s.total() - 3 - s.terminals());
        leversLeft.update(s == null ? null : 2L - s.levers());
        deviceDone.update(s == null ? null : s.device());
        gate.update(s == null ? null : s.gateState());
        state.update(s == null ? null : s.state());
        marks();
        int number = s == null ? 0 : s.number();
        var closest = spots == null ? null : spots.next(number);
        String name = closest == null ? null : closest.mark().name(number);
        nearestName.update(name);
        tasks.update(spots == null || number == 0 ? null : new BossJobs.Tasks(spots.tasks(number)));
        nearest.update(closest == null ? null : closest.mark().kind().id());
        nearestAt.update(closest == null ? null : closest.position());
        nearestDistance.update(closest == null ? null : spots.distance(closest));
        String label = closest == null || !settings.get(SHOW_NEAREST) ? null
                : name + " · " + Math.round(spots.distance(closest)) + " m";
        card.update(board == null || !settings.get(HUD) ? null : new GoldorCard(s, settings.get(COMPACT),
                label, spots == null ? List.of() : spots.open(number).stream().map(m -> m.place().number()).filter(n -> n > 0).toList(),
                settings.get(TALLY) ? board.players(self) : List.of(), self,
                settings.get(MELODY) && s != null ? melody.open(time.millis()) : List.of()));
    }

    private void marks() {
        var kinds = EnumSet.noneOf(Kind.class);
        if (settings.get(MARK_TERMINALS)) kinds.add(Kind.TERMINAL);
        if (settings.get(MARK_LEVERS)) kinds.add(Kind.LEVER);
        if (settings.get(MARK_DEVICES)) kinds.add(Kind.DEVICE);
        List<GoldorSpots.Spot> visible = spots == null || !settings.get(MARKS)
                ? List.of() : spots.nearest(kinds, settings.get(MAX_MARKS));
        var next = visible.stream().map(GoldorSpots.Spot::mark).collect(Collectors.toSet());
        int number = phase.board == null ? 0 : phase.board.section().number();
        if (shown.equals(next) && (next.isEmpty() || shownSection == number)) return;
        shown = next;
        shownSection = number;
        shapes.set(GoldorSpots.shapes(visible, number));
    }
}
