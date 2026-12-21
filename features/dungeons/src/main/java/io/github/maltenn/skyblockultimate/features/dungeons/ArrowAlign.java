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

@RegisterFeature(id = "dungeons.arrow_align", islands = {"dungeon"})
public final class ArrowAlign implements Feature {
    private static final String ID = "dungeons.arrow_align";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> SHOW_DONE = Setting.toggle(ID + ".show_done", false);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");
    public static final Setting<String> COLOR_NEXT = Setting.text(ID + ".color_next", "");
    public static final Setting<String> COLOR_UNSURE = Setting.text(ID + ".color_unsure", "");

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.arrow_state", String.class);
    public static final ValueKey<Long> CLICKS_LEFT = ValueKey.of("dungeon.arrow_clicks_left", Long.class);
    public static final ValueKey<Long> FRAMES_LEFT = ValueKey.of("dungeon.arrow_frames_left", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("dungeon.arrow_exact", Boolean.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.arrow_card", Card.class);

    record Card(String count, String hint, String label, Tone tone) {
        Element render() {
            return Ui.card(Ui.header("Arrow Align", Ui.value(count, Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(label, tone)));
        }
    }

    private final RunClock run = new RunClock();
    private Mobs mobs;
    private Settings settings;
    private InstantSource time;
    private Triggers triggers;
    private ArrowMarks marks;
    private Subscription watch, demand;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> clicksLeft, framesLeft;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Card> card;
    private Card shown;
    private ArrowMemory memory;
    private ArrowBoard board;
    private String layout;
    private ArrowSolver.Result solution;
    private boolean ended, announced;
    private long foundAt, observed;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        time = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        marks = new ArrowMarks(context);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        clicksLeft = context.own(values.publish(CLICKS_LEFT));
        framesLeft = context.own(values.publish(FRAMES_LEFT));
        exact = context.own(values.publish(EXACT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.score", 80).name("Arrow Align")
                .placement(Placement.below(Id.of("dungeons.simon_says"), 4)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, v.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card("12 clicks", "5 frames left", "Solved", Tone.ACCENT)).build()));
        context.own(this::release);
        memory = new ArrowMemory(settings.get(LEARNED));
        context.own(settings.onChange(LEARNED, text -> {
            memory = new ArrowMemory(text);
            solution = board == null ? null : memory.solve(board);
            redraw(false);
        }));
        for (var setting : List.of(HUD, MARKS, SHOW_DONE, COLOR_NEXT, COLOR_UNSURE)) {
            context.own(settings.onChange(setting, ignored -> redraw(false)));
        }
        run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        context.on(SidebarChanged.class, event -> {
            if (run.update(DungeonText.lines(event.sidebar()))) reset(false);
        });
        context.on(ProfileChanged.class, ignored -> reset(false));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> reset(false)));
        context.own(chat.on(context.featureId(), SplitCues.STORM.cue(), match -> arm()));
        context.own(chat.on(context.featureId(), SimonPatterns.PROGRESS, match -> {
            arm();
            if ("completed a device".equals(match.group("kind"))) learn();
        }));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), match -> reset(true)));
        context.on(MobsUpdated.class, ignored -> poll());
    }

    private void arm() {
        if (ended || watch != null || !("F7".equals(run.floor()) || "M7".equals(run.floor()))) return;
        demand = mobs.need();
        watch = mobs.watchFrames(ArrowBoard.IDS);
        redraw(false);
    }

    private void release() {
        if (watch != null) watch.close();
        if (demand != null) demand.close();
        watch = demand = null;
        board = null;
        layout = null;
        solution = null;
    }

    private void reset(boolean finished) {
        ended = finished;
        if (watch == null) return;
        release();
        marks.clear();
        state.clear();
        clicksLeft.clear();
        framesLeft.clear();
        exact.clear();
        show(null);
    }

    private void poll() {
        if (watch == null) return;
        if (!mobs.framedItemsAvailable()) {
            redraw(false);
            return;
        }
        var previous = board;
        board = ArrowBoard.read(mobs.framedItems(), mobs.player()).orElse(null);
        boolean found = board != null && !board.layout().equals(layout);
        if (found) {
            layout = board.layout();
            foundAt = time.millis();
            observed = 0;
            announced = false;
        } else if (board != null && previous != null) {
            board.arrows().forEach((i, frame) -> {
                var before = previous.arrows().get(i);
                if (before.id() == frame.id()) observed += (frame.rotation() - before.rotation() + 8) % 8;
            });
        }
        if (board != null && (found || solution == null)) solution = memory.solve(board);
        redraw(found);
    }

    private void learn() {
        if (board == null || !mobs.framedItemsAvailable() || !settings.get(LEARN)
                || solution.targets().isEmpty()) return;
        for (var entry : solution.targets().entrySet()) {
            var targets = entry.getValue();
            if (targets.size() == 1 && !targets.contains(board.arrows().get(entry.getKey()).rotation())) return;
        }
        if (memory.remember(board)) {
            settings.set(LEARNED, memory.text());
            triggers.fire(Id.of("dungeon.arrow_learned"), Map.of("layout", layout));
        }
    }

    private void redraw(boolean found) {
        if (watch == null) return;
        boolean available = mobs.framedItemsAvailable();
        if (!available || board == null || solution.targets().isEmpty()) {
            state.set(!available ? "unavailable" : board == null ? "waiting" : "no_solution");
            clicksLeft.clear();
            framesLeft.clear();
            exact.set(false);
            marks.clear();
            show(board == null ? null : !available
                    ? new Card("—", "Frames not readable", "Unavailable", Tone.DANGER)
                    : new Card("—", "No match: turn by hand", "No match", Tone.DANGER));
            if (found) fireFound(0);
            return;
        }

        long clicks = 0, left = 0, unsure = 0;
        for (var entry : board.arrows().entrySet()) {
            int i = entry.getKey();
            int count = solution.clicks(i, entry.getValue().rotation());
            clicks += count;
            if (count > 0) left++;
            if (solution.targets().get(i).size() > 1) unsure++;
        }
        boolean done = left == 0;
        state.set(done ? "done" : solution.exact() ? "solved" : "unsure");
        clicksLeft.set(clicks);
        framesLeft.set(left);
        exact.set(solution.exact());
        if (done || !settings.get(MARKS)) marks.clear();
        else marks.update(new ArrowMarks.View(board, solution, settings.get(SHOW_DONE),
                color(settings.get(COLOR_NEXT), 0xFF9ECE6A), color(settings.get(COLOR_UNSURE), 0xFFE0AF68)));
        String count = clicks + " clicks";
        if (done) show(new Card(count, "0 frames left", "Done", Tone.SUCCESS));
        else if (solution.exact()) show(new Card(count, frames(left) + " left", "Solved", Tone.ACCENT));
        else show(new Card(count, frames(unsure) + " unsure", "Unsure", Tone.WARNING));
        if (found) fireFound(clicks);
        if (done && !announced) {
            announced = true;
            triggers.fire(Id.of("dungeon.arrow_done"), Map.of("seconds", Math.max(0, time.millis() - foundAt) / 1000,
                    "clicks", observed));
        }
    }

    private void fireFound(long clicks) {
        triggers.fire(Id.of("dungeon.arrow_found"), Map.of("frames", (long) board.arrows().size(),
                "clicks", clicks, "exact", solution.exact()));
    }

    private static String frames(long n) {
        return n + (n == 1 ? " frame" : " frames");
    }

    private void show(Card next) {
        if (!settings.get(HUD)) next = null;
        if (Objects.equals(shown, next)) return;
        shown = next;
        if (next == null) card.clear();
        else card.set(next);
    }

    private static int color(String text, int fallback) {
        if (text.length() != 6 && text.length() != 8) return fallback;
        try {
            return HexFormat.fromHexDigits(text) | (text.length() == 6 ? 0xFF000000 : 0);
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }
}
