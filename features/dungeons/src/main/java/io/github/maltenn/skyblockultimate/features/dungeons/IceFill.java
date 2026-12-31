package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Cell;
import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Tile;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.ice_fill", islands = {"dungeon"})
public final class IceFill implements Feature {
    public static final Setting<Boolean> ROUTE = Setting.toggle("dungeons.ice_fill.route", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber("dungeons.ice_fill.ahead", 3, 1, 49).onlyIf(ROUTE);
    public static final Setting<Boolean> FULL_ROUTE = Setting.toggle("dungeons.ice_fill.full_route", true).onlyIf(ROUTE);
    public static final Setting<Boolean> TURN_MARKS = Setting.toggle("dungeons.ice_fill.turn_marks", true).onlyIf(ROUTE);
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.ice_fill.hud", true);
    public static final Setting<String> COLOR_ROUTE = Setting.color("dungeons.ice_fill.color_route", "FF7AA2F7").onlyIf(ROUTE);
    public static final Setting<String> COLOR_NEXT = Setting.color("dungeons.ice_fill.color_next", "FF9ECE6A").onlyIf(ROUTE);

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.ice_fill_state", String.class);
    public static final ValueKey<Long> BOARD = ValueKey.of("dungeon.ice_fill_board", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.ice_fill_left", Long.class);
    public static final ValueKey<Boolean> OBSTACLES_READ = ValueKey.of("dungeon.ice_fill_obstacles_read", Boolean.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.ice_fill_card", Card.class);

    record Card(int number, String hint, String label, Tone tone) {
        Element render() {
            return DungeonCard.step("Ice Fill", "Floor " + number + "/3", label.isEmpty() ? hint : label, tone);
        }
    }

    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private Scheduler scheduler;
    private InstantSource time;
    private IceMarks marks;
    private PuzzleRoom room;
    private Pattern name;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> number;
    private ValuePublisher<Long> left;
    private ValuePublisher<Boolean> read;
    private ValuePublisher<Card> card;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private final PuzzleEnd end = new PuzzleEnd();
    private Subscription watching;
    private Subscription blocks;
    private long started;
    private long entered;
    private long signature;
    private boolean scanned;
    private int completed;
    private IceBoard board;
    private Cell standing;
    private final Set<Cell> footsteps = new HashSet<>();
    /** Tiles of the route run over between two reads. The ice there may still have to change. */
    private final Set<Cell> crossed = new HashSet<>();
    private List<Cell> path = List.of();
    private int remaining;
    private String status = "waiting";
    private Subscription warning;
    private boolean limited;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        name = PuzzleSupport.compiled(game, IcePatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        time = context.service(InstantSource.class);
        marks = new IceMarks(context);
        room = new PuzzleRoom(context, () -> scanned = false, "Ice Fill");
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        number = context.own(values.publish(BOARD));
        left = context.own(values.publish(LEFT));
        read = context.own(values.publish(OBSTACLES_READ));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.ice_fill").takesTurns("dungeons.score", 50).name("Ice Fill")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card(2, "14 blocks left", "", Tone.ACCENT)).build()));
        context.own(this::release);
        for (var setting : List.of(ROUTE, AHEAD, FULL_ROUTE, TURN_MARKS, HUD, COLOR_ROUTE, COLOR_NEXT)) {
            context.own(settings.onChange(setting, value -> redraw()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> finishRun()));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, event -> {
            boolean running = clock.floor() != null;
            if (clock.update(DungeonText.lines(event.sidebar())) && running) {
                reset();
                end.clear();
                room.forget();
            }
        });
        context.on(TabWidgetChanged.class, event -> refresh());
        context.on(MobsUpdated.class, event -> scan());
        // Plain dungeon tabs can change only the player column, without a widget event.
        scheduler.every(5, this::refresh);
        refresh();
    }

    private void refresh() {
        var tab = game.tabList();
        if (end.over()) {
            if (!end.reopened(tab, puzzleRows, name)) return;
            state.clear();
        } else if (previous == tab) {
            return;
        }
        previous = tab;
        for (String statusLine : puzzleRows.read(tab, DungeonText.PUZZLE.compiled(), name)) {
            if (!statusLine.equals("✦")) {
                boolean active = watching != null;
                if (active && board != null && remaining == 0 && board.exit().equals(standing)) complete();
                end.puzzle();
                end.shown();
                reset();
                state.set(statusLine.equals("✔") ? "done" : "failed");
                if (active && statusLine.equals("✔")) triggers.fire(Id.of("dungeon.ice_fill_done"), Map.of("seconds", seconds(started)));
            } else if (watching == null) {
                watching = mobs.need();
                blocks = mobs.watchBlocks(Set.of(IceScan.ICE, IceScan.PACKED));
                started = time.millis();
                state.set("waiting");
            }
            return;
        }
        if (watching != null) reset();
    }

    private long seconds(long since) {
        return Math.max(0, time.millis() - since) / 1000;
    }

    private void release() {
        if (watching != null) {
            blocks.close();
            watching.close();
            watching = null;
        }
        cancelWarning();
    }

    private void finishRun() {
        end.run();
        reset();
    }

    private void reset() {
        previous = game.tabList();
        release();
        completed = 0;
        scanned = false;
        forget();
        state.clear();
    }

    private void forget() {
        cancelWarning();
        board = null;
        standing = null;
        footsteps.clear();
        crossed.clear();
        path = List.of();
        number.clear();
        left.clear();
        read.clear();
        card.clear();
        marks.clear();
        status = "waiting";
        if (watching != null) state.set(status);
    }

    // Order independent: nearest-first rows can shuffle as the player moves inside a square.
    private long signature(Vec3 feet, List<BlockSeen> rows) {
        long hash = (long) Math.floor(feet.x()) * 73856093L + (long) Math.floor(feet.z()) * 19349663L
                + Math.round(feet.y()) * 83492791L;
        hash = 31 * hash + (mobs.blockAboveAvailable() ? 1 : 0);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (!IceScan.floor(row)) continue;
            var p = row.position();
            long key = ((long) p.x() * 73856093 ^ (long) p.z() * 19349663 ^ (long) p.y() * 83492791);
            key = 31 * key + row.block().hashCode();
            key = 31 * key + mobs.blockAbove(p).hashCode();
            hash += key * key * 0x9e3779b97f4a7c15L;
        }
        return hash;
    }

    private void scan() {
        refresh();
        if (watching == null) return;
        var feet = mobs.player().orElse(null);
        if (feet == null || !mobs.blocksAvailable()) {
            if (scanned) forget();
            scanned = false;
            return;
        }
        var rows = mobs.blocks();
        long current = signature(feet, rows);
        if (scanned && signature == current) return;
        scanned = true;
        signature = current;
        var boards = room.frame() == null ? new IceScan(feet).read(rows, mobs::blockAbove, mobs.blockAboveAvailable())
                : IceScan.read(rows, mobs::blockAbove, mobs.blockAboveAvailable(), room.frame());
        if (board != null && standing != null && board.cellAt(feet).isEmpty()) {
            boolean next = boards.stream().anyMatch(b -> b.number() == board.number() + 1 && b.cellAt(feet).isPresent());
            if (remaining == 0 && (standing.equals(board.exit()) || next)) complete();
        }
        IceBoard chosen = null;
        double nearest = 8;
        for (var b : boards) {
            if (b.number() <= completed) continue;
            if (b.cellAt(feet).isPresent()) {
                chosen = b;
                break;
            }
            double distance = b.distance(feet);
            if (feet.y() - b.y() <= 1 && distance <= nearest) {
                nearest = distance;
                chosen = b;
            }
        }
        if (chosen == null) {
            if (board != null) forget();
            return;
        }
        follow(chosen, chosen.cellAt(feet).orElse(null));
    }

    private void complete() {
        completed = board.number();
        triggers.fire(Id.of("dungeon.ice_fill_board_done"),
                Map.of("board", (long) completed, "seconds", seconds(entered)));
    }

    private void follow(IceBoard next, Cell here) {
        boolean same = next.sameSquare(board);
        boolean reset = same && Collections.frequency(next.tiles(), Tile.WALKED)
                < Collections.frequency(board.tiles(), Tile.WALKED);
        if (same && standing != null && !reset) {
            // The nearest edge changes mid-walk. Keep the approach direction until we leave.
            next = next.oriented(board.entry(), board.exit());
        }
        if (next.equals(board) && Objects.equals(standing, here)) return;
        if (!same || reset || here == null && standing != null) {
            footsteps.clear();
            crossed.clear();
            path = List.of();
            cancelWarning();
        }
        if (!same || reset || standing == null && here != null) entered = time.millis();
        boolean moved = here != null && !here.equals(standing);
        if (same && !reset && !crossed.isEmpty() && elsewhere(next)) {
            for (var c : crossed) if (next.tile(c) == Tile.FREE) footsteps.remove(c);
            crossed.clear();
        }
        int run = moved ? along(here, next) : -1;
        boolean wrong = moved && !path.isEmpty() && run < 0;
        standing = here;
        board = next;
        for (int i = 0; i < run; i++) if (footsteps.add(path.get(i))) crossed.add(path.get(i));
        if (run > 0) path = path.subList(run, path.size());
        if (here != null && board.tile(here) != Tile.BLOCKED) footsteps.add(here);
        remaining = Collections.frequency(board.tiles(), Tile.FREE);
        for (var c : footsteps) if (board.tile(c) == Tile.FREE) remaining--;
        Cell from = here == null ? board.entry() : here;
        if (!valid(from)) {
            var result = IceRoute.solve(board, from, footsteps, IceRoute.BUDGET);
            path = result.route();
            limited = result.status() == IceRoute.Status.BUDGET;
        }
        number.set((long) board.number());
        left.set((long) remaining);
        read.set(board.obstaclesRead());
        if (wrong) {
            triggers.fire(Id.of("dungeon.ice_fill_off_route"),
                    Map.of("board", (long) board.number(), "left", (long) remaining));
        }
        if (path.isEmpty()) {
            cancelWarning();
            status = limited || !board.obstaclesRead() ? "unreadable" : "no_route";
        } else if (remaining == 0) {
            cancelWarning();
            status = "done";
        } else {
            if (wrong) {
                cancelWarning();
                warning = scheduler.after(40, () -> {
                    warning = null;
                    status = "route";
                    state.set(status);
                    redraw();
                });
            }
            status = warning == null ? "route" : "off_route";
        }
        state.set(status);
        redraw();
    }

    /**
     * How far along the route this tile is, or -1 when the player left it. Positions come every few ticks, so somebody who runs
     * is several tiles further each time. A tile beside them that the route only reaches later is not on their way.
     */
    private int along(Cell here, IceBoard next) {
        int run = path.indexOf(here);
        if (run < 2) return run;
        var from = path.getFirst();
        if (Math.abs(here.x() - from.x()) + Math.abs(here.z() - from.z()) != run) return -1;
        var way = path.subList(0, run);
        for (int i = 0; i < next.tiles().size(); i++) {
            var c = new Cell(i % next.n(), i / next.n());
            if (fresh(c, next) && !way.contains(c) && !c.equals(here)) return -1;
        }
        return run;
    }

    /** Whether the ice shows a way that is not the one we took for granted. */
    private boolean elsewhere(IceBoard next) {
        for (int i = 0; i < next.tiles().size(); i++) {
            var c = new Cell(i % next.n(), i / next.n());
            if (fresh(c, next) && !path.contains(c)) return true;
        }
        return false;
    }

    /** Walked on since the last read, without a step of the player there that we know of. */
    private boolean fresh(Cell c, IceBoard next) {
        return next.tile(c) == Tile.WALKED && board.tile(c) == Tile.FREE && !footsteps.contains(c);
    }

    private void cancelWarning() {
        if (warning != null) warning.close();
        warning = null;
    }

    private boolean valid(Cell from) {
        if (path.isEmpty() || !path.getFirst().equals(from) || !path.getLast().equals(board.exit())
                || board.tile(from) == Tile.BLOCKED || path.size() != remaining + (standing == null ? 0 : 1)) {
            return false;
        }
        for (int i = 1; i < path.size(); i++) {
            var c = path.get(i);
            if (board.tile(c) != Tile.FREE || footsteps.contains(c)) return false;
        }
        return true;
    }

    private void redraw() {
        if (board == null) return;
        if (settings.get(HUD)) {
            String hint = remaining + (remaining == 1 ? " block left" : " blocks left");
            // One reason at most, what to do first: the card has one short line.
            if (status.equals("no_route")) hint += " · step off the ice to restart";
            else if (limited) hint += " · no way found in time";
            else if (!board.obstaclesRead()) hint += " · room not fully seen";
            Tone tone = switch (status) {
                case "route" -> Tone.ACCENT;
                case "off_route", "no_route" -> Tone.WARNING;
                case "done" -> Tone.SUCCESS;
                default -> Tone.NEUTRAL;
            };
            card.set(new Card(board.number(), hint, switch (status) {
                case "no_route" -> "No way left: step off to reset";
                case "off_route" -> "New route · " + hint;
                case "done" -> "Done";
                default -> "";
            }, tone));
        } else {
            card.clear();
        }
        if (!settings.get(ROUTE) || path.size() < 2) {
            marks.clear();
            return;
        }
        int ahead = settings.get(AHEAD).intValue();
        boolean preview = standing == null;
        int count = preview ? 2 : settings.get(FULL_ROUTE) ? path.size() : Math.min(ahead + 1, path.size());
        var points = path.subList(0, count).stream().map(board::centre).toList();
        var turns = new ArrayList<Vec3>();
        if (settings.get(TURN_MARKS) && !preview) {
            for (int i = 1; i + 1 < path.size() && i < count && turns.size() < 3; i++) {
                var before = path.get(i - 1);
                var after = path.get(i + 1);
                if (before.x() != after.x() && before.z() != after.z()) turns.add(points.get(i));
            }
        }
        marks.update(new IceMarks.View(points, ahead, turns, ColorCode.of(settings.get(COLOR_ROUTE), COLOR_ROUTE),
                ColorCode.of(settings.get(COLOR_NEXT), COLOR_NEXT), board.obstaclesRead(), board.centre(board.entry()), preview));
    }
}
