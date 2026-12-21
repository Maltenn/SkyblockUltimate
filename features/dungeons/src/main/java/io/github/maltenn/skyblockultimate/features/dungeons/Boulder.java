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
    private TabList previous;
    private boolean finished;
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
        name = expression(BoulderPatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        marks = new BoulderMarks(context);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        next = context.own(values.publish(NEXT));
        exact = context.own(values.publish(EXACT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.boulder").takesTurns("dungeons.score", 50).name("Boulder")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(Boulder::content)
                .preview(CARD, new Card(2, 5, "Press 3: left", "plan", Tone.ACCENT)).build()));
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
        var blocks = mobs.blocks().stream().filter(b -> b.holder() == BlockSeen.Holder.PLACED
                && BoulderScan.IDS.contains(b.block())).toList();
        long hash = Objects.hash(Math.floor(player.x()), Math.floor(player.y()), Math.floor(player.z()));
        // Nearest-first order changes as the player moves within one block.
        for (var b : blocks) {
            Vec3 pos = b.position();
            long key = ((long) pos.x() << 38) ^ (((long) pos.z() & 0x3ffffff) << 12)
                    ^ ((long) pos.y() & 0xfff) ^ b.block().hashCode();
            key = (key ^ (key >>> 33)) * 0xff51afd7ed558ccdL;
            hash += key ^ (key >>> 33);
        }
        if (signature != null && signature == hash) return;
        signature = hash;
        var read = BoulderScan.read(blocks, player, memory);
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

    private void update(BoulderBoard current) {
        boolean changed = !current.equals(board);
        boolean off = false;
        if (changed) {
            cancel();
            if (board == null) started = time.millis();
            boolean sameFrame = board != null && board.with(current.boxes()).equals(current);
            if (sameFrame && !plan.presses().isEmpty()
                    && plan.presses().getFirst().apply(board.boxes()) == current.boxes()) {
                plan = plan.advance();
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
                color(settings.get(COLOR_NEXT), 0xFF9ECE6A), color(settings.get(COLOR_LATER), 0xFF7AA2F7));
    }

    private Card view() {
        String hint = switch (status) {
            case "plan" -> pending == null ? "Press " + (done + 1) + ": " + direction()
                    : "Pressed, waiting for the box to move";
            case "open" -> "Path open: walk to the chest";
            case "no_route" -> "No solution from here";
            case "unreadable" -> "Board not readable";
            default -> "Move closer";
        };
        boolean tentative = board != null && !board.exact() && !status.equals("reading");
        Tone tone = switch (status) {
            case "no_route", "unreadable" -> Tone.DANGER;
            case "plan" -> tentative ? Tone.WARNING : Tone.ACCENT;
            case "open" -> tentative ? Tone.WARNING : Tone.SUCCESS;
            default -> Tone.WARNING;
        };
        return new Card(done, Math.max(0, initial), hint, tentative ? "tentative" : status.replace('_', ' '), tone);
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
