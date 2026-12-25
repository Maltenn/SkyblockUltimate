package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

@RegisterFeature(id = "dungeons.terminal_lights", islands = {"dungeon"})
public final class TerminalLights implements Feature {
    public static final Setting<Boolean> SHOW_COUNT = Setting.toggle("dungeons.terminal_lights.show_count", false);
    public static final Setting<Boolean> LEARN_RULE = Setting.toggle("dungeons.terminal_lights.learn_rule", true);
    public static final Setting<Boolean> DIM_DONE = Setting.toggle("dungeons.terminal_lights.dim_done", true);
    public static final Setting<Boolean> INSTANT = Setting.toggle("dungeons.terminal_lights.instant", true).more();
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_lights.floor7_only", true);
    public static final ValueKey<String> RULE = ValueKey.of("dungeon.terminal_lights_rule", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_lights_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.terminal_lights_total", Long.class);

    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private SkyblockState game;
    private ValuePublisher<String> rule;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private TermView view;
    /** The board as the server last had it, for learning what a click does. */
    private PaneBoard.Board seen;
    private PaneBoard.Board board;
    private PaneRule learned = PaneRule.SINGLE;
    private PaneRule solvedRule;
    private boolean told;
    private Set<Integer> answer = Set.of();
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private long start;
    private int lastLit;
    private boolean opened;
    private boolean cleared;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        values = context.service(Values.class);
        rule = context.own(values.publish(RULE));
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        context.own((Subscription) this::removeOverlay);
        context.own(values.observe(Comfort.SAFE_COLORS, ignored -> refresh()));
        context.own(settings.onChange(LEARN_RULE, ignored -> refresh()));
        context.own(settings.onChange(SHOW_COUNT, ignored -> refresh()));
        context.own(settings.onChange(DIM_DONE, ignored -> refresh()));
        context.own(settings.onChange(FLOOR7_ONLY, ignored -> refresh()));
        view = new TermView(context, TermKind.PANES, INSTANT, this::update, this::refresh);
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().filter(PaneBoard::matches).isPresent() && allowed() != (board != null)) {
                update(false);
            }
        });
        update(true);
    }

    private void refresh() {
        // Invalidate decorations cached against the unchanged menu.
        removeOverlay();
        update(false);
    }

    private void update(boolean newMenu) {
        if (newMenu) {
            start = clock.millis();
            opened = false;
            cleared = false;
            lastLit = 0;
            board = null;
            seen = null;
        }
        boolean learn = settings.get(LEARN_RULE);
        boolean discovered = learn && learn();
        PaneRule active = learn ? learned : PaneRule.SINGLE;
        view.sure(active == PaneRule.SINGLE);
        var previous = board;
        board = view.menu().flatMap(PaneBoard::read).orElse(null);
        if (board == null || !allowed()) {
            board = null;
            removeOverlay();
            marks.clear();
            rule.clear();
            left.clear();
            total.clear();
            return;
        }

        if (active != solvedRule || !board.equals(previous)) {
            solvedRule = active;
            answer = PaneSolver.solve(board, active)
                    .orElseGet(() -> PaneSolver.solve(board, PaneRule.SINGLE).orElseThrow());
        }
        prepareMarks();
        if (overlay == null) overlay = overlays.addMenuSlots(owner, this::decorate);

        boolean settled = view.settled();
        int before = lastLit;
        if (settled) lastLit = board.lit();
        long count = board.total();
        long remaining = answer.size();
        String name = active == PaneRule.CROSS ? "cross" : "single";
        rule.set(name);
        left.set(remaining);
        total.set(count);
        if (discovered && !told) {
            told = true;
            triggers.fire(Id.of("dungeon.terminal_rule_learned"), Map.of("terminal", "lights", "rule", name));
        }
        if (!opened && view.complete()) {
            opened = true;
            triggers.fire(Id.of("dungeon.terminal_opened"),
                    Map.of("terminal", "lights", "left", remaining, "total", count, "rule", name));
        }
        if (settled && before > 0 && lastLit == 0) {
            triggers.fire(Id.of("dungeon.terminal_reset"), Map.of("terminal", "lights", "done_before", (long) before));
        }
        if (settled && !cleared && board.unlit() == 0) {
            cleared = true;
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", "lights",
                    "total", count, "seconds", Math.max(0, clock.millis() - start) / 1000.0));
        }
    }

    /** True when a cross was seen for the first time. Several clicks answered at once can look like one. */
    private boolean learn() {
        var now = game.menu().flatMap(PaneBoard::read).orElse(null);
        if (now == null || now.equals(seen)) return false;
        var before = seen;
        seen = now;
        if (before == null || view.takeClicks() > 1 || !allowed()) return false;
        var rule = RuleWatch.evidence(before, now).orElse(learned);
        boolean discovered = rule == PaneRule.CROSS && learned == PaneRule.SINGLE;
        learned = rule;
        return discovered;
    }

    private void prepareMarks() {
        marks.clear();
        boolean count = settings.get(SHOW_COUNT);
        boolean dim = settings.get(DIM_DONE);
        boolean words = Comfort.safeColors(values);
        for (var cell : board.cells()) {
            if (answer.contains(cell.slot())) {
                marks.put(cell.slot(), count
                        ? new SlotDecoration(Optional.of(Integer.toString(answer.size())), 0xffffff,
                                OptionalInt.of(0x403adf86))
                        : TerminalMark.of(0x403adf86, TerminalMark.CLICK, words));
                count = false;
            } else if (dim && cell.lit()) {
                marks.put(cell.slot(), TerminalMark.of(0x90000000, TerminalMark.DONE, words));
            }
        }
    }

    private void removeOverlay() {
        if (overlay != null) {
            overlay.close();
            overlay = null;
        }
    }

    private boolean allowed() {
        return !settings.get(FLOOR7_ONLY) || DungeonText.floor(DungeonText.lines(game.sidebar()))
                .map(floor -> floor.equals("F7") || floor.equals("M7")).orElse(true);
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (board == null || !menu.equals(game.menu().orElse(null))) return Optional.empty();
        return Optional.ofNullable(marks.get(item.slot()));
    }
}
