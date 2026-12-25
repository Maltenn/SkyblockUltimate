package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Observes the wall and shows the reply. All resources belong to this dungeon activation. */
@RegisterFeature(id = "dungeons.tictactoe", islands = {"dungeon"})
public final class TicTacToe implements Feature {
    public static final Setting<Boolean> LABEL = Setting.toggle("dungeons.tictactoe.label", true);
    public static final Setting<Boolean> ALTERNATIVES = Setting.toggle("dungeons.tictactoe.alternatives", false);
    public static final Setting<Boolean> THROUGH_WALLS = Setting.toggle("dungeons.tictactoe.through_walls", false);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.tictactoe_state", String.class);
    public static final ValueKey<String> MOVE = ValueKey.of("dungeon.tictactoe_move", String.class);
    public static final ValueKey<String> OUTCOME = ValueKey.of("dungeon.tictactoe_outcome", String.class);

    private final RunClock clock = new RunClock();
    private final Map<Vec3, String> pictures = new HashMap<>();
    private final Set<Map<Vec3, Cell>> announced = new HashSet<>();
    private SkyblockState game;
    private Mobs mobs;
    private Subscription watching;
    private final PuzzleEnd end = new PuzzleEnd();
    private TicTacToeMarks marks;
    private Triggers triggers;
    private ValuePublisher<String> state;
    private ValuePublisher<String> move;
    private ValuePublisher<String> outcome;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private TicTacToeBoard.Read visible;
    private List<Cell> solved = List.of();
    private TicTacToeSolver.Answer answer;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        mobs = context.service(Mobs.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        move = context.own(values.publish(MOVE));
        outcome = context.own(values.publish(OUTCOME));
        var settings = context.service(Settings.class);
        marks = new TicTacToeMarks(context, settings);
        for (var setting : List.of(LABEL, ALTERNATIVES, THROUGH_WALLS)) {
            context.own(settings.onChange(setting, enabled -> {
                if (visible != null) {
                    marks.update(visible, answer);
                }
            }));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.PUZZLE_FAIL, match -> {
            if (CluePatterns.LOST.compiled().matcher(match.group("rest")).matches()) {
                finish();
            }
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.OPEN, match -> {
            if ("E".equals(clock.floor())) {
                finishRun();
            }
        }));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, change -> {
            boolean hadFloor = clock.floor() != null;
            if (clock.update(DungeonText.lines(change.sidebar())) && hadFloor) {
                finish();
                previous = game.tabList();
                // Release the old run's scan immediately. Resume after the sidebar transition.
                end.clear();
            }
        });
        context.on(TabWidgetChanged.class, change -> tab());
        context.on(MobsUpdated.class, change -> scan());
        context.own(this::release);
        // Puzzle lines may change outside a named tab widget.
        context.scheduler().every(5, this::refresh);
        refresh();
    }

    private void refresh() {
        if (end.reopened(game.tabList(), puzzleRows, CluePatterns.TIC.compiled())) previous = null;
        if (!end.over() && watching == null) {
            watching = mobs.need();
        }
        tab();
    }

    private void tab() {
        var current = game.tabList();
        if (watching == null || previous == current) {
            return;
        }
        previous = current;
        for (String statusLine : puzzleRows.read(current, DungeonText.PUZZLE.compiled(), CluePatterns.TIC.compiled())) {
            if (!statusLine.equals("✦")) {
                finish();
                end.shown();
                return;
            }
        }
    }

    private void scan() {
        tab();
        if (watching != null) {
            TicTacToeBoard.read(mobs.mapFrames(), mobs.buttons(), mobs.player(), pictures)
                    .ifPresentOrElse(this::show, this::clear);
        }
    }

    private void show(TicTacToeBoard.Read board) {
        board.ai().ifPresent(ai -> pictures.put(board.center(), ai));
        var cells = board.cells();
        if (cells.isEmpty()) {
            clear();
            state.set(board.turn().name().toLowerCase(Locale.ROOT));
            return;
        }
        if (!cells.equals(solved)) {
            solved = cells;
            answer = board.turn() == TicTacToeBoard.Turn.YOUR_MOVE ? TicTacToeSolver.solve(cells)
                    : TicTacToeSolver.solve(cells, Cell.THEIRS);
        }
        String result = answer.outcome().name().toLowerCase(Locale.ROOT);
        outcome.set(result);
        if (answer.best().isEmpty()) {
            visible = null;
            marks.clear();
            move.clear();
            state.set(switch (TicTacToeSolver.winner(cells)) {
                case MINE -> "won";
                case THEIRS -> "lost";
                case EMPTY -> TicTacToeSolver.full(cells) ? "draw" : "waiting";
            });
            return;
        }
        String name = board.name(answer.best().getFirst());
        state.set("your_move");
        move.set(name);
        marks.update(board, answer);
        if (!board.equals(visible)) {
            visible = board;
            // A temporary missing frame or walking behind the wall is not a new turn.
            Map<Vec3, Cell> position = new HashMap<>();
            for (int i = 0; i < 9; i++) {
                position.put(board.blocks().get(i), cells.get(i));
            }
            if (announced.add(position)) {
                triggers.fire(Id.of("dungeon.tictactoe_your_move"), Map.of("move", name, "outcome", result));
            }
        }
    }

    private void clear() {
        visible = null;
        marks.clear();
        state.clear();
        move.clear();
        outcome.clear();
    }

    private void release() {
        if (watching != null) {
            watching.close();
            watching = null;
        }
    }

    private void finishRun() {
        finish();
        end.run();
    }

    private void finish() {
        end.puzzle();
        release();
        clear();
        pictures.clear();
        announced.clear();
        solved = List.of();
    }
}
