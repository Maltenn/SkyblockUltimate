package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.silverfish", islands = {"dungeon"})
public final class SilverfishPath implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.silverfish.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.silverfish.marks", true);
    public static final Setting<Boolean> FULL_PATH = Setting.toggle("dungeons.silverfish.full_path", true);
    public static final Setting<Boolean> HIT_MARKS = Setting.toggle("dungeons.silverfish.hit_marks", true);
    public static final Setting<String> COLOR_NEXT = Setting.text("dungeons.silverfish.color_next", "");
    public static final Setting<String> COLOR_LATER = Setting.text("dungeons.silverfish.color_later", "");

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.silverfish_state", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.silverfish_pushes_left", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("dungeon.silverfish_next", String.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("dungeon.silverfish_exact", Boolean.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.silverfish_card", Card.class);

    private record Card(int left, String hint, String chip, Tone tone) {
        Element render() {
            return Ui.card(Ui.header("Ice Path", Ui.value(left + (left == 1 ? " hit left" : " hits left"), Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(chip, tone)));
        }
    }

    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private SilverfishMarks marks;
    private Pattern name;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> left;
    private ValuePublisher<String> next;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Card> card;
    private Card shown;
    private TabList previous;
    private boolean finished;
    private boolean tabOpen;
    private Subscription need;
    private Subscription watch;
    private Subscription bodies;
    private long started;
    private int taken;
    private boolean found;
    private String status;
    private Vec3 entry;
    private SilverfishBoard.Cell last;
    private SilverfishBoard.Cell settled;
    private SilverfishBoard board;
    private SilverfishSolver.Result plan;
    private SilverfishScan.Snapshot signature;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        name = expression(SilverfishPatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        marks = new SilverfishMarks(context);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        left = context.own(values.publish(LEFT));
        next = context.own(values.publish(NEXT));
        exact = context.own(values.publish(EXACT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.silverfish").takesTurns("dungeons.score", 50).name("Ice Path")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(SilverfishPath::content)
                .preview(CARD, new Card(3, "Hit from the south", "plan", Tone.ACCENT)).build()));
        context.own(this::release);
        for (var setting : List.of(HUD, MARKS, FULL_PATH, HIT_MARKS, COLOR_NEXT, COLOR_LATER)) {
            context.own(settings.onChange(setting, value -> redraw()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> finishRun()));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, e -> {
            boolean running = clock.floor() != null;
            if (clock.update(DungeonText.lines(e.sidebar())) && running) {
                finished = false;
                reset();
            }
        });
        context.on(TabWidgetChanged.class, e -> refresh());
        context.scheduler().every(5, this::refresh);
        context.on(MobsUpdated.class, e -> scan());
        refresh();
    }

    /** Its lines for the one dungeon card. */
    static Element part(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    static Element content(ValueReader values) {
        return DungeonCard.alone(values, part(values));
    }

    private Pattern expression(TextPattern pattern) {
        try {
            return game.compiled(pattern);
        } catch (IllegalArgumentException missing) {
            return pattern.compiled();
        }
    }

    private void finishRun() {
        finished = true;
        reset();
    }

    private void refresh() {
        if (finished) return;
        var tab = game.tabList();
        if (previous == tab) return;
        previous = tab;
        for (String line : DungeonText.lines(tab)) {
            var m = DungeonText.PUZZLE.compiled().matcher(line);
            if (!m.find() || !name.matcher(m.group("name")).matches()) continue;
            switch (m.group("state")) {
                case "✦" -> {
                    if (need != null || "done".equals(status)) return;
                    tabOpen = true;
                    need = mobs.need();
                    bodies = mobs.watchBodies(Set.of(SilverfishScan.SILVERFISH));
                    watch = mobs.watchBlocks(SilverfishScan.FLOOR, SilverfishScan.HORIZONTAL, SilverfishScan.VERTICAL);
                    show("waiting");
                }
                case "✔" -> {
                    tabOpen = false;
                    complete();
                    redraw();
                }
                default -> reset();
            }
            return;
        }
        if (status != null) reset();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("dungeon.silverfish_" + suffix), fields);
    }

    private void release() {
        if (need != null) {
            bodies.close();
            watch.close();
            need.close();
            need = null;
        }
    }

    private void complete() {
        if ("done".equals(status)) return;
        boolean active = need != null;
        long seconds = found ? Math.max(0, time.millis() - started) / 1000 : 0;
        long pushes = taken;
        boolean open = tabOpen;
        reset();
        tabOpen = open;
        show("done");
        if (active) fire("done", Map.of("seconds", seconds, "pushes", pushes));
    }

    private void reset() {
        previous = game.tabList();
        release();
        tabOpen = false;
        entry = null;
        signature = null;
        board = null;
        last = settled = null;
        plan = null;
        found = false;
        taken = 0;
        status = null;
        state.clear();
        clearGuidance();
        redraw();
    }

    private void clearGuidance() {
        left.clear();
        next.clear();
        exact.clear();
        marks.clear();
    }

    private void show(String value) {
        if (!value.equals(status)) state.set(status = value);
        redraw();
    }

    private void scan() {
        if (need == null) return;
        var player = mobs.player().orElse(null);
        if (entry == null) entry = player;
        if (player == null || !mobs.blocksAvailable()) {
            signature = null;
            missing("unreadable");
            return;
        }
        var snapshot = SilverfishScan.snapshot(mobs.blocks(), mobs::blockAbove, mobs.blockAboveAvailable(),
                mobs.bodies(), player);
        // A second identical frame is meaningful only while waiting for a stop.
        if (!"sliding".equals(status) && snapshot.equals(signature)) return;
        signature = snapshot;
        var read = SilverfishScan.read(snapshot, entry);
        if (read.board().isEmpty()) {
            missing(read.status());
            return;
        }
        var current = read.board().get();
        var cell = read.fish();
        boolean moving = last != null && !last.equals(cell);
        last = cell;
        if (moving) {
            show("sliding");
            return;
        }
        boolean changed = !current.equals(board);
        boolean pushed = settled != null && !cell.equals(settled);
        if (!changed && !pushed && !"sliding".equals(status) && !"reading".equals(status)
                && !"unreadable".equals(status)) return;
        boolean expected = pushed && plan != null && !plan.pushes().isEmpty()
                && cell.equals(plan.pushes().getFirst().to());
        if (pushed) taken++;
        if (changed || pushed) {
            board = current;
            settled = cell;
            plan = expected && !changed ? plan.advance() : SilverfishSolver.solve(board, cell);
        }
        long count = plan.pushes().size();
        boolean first = !found && count > 0;
        if (first) {
            found = true;
            started = time.millis();
        }
        if (count > 0) {
            left.set(count);
            next.set(direction(plan.pushes().getFirst().dir()));
            exact.set(board.certain());
            show("plan");
        } else {
            clearGuidance();
            if (plan.status() != SilverfishSolver.Status.AT_EXIT)
                show(!board.obstaclesRead() ? "unreadable" : board.exits().isEmpty() ? "no_exit" : "no_route");
        }
        if (first) fire("found", Map.of("pushes", count, "exact", board.certain()));
        if (expected) fire("push", Map.of("left", count, "on_plan", true));
        else if (pushed) fire("off_plan", Map.of("left", count));
        if (plan.status() == SilverfishSolver.Status.AT_EXIT) complete();
    }

    private void missing(String reason) {
        clearGuidance();
        show(reason);
    }

    private static String direction(SilverfishBoard.Dir dir) {
        return dir.name().toLowerCase(Locale.ROOT);
    }

    private void redraw() {
        Card view = tabOpen && settings.get(HUD) ? view() : null;
        if (!Objects.equals(view, shown)) {
            shown = view;
            if (view == null) card.clear();
            else card.set(view);
        }
        if (need == null || plan == null || plan.pushes().isEmpty() || !settings.get(MARKS)
                || !("plan".equals(status) || "sliding".equals(status))) {
            marks.clear();
            return;
        }
        marks.update(new SilverfishMarks.View(board, plan.pushes(), settings.get(FULL_PATH),
                settings.get(HIT_MARKS), color(settings.get(COLOR_NEXT), 0xFF9ECE6A),
                color(settings.get(COLOR_LATER), 0xFF7AA2F7)));
    }

    private Card view() {
        String hint = switch (status) {
            case "plan" -> "Hit from the " + direction(plan.pushes().getFirst().dir().opposite());
            case "sliding" -> "Sliding";
            case "done" -> "At the exit";
            case "no_route" -> "No way out: wait for reset";
            case "no_exit" -> "Exit not found";
            case "unreadable" -> "Board unreadable";
            default -> "Reading the board";
        };
        boolean tentative = "plan".equals(status) && !board.certain();
        Tone tone = switch (status) {
            case "plan" -> tentative ? Tone.WARNING : Tone.ACCENT;
            case "no_exit" -> Tone.DANGER;
            case "done" -> Tone.SUCCESS;
            default -> Tone.WARNING;
        };
        return new Card(plan == null ? 0 : plan.pushes().size(), hint,
                tentative ? "tentative ?" : status.replace('_', ' '), tone);
    }

    private static int color(String text, int fallback) {
        if (text.length() != 6 && text.length() != 8) return fallback;
        int value = text.length() == 6 ? 255 : 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) return fallback;
            value = value * 16 + digit;
        }
        return value;
    }
}
