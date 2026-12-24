package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WeirdoSolver.State.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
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
import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Local clues and overlays only. The dungeon scope owns all subscriptions, marks and values. */
@RegisterFeature(id = "dungeons.weirdos", islands = {"dungeon"})
public final class ThreeWeirdos implements Feature {
    public static final Setting<Boolean> MARK_WORLD = Setting.toggle("dungeons.weirdos.mark_world", true);
    public static final Setting<Boolean> MARK_CHEST = Setting.toggle("dungeons.weirdos.mark_chest", true);
    public static final Setting<Boolean> MARK_WRONG = Setting.toggle("dungeons.weirdos.mark_wrong", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("dungeons.weirdos.chat", true);
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.weirdos.hud", true);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.weirdos_state", String.class);
    public static final ValueKey<String> CHEST = ValueKey.of("dungeon.weirdos_chest", String.class);
    public static final ValueKey<String> CANDIDATES = ValueKey.of("dungeon.weirdos_candidates", String.class);
    public static final ValueKey<Long> HEARD = ValueKey.of("dungeon.weirdos_heard", Long.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of("dungeon.weirdos_hud", Boolean.class);

    private static final System.Logger LOG = System.getLogger(ThreeWeirdos.class.getName());
    private final RunClock clock = new RunClock();
    private final LinkedHashMap<String, Optional<WeirdoLines.Line>> lines = new LinkedHashMap<>();
    private final Map<String, String> said = new HashMap<>();
    private final Set<String> logged = new HashSet<>();
    private final Set<String> row = new LinkedHashSet<>();
    private Set<String> names = Set.of();
    private WeirdoSolver.Result result;
    private WeirdoLines parser;
    private WeirdoMarks marks;
    private Mobs mobs;
    private Subscription watching;
    private Settings settings;
    private SkyblockState game;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<String> state;
    private ValuePublisher<String> chest;
    private ValuePublisher<String> candidates;
    private ValuePublisher<Long> heard;
    private ValuePublisher<Boolean> show;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private boolean listed;
    private boolean tabSeen;
    private final PuzzleEnd end = new PuzzleEnd();
    private boolean solvedSent;
    private boolean conflictSent;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        parser = new WeirdoLines(game::compiled);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        context.own(this::stopWatching);
        marks = new WeirdoMarks(context.service(WorldShapes.class), context, settings);
        Values values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        chest = context.own(values.publish(CHEST));
        candidates = context.own(values.publish(CANDIDATES));
        heard = context.own(values.publish(HEARD));
        show = context.own(values.publish(SHOW));
        context.own(settings.onChange(HUD, enabled -> {
            if (result != null) {
                show.set(enabled);
            }
        }));
        for (var setting : Set.of(MARK_WORLD, MARK_WRONG, MARK_CHEST)) {
            context.own(settings.onChange(setting, enabled -> draw()));
        }
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), WeirdoPatterns.NPC, m -> clue(m.group("npc"), m.group("text"))));
        context.own(chat.on(context.featureId(), WeirdoPatterns.SOLVED, m -> finish()));
        context.own(chat.on(context.featureId(), WeirdoPatterns.FAILED, m -> {
            if (result != null && result.holder().filter(m.group("npc")::equals).isPresent()) {
                LOG.log(System.Logger.Level.WARNING, "Three Weirdos failed at predicted chest " + m.group("npc"));
            }
            finish();
        }));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, change -> {
            boolean hadFloor = clock.floor() != null;
            if (clock.update(DungeonText.lines(change.sidebar())) && hadFloor) {
                reset();
                previous = game.tabList();
                tabSeen = false;
                end.clear();
                listed = false;
            }
        });
        context.on(TabWidgetChanged.class, change -> tab());
        context.on(MobsUpdated.class, change -> {
            if (listed && !lines.isEmpty() && names.size() < 3 && discoverRow(names)) {
                solve();
            } else {
                draw();
            }
        });
        context.scheduler().every(5, this::refresh);
        refresh();
    }

    private void refresh() {
        tab();
        if (!end.over() && (!tabSeen || listed) && watching == null) {
            watching = mobs.need();
        }
    }

    private void stopWatching() {
        if (watching != null) {
            watching.close();
            watching = null;
        }
    }

    private void tab() {
        TabList current = game.tabList();
        if (end.reopened(current, puzzleRows, CluePatterns.WEIRDOS.compiled())) {
            previous = null;
        }
        if (end.over() || previous == current) {
            return;
        }
        previous = current;
        tabSeen |= !current.equals(TabList.EMPTY);
        for (String statusLine : puzzleRows.read(current, DungeonText.PUZZLE.compiled(), CluePatterns.WEIRDOS.compiled())) {
            if (!statusLine.equals("✦")) {
                finish();
                end.shown();
            } else {
                listed = true;
                if (watching == null) {
                    watching = mobs.need();
                }
                if (result == null) {
                    solve();
                }
            }
            return;
        }
        if (tabSeen) {
            if (result != null) {
                reset();
            }
            stopWatching();
            listed = false;
        }
    }

    private void clue(String npc, String text) {
        tab();
        if (end.over() || (!listed && tabSeen)) {
            return;
        }
        var parsed = parser.parse(text);
        boolean known = known(text);
        if (row.isEmpty() && (parsed.isPresent() || known)) {
            discoverRow(Set.of(npc));
        }
        if (!listed && !row.contains(npc)) {
            return;
        }
        if (parsed.isEmpty() && !known) {
            if (!names.contains(npc) && !row.contains(npc)
                    && !CluePatterns.CLUE.compiled().matcher(text).matches()) {
                return;
            }
            if (logged.add(text)) {
                LOG.log(System.Logger.Level.DEBUG, "Unknown Three Weirdos line: " + text);
            }
        }
        lines.remove(npc);
        lines.put(npc, parsed);
        said.put(npc, text.strip());
        if (lines.size() > 3) {
            LOG.log(System.Logger.Level.DEBUG, "Fourth Three Weirdos speaker, dropping " + lines.firstEntry().getKey());
            said.remove(lines.pollFirstEntry().getKey());
            row.clear();
        }
        solve();
    }

    private static boolean known(String text) {
        String line = text.strip();
        return CluePatterns.ANSWER.compiled().matcher(line).matches() || CluePatterns.WRONG.compiled().matcher(line).matches();
    }

    /**
     * Hypixel's fixed lines decide the puzzle without logic: whoever says one of the six answer lines
     * holds the reward, whoever says one of the twelve others does not (as Skyblocker and Odin read it).
     */
    private Optional<WeirdoSolver.Result> reference() {
        Set<String> wrong = new LinkedHashSet<>();
        for (var entry : said.entrySet()) {
            if (!lines.containsKey(entry.getKey())) continue;
            if (CluePatterns.ANSWER.compiled().matcher(entry.getValue()).matches()) {
                String holder = entry.getKey();
                Set<String> others = new LinkedHashSet<>(names);
                others.remove(holder);
                return Optional.of(new WeirdoSolver.Result(SOLVED, Optional.of(holder), Set.of(holder),
                        Set.copyOf(others), Set.of()));
            }
            if (CluePatterns.WRONG.compiled().matcher(entry.getValue()).matches()) wrong.add(entry.getKey());
        }
        if (wrong.isEmpty()) return Optional.empty();
        Set<String> possible = new LinkedHashSet<>(names);
        possible.removeAll(wrong);
        if (names.size() == 3 && possible.size() == 1) {
            String holder = possible.iterator().next();
            return Optional.of(new WeirdoSolver.Result(SOLVED, Optional.of(holder), Set.of(holder),
                    Set.copyOf(wrong), Set.of()));
        }
        return Optional.of(new WeirdoSolver.Result(NARROWED, Optional.empty(), Set.copyOf(possible),
                Set.copyOf(wrong), Set.of()));
    }

    private boolean discoverRow(Set<String> known) {
        var nearby = WeirdoPlaces.nearby(mobs.nearby(), Set.of());
        var guesses = WeirdoPlaces.chests(nearby);
        if (!guesses.keySet().containsAll(known)) {
            return false;
        }
        row.clear();
        row.addAll(guesses.keySet());
        return true;
    }

    private void solve() {
        names = new LinkedHashSet<>(lines.keySet());
        lines.reversed().values().stream().flatMap(Optional::stream).flatMap(WeirdoLines.Line::others)
                .distinct().filter(n -> !names.contains(n)).limit(3 - names.size()).forEach(names::add);
        if (row.containsAll(names)) {
            names.addAll(row);
        }
        Map<String, WeirdoStatement> clues = new HashMap<>();
        lines.forEach((speaker, line) -> line.filter(l -> l.others().allMatch(names::contains))
                .ifPresent(l -> clues.put(speaker, l.expand(speaker, names))));
        result = WeirdoSolver.solve(clues, names);
        long table = lines.keySet().stream().filter(n -> known(said.getOrDefault(n, ""))).count();
        result = reference().orElse(result);
        boolean unknown = clues.size() + table < lines.size() && result.holder().isEmpty();
        state.set(unknown ? "unknown_line" : result.state().name().toLowerCase(Locale.ROOT));
        result.holder().ifPresentOrElse(chest::set, chest::clear);
        candidates.set(result.possible().stream().sorted().map(n -> n.startsWith("?") ? "?" : n)
                .distinct().collect(Collectors.joining(" or ")));
        heard.set(Math.max((long) clues.size(), table));
        show.set(settings.get(HUD));
        draw();
        if (!solvedSent && result.holder().isPresent()) {
            solvedSent = true;
            String npc = result.holder().get();
            boolean loose = result.state() == SOLVED_LOOSE;
            triggers.fire(Id.of("dungeon.weirdos_solved"), Map.of("npc", npc, "heard", Math.max((long) clues.size(), table),
                    "loose", Boolean.toString(loose)));
            if (settings.get(CHAT)) {
                alerts.chat("Three Weirdos: open " + npc + "'s chest" + (loose ? " ? (rules did not fit, best guess)" : ""));
            }
        } else if (!conflictSent && result.state() == CONFLICT && !unknown) {
            conflictSent = true;
            triggers.fire(Id.of("dungeon.weirdos_conflict"), Map.of("heard", (long) clues.size()));
            if (settings.get(CHAT)) {
                alerts.chat("Three Weirdos: statements contradict, check the wording");
            }
        }
    }

    private void draw() {
        marks.update(result, names, mobs.nearby());
    }

    private void finish() {
        reset();
        end.puzzle();
    }

    private void reset() {
        stopWatching();
        lines.clear();
        said.clear();
        row.clear();
        names = Set.of();
        logged.clear();
        result = null;
        solvedSent = false;
        conflictSent = false;
        state.clear();
        chest.clear();
        candidates.clear();
        heard.clear();
        show.clear();
        draw();
    }
}
