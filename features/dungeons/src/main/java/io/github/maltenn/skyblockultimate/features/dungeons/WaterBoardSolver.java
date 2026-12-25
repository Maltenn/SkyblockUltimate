package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.water_board", islands = {"dungeon"})
public final class WaterBoardSolver implements Feature {
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.water_board.marks", true);
    public static final Setting<Boolean> PATH = Setting.toggle("dungeons.water_board.path", true);
    public static final Setting<Boolean> PREVIEW = Setting.toggle("dungeons.water_board.preview", true);
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.water_board.hud", true);
    public static final Setting<String> COLOR_NEXT = Setting.text("dungeons.water_board.color_next", "");
    public static final Setting<String> COLOR_LATER = Setting.text("dungeons.water_board.color_later", "");

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.water_board_state", String.class);
    public static final ValueKey<String> NEXT = ValueKey.of("dungeon.water_board_next", String.class);
    public static final ValueKey<Double> NEXT_IN = ValueKey.of("dungeon.water_board_next_in", Double.class);
    public static final ValueKey<Long> STEPS_LEFT = ValueKey.of("dungeon.water_board_steps_left", Long.class);
    public static final ValueKey<Double> FINISH = ValueKey.of("dungeon.water_board_finish", Double.class);
    public static final ValueKey<String> GATES = ValueKey.of("dungeon.water_board_gates", String.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.water_board_card", Card.class);

    record Card(String step, String next, String finish, String hint) {
        Element render() {
            if (step.isEmpty() && finish.isEmpty()) return DungeonCard.step("Water Board", "", hint, Tone.WARNING);
            var rows = new ArrayList<Element>();
            if (!next.isEmpty()) rows.add(Ui.row("Next", next, next.endsWith(" · now") ? Tone.SUCCESS : Tone.NEUTRAL));
            if (!finish.isEmpty()) rows.add(Ui.row("Finish time", finish));
            if (!hint.isEmpty()) rows.add(Ui.hint(hint));
            return Ui.card(Ui.header("Water Board", Ui.value(step, Tone.NEUTRAL)), rows);
        }
    }

    static Element part(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    private ValuePublisher<String> state;
    private ValuePublisher<String> next;
    private ValuePublisher<Double> nextIn;
    private ValuePublisher<Long> stepsLeft;
    private ValuePublisher<Double> finish;
    private ValuePublisher<String> gates;
    private ValuePublisher<Card> card;
    private final RunClock clock = new RunClock();
    private final PuzzleRows rows = new PuzzleRows();
    private final List<Subscription> watches = new ArrayList<>();
    private final List<Integer> positions = new ArrayList<>();
    private WaterOutlets mapping = new WaterOutlets();
    private Mobs mobs;
    private BlockChanges changes;
    private WaterMarks marks;
    int previewSimulations() { return marks.simulations; }

    private Settings settings;
    private SkyblockState game;
    private Triggers triggers;
    private InstantSource time;
    private Pattern name;
    private TabList previous;
    private WaterFrame frame;
    private WaterBoard board;
    private WaterPlanner planner;
    private WaterPlanner.Plan plan;
    private WaterSim prediction;
    private long start = -1, usedAt, hintUntil, outletAt;
    private int step, flips, replans, used = -1, outlet = -1, shown = -1;
    private boolean near, planned, fired, corrected, mirrored;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        changes = context.service(BlockChanges.class);
        marks = new WaterMarks(context);
        settings = context.service(Settings.class);
        game = context.service(SkyblockState.class);
        name = PuzzleSupport.compiled(game, WaterPatterns.PUZZLE);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        next = context.own(values.publish(NEXT));
        nextIn = context.own(values.publish(NEXT_IN));
        stepsLeft = context.own(values.publish(STEPS_LEFT));
        finish = context.own(values.publish(FINISH));
        gates = context.own(values.publish(GATES));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.water_board")
                .takesTurns("dungeons.score", 50).name("Water Board")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, WaterBoardSolver::part))
                .preview(CARD, new Card("Step 2/5", "Gold · now", "12.3s", "")).build()));
        context.own(this::release);
        for (var setting : List.of(MARKS, PATH, PREVIEW, HUD, COLOR_NEXT, COLOR_LATER)) {
            context.own(settings.onChange(setting, value -> draw()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> reset()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, event -> {
            boolean running = clock.floor() != null;
            if (clock.update(DungeonText.lines(event.sidebar())) && running) reset();
        });
        context.on(TabWidgetChanged.class, e -> refresh());
        context.on(MobsUpdated.class, e -> scan());
        context.on(BlockUsed.class, e -> {
            if (frame != null && WaterFrame.LEVER.equals(e.block())) {
                used = frame.lever(e.position());
                usedAt = e.atMillis();
            }
        });
        context.on(BlockChanged.class, this::change);
        context.scheduler().every(5, this::refresh);
        context.scheduler().every(1, this::tick);
        refresh();
    }

    private void refresh() {
        var tab = game.tabList();
        if (tab == previous) return;
        previous = tab;
        var statuses = rows.read(tab, DungeonText.PUZZLE.compiled(), name);
        if (statuses.contains("✦")) {
            if (watches.isEmpty()) {
                state.clear();
                watches.add(mobs.need());
                watches.add(mobs.watchBlocks(Set.of(WaterFrame.LEVER), 24, 12));
            }
        } else if (!watches.isEmpty()) {
            boolean solved = statuses.contains("✔") && planned;
            if (solved) fire("done", Map.of("seconds", elapsed() / 20.0, "flips", (long) flips, "replans", (long) replans));
            reset();
            if (solved) state.set("done");
        }
    }

    private void release() {
        for (var watch : watches.reversed()) watch.close();
        watches.clear();
    }

    private void clearOrder() {
        next.clear();
        nextIn.clear();
        stepsLeft.clear();
        finish.clear();
    }

    private void reset() {
        previous = game.tabList();
        release();
        frame = null;
        board = null;
        plan = null;
        planner = null;
        prediction = null;
        start = -1;
        used = outlet = shown = -1;
        step = flips = replans = 0;
        hintUntil = 0;
        near = planned = fired = corrected = false;
        mapping = new WaterOutlets();
        clearOrder();
        gates.clear();
        state.clear();
        card.clear();
        marks.clear();
    }

    private void request(Vec3 a, Vec3 b) {
        watches.add(mobs.watchArea(new Vec3(Math.min(a.x(), b.x()), a.y(), Math.min(a.z(), b.z())),
                new Vec3(Math.max(a.x(), b.x()), b.y(), Math.max(a.z(), b.z()))));
    }

    private void lock(WaterFrame found) {
        frame = found;
        positions.clear();
        for (int i = 0; i < 7; i++) positions.add(mirrored && i < 6 ? 5 - i : i);
        request(frame.cell(0, 0), frame.cell(WaterBoard.SIZE - 1, 1));
        request(frame.at(15, 56, 15), frame.at(15, 57, 19));
        Set<String> ids = new HashSet<>(WaterFrame.IDS);
        for (int g = 0; g < 5; g++) ids.add(WaterOutlets.wool(g));
        watches.add(changes.watch(ids));
    }

    private static boolean contains(BlockArea area, Vec3 p) {
        return area.contains((int) p.x(), (int) p.y(), (int) p.z());
    }

    private void scan() {
        if (watches.isEmpty()) return;
        var player = mobs.player().orElse(null);
        if (player == null) {
            reset();
            return;
        }
        if (frame == null) WaterFrame.find(mobs.blocks()).ifPresent(this::lock);
        if (frame == null) return;
        if (frame.at(15, 70, 26).distanceTo(player) > 40) {
            reset();
            return;
        }
        near = frame.near(player);
        BlockArea grid = null, doors = null;
        for (var area : mobs.areas()) {
            if (contains(area, frame.cell(0, 0)) && contains(area, frame.cell(WaterBoard.SIZE - 1, 1))) grid = area;
            if (contains(area, frame.at(15, 56, 15)) && contains(area, frame.at(15, 57, 19))) doors = area;
        }
        var read = grid == null || doors == null ? null : WaterBoard.read(frame, grid, doors, mapping).orElse(null);
        if (read == null) {
            board = null;
            plan = null;
            planner = null;
            prediction = null;
            clearOrder();
            marks.clear();
            draw();
            return;
        }
        var old = board;
        board = read;
        if (old == null) {
            if (!planned) {
                var colors = new StringJoiner(", ");
                for (int g = 0; g < 5; g++) if ((board.closed & (1 << g)) != 0) colors.add(WaterOutlets.COLORS.get(g));
                if (colors.length() > 0) gates.set(colors.toString());
            }
            if (start < 0 && board.wet.get(WaterBoard.ENTRY)) start = time.millis();
            search(null);
        } else {
            int changed = old.extended ^ board.extended;
            if (changed != 0) {
                if (Integer.bitCount(changed) == 1) moved(Integer.numberOfTrailingZeros(changed));
                else search("lever");
            }
            if (start < 0 && board.wet.get(WaterBoard.ENTRY)) water(time.millis());
            if (old.wet.get(WaterBoard.ENTRY) && !board.wet.get(WaterBoard.ENTRY)) {
                start = -1;
                search("water");
            } else if (start < 0 && (old.closed != board.closed || !Arrays.equals(old.outlets, board.outlets))) {
                search("water");
            } else if (prediction != null && start >= 0) {
                prediction.run(elapsed());
                var delta = prediction.wet();
                delta.xor(board.wet);
                if (delta.cardinality() > 2 || !Arrays.equals(old.outlets, board.outlets)
                        || prediction.closed != board.closed && old.closed != board.closed) search("water");
            }
        }
        draw();
    }

    private int elapsed() {
        return start < 0 ? 0 : (int) Math.max(0, (time.millis() - start) / 50);
    }

    private void fire(String event, Map<String, Object> fields) {
        triggers.fire(Id.of("dungeon.water_board_" + event), fields);
    }

    private void search(String reason) {
        plan = null;
        clearOrder();
        planner = new WaterPlanner(board, elapsed());
        prediction = new WaterSim(board, elapsed());
        step = 0;
        fired = false;
        if (reason != null && near) {
            replans++;
            hintUntil = time.millis() + 2000;
            fire("replanned", Map.of("reason", reason));
        }
    }

    private WaterPlanner.Move current() {
        return plan == null || step >= plan.moves().size() ? null : plan.moves().get(step);
    }

    private void moved(int type) {
        flips++;
        var move = current();
        if (move == null || move.type() != type || start >= 0 && Math.abs(move.tick() - elapsed()) > 5) {
            search("lever");
        } else {
            step++;
            fired = false;
            prediction.run(elapsed());
            prediction.flip(type);
        }
        draw();
    }

    private void water(long at) {
        start = at;
        if (board != null) {
            board.wet.set(WaterBoard.ENTRY);
            moved(WaterFrame.SOURCE);
        }
    }

    private void change(BlockChanged event) {
        if (frame == null) return;
        var p = event.position();
        int to = WaterFrame.IDS.indexOf(event.to());
        if (to == WaterFrame.SOURCE && p.equals(frame.cell(WaterBoard.ENTRY, 0)) && start < 0) {
            water(event.atMillis());
            return;
        }
        if (board == null) return;
        for (int g = 0; g < 5; g++) {
            if (p.equals(frame.at(15, 57, 19 - g)) || p.equals(frame.at(15, 56, 19 - g))) {
                if (outlet >= 0 && event.atMillis() - outletAt <= 1000) {
                    mapping.confirm(outlet, g);
                    outlet = -1;
                }
                return;
            }
        }
        int type = to >= 0 && to < 6 ? to : WaterFrame.IDS.indexOf(event.from());
        int index = frame.index(p);
        if (index < 0) return;
        boolean front = index < WaterBoard.SIZE;
        int i = index % WaterBoard.SIZE;
        if (front && to == WaterFrame.SOURCE) {
            if (i < WaterBoard.WIDTH && board.cells[i] != WaterBoard.WALL) {
                outlet = 0;
                for (int hole : board.outlets) if (hole < i) outlet++;
                if (outlet >= 5) outlet = -1;
                outletAt = event.atMillis();
            }
            board.wet.set(i);
        } else if (front) {
            board.wet.clear(i);
            if (i == WaterBoard.ENTRY && start >= 0) {
                start = -1;
                search("water");
                draw();
                return;
            }
        }
        if (type < 0 || type >= 6 || board.cells[i] != type) return;
        boolean extended = front == (to == type);
        if (extended == ((board.extended & (1 << type)) != 0)) return;
        board.extended ^= 1 << type;
        if (used >= 0 && used < 6 && event.atMillis() >= usedAt && event.atMillis() - usedAt <= 1000) {
            int assumed = positions.indexOf(used);
            used = -1;
            if (assumed != type) {
                if (type == 5 - assumed) {
                    mirrored = !mirrored;
                    for (int k = 0; k < 6; k++) positions.set(k, 5 - positions.get(k));
                } else Collections.swap(positions, assumed, type);
                corrected = true;
                flips++;
                search("identity");
                draw();
                return;
            }
        }
        moved(type);
    }

    private void tick() {
        // First: while water runs the countdown below changes every tick and would keep the hint until the last lever.
        if (hintUntil > 0 && time.millis() >= hintUntil) {
            hintUntil = 0;
            corrected = false;
            if (planner == null) update();
        }
        if (planner != null) {
            planner.slice(6000);
            if (!planner.done()) return;
            plan = planner.result();
            planned |= plan != null;
            planner = null;
            update();
        } else if (near && plan != null && start >= 0 && current() != null && elapsed() != shown) {
            if (elapsed() > current().tick() + 6) search("lever");
            update();
        }
    }

    static String when(int ticks) {
        if (ticks <= 0) return "now";
        int tenths = (ticks + 1) / 2;
        return tenths / 10 + "." + tenths % 10 + "s";
    }

    private void draw() {
        if (near && board != null) marks.preview(frame, board, positions);
        else marks.clear();
        update();
    }

    private void update() {
        if (!near) {
            card.clear();
            state.clear();
            clearOrder();
            return;
        }
        shown = elapsed();
        String status = board == null ? "reading" : planner != null ? "planning" : plan == null ? "no_plan"
                : hintUntil > 0 ? "replanned" : start < 0 ? "ready" : "running";
        state.set(status);
        if (board != null) marks.order(frame, positions, plan, step, shown);
        if (board == null || plan == null) {
            if (board != null && planner == null && settings.get(HUD) && !marks.hint().isEmpty()) {
                card.set(new Card("", "", "", marks.hint()));
            } else card.clear();
            return;
        }
        String header = "", instruction = "", end = "";
        String hint = corrected ? "Levers re-read" : hintUntil > 0 ? "Re-planned" : "";
        var move = current();
        finish.set(plan.finish() / 20.0);
        if (start >= 0) end = when(plan.finish());
        stepsLeft.set((long) plan.moves().size() - step);
        if (move == null) {
            next.clear();
            nextIn.clear();
        } else {
            String lever = WaterFrame.NAMES.get(move.type());
            next.set(lever);
            int wait = Math.max(0, move.tick() - shown);
            if (start >= 0) nextIn.set(wait / 20.0);
            instruction = lever + " · " + (wait <= 0 ? "now" : "in " + when(wait));
            header = "Step " + (step + 1) + "/" + plan.moves().size();
            if (!fired && wait == 0) {
                fired = true;
                fire("flip", Map.of("lever", lever, "step", step + 1L));
            }
        }
        if (!board.exact) header += " ?";
        if (settings.get(HUD) && (move != null || !end.isEmpty())) card.set(new Card(header, instruction, end, hint));
        else card.clear();
    }
}
