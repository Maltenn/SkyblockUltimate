package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

import io.github.maltenn.skyblockultimate.features.dungeons.PuzzleEntry.State;

@RegisterFeature(id = "dungeons.puzzle_status", islands = {"dungeon"})
public final class PuzzleStatus implements Feature {
    private static final String ID = "dungeons.puzzle_status";
    public static final Setting<Boolean> DRAFT = Setting.toggle(ID + ".draft", true);
    public static final ValueKey<Long> DRAFTS = ValueKey.of("dungeon.drafts_owned", Long.class);
    private static final String ITEM = "Architect's First Draft";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> WHO = Setting.toggle(ID + ".who", true);
    public static final Setting<Boolean> HIDE_DONE = Setting.toggle(ID + ".hide_done", false);
    public static final Setting<Boolean> BEFORE_RUN = Setting.toggle(ID + ".before_run", true);

    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.puzzles_total", Long.class);
    public static final ValueKey<Long> OPEN = ValueKey.of("dungeon.puzzles_open", Long.class);
    public static final ValueKey<Long> SOLVED = ValueKey.of("dungeon.puzzles_solved", Long.class);
    public static final ValueKey<Long> FAILED = ValueKey.of("dungeon.puzzles_failed", Long.class);
    public static final ValueKey<String> NAMES = ValueKey.of("dungeon.puzzles_open_names", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.puzzles_state", String.class);
    static final ValueKey<Element> CARD = ValueKey.of("dungeon.puzzles_card", Element.class);

    private final PuzzleLedger ledger = new PuzzleLedger();
    private final RunClock run = new RunClock();
    private TabList snapshot;
    private List<String> last = List.of();
    private boolean started;
    private boolean boss;
    private long carried = -1;
    private long expires = Long.MAX_VALUE;
    private PuzzleCard.View drawn;
    private Element drawing;
    private Alerts alerts;
    private OneVoice voice;
    private InventoryQuery inventory;
    private Values values;
    private InstantSource clock;
    private ValuePublisher<Long> drafts;
    private long nextHide = Long.MAX_VALUE;
    private SkyblockState game;
    private Settings settings;
    private Triggers triggers;
    private ValuePublisher<Long> total, open, solved, failed;
    private ValuePublisher<String> names, state;
    private ValuePublisher<MapPuzzleLinks.Board> mapBoard;
    private ValuePublisher<Element> card;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        inventory = context.service(InventoryQuery.class);
        drafts = context.own(values.publish(DRAFTS));
        context.on(InventorySnapshot.class, snapshot -> {
            long count = 0;
            for (int slot = 0; slot < 36; slot++) {
                var item = snapshot.slots().get(slot);
                if (item != null && DungeonStock.DRAFT.equals(item.id())) count += item.count();
            }
            if (count != carried) {
                carried = count;
                stock();
            }
        });
        context.own(values.observe(SackStock.STOCK, ignored -> stock()));
        stock();
        mapBoard = context.own(values.publish(MapPuzzleLinks.BOARD));
        total = context.own(values.publish(TOTAL));
        open = context.own(values.publish(OPEN));
        solved = context.own(values.publish(SOLVED));
        failed = context.own(values.publish(FAILED));
        names = context.own(values.publish(NAMES));
        state = context.own(values.publish(STATE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Puzzle list")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 206)).show(Show.ALWAYS)
                .content(v -> v.get(CARD).orElse(Element.EMPTY)).preview(CARD, PuzzleCard.preview()).build()));
        context.own(ledger::reset);
        for (var setting : List.of(HUD, WHO, HIDE_DONE, BEFORE_RUN)) {
            context.own(settings.onChange(setting, ignored -> redraw()));
        }
        context.on(ProfileChanged.class, event -> {
            // The first profile line of a server comes after its tab list. That is no switch.
            if (event.previous().isEmpty()) return;
            reset();
            carried = -1;
            drafts.clear();
            expires = Long.MAX_VALUE;
        });
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().contains("Puzzles")) read();
        });
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, SplitCues.ENTRY, ignored -> boss = true));
        context.own(chat.on(owner, SplitCues.END, ignored -> boss = true));
        context.own(chat.on(owner, SplitCues.START, ignored -> boss = false));
        context.own(chat.on(owner, WeirdoPatterns.SOLVED, m ->
                result("Three Weirdos", State.SOLVED, m.group("player"), m.text())));
        context.own(chat.on(owner, PuzzlePatterns.TTT, m ->
                result("Tic Tac Toe", State.SOLVED, m.group("player"), m.text())));
        context.own(chat.on(owner, PuzzlePatterns.QUIZ_LOST, m ->
                result("Quiz", State.FAILED, m.group("player"), m.text())));
        context.own(chat.on(owner, PuzzlePatterns.LOST, m -> {
            String puzzle = WeirdoPatterns.FAILED.compiled().matcher(m.text()).matches()
                    ? "Three Weirdos" : PuzzleNaming.failure(m.group("what"));
            result(puzzle, State.FAILED, m.group("player"), m.text());
        }));
        sidebar(game.sidebar());
        read();
        context.scheduler().every(10, this::read);
    }

    private void sidebar(Sidebar sidebar) {
        var lines = DungeonText.lines(sidebar);
        boolean known = run.floor() != null;
        if (run.update(lines) && known) reset();
        if (!started && DungeonText.seconds(lines).isPresent()) {
            started = true;
            redraw();
        } else if (run.seconds() >= nextHide) redraw();
    }

    private void reset() {
        boss = false;
        ledger.reset();
        mapBoard.clear();
        started = false;
        nextHide = Long.MAX_VALUE;
        // A previous run's tab can still be visible until the next server refresh.
        snapshot = game.tabList();
        last = DungeonText.lines(snapshot);
        for (var publisher : List.of(total, open, solved, failed, names, state, card)) publisher.clear();
    }

    private void read() {
        if (expires != Long.MAX_VALUE && clock.millis() >= expires) stock();
        var tab = game.tabList();
        if (tab.equals(snapshot)) return;
        snapshot = tab;
        var lines = DungeonText.lines(tab);
        if (lines.equals(last)) return;
        last = lines;
        var count = PuzzleBoard.declared(lines);
        var rows = PuzzleBoard.read(lines);
        if (rows.isEmpty() && count.isEmpty() && ledger.read() == 0) return;
        mapBoard.set(new MapPuzzleLinks.Board(List.copyOf(rows)));
        publish(ledger.board(rows, count, run.seconds()), "");
    }

    private void result(String puzzle, State outcome, String player, String text) {
        if (puzzle.isEmpty()) lost("", player, text);
        else publish(ledger.chat(puzzle, outcome, player, run.seconds()), text);
    }

    private void lost(String puzzle, String player, String text) {
        triggers.fire(Id.of("dungeon.puzzle_lost"),
                Map.of("puzzle", puzzle, "player", player, "seconds", run.seconds(), "text", text));
        if (boss || puzzle.isEmpty() || puzzle.equals("???") || !settings.get(DRAFT)) return;
        boolean held = carried > 0 || (carried < 0 && inventory.contains(
                item -> DungeonStock.DRAFT.equals(item.id()) && item.count() > 0));
        long amount = stock();
        if (!held && amount <= 0) return;
        String where = held ? "inventory" : "sacks";
        alerts.chat(puzzle + " failed · " + ITEM + " in your " + where
                + (held ? "" : " (" + amount + ") · /gfs architect's first draft 1"));
        voice.tell(OneVoice.PUZZLE_FAILED);
        triggers.fire(Id.of("dungeons.draft_available"), Map.of("puzzle", puzzle, "player", player, "where", where));
    }

    private long stock() {
        expires = Long.MAX_VALUE;
        if (carried > 0) {
            drafts.set(carried);
            return carried;
        }
        var entry = DungeonStock.reading(values, DungeonStock.DRAFT, ITEM, clock.millis()).orElse(null);
        if (entry == null || (entry.amount() == 0 && carried < 0)) {
            drafts.clear();
            return -1;
        }
        expires = entry.readMillis() + DungeonStock.MAX_AGE + 1;
        drafts.set(entry.amount());
        return entry.amount();
    }

    private PuzzleCard.View view() {
        return new PuzzleCard.View(ledger.entries(), ledger.declared(), ledger.read(),
                settings.get(WHO), settings.get(HIDE_DONE), run.seconds());
    }

    private void publish(List<PuzzleEntry> changes, String text) {
        var view = view();
        total.set((long) view.entries().size());
        open.set(view.count(State.OPEN));
        solved.set(view.count(State.SOLVED));
        failed.set(view.count(State.FAILED));
        names.set(view.entries().stream().filter(e -> e.state() == State.OPEN)
                .map(PuzzleEntry::name).collect(Collectors.joining(", ")));
        state.set(view.status());
        redraw(view);
        for (var entry : changes) {
            if (entry.state() == State.FAILED) lost(entry.name(), entry.who(), text);
            else triggers.fire(Id.of("dungeon.puzzle_solved"), Map.of("puzzle", entry.name(),
                    "player", entry.who(), "seconds", run.seconds()));
        }
        if (ledger.takeCleared()) triggers.fire(Id.of("dungeon.puzzles_cleared"), Map.of("seconds", run.seconds()));
    }

    private void redraw() {
        redraw(view());
    }

    private void redraw(PuzzleCard.View view) {
        nextHide = Long.MAX_VALUE;
        if (view.entries().isEmpty() || !settings.get(HUD) || (!started && !settings.get(BEFORE_RUN))) {
            card.clear();
            return;
        }
        if (view.hideDone()) {
            for (var entry : view.entries()) {
                long deadline = entry.changedAt() + 30;
                if (entry.state() == State.SOLVED && deadline > run.seconds()) nextHide = Math.min(nextHide, deadline);
            }
        }
        // Only the hiding of solved rooms follows the clock.
        var still = view.hideDone() ? view : new PuzzleCard.View(view.entries(), view.declared(), view.read(),
                view.who(), false, 0);
        if (!still.equals(drawn)) {
            drawn = still;
            drawing = still.render();
        }
        card.set(drawing);
    }
}
