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
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.guardians", islands = {"dungeon"})
public final class Guardians implements Feature {
    private static final String ID = "dungeons.guardians";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> NUMBERS = Setting.choice(ID + ".numbers", "both", "both", "percent", "health");
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<Boolean> PROFESSOR = Setting.toggle(ID + ".professor", true);
    public static final Setting<Boolean> ALERT_READY = Setting.toggle(ID + ".alert_ready", true);
    public static final Setting<Boolean> ALERT_AHEAD = Setting.toggle(ID + ".alert_ahead", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Long> READY_PERCENT = Setting.wholeNumber(ID + ".ready_percent", 15, 1, 50);
    public static final Setting<Long> AHEAD_GAP = Setting.wholeNumber(ID + ".ahead_gap", 30, 5, 90);
    public static final Setting<Double> WINDOW = Setting.number(ID + ".window_seconds", 10.0, 1, 30);
    public static final Setting<Double> MASTER = Setting.number(ID + ".window_seconds_master", 7.0, 1, 30);
    static final ValueKey<GuardianCard> CARD = ValueKey.of("dungeon.guardians_card", GuardianCard.class);

    private final RunClock run = new RunClock();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource time;
    private Mobs mobs;
    private WorldShapes.Handle labels;
    private List<Shape> shown = List.of();
    private GuardianBoard board;
    private boolean finished, ended;
    private long doneAt, wakeAt;
    private Subscription demand, countdown, wake;

    private final List<Output<?>> phase = new ArrayList<>();
    private final Map<GuardianKind, Output<Long>> health = new EnumMap<>(GuardianKind.class);
    private final Map<GuardianKind, Output<Double>> percent = new EnumMap<>(GuardianKind.class);
    private Output<Long> total, max, known, alive, window, revives, professorHealth;
    private Output<Double> overall, spread, professorPercent;
    private Output<String> lowest, highest;
    private Output<Boolean> ready;
    private Output<GuardianCard> card;

    private final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(ValueKey<T> key) {
            publisher = context.own(values.publish(key));
        }

        void set(T next) {
            if (Objects.equals(next, last)) return;
            last = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private <T> Output<T> output(String name, Class<T> type) {
        var out = new Output<>(ValueKey.of("dungeon." + name, type));
        phase.add(out);
        return out;
    }

    private void publish() {
        total = output("guardians_health", Long.class);
        max = output("guardians_max", Long.class);
        overall = output("guardians_percent", Double.class);
        known = output("guardians_known", Long.class);
        alive = output("guardians_alive", Long.class);
        lowest = output("guardians_lowest", String.class);
        highest = output("guardians_highest", String.class);
        spread = output("guardians_spread", Double.class);
        ready = output("guardians_ready", Boolean.class);
        window = output("guardians_window_tenths", Long.class);
        revives = output("guardians_revives", Long.class);
        for (var kind : GuardianKind.values()) {
            health.put(kind, output("guardian_" + kind.id() + "_health", Long.class));
            percent.put(kind, output("guardian_" + kind.id() + "_percent", Double.class));
        }
        professorHealth = new Output<>(ValueKey.of("dungeon.professor_health", Long.class));
        professorPercent = new Output<>(ValueKey.of("dungeon.professor_percent", Double.class));
        card = new Output<>(CARD);
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        labels = context.own(context.service(WorldShapes.class).add(List.of()));
        publish();
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("F3 Guardians")
                .placement(Placement.below(Id.of("dungeons.splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(v -> DungeonCard.alone(v, Guardians::content))
                .preview(CARD, GuardianCard.PREVIEW).build()));

        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, SplitCues.ENTRY, match -> {
            if ("The Professor".equals(match.group("boss")) && board == null && !ended)
                sidebar(context.service(SkyblockState.class).sidebar(), true);
        }));
        context.own(chat.on(id, SplitCues.GUARDIANS.cue(), match -> finish(time.millis())));
        context.own(chat.on(id, SplitCues.END, match -> reset(true)));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar(), false));
        context.on(MobsUpdated.class, event -> entities());
        ProfileSwitch.on(context, () -> reset(false));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset(false)));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset(false)));
        for (var setting : List.of(HUD, NUMBERS, LABELS, PROFESSOR, ALERT_READY, ALERT_AHEAD, SOUND,
                READY_PERCENT, AHEAD_GAP, WINDOW, MASTER))
            context.own(settings.onChange(setting, v -> refresh()));
        sidebar(context.service(SkyblockState.class).sidebar(), false);
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(c -> c.render(values.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY);
    }

    private String floor() {
        return run.floor() != null ? run.floor() : values.get(DungeonRun.FLOOR).orElse("");
    }

    private void sidebar(Sidebar sidebar, boolean entry) {
        var lines = DungeonText.lines(sidebar);
        boolean knownFloor = run.floor() != null;
        if (run.update(lines) && (knownFloor || !Set.of("F3", "M3").contains(run.floor()))) reset(false);
        String floor = floor();
        if (ended || finished || !Set.of("", "F3", "M3").contains(floor)) return;
        if (floor.isEmpty() && !entry && board == null) return;
        long now = time.millis();
        var side = GuardianBoard.lines(lines, now);
        if (board == null) {
            if (!entry && side.size() < 2) return;
            board = new GuardianBoard(now);
            demand = context.own(mobs.need());
            triggers.fire(Id.of("dungeon.guardians_start"), Map.of("floor", floor));
        }
        board.sidebar(side, now);
        refresh();
    }

    private void entities() {
        if (demand == null) return;
        // MobState clears the player on a server switch. This is not a frame of missing tags.
        var player = mobs.player();
        if (player.isEmpty()) {
            reset(false);
            return;
        }
        long now = time.millis();
        if (finished) board.professor(mobs.nameTags(), now);
        else board.entities(mobs.nameTags(), player.get(), now);
        refresh();
    }

    private void refresh() {
        if (board == null) return;
        long now = time.millis();
        if (finished) {
            showProfessor(now);
            return;
        }
        double seconds = settings.get("M3".equals(floor()) ? MASTER : WINDOW);
        board.update(now, seconds, settings.get(READY_PERCENT), settings.get(AHEAD_GAP));
        if (board.done(now)) {
            finish(now);
            return;
        }
        if (board.tenths != null && countdown == null) countdown = context.scheduler().every(2, this::refresh);
        if (board.tenths == null) stopCountdown();
        schedule(board.allDown != null ? board.allDown + 3000 : board.revived != null ? board.revivedUntil : 0, now);

        total.set(board.total.hp());
        max.set(board.total.max());
        overall.set(board.total.percent());
        known.set((long) board.rows.size());
        alive.set(board.alive());
        lowest.set(board.alive() < 2 ? null : board.low.id());
        highest.set(board.alive() < 2 ? null : board.high.id());
        spread.set(board.spread());
        ready.set(board.ready);
        window.set(board.tenths);
        revives.set(board.revives);
        board.rows.forEach((kind, row) -> {
            health.get(kind).set(row.hp());
            percent.get(kind).set(row.percent());
        });
        card.set(settings.get(HUD) ? GuardianCard.fight(board, settings.get(NUMBERS)) : null);
        draw();
        announce(seconds);
    }

    private void announce(double seconds) {
        for (var kind : board.fell)
            triggers.fire(Id.of("dungeon.guardian_down"), Map.of("kind", kind.id(), "alive", board.alive(),
                    "window_seconds", seconds));
        board.fell.clear();
        long count = board.revives - board.returned.size();
        for (var kind : board.returned)
            triggers.fire(Id.of("dungeon.guardian_revived"), Map.of("kind", kind.id(), "revives", ++count));
        board.returned.clear();
        if (board.high == null) return;
        double top = board.rows.get(board.high).percent();
        for (var kind : board.ahead) {
            if (!board.announceAhead(kind)) continue;
            triggers.fire(Id.of("dungeon.guardian_ahead"), Map.of("kind", kind.id(),
                    "percent", board.rows.get(kind).percent(), "highest", board.high.id(), "highest_percent", top));
            if (settings.get(ALERT_AHEAD))
                alert("Hold " + kind.display + ": " + board.high.display + " at " + Math.round(top) + "%");
        }
        if (board.announceReady()) {
            triggers.fire(Id.of("dungeon.guardians_ready"), Map.of("percent", top));
            if (settings.get(ALERT_READY)) alert("Guardians low: finish together");
        }
    }

    private void alert(String line) {
        var alerts = context.service(Alerts.class);
        alerts.urgent(line, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void draw() {
        var shapes = new ArrayList<Shape>(4);
        var words = new ArrayList<Shape.Label>();
        if (settings.get(LABELS)) board.tags.forEach((kind, tag) -> {
            if (tag.hp() == 0) return;
            var p = tag.position();
            var pos = new Vec3(round(p.x()), round(p.y() + .8), round(p.z()));
            int color = board.ahead.contains(kind) ? 0xFFF7768E : kind == board.low ? 0xFFE0AF68 : 0xFF9ECE6A;
            String text = kind.display + " " + Math.round(board.rows.get(kind).percent()) + "%";
            shapes.add(new Shape.Label(pos, text, color, false, false));
            if (board.ahead.contains(kind)) words.add(new Shape.Label(pos.add(0, .3, 0), "Hold", color, false, false));
            else if (kind == board.low) words.add(new Shape.Label(pos.add(0, .3, 0), "Lowest", color, false, false));
        });
        showLabels(shapes, words);
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private void showLabels(List<Shape> next, List<Shape.Label> words) {
        if (!next.equals(shown)) labels.set(next, words);
        shown = next;
    }

    private void finish(long now) {
        if (finished || ended) return;
        finished = true;
        if (board == null) return;
        doneAt = now;
        clearPhase();
        showProfessor(now);
        triggers.fire(Id.of("dungeon.guardians_done"), Map.of("seconds", (now - board.start) / 1000,
                "revives", board.revives));
    }

    private void showProfessor(long now) {
        var reading = board.professor;
        boolean fresh = reading != null && now - reading.at() < 10000;
        professorHealth.set(fresh ? reading.hp() : null);
        professorPercent.set(fresh ? reading.percent() : null);
        boolean summary = !settings.get(PROFESSOR) && now < doneAt + 3000;
        GuardianCard next = null;
        if (settings.get(HUD)) {
            if (summary) next = GuardianCard.summary((doneAt - board.start) / 1000, board.revives);
            else if (settings.get(PROFESSOR) && fresh) next = GuardianCard.professor(reading);
        }
        card.set(next);
        schedule(summary ? doneAt + 3000 : fresh ? reading.at() + 10000 : 0, now);
    }

    // One-shot expiry for quiet periods without an entity frame. Only the kill window ticks.
    private void schedule(long deadline, long now) {
        if (wakeAt == deadline) return;
        // A fresh Professor sample extends expiry. Recheck at the earlier wake instead
        // of allocating and cancelling a new timer for every entity read.
        if (wake != null && deadline > wakeAt) return;
        if (wake != null) wake.close();
        wakeAt = deadline;
        wake = deadline == 0 ? null : context.scheduler().after((int) Math.max(1, (deadline - now + 49) / 50), () -> {
            wakeAt = 0;
            wake = null;
            refresh();
        });
    }

    private void stopCountdown() {
        if (countdown != null) countdown.close();
        countdown = null;
    }

    private void clearPhase() {
        stopCountdown();
        phase.forEach(out -> out.set(null));
        showLabels(List.of(), List.of());
    }

    private void reset(boolean ended) {
        this.ended = ended;
        finished = false;
        if (demand != null) demand.close();
        demand = null;
        board = null;
        schedule(0, time.millis());
        clearPhase();
        professorHealth.set(null);
        professorPercent.set(null);
        card.set(null);
    }
}
