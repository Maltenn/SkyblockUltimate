package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction;
import io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Source;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Higher or Lower. All hints are local and every deferred decision belongs to one roster. */
@RegisterFeature(id = "dungeons.blaze", islands = {"dungeon"})
public final class BlazeOrder implements Feature {
    public static final Setting<Boolean> MARK_NEXT = Setting.toggle("dungeons.blaze.mark_next", true);
    public static final Setting<Boolean> NUMBERS = Setting.toggle("dungeons.blaze.numbers", false);
    public static final Setting<String> ORDER = Setting.choice("dungeons.blaze.order", "auto",
            "auto", "lowest_first", "highest_first");
    public static final Setting<Boolean> WARN_BOW = Setting.toggle("dungeons.blaze.warn_bow", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("dungeons.blaze.chat", false);
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.blaze.hud", true);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.blaze_state", String.class);
    public static final ValueKey<String> DIRECTION = ValueKey.of("dungeon.blaze_direction", String.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("dungeon.blaze_source", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.blaze_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.blaze_total", Long.class);
    public static final ValueKey<Long> KILLED = ValueKey.of("dungeon.blaze_killed", Long.class);
    public static final ValueKey<Long> NEXT_HEALTH = ValueKey.of("dungeon.blaze_next_health", Long.class);
    public static final ValueKey<String> WARNING = ValueKey.of("dungeon.blaze_warning", String.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of("dungeon.blaze_hud", Boolean.class);

    /** Tab Puzzles widget name "Higher Or Lower". Source: Odin DungeonEnums.kt (Puzzle), DungeonListener.kt; OBSERVED */
    static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.blaze_puzzle",
            "(?i)^(?:.*higher or lower.*|blaze)$", "Higher Or Lower", "Higher or Lower", "Blaze");
    private static final Set<String> BOWS = Set.of("RUNAANS_BOW", "HURRICANE_BOW");
    private static final System.Logger LOG = System.getLogger(BlazeOrder.class.getName());
    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Pattern puzzleName;
    private Pattern mobName;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private Scheduler scheduler;
    private Values values;
    private BlazeMarks marks;
    private Subscription watching;
    private Subscription blocks;
    private ValuePublisher<String> state;
    private ValuePublisher<String> direction;
    private ValuePublisher<String> source;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> killed;
    private ValuePublisher<Long> nextHealth;
    private ValuePublisher<String> warning;
    private ValuePublisher<Boolean> show;

    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private boolean tabSeen;
    private boolean listed;
    private final PuzzleEnd end = new PuzzleEnd();
    private PuzzleRoom room;
    private boolean warned;
    private boolean bounced;
    private boolean announced;
    private boolean logged;
    private boolean mismatch;
    private boolean ambiguous;
    private BlazeRoster roster = new BlazeRoster();
    private Direction height = UNKNOWN;
    private Direction chest = UNKNOWN;
    private Direction accepted = UNKNOWN;
    private BlazeDirection decision = BlazeDirection.decide("auto", UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN);

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        puzzleName = PuzzleSupport.compiled(game, PUZZLE);
        mobName = PuzzleSupport.compiled(game, BlazeRoster.NAME);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        scheduler = context.scheduler();
        values = context.service(Values.class);
        marks = new BlazeMarks(context);
        room = new PuzzleRoom(context, () -> {
            if (roster.left() > 0) publish(false);
        }, BlazeDirection.HIGHER, BlazeDirection.LOWER);
        state = context.own(values.publish(STATE));
        direction = context.own(values.publish(DIRECTION));
        source = context.own(values.publish(SOURCE));
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        killed = context.own(values.publish(KILLED));
        nextHealth = context.own(values.publish(NEXT_HEALTH));
        warning = context.own(values.publish(WARNING));
        show = context.own(values.publish(SHOW));
        context.own(this::release);
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> bow()));
        context.own(values.observe(Teammates.MY_CLASS, role -> bow()));
        for (var setting : List.of(MARK_NEXT, NUMBERS, WARN_BOW, CHAT, HUD)) {
            context.own(settings.onChange(setting, enabled -> redraw()));
        }
        context.own(settings.onChange(ORDER, order -> redraw()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.PUZZLE_FAIL, match -> {
            if (CluePatterns.BLAZE.compiled().matcher(match.group("rest")).matches()) finish("failed", true);
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> finishRun()));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, change -> {
            boolean hadFloor = clock.floor() != null;
            if (clock.update(DungeonText.lines(change.sidebar())) && hadFloor) {
                reset();
                end.clear();
                room.forget();
                previous = game.tabList();
                tabSeen = !previous.equals(TabList.EMPTY);
            }
        });
        context.on(TabWidgetChanged.class, change -> refresh());
        context.on(MobsUpdated.class, update -> scan());
        context.on(MobDied.class, death -> kill(death.id(), "MobDied"));
        scheduler.every(5, this::refresh);
        refresh();
    }

    // The domain catalogue currently holds domain declarations only. Feature-local
    // patterns still work on clients without a catalogue entry for these keys.

    private void refresh() {
        TabList tab = game.tabList();
        if (end.over()) {
            if (!end.reopened(tab, puzzleRows, puzzleName)) return;
            reset();
            previous = null;
        }
        if (previous != tab) {
            previous = tab;
            tabSeen |= !tab.equals(TabList.EMPTY);
            // A result already there when we (re)join is no news.
            boolean seen = listed || roster.total() > 0;
            listed = false;
            for (String statusLine : puzzleRows.read(tab, DungeonText.PUZZLE.compiled(), puzzleName)) {
                if (!statusLine.equals("✦")) {
                    finish(statusLine.equals("✔") ? "done" : "failed", seen);
                    end.shown();
                    return;
                }
                listed = true;
                if (roster.left() == 0) {
                    state.set("searching");
                    show.set(settings.get(HUD));
                }
                break;
            }
        }
        if (tabSeen && !listed) {
            if (watching != null) reset();
        } else if (watching == null) {
            watching = mobs.need();
            blocks = mobs.watchBlocks(Set.of("minecraft:chest"));
        }
    }

    private void scan() {
        refresh();
        if (watching == null) return;
        boolean first = roster.total() == 0;
        var vanished = roster.read(mobs.nearby(), mobName, listed, mobs.player());
        if (roster.left() == 0) return;
        var column = roster.ordered(LOWEST_FIRST);
        if (first) height = mobs.player().map(p -> BlazeDirection.height(column, p.y())).orElse(UNKNOWN);
        if (chest == UNKNOWN) chest = BlazeDirection.chest(column, mobs.blocks());
        if (vanished.isPresent()) kill(vanished.get(), "vanished");
        else publish(first);
    }

    private void kill(int id, String signal) {
        var entry = roster.get(id);
        if (entry == null) return;
        var entries = roster.ordered(LOWEST_FIRST);
        long min = entries.getFirst().key();
        long max = entries.getLast().key();
        long key = entry.key();
        Direction proof = min == max ? UNKNOWN : key == min ? LOWEST_FIRST : key == max ? HIGHEST_FIRST : UNKNOWN;
        boolean known = decision.direction() != UNKNOWN;
        long expected = decision.direction() == HIGHEST_FIRST ? max : min;
        boolean wrong = known && key != expected;
        boolean infer = decision.source().ordinal() > Source.ROOM.ordinal() && accepted == UNKNOWN;
        LOG.log(System.Logger.Level.DEBUG, "Blaze " + key + " killed via " + signal);
        roster.kill(id);
        killed.set((long) roster.kills());
        left.set((long) roster.left());
        triggers.fire(Id.of("dungeon.blaze_killed"), Map.of("left", (long) roster.left(),
                "in_order", known ? Boolean.toString(!wrong) : "unknown"));
        if (roster.left() == 0) {
            finish("done", true);
            return;
        }
        publish(false);
        BlazeRoster current = roster;
        scheduler.after(60, () -> {
            if (current != roster) return;
            if (wrong) {
                LOG.log(System.Logger.Level.WARNING, "Blaze accepted " + key + ", expected " + expected);
                mismatch = true;
                ambiguous = proof == UNKNOWN && BlazeDirection.room(room.name()) == UNKNOWN;
            }
            if (infer && accepted == UNKNOWN && proof != UNKNOWN) {
                accepted = proof;
                ambiguous = false;
            }
            publish(false);
        });
    }

    private void redraw() {
        if (roster.left() > 0) publish(false);
        else if (values.get(STATE).isPresent()) show.set(settings.get(HUD));
    }

    private void publish(boolean first) {
        Direction before = decision.direction();
        decision = ambiguous && settings.get(ORDER).equals("auto")
                ? new BlazeDirection(UNKNOWN, Source.NONE, false)
                : BlazeDirection.decide(settings.get(ORDER), BlazeDirection.room(room.name()), accepted, chest, height);
        if (decision.conflict() && !logged) {
            logged = true;
            LOG.log(System.Logger.Level.WARNING, "Blaze evidence disagrees, using " + decision.evidence());
        }
        var entries = roster.ordered(decision.direction());
        boolean unknown = decision.direction() == UNKNOWN;
        boolean tie = roster.tie();
        state.set(mismatch ? "mismatch" : tie ? "tie" : "active");
        direction.set(decision.order());
        source.set(decision.evidence());
        total.set((long) roster.total());
        left.set((long) roster.left());
        killed.set((long) roster.kills());
        if (unknown) nextHealth.clear();
        else nextHealth.set(entries.getFirst().key());
        show.set(settings.get(HUD));
        marks.update(new BlazeMarks.View(entries, unknown, decision.source() == Source.HEIGHT, tie,
                settings.get(MARK_NEXT), settings.get(NUMBERS)));
        bow();
        if (first) triggers.fire(Id.of("dungeon.blaze_found"), Map.of("total", (long) roster.total(),
                "direction", decision.order(), "source", decision.evidence()));
        if (!unknown && before != decision.direction()) {
            triggers.fire(Id.of("dungeon.blaze_direction"), Map.of("direction", decision.order(),
                    "source", decision.evidence()));
            if (!announced && settings.get(CHAT)) {
                alerts.chat("Blaze: shoot the " + (decision.direction() == Direction.LOWEST_FIRST ? "lowest" : "highest")
                        + " health first" + (decision.source() == Source.HEIGHT || decision.conflict() ? " (best guess)" : ""));
            }
            announced = true;
        }
    }

    private void bow() {
        if (roster.left() > 0 && values.get(SkyblockValues.HELD_ITEM).filter(i -> BOWS.contains(i.id())).isPresent()) {
            warning.set("multi_arrow");
            if (!warned && settings.get(WARN_BOW)) {
                warned = true;
                alerts.title("Use a bow with one arrow", 2);
            }
        } else if (roster.left() > 1 && values.get(Teammates.MY_CLASS).filter("archer"::equals).isPresent()) {
            warning.set("bouncy_arrows");
            if (!bounced && settings.get(WARN_BOW)) {
                bounced = true;
                alerts.urgent("Your arrows can bounce to a wrong Blaze", 4);
            }
        } else {
            warning.clear();
        }
    }

    private void release() {
        if (watching != null) {
            blocks.close();
            watching.close();
            watching = null;
        }
    }

    private void reset() {
        release();
        marks.clear();
        roster = new BlazeRoster();
        height = chest = accepted = UNKNOWN;
        decision = BlazeDirection.decide("auto", UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN);
        listed = warned = bounced = logged = announced = mismatch = ambiguous = false;
        for (var publisher : List.of(state, direction, source, left, total, killed, nextHealth, warning, show)) {
            publisher.clear();
        }
    }

    private void finishRun() {
        end.run();
        reset();
    }

    private void finish(String result, boolean news) {
        if (end.over()) return;
        end.puzzle();
        if (news) triggers.fire(Id.of("dungeon.blaze_" + result), Map.of());
        reset();
        state.set(result);
        show.set(settings.get(HUD));
    }
}
