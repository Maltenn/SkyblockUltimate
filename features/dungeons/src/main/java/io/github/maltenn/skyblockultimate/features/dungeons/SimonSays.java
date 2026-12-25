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
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.simon_says", islands = {"dungeon"})
public final class SimonSays implements Feature {
    private static final String ID = "dungeons.simon_says";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber(ID + ".ahead", 2, 1, 5);
    public static final Setting<Boolean> NUMBERS = Setting.toggle(ID + ".numbers", true);
    public static final Setting<Boolean> FILL = Setting.toggle(ID + ".fill", true);
    public static final Setting<Boolean> ALERT_WRONG = Setting.toggle(ID + ".alert_wrong", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<String> COLOR_NEXT = Setting.text(ID + ".color_next", "");
    public static final Setting<String> COLOR_LATER = Setting.text(ID + ".color_later", "");

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.simon_state", String.class);
    public static final ValueKey<Long> STAGE = ValueKey.of("dungeon.simon_stage", Long.class);
    public static final ValueKey<Long> PROGRESS = ValueKey.of("dungeon.simon_progress", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.simon_left", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("dungeon.simon_next", String.class);
    public static final ValueKey<String> SEQUENCE = ValueKey.of("dungeon.simon_sequence", String.class);
    public static final ValueKey<String> TIMING = ValueKey.of("dungeon.simon_timing", String.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.simon_card", Card.class);

    record Card(String stage, String hint, String label, Tone tone) {
        Element render() {
            // One row: what to do and the buttons it is about.
            return Ui.card(Ui.header("Simon Says", Ui.value(stage)),
                    List.of(hint.isEmpty() || tone == Tone.SUCCESS ? Ui.value(label, tone) : Ui.row(label, hint, DungeonCard.plain(tone))));
        }
    }

    private static final String LIGHT = "minecraft:sea_lantern";
    private static final String BUTTON = "minecraft:stone_button";
    private static final String BASE = "minecraft:obsidian";
    private static final String AIR = "minecraft:air";
    private static final Set<String> IDS = Set.of(LIGHT, BUTTON);

    private final SimonBoard board = new SimonBoard();
    private final SimonSequence seq = new SimonSequence();
    private final RunClock run = new RunClock();
    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private Mobs mobs;
    private BlockChanges changes;
    private Subscription watch, demand, timer;
    private SimonPolling polling;
    private SimonMarks marks;
    private boolean ended;
    private ValuePublisher<String> state, next, sequence, timing;
    private ValuePublisher<Long> stage, progress, left;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        changes = context.service(BlockChanges.class);
        marks = new SimonMarks(context);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        next = context.own(values.publish(NEXT));
        sequence = context.own(values.publish(SEQUENCE));
        timing = context.own(values.publish(TIMING));
        stage = context.own(values.publish(STAGE));
        progress = context.own(values.publish(PROGRESS));
        left = context.own(values.publish(LEFT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.score", 80).name("Simon Says")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 270)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card("Stage 3/4", "B3 · A1 · D4", "Press 2/3", Tone.ACCENT)).build()));
        context.own(this::release);
        for (var setting : List.of(HUD, MARKS, AHEAD, NUMBERS, FILL, COLOR_NEXT, COLOR_LATER)) {
            context.own(settings.onChange(setting, ignored -> redraw()));
        }
        run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        context.on(SidebarChanged.class, event -> {
            boolean known = run.floor() != null;
            if (run.update(DungeonText.lines(event.sidebar())) && (known || !seven())) reset();
        });
        context.on(ProfileChanged.class, event -> reset());
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> reset()));
        context.own(chat.on(context.featureId(), SplitCues.STORM.cue(), match -> arm()));
        context.own(chat.on(context.featureId(), SimonPatterns.PROGRESS, match -> {
            if (seven()) arm();
            if (match.group("kind").equals("completed a device")) seq.deviceDone(time.millis());
        }));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), match -> finish()));
        context.on(BlockChanged.class, this::change);
        context.on(BlockUsed.class, this::use);
        context.on(MobsUpdated.class, ignored -> poll());
    }

    private boolean seven() {
        return "F7".equals(run.floor()) || "M7".equals(run.floor());
    }

    private void arm() {
        if (ended || watch != null || run.floor() != null && !seven()) return;
        if (changes.available()) watch = context.own(changes.watch(IDS));
        else fallback();
        timer = context.scheduler().every(5, this::tick);
        redraw();
    }

    private void fallback() {
        if (watch != null) watch.close();
        demand = mobs.need();
        watch = mobs.watchBlocks(IDS);
        polling = new SimonPolling(board, seq);
    }

    private void release() {
        if (timer != null) timer.close();
        if (watch != null) watch.close();
        if (demand != null) demand.close();
        timer = watch = demand = null;
        polling = null;
        board.reset();
        seq.reset(time.millis());
    }

    private void finish() {
        reset();
        ended = true;
    }

    private void reset() {
        ended = false;
        if (watch == null) return;
        release();
        marks.update(null);
        state.clear();
        stage.clear();
        progress.clear();
        left.clear();
        next.clear();
        sequence.clear();
        timing.clear();
        card.clear();
    }

    private void tick() {
        long now = time.millis();
        if (polling == null && !changes.available()) {
            fallback();
            redraw();
        }
        if (seq.state() == SimonSequence.State.DONE) {
            if (now - seq.doneAt() >= 30_000) finish();
            else if (now - seq.doneAt() >= 5000) card.clear();
        } else {
            boolean stopped = seq.stopped();
            seq.tick(now);
            if (seq.state() == SimonSequence.State.DONE) done(false);
            else if (stopped != seq.stopped()) redraw();
        }
    }

    private void change(BlockChanged event) {
        if (watch == null || polling != null) return;
        var pos = event.position();
        var before = seq.state();
        long now = event.atMillis();
        if (BASE.equals(event.from()) && LIGHT.equals(event.to())) {
            if (!board.flash(pos)) return;
            seq.lit(pos, now);
        } else if (LIGHT.equals(event.from()) && BASE.equals(event.to())) {
            if (!board.flash(pos)) return;
        } else if (AIR.equals(event.from()) && BUTTON.equals(event.to())) {
            if (!board.button(pos)) return;
            seq.buttonsBack(now);
        } else if (BUTTON.equals(event.from()) && AIR.equals(event.to()) && board.cellOf(pos).isPresent()) {
            seq.buttonsGone(now);
        } else return;
        observed(before != SimonSequence.State.INPUT && seq.state() == SimonSequence.State.INPUT);
    }

    private void poll() {
        if (polling == null) return;
        var lights = new HashSet<Vec3>();
        var buttons = new HashSet<Vec3>();
        for (var block : mobs.blocks()) {
            if (block.holder() != BlockSeen.Holder.PLACED) continue;
            if (LIGHT.equals(block.block())) lights.add(block.position());
            if (BUTTON.equals(block.block())) buttons.add(block.position());
        }
        observed(polling.update(lights, buttons, time.millis()));
    }

    private String mode() { return polling == null ? "event" : "polled"; }

    private void observed(boolean finalized) {
        redraw();
        if (finalized) {
            triggers.fire(Id.of("dungeon.simon_stage"), Map.of("stage", (long) seq.stage(),
                    "repaired", seq.repaired(), "uncertain", seq.uncertain(), "timing", mode()));
        }
    }

    private void use(BlockUsed event) {
        if (watch == null || !BUTTON.equals(event.block())) return;
        var hit = board.cellOf(event.position());
        if (hit.isEmpty()) {
            // Before the first flash nobody knows where the start button is.
            if (!board.known() || board.start(event.position())) {
                seq.started(event.atMillis());
                redraw();
            }
            return;
        }
        var expected = seq.next(0);
        if (expected.isEmpty()) return;
        seq.pressed(hit.get(), event.atMillis());
        if (seq.state() == SimonSequence.State.DONE) {
            done(true);
            return;
        }
        redraw();
        if (seq.offSequence()) {
            triggers.fire(Id.of("dungeon.simon_wrong"), Map.of("stage", (long) seq.stage(),
                    "expected", board.name(expected.get()), "pressed", board.name(hit.get())));
            if (settings.get(ALERT_WRONG)) {
                var alerts = context.service(Alerts.class);
                alerts.line("Simon Says: off sequence", 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        }
    }

    private void done(boolean own) {
        redraw();
        triggers.fire(Id.of("dungeon.simon_done"), Map.of("seconds", seq.seconds(),
                "stages", (long) seq.stage(), "by_you", own));
    }

    private void redraw() {
        if (watch == null) return;
        var cells = seq.sequence();
        var names = new ArrayList<String>();
        for (var cell : cells) {
            String name = board.name(cell);
            names.add(name.isEmpty() ? Integer.toString(names.size() + 1) : name);
        }
        state.set(seq.stopped() ? "stopped" : seq.state() == SimonSequence.State.IDLE ? "waiting" : seq.state().name().toLowerCase(Locale.ROOT));
        timing.set(mode());
        stage.set((long) seq.stage());
        progress.set((long) seq.progress());
        left.set(seq.state() == SimonSequence.State.DONE ? 0L : (long) seq.stage() - seq.progress());
        sequence.set(String.join(" ", names));
        if (seq.next(0).isPresent()) next.set(names.get(seq.progress()));
        else next.clear();
        boolean input = seq.state() == SimonSequence.State.INPUT;
        marks.update(input && settings.get(MARKS) ? new SimonMarks.View(cells, board.normal(), seq.progress(),
                settings.get(AHEAD), settings.get(NUMBERS), settings.get(FILL),
                PuzzleSupport.color(settings.get(COLOR_NEXT), 0xFF9ECE6A), PuzzleSupport.color(settings.get(COLOR_LATER), 0xFFE0AF68)) : null);
        boolean done = seq.state() == SimonSequence.State.DONE;
        if (!settings.get(HUD) || !board.known() || done && time.millis() - seq.doneAt() >= 5000) {
            card.clear();
            return;
        }
        String label = "Watch";
        Tone tone = Tone.NEUTRAL;
        if (done) {
            label = "Done";
            tone = Tone.SUCCESS;
        } else if (seq.stopped()) {
            label = "Stopped";
            tone = Tone.WARNING;
        } else if (input && seq.progress() == seq.stage()) {
            label = "Watch";
        } else if (seq.offSequence() || seq.uncertain()) {
            label = seq.offSequence() ? "Off sequence" : "Unsure";
            tone = Tone.WARNING;
        } else if (seq.repaired()) {
            label = "Repaired";
        } else if (input) {
            label = "Press " + (seq.progress() + 1) + "/" + seq.stage();
            tone = Tone.ACCENT;
        }
        card.set(new Card((polling == null ? "" : "~") + "Stage " + (seq.stopped() ? 0 : seq.stage()) + "/" + Math.max(SimonSequence.LAST, seq.stage()),
                String.join(" · ", names), label, tone));
    }
}
