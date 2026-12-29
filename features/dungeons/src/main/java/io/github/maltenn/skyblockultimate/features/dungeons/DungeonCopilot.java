package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.DungeonCopilotPatterns;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.copilot", islands = {"dungeon"})
public final class DungeonCopilot implements Feature {
    private static final String ID = "dungeons.copilot";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    /** How the step is shown: a waypoint with a short ladder, a strip, an arrow, or a card. */
    public static final Setting<String> STYLE = Setting.choice(ID + ".style", CopilotView.WAYPOINT,
            CopilotView.WAYPOINT, CopilotView.STRIP, CopilotView.BLOCK, CopilotView.CARD);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", false);
    public static final Setting<Boolean> READY_UP = Setting.toggle(ID + ".ready_up", true);
    public static final Setting<Boolean> KEYS_AND_DOORS = Setting.toggle(ID + ".keys_and_doors", true);
    public static final Setting<Boolean> PUZZLES = Setting.toggle(ID + ".puzzles", true);
    public static final Setting<Boolean> BLOOD_EVERYONE = Setting.toggle(ID + ".blood_everyone", false).more();
    public static final Setting<Boolean> SCORE_CHECK = Setting.toggle(ID + ".score_check", true);
    public static final Setting<Long> TARGET_SCORE = Setting.wholeNumber(ID + ".target_score", 300, 250, 317).more();
    public static final Setting<Boolean> BOSS = Setting.toggle(ID + ".boss", true);
    public static final Setting<Boolean> CHESTS = Setting.toggle(ID + ".chests", true);
    public static final Setting<Boolean> DISTANCES = Setting.toggle(ID + ".distances", true).more();

    public static final ValueKey<String> STEP = ValueKey.of("dungeon.copilot_step", String.class);
    public static final ValueKey<String> TEXT = ValueKey.of("dungeon.copilot_text", String.class);
    static final ValueKey<Element> CARD = ValueKey.of("dungeons.copilot_card", Element.class);
    static final ValueKey<Element> AIM = ValueKey.of("dungeons.copilot_aim", Element.class);
    /** How long the words of a new step stay under the crosshair. */
    private static final long WORDS = 5_000;
    /** Degrees from the middle of the screen: gone past the first, back within the second. */
    private static final int OUT = 38, IN = 30;
    /** This close there is nothing left to point at. */
    private static final double THERE = 4;
    private static final int COLOR = 0xFF8F88FF;
    static final Id CHANGE = Id.of("dungeons.copilot_step");

    // Fresh feature instance on each activation. Keep only the last visible id per client session.
    private static final Map<Values, String> BASELINES = new WeakHashMap<>();
    /** What the chat said about this run. It waits out a disconnect, which makes the player a ghost. */
    private static final class Heard {
        private WayBack.Run run = WayBack.Run.NEW;
    }

    private static final KeptRun<Heard> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private Heard heard = new Heard();
    private InstantSource clock;
    private ValuePublisher<WayBack.Run> back;
    private final Set<String> ready = new HashSet<>();
    private boolean countdown, started, dirty = true;
    private String stage = "", blood = "", baseline;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> step, text;
    private ValuePublisher<Element> card;
    private CopilotSteady steady;
    private CopilotRules.Rule shown;
    private CopilotStep rendered;
    private String previous = "";
    private final CopilotTrail trail = new CopilotTrail();
    private PlayerPosition player;
    private WorldShapes.Handle marks;
    private List<Shape> marked = List.of();
    private ValuePublisher<Element> aim;
    private CopilotState state;
    private CopilotView view, ladder;
    private CopilotPlace place;
    private int sought;
    private String words = "", coming = "";
    private Shape.Label label;
    private Element under;
    private boolean away;
    private long wordsUntil;

    @Override
    public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        TeamReading.READING.join(context);
        ScoreReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        steady = new CopilotSteady(clock = context.service(InstantSource.class));
        RUN.open(context);
        back = context.own(values.publish(WayBack.Run.KEY));
        baseline = BASELINES.remove(values);
        step = context.own(values.publish(STEP));
        text = context.own(values.publish(TEXT));
        card = context.own(values.publish(CARD));
        aim = context.own(values.publish(AIM));
        player = context.service(PlayerPosition.class);
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(() -> {
            if (shown != null) BASELINES.put(values, shown.id());
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Next step in dungeons")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 8)).show(Show.WHEN_ACTIVE)
                .activity(STEP, TEXT, CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).orElse(Element.EMPTY))
                .preview(TEXT, sample(CopilotView.WAYPOINT).step().text()).preview(CARD, sample(CopilotView.WAYPOINT).top()).build()));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.copilot_aim").name("Way to the next step").settings(ID)
                // Below the crosshair and the bar that fills up after a hit.
                .placement(new Placement(Placement.Target.SCREEN, Anchor.CENTER, Anchor.TOP_CENTER, 0, 15, 1f)).show(Show.WHEN_ACTIVE)
                .activity(AIM).happening(v -> v.get(AIM).isPresent())
                .content(v -> v.get(AIM).orElse(Element.EMPTY)).preview(AIM, sample(CopilotView.WAYPOINT).aim()).build()));
        for (var key : CopilotState.INPUTS) context.own(values.observe(key, ignored -> dirty = true));
        for (var option : List.of(HUD, STYLE, READY_UP, KEYS_AND_DOORS, PUZZLES, BLOOD_EVERYONE, SCORE_CHECK,
                TARGET_SCORE, BOSS, CHESTS, DISTANCES)) {
            context.own(settings.onChange(option, ignored -> dirty = true));
        }
        context.on(ProfileChanged.class, ignored -> reset());
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, DungeonCopilotPatterns.COUNTDOWN, m -> {
            if (!stage.isEmpty()) reset();
            countdown = dirty = true;
        }));
        context.own(chat.on(owner, DungeonCopilotPatterns.READY, m -> {
            ready.add(m.group("player"));
            dirty = true;
        }));
        for (var cue : List.of(SplitCues.START, DoorPatterns.WITHER_DOOR_OPEN,
                DungeonCallouts.KEY_PICKED, DungeonCallouts.KEY_OBTAINED)) {
            context.own(chat.on(owner, cue, m -> started = dirty = true));
        }
        context.own(chat.on(owner, SplitCues.OPEN, m -> blood("open")));
        context.own(chat.on(owner, DungeonCallouts.BLOOD_SPAWNED, m -> blood("spawned")));
        context.own(chat.on(owner, DungeonCallouts.BLOOD_DONE, m -> blood("done")));
        context.own(chat.on(owner, SplitCues.ENTRY, m -> stage("boss")));
        context.own(chat.on(owner, SplitCues.END, m -> stage("done")));
        context.own(chat.on(owner, SplitCues.START, m -> heard(WayBack.Run.NEW)));
        context.own(chat.on(owner, WayBack.FAIRY, m -> heard(new WayBack.Run(heard.run.fairies() + 1, heard.run.over()))));
        // A lost run ends with its score alone.
        context.own(chat.on(owner, DungeonStats.TEAM_SCORE, m -> heard(new WayBack.Run(heard.run.fairies(), true))));
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        sidebar(context.service(SkyblockState.class).sidebar());
        context.scheduler().every(1, () -> {
            if (dirty || steady.pending()) reevaluate();
        });
        context.scheduler().every(4, () -> {
            // A room is entered or a nearer one opens; between the steps that is soon enough.
            sought--;
            draw();
        });
    }

    private static CopilotView sample(String style) {
        return new CopilotView(style, new CopilotStep("open_wither_door", "Open the Wither door · 14 m", "", Tone.NEUTRAL),
                "Pick up the key", "Solve Water Board", "Blood rush", 2, 14, false, true);
    }

    /** Every style with the same step, for the pictures of the game test; the last is what stands under the crosshair. */
    public static List<Element> samples() {
        var out = new ArrayList<Element>();
        for (String style : STYLE.choices()) out.add(sample(style).top());
        out.add(sample(CopilotView.WAYPOINT).aim());
        return out;
    }

    private void sidebar(Sidebar sidebar) {
        boolean known = run.floor() != null;
        if (run.update(DungeonText.lines(sidebar)) && known) heard = new Heard();
        heard = RUN.sync(values, run, clock.millis(), heard);
        back.set(heard.run);
    }

    private void heard(WayBack.Run now) {
        heard.run = now;
        back.set(now);
    }

    private void reset() {
        countdown = started = false;
        ready.clear();
        trail.clear();
        blood = stage = "";
        dirty = true;
    }

    private void blood(String phase) {
        blood = phase;
        started = dirty = true;
    }

    private void stage(String phase) {
        stage = phase;
        if (phase.equals("done")) trail.clear();
        started = dirty = true;
    }

    private void reevaluate() {
        dirty = false;
        var options = new CopilotState.Options(settings.get(READY_UP), settings.get(KEYS_AND_DOORS),
                settings.get(PUZZLES), settings.get(BLOOD_EVERYONE), settings.get(SCORE_CHECK),
                settings.get(TARGET_SCORE), settings.get(BOSS), settings.get(CHESTS), settings.get(DISTANCES));
        state = CopilotState.read(values, options, countdown, ready, started, stage, blood);
        var next = CopilotRules.choose(state);
        shown = steady.update(next, shown != null && CopilotRules.holds(shown, state));
        if (shown != null || next == null) trail.update(shown, state, values.get(PuzzleStatus.FAILED).orElse(null));
        if (shown == null) {
            if (next == null) previous = "";
            if (rendered != null) {
                step.clear();
                text.clear();
                rendered = null;
            }
            draw();
            return;
        }
        var line = shown.step(state);
        if (!line.equals(rendered)) {
            step.set(line.id());
            text.set(line.text());
        }
        rendered = line;
        if (!line.id().equals(previous) && !line.id().equals(baseline)) wordsUntil = clock.millis() + WORDS;
        if (!line.id().equals(previous) && !line.id().equals(baseline)) {
            triggers.fire(CHANGE, Map.of("step", line.id(), "text", line.text(), "previous", previous));
            if (settings.get(ALERT)) alerts.sound(Alerts.Sound.PING);
        }
        baseline = null;
        previous = line.id();
        words = CopilotView.words(line.text());
        coming = CopilotTrail.coming(shown, state);
        place = null;
        sought = 0;
        draw();
    }

    /** Where the player looks changes all the time; what is drawn changes only in steps. */
    private void draw() {
        if (rendered == null || !settings.get(HUD)) {
            if (view == null) return;
            view = ladder = null;
            under = null;
            place = null;
            sought = 0;
            away = false;
            card.clear();
            aim.clear();
            mark(List.of());
            return;
        }
        String style = settings.get(STYLE);
        String text = rendered.text();
        int turn = -1;
        long meters = CopilotView.meters(text);
        var feet = style.equals(CopilotView.CARD) ? null : player.feet().orElse(null);
        if (feet == null) place = null;
        else if (sought <= 0) {
            place = CopilotPlace.find(rendered.id(), state, values, settings, feet);
            sought = 5;
        }
        boolean gone = false;
        if (place != null) {
            double dx = place.at().x() - feet.x(), dz = place.at().z() - feet.z(), far = Math.hypot(dx, dz);
            meters = settings.get(DISTANCES) ? Math.round(far) : -1;
            var look = player.look().orElse(null);
            if (look != null && far > THERE) {
                double off = Math.toDegrees(Math.atan2(-dx, dz)) - look.yaw();
                off -= 360 * Math.rint(off / 360);
                turn = Pointers.turn(off);
                gone = Math.abs(off) > (away ? IN : OUT);
            }
        }
        away = gone;
        // The steps around it are for the moment it changes. After that one line is enough.
        boolean fresh = clock.millis() < wordsUntil;
        String role = state.job() == null ? "" : state.job().title;
        var next = new CopilotView(style, rendered, fresh ? trail.done() : "", fresh ? coming : "", role, turn, meters, fresh, away);
        if (!next.equals(view)) {
            view = next;
            // A turn of the head changes nothing on the ladder.
            var above = style.equals(CopilotView.WAYPOINT) ? next.still() : next;
            if (!above.equals(ladder)) card.set((ladder = above).top());
            var now = next.aim();
            if (now == Element.EMPTY) {
                if (under != null) aim.clear();
                under = null;
            } else if (!now.equals(under)) aim.set(under = now);
        }
        if (place == null || !place.mark() || !style.equals(CopilotView.WAYPOINT)) mark(List.of());
        else if (marked.isEmpty() || !label.position().equals(place.at()) || !label.text().equals(words)
                || label.showDistance() != settings.get(DISTANCES)) {
            mark(List.of(label = new Shape.Label(place.at(), words, COLOR, place.walls(), settings.get(DISTANCES))));
        }
    }

    private void mark(List<Shape> next) {
        if (!next.equals(marked)) marks.set(marked = next);
    }
}
