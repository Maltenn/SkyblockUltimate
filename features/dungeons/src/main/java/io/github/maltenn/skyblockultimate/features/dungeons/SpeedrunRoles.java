package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * The job the player picked, or the usual one of their class, as the next room and the doors on the way there. The words
 * go on the Next card ({@link DungeonCopilot}), the target on the dungeon map ({@link DungeonMap}). It runs on every
 * island only for its command: the party agrees on the roles before the run starts.
 */
@RegisterFeature(id = "dungeons.roles")
public final class SpeedrunRoles implements Feature, ModCommands.Command {
    private static final String ID = "dungeons.roles";
    private static final String AUTO = "auto";
    /** Blood was opened before this activation: long ago for every rule that asks. */
    private static final long BEFORE = -1_000_000;
    private static final int COLOR = 0xFF7AA2F7;
    public static final Setting<String> ROLE = Setting.choice(ID + ".role", AUTO,
            AUTO, "camp", "rush", "door", "big", "small", "near");
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> MAP_MARK = Setting.toggle(ID + ".map_mark", true);
    public static final Setting<Boolean> BOSS_JOBS = Setting.toggle(ID + ".boss_jobs", true);

    public static final ValueKey<String> CURRENT = ValueKey.of("dungeon.role", String.class);
    static final ValueKey<Integer> MARK = ValueKey.of("dungeons.role_mark", Integer.class);
    /** The first door on the way, while the line to it is wanted. {@link RoomMarks} lights the ground to it. */
    static final ValueKey<Vec3> DOOR = ValueKey.of("dungeons.role_door", Vec3.class);
    static final ValueKey<Boolean> LINE_SHOWN = ValueKey.of("dungeons.role_line", Boolean.class);
    static final ValueKey<String> JOB = ValueKey.of("dungeons.role_job", String.class);
    static final ValueKey<BossJobs.Open> TASK = ValueKey.of("dungeons.role_task", BossJobs.Open.class);

    private final RolePlanner planner = new RolePlanner();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private PlayerPosition player;
    private GuideLines lines;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Output<String> role, job;
    private Output<RoleStep> step;
    private Output<Integer> mark;
    private Output<Boolean> line;
    private Output<Vec3> door;
    private Output<BossJobs.Open> task;
    private RoleStep planned;
    private boolean opened, relicSeen, relicDone;
    private final Set<String> relicsTaken = new HashSet<>();
    private long openedAt;
    private final CrystalCarry crystal = new CrystalCarry();
    private Triggers triggers;
    /** The keys of the team while {@link DoorKeys} is off. */
    private final KeyLedger keys = new KeyLedger();
    private String self = "";
    private String server;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void set(T next) {
            if (Objects.equals(next, last)) return;
            last = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    @Override public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        TeamReading.READING.join(context);
        ScoreReading.READING.join(context);
        BossRoom.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        lines = context.service(GuideLines.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        role = new Output<>(context, CURRENT);
        job = new Output<>(context, JOB);
        step = new Output<>(context, RoleStep.KEY);
        mark = new Output<>(context, MARK);
        line = new Output<>(context, LINE_SHOWN);
        door = new Output<>(context, DOOR);
        task = new Output<>(context, TASK);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.START, _ -> reset()));
        context.own(chat.on(context.featureId(), DungeonCallouts.KEY_OBTAINED, m -> key(m.group("key"), m.group("player"))));
        context.own(chat.on(context.featureId(), DungeonCallouts.KEY_PICKED, m -> key(m.group("key"), "")));
        var game = context.service(SkyblockState.class);
        context.on(SidebarChanged.class, e -> keys.sidebar(DungeonText.lines(e.sidebar())));
        context.own(chat.on(context.featureId(), DoorPatterns.WITHER_DOOR_OPEN, _ -> keys.doorOpened(DoorScan.Kind.WITHER)));
        // Somebody has that relic, or a dragon is dead already: nothing left to take.
        context.own(chat.on(context.featureId(), RelicSpots.PICKED, m -> relicsTaken.add(m.group("colour"))));
        context.own(chat.on(context.featureId(), CrystalPatterns.PICKED, m ->
                crystal.picked(m.group("player"), m.group("player").equalsIgnoreCase(self), clock.millis())));
        context.on(TitleShown.class, shown -> {
            var m = CrystalPatterns.ACTIVE.compiled().matcher(shown.text().strip());
            if (m.matches()) placed(crystal.active(Integer.parseInt(m.group("done")), Integer.parseInt(m.group("total")), clock.millis()));
        });
        context.own(chat.on(context.featureId(), CrystalPatterns.STUNNED, _ -> crystal.stunned(clock.millis())));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, _ -> crystal.reset()));
        context.on(InventorySnapshot.class, next -> {
            if (crystal.carrying()) placed(crystal.hotbar(next.slots().values().stream()
                    .anyMatch(item -> CrystalPatterns.ITEM.compiled().matcher(item.name().strip()).matches()), clock.millis()));
        });
        context.own(chat.on(context.featureId(), DragonPatterns.ADMITTED, _ -> relicDone = true));
        context.own(chat.on(context.featureId(), SplitCues.OPEN, _ -> {
            keys.doorOpened(DoorScan.Kind.BLOOD);
            if (opened) return;
            opened = true;
            openedAt = clock.millis();
        }));
        context.own(values.observe(SkyblockValues.SERVER, next -> next.ifPresent(id -> {
            if (server != null && !server.equals(id)) reset();
            server = id;
        })));
        context.own(settings.onChange(ROLE, _ -> {
            planner.reset();
            planned = null;
            thoughtOver = null;
        }));
        context.own(context.service(ModCommands.class).add(context.featureId(), "role", this));
        keys.reset();
        keys.sidebar(DungeonText.lines(game.sidebar()));
        context.scheduler().every(4, this::update);
    }

    private void placed(OptionalLong millis) {
        millis.ifPresent(ms -> triggers.fire(Id.of("dungeon.crystal_placed"), Map.of("seconds", ms / 1000.0)));
    }

    private void key(String kind, String player) {
        keys.obtained(kind.equals("Blood") ? DoorScan.Kind.BLOOD : DoorScan.Kind.WITHER, player, clock.millis());
    }

    private void reset() {
        crystal.reset();
        keys.reset();
        planner.reset();
        planned = null;
        opened = relicSeen = relicDone = false;
        relicsTaken.clear();
    }

    private void update() {
        if (!values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("dungeon")) {
            role.set(null);
            job.set(null);
            task.set(null);
            show(null, null);
            return;
        }
        var team = values.get(MapMarks.ROSTER).map(MapMarks.Roster::mates).orElse(List.of());
        var self = team.stream().filter(TeamBook.Mate::self).findFirst().orElse(null);
        String floor = values.get(DungeonRun.FLOOR).orElse("");
        String stage = values.get(DungeonCard.STAGE).orElse("");
        boss(floor, stage, self);

        var roles = SpeedrunRole.assign(floor, team);
        var mine = SpeedrunRole.of(settings.get(ROLE));
        if (mine == null && self != null) mine = roles.get(self.name());
        var view = values.get(RolePlanner.View.KEY).orElse(null);
        boolean started = values.get(DungeonRun.SECONDS).orElse(0L) > 0;
        // Without the map there is no route, so the Next card keeps to its own rules.
        if (mine == null || !stage.isEmpty() || started && view == null) {
            role.set(null);
            show(null, null);
            return;
        }
        role.set(mine.id);
        if (!started || self != null && self.state() == TeamBook.State.DEAD) {
            show(null, null);
            return;
        }
        // Between two rooms the last step still holds.
        if (view.own() >= 0) {
            var need = need(mine, roles, team, self);
            // Nothing new on the map or with the team: once a second is enough for what only takes time.
            if (view != thoughtOver || !need.same(needed) || ++rested >= 5) {
                planned = planner.next(view, need, clock.millis());
                thoughtOver = view;
                needed = need;
                rested = 0;
            }
        }
        show(planned, view);
    }

    private RolePlanner.View thoughtOver;
    private RolePlanner.Need needed;
    private int rested;

    private RolePlanner.Need need(SpeedrunRole mine, Map<String, SpeedrunRole> roles, List<TeamBook.Mate> team, TeamBook.Mate self) {
        String doorman = team.stream().filter(m -> m != self && m.living() && roles.get(m.name()) == SpeedrunRole.DOOR)
                .map(TeamBook.Mate::name).findFirst().orElse("");
        String phase = values.get(BloodCamp.PHASE).orElse("");
        boolean cleared = values.get(DungeonCard.BLOOD_DONE).orElse(phase.equals("done"));
        if (!opened && (cleared || !phase.isEmpty() || values.get(DungeonMap.BLOOD_OPEN).orElse(false))) {
            opened = true;
            openedAt = clock.millis() + BEFORE;
        }
        return new RolePlanner.Need(mine,
                values.get(DoorKeys.WITHER_KEYS).orElseGet(keys::witherKeys) > 0 || values.get(DoorKeys.BLOOD_KEY).orElseGet(keys::bloodKey),
                doorman, opened ? clock.millis() - openedAt : -1, cleared,
                values.get(DungeonRun.SECRETS_NEEDED).orElse(99L),
                values.get(DungeonRun.SCORE).orElse(0L) >= settings.get(DungeonCopilot.TARGET_SCORE)
                        // Who does not want to hear what the score lacks goes in once Blood is done, as without a role.
                        || cleared && !settings.get(DungeonCopilot.SCORE_CHECK),
                phase.equals("spawned"), team.size() == 1);
    }

    private void show(RoleStep next, RolePlanner.View view) {
        if (next == null) {
            planned = null;
            thoughtOver = null;
        }
        step.set(next);
        boolean away = next != null && !next.route().isEmpty();
        mark.set(away && settings.get(MAP_MARK) ? next.tile() : null);
        var way = away && settings.get(LINE) ? way(next, view) : List.<Shape>of();
        line.set(way.isEmpty() ? null : true);
        // A line the player asked for by name goes first. The words and the mark on the map stay.
        if (lines.outranked(GuideLines.Rank.SEARCH)) way = List.of();
        door.set(way.isEmpty() ? null : door(next.route().getFirst()));
        // The ground through the room is lit already: a straight line through its walls says less.
        if (!way.isEmpty() && values.get(RoomMarks.WAY_OUT).isPresent()) way = List.of();
        if (way.equals(drawn)) return;
        drawn = way;
        shapes.set(way);
    }

    /** To the next door, only while the map and the ground agree on the room the player is in. */
    private List<Shape> way(RoleStep next, RolePlanner.View view) {
        var feet = player.feet().orElse(null);
        if (feet == null || view.own() < 0) return List.of();
        var here = view.grid().tiles().get(view.own());
        if (here == null || !here.tiles().contains(MapMarks.feet(feet))) return List.of();
        // Only as far as the next door: lines through the rooms behind it say nothing yet.
        return List.of(new Shape.Line(feet.add(0, 1, 0), door(next.route().getFirst()), COLOR, true));
    }

    /** The middle of a door, where {@link MapDoors} draws it. */
    static Vec3 door(int edge) {
        boolean down = edge % 2 == 1;
        return RoomGrid.centre(edge / 2, 69).add(down ? 0.5 : 16.5, 1.5, down ? 16.5 : 0.5);
    }

    private void boss(String floor, String stage, TeamBook.Mate self) {
        if (self != null) this.self = self.name();
        var cls = self == null ? null : self.cls().orElse(null);
        if (!stage.equals("boss") || !settings.get(BOSS_JOBS) || cls == null || !Set.of("F7", "M7").contains(floor)) {
            job.set(null);
            task.set(null);
            return;
        }
        // The split times can be off.
        String phase = values.get(DungeonSplits.SPLIT).or(() -> values.get(BossRoom.PLACE).map(BossRoom.Place::phase)
                .filter(Set.of("maxor", "storm", "dragons")::contains).map(p -> Character.toUpperCase(p.charAt(0)) + p.substring(1))).orElse("");
        if (phase.equals("Dragons")) {
            // The relic is placed, or the first dragon is there: the job is over.
            boolean carried = values.get(Relics.CURRENT).isPresent();
            relicDone |= relicSeen && !carried || values.get(M7Dragons.PRIORITY).isPresent();
            relicSeen |= carried;
        }
        String line = phase.equals("Dragons") && (relicDone || relicSeen) ? "" : BossJobs.job(floor, cls, phase);
        if (phase.equals("Maxor")) line = crystal.line(cls, line, clock.millis());
        if (phase.equals("Dragons") && relicsTaken.stream().anyMatch(line::contains)) line = "";
        job.set(line.isEmpty() ? null : line);
        int section = values.get(GoldorTasks.SECTION).orElse(0L).intValue();
        task.set(BossJobs.mine(cls, section, values.get(BossJobs.Tasks.KEY).map(BossJobs.Tasks::open).orElse(List.of())));
    }

    @Override public String run(String input) {
        String word = input.toLowerCase(Locale.ROOT);
        if (word.isEmpty()) {
            var now = SpeedrunRole.of(values.get(CURRENT).orElse(settings.get(ROLE)));
            return now == null ? "Role: by class. Pick your own, for example /sbu role rush"
                    : "Role: " + now.title + (settings.get(ROLE).equals(AUTO) ? " (by class)" : "") + ". " + now.job + ".";
        }
        if (!choices().contains(word)) throw new IllegalArgumentException("No role called \"" + word + "\". Choose " + String.join(", ", choices()));
        settings.set(ROLE, word);
        if (word.equals(AUTO)) return "Role: by class, floor and party.";
        var picked = SpeedrunRole.of(word);
        return "Role: " + picked.title + ". " + picked.job + ".";
    }

    @Override public List<String> suggest(String typed) { return choices(); }

    private static List<String> choices() {
        var out = new ArrayList<>(List.of(AUTO));
        for (var role : SpeedrunRole.values()) out.add(role.id);
        return out;
    }
}
