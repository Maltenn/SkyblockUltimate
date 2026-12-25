package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.boulder", islands = {"dungeon"})
public final class Boulder implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.boulder.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.boulder.marks", true);
    public static final Setting<Boolean> PATH = Setting.toggle("dungeons.boulder.path", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber("dungeons.boulder.ahead", 2, 1, 10);
    public static final Setting<String> COLOR_NEXT = Setting.text("dungeons.boulder.color_next", "");
    public static final Setting<String> COLOR_LATER = Setting.text("dungeons.boulder.color_later", "");

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.boulder_state", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.boulder_presses_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.boulder_presses_total", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("dungeon.boulder_next", String.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("dungeon.boulder_exact", Boolean.class);
    private static final int SKY = 250;
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.boulder_card", Card.class);

    private record Card(int done, int total, String hint, String chip, Tone tone) {
        Element render() {
            return Ui.card(Ui.header("Boulder", Ui.value(done + "/" + total + " presses", Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(chip, tone)));
        }
    }

    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private BoulderMarks marks;
    private Pattern name;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private ValuePublisher<String> next;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Card> card;
    private Card shown;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private boolean finished;
    private PuzzleRoom room;
    private BoulderBoard known;
    private GroundBlocks blocks;
    /** One layer far above the rooms, just to tell which chunks are loaded. */
    private GroundBlocks.Ground chunks = GroundBlocks.Ground.NONE;
    private BoulderScan.Point chunk;
    private Subscription need;
    private Subscription watch;
    private Subscription pending;
    private long started;
    private int done;
    private int initial = -1;
    private String status;
    private BoulderScan.Memory memory = BoulderScan.Memory.EMPTY;
    private BoulderBoard board;
    private BoulderSolver.Result plan;
    private List<Vec3> buttons = List.of();
    private Long signature;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        name = PuzzleSupport.compiled(game, BoulderPatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        blocks = context.service(GroundBlocks.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        marks = new BoulderMarks(context);
        room = new PuzzleRoom(context, () -> {
            if (room.frame() == null) return;
            known = BoulderBoard.in(room.frame());
            signature = null;
        }, "Boulder");
        if (room.frame() != null) known = BoulderBoard.in(room.frame());
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        next = context.own(values.publish(NEXT));
        exact = context.own(values.publish(EXACT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.boulder").takesTurns("dungeons.score", 50).name("Boulder puzzle")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(Boulder::content)
                .preview(CARD, new Card(2, 5, "Button 3: push left", "Way found", Tone.ACCENT)).build()));
        context.own(this::release);
        for (var setting : List.of(HUD, MARKS, PATH, AHEAD, COLOR_NEXT, COLOR_LATER)) {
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
                room.forget();
                known = null;
            }
        });
        context.on(TabWidgetChanged.class, e -> refresh());
        context.scheduler().every(5, this::refresh);
        context.on(MobsUpdated.class, e -> scan());
        context.on(BlockUsed.class, e -> {
            if (need == null || !"plan".equals(status) || !BoulderScan.BUTTON.equals(e.block())) return;
            cancel();
            pending = context.scheduler().after(40, () -> {
                pending = null;
                redraw();
            });
            redraw();
        });
        refresh();
    }

    /** Its lines for the one dungeon card. */
    static Element part(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    static Element content(ValueReader values) {
        return DungeonCard.alone(values, Boulder::part);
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
        for (String statusLine : puzzleRows.read(tab, DungeonText.PUZZLE.compiled(), name)) {
            switch (statusLine) {
                case "✦" -> {
                    if (need != null) return;
                    need = mobs.need();
                    watch = mobs.watchBlocks(BoulderScan.IDS, BoulderScan.HORIZONTAL, BoulderScan.VERTICAL);
                    state.set(status = "waiting");
                    redraw();
                }
                case "✔" -> {
                    boolean active = need != null;
                    long elapsed = board == null ? 0 : seconds();
                    long presses = done;
                    reset();
                    state.set(status = "done");
                    if (active) fire("done", Map.of("seconds", elapsed, "presses", presses));
                }
                default -> reset();
            }
            return;
        }
        if (status != null) reset();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("dungeon.boulder_" + suffix), fields);
    }

    private long seconds() {
        return Math.max(0, time.millis() - started) / 1000;
    }

    private void cancel() {
        if (pending != null) pending.close();
        pending = null;
    }

    private void release() {
        cancel();
        chunks.close();
        chunks = GroundBlocks.Ground.NONE;
        chunk = null;
        if (need != null) {
            watch.close();
            need.close();
            need = null;
        }
    }

    private void reset() {
        previous = game.tabList();
        release();
        memory = BoulderScan.Memory.EMPTY;
        signature = null;
        board = null;
        plan = null;
        status = null;
        done = 0;
        initial = -1;
        buttons = List.of();
        state.clear();
        total.clear();
        clearGuidance();
        redraw();
    }

    private void clearGuidance() {
        left.clear();
        next.clear();
        exact.clear();
        marks.clear();
    }

    /** Chunks in reach of the scan that are not loaded, or null while that is being found out. */
    private Set<BoulderScan.Point> missing(Vec3 player) {
        if (!blocks.available()) return Set.of();
        var here = new BoulderScan.Point((int) Math.floor(player.x()) >> 4, (int) Math.floor(player.z()) >> 4);
        if (!here.equals(chunk)) {
            chunk = here;
            chunks.close();
            var min = new Vec3((here.x() - 2) * 16, SKY, (here.z() - 2) * 16);
            chunks = blocks.read(min, min.add(79, 0, 79));
        }
        if (!chunks.ready()) return null;
        var missing = new HashSet<BoulderScan.Point>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            var p = here.add(x, z);
            if (chunks.at(p.x() * 16, SKY, p.z() * 16) == GroundBlocks.UNKNOWN) missing.add(p);
        }
        return missing;
    }

    private void scan() {
        if (need == null) return;
        var player = mobs.player().orElse(null);
        if (!mobs.blocksAvailable() || player == null) {
            signature = null;
            clearGuidance();
            state.set(status = "unreadable");
            redraw();
            return;
        }
        var missing = missing(player);
        if (missing == null) return;
        long hash = Objects.hash(Math.floor(player.x()), Math.floor(player.y()), Math.floor(player.z()), missing);
        // Nearest-first order changes as the player moves within one block.
        for (var b : mobs.blocks()) {
            if (!ofRoom(b)) continue;
            Vec3 pos = b.position();
            long key = ((long) pos.x() << 38) ^ (((long) pos.z() & 0x3ffffff) << 12)
                    ^ ((long) pos.y() & 0xfff) ^ b.block().hashCode();
            key = (key ^ (key >>> 33)) * 0xff51afd7ed558ccdL;
            hash += key ^ (key >>> 33);
        }
        if (signature != null && signature == hash) return;
        signature = hash;
        var blocks = mobs.blocks().stream().filter(Boulder::ofRoom).toList();
        var read = BoulderScan.read(blocks, player, memory, known, missing);
        memory = read.memory();
        if (read.board().isEmpty()) {
            clearGuidance();
            state.set(status = read.status());
            redraw();
            return;
        }
        buttons = blocks.stream().filter(b -> BoulderScan.BUTTON.equals(b.block())).map(BlockSeen::position).toList();
        update(read.board().orElseThrow());
    }

    private static boolean ofRoom(BlockSeen b) {
        return b.holder() == BlockSeen.Holder.PLACED && BoulderScan.IDS.contains(b.block());
    }

    private void update(BoulderBoard current) {
        boolean changed = !current.equals(board);
        boolean off = false;
        if (changed) {
            cancel();
            if (board == null) started = time.millis();
            boolean sameFrame = board != null && board.with(current.boxes()).equals(current);
            var followed = sameFrame ? plan.follow(board, current) : null;
            if (followed != null) {
                plan = followed;
                done++;
            } else {
                off = sameFrame;
                if (off && Long.bitCount(board.boxes() ^ current.boxes()) == 2) done++;
                plan = BoulderSolver.solve(current);
            }
            board = current;
        }
        boolean opened = changed && plan.status() == BoulderSolver.Status.OPEN && !"open".equals(status);
        status = switch (plan.status()) {
            case OPEN -> "open";
            case PLAN -> "plan";
            case LIMIT -> "unreadable";
            case NO_ROUTE -> "no_route";
        };
        state.set(status);
        exact.set(board.exact());
        long remaining = plan.presses().size();
        boolean solved = status.equals("plan") || status.equals("open");
        boolean found = solved && initial < 0;
        if (found) {
            initial = (int) remaining;
            total.set(remaining);
        }
        if (solved) left.set(remaining);
        else left.clear();
        if (remaining == 0) next.clear();
        else {
            var p = plan.presses().getFirst();
            next.set("row " + (p.row() + 1) + " col " + (p.col() + 1) + " " + direction());
        }
        redraw();
        if (found) fire("found", Map.of("presses", remaining, "exact", board.exact()));
        if (off) fire("off_plan", Map.of("left", remaining));
        if (opened) fire("open", Map.of("seconds", seconds()));
    }

    private String direction() {
        return plan.presses().getFirst().push().name().toLowerCase(Locale.ROOT);
    }

    private void redraw() {
        Card view = need != null && settings.get(HUD) ? view() : null;
        if (!Objects.equals(view, shown)) {
            shown = view;
            if (view == null) card.clear();
            else card.set(view);
        }
        if (need == null || board == null || !settings.get(MARKS)
                || status.equals("reading") || status.equals("unreadable")) {
            marks.clear();
            return;
        }
        int count = Math.min(settings.get(AHEAD).intValue(), plan.presses().size());
        marks.draw(board, plan.presses().subList(0, count),
                status.equals("open") && settings.get(PATH) ? plan.path() : List.of(), buttons, done,
                PuzzleSupport.color(settings.get(COLOR_NEXT), 0xFF9ECE6A), PuzzleSupport.color(settings.get(COLOR_LATER), 0xFF7AA2F7));
    }

    private Card view() {
        String hint = switch (status) {
            case "plan" -> pending == null ? "Button " + (done + 1) + ": push " + direction()
                    : "Pressed, waiting for the box to move";
            case "open" -> "Way is open: walk to the chest";
            case "no_route" -> "No way through from here";
            case "unreadable" -> "Cannot read the boxes";
            default -> "Move closer";
        };
        boolean tentative = board != null && !board.exact() && !status.equals("reading");
        Tone tone = switch (status) {
            case "no_route", "unreadable" -> Tone.DANGER;
            case "plan" -> tentative ? Tone.WARNING : Tone.ACCENT;
            case "open" -> tentative ? Tone.WARNING : Tone.SUCCESS;
            default -> Tone.WARNING;
        };
        return new Card(done, Math.max(0, initial), hint, tentative ? "Not sure" : switch (status) {
            case "plan" -> "Way found";
            case "open" -> "Open";
            case "no_route" -> "Stuck";
            case "unreadable" -> "No answer";
            default -> "Reading";
        }, tone);
    }
}
