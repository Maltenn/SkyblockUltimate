package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileSwitch;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import io.github.maltenn.skyblockultimate.features.dungeons.KeyStands.KeyStand;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "dungeons.door_keys", islands = {"dungeon"})
public final class DoorKeys implements Feature {
    private static final int NEAR = 5;
    public static final Setting<Boolean> DOORS = Setting.toggle("dungeons.door_keys.doors", true);
    public static final Setting<Boolean> MAP = Setting.toggle("dungeons.door_keys.map", true);
    public static final Setting<Boolean> KEYS = Setting.toggle("dungeons.door_keys.keys", true);
    public static final Setting<String> MARK = MarkStyle.place("dungeons.door_keys.mark", MarkStyle.BOTH);
    public static final Setting<Boolean> GUIDE_LINE = Setting.toggle("dungeons.door_keys.guide_line", true);
    public static final Setting<Long> GUIDE_RANGE = Setting.wholeNumber("dungeons.door_keys.guide_range", 48, 8, 128).onlyIf(GUIDE_LINE);
    public static final Setting<String> COLOR_READY = Setting.color("dungeons.door_keys.color_ready", "5B8CFF");
    public static final Setting<String> COLOR_LOCKED = Setting.color("dungeons.door_keys.color_locked", "FFB347");
    public static final Setting<String> COLOR_KEY = Setting.color("dungeons.door_keys.color_key", "C38CFF");

    public static final ValueKey<Long> WITHER_KEYS = ValueKey.of("dungeon.wither_keys", Long.class);
    public static final ValueKey<Boolean> BLOOD_KEY = ValueKey.of("dungeon.blood_key", Boolean.class);
    public static final ValueKey<String> KEY_STEP = ValueKey.of("dungeon.key_step", String.class);
    public static final ValueKey<Long> DOORS_KNOWN = ValueKey.of("dungeon.doors_known", Long.class);
    public static final ValueKey<String> NEAREST_DOOR = ValueKey.of("dungeon.nearest_door", String.class);
    public static final ValueKey<Double> NEAREST_DOOR_DISTANCE = ValueKey.of("dungeon.nearest_door_distance", Double.class);

    public static final ValueKey<Boolean> NEAREST_DOOR_MAP = ValueKey.of("dungeon.nearest_door_map", Boolean.class);

    private final RunClock clock = new RunClock();
    private final List<Door> approached = new ArrayList<>();
    private DoorBook book = new DoorBook();
    private MapDoors far = new MapDoors();
    /** Set while the line to a door is drawn. */
    static final ValueKey<Boolean> LINE_SHOWN = ValueKey.of("dungeons.door_line", Boolean.class);
    /** The middle of the door {@link #NEAREST_DOOR} is about. */
    static final ValueKey<Vec3> DOOR_AT = ValueKey.of("dungeons.door_at", Vec3.class);
    private ValuePublisher<Boolean> line;
    private ValuePublisher<Vec3> at;
    private KeyLedger ledger = new KeyLedger();
    private List<KeyStand> stands = List.of();
    private boolean finished;
    private boolean fresh;
    private boolean previousAvailable;
    private Subscription polling;
    private Subscription watching;
    private Mobs mobs;
    private Values values;
    private DungeonMaps maps;
    private Scheduler scheduler;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private WorldShapes.Handle handle;
    private DoorGuide previous;
    private List<Shape> drawn = List.of();
    private ValuePublisher<Long> wither;
    private ValuePublisher<Boolean> blood;
    private ValuePublisher<String> step;
    private ValuePublisher<Long> known;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Boolean> fromMap;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        values = context.service(Values.class);
        maps = context.service(DungeonMaps.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
        handle.style(MARK);
        line = context.own(values.publish(LINE_SHOWN));
        wither = context.own(values.publish(WITHER_KEYS));
        blood = context.own(values.publish(BLOOD_KEY));
        step = context.own(values.publish(KEY_STEP));
        known = context.own(values.publish(DOORS_KNOWN));
        nearest = context.own(values.publish(NEAREST_DOOR));
        at = context.own(values.publish(DOOR_AT));
        distance = context.own(values.publish(NEAREST_DOOR_DISTANCE));
        fromMap = context.own(values.publish(NEAREST_DOOR_MAP));

        context.own(this::reset);
        ProfileSwitch.on(context, this::reset);
        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        context.on(MobsUpdated.class, update -> fresh = watching != null);
        ChatPatterns chat = context.service(ChatPatterns.class);
        Id me = context.featureId();
        context.own(chat.on(me, DungeonCallouts.KEY_OBTAINED, m -> pickup(m.group("key"), m.group("player"))));
        context.own(chat.on(me, DungeonCallouts.KEY_PICKED, m -> pickup(m.group("key"), "")));
        context.own(chat.on(me, DoorPatterns.WITHER_DOOR_OPEN, m -> opened(Kind.WITHER, m.group("player"))));
        context.own(chat.on(me, SplitCues.OPEN, m -> opened(Kind.BLOOD, "")));
        context.own(chat.on(me, SplitCues.ENTRY, m -> finish()));
        // A partial recording or reconnect can miss both earlier cues.
        context.own(chat.on(me, DungeonStats.TEAM_SCORE, m -> finish()));
        sidebar(context.service(SkyblockState.class).sidebar());
    }

    private void sidebar(Sidebar sidebar) {
        var lines = DungeonText.lines(sidebar);
        if (clock.update(lines)) reset();
        if (!clock.started()) {
            stop();
        } else if (!finished && polling == null) {
            polling = scheduler.every(5, this::poll);
            ledger.sidebar(lines);
            publishKeys();
            step.set("explore");
        } else if (polling != null && ledger.sidebar(lines)) {
            publishKeys();
        }
    }

    private void pickup(String key, String player) {
        if (polling == null) return;
        ledger.obtained(key.equals("Blood") ? Kind.BLOOD : Kind.WITHER, player, time.millis());
        publishKeys();
    }

    private void publishKeys() {
        wither.set(ledger.witherKeys());
        blood.set(ledger.bloodKey());
    }

    private static String name(Kind kind) {
        return kind == Kind.BLOOD ? "blood" : "wither";
    }

    private void opened(Kind kind, String player) {
        if (polling == null) return;
        ledger.doorOpened(kind);
        book.opened(kind);
        publishKeys();
        triggers.fire(Id.of("dungeon.door_opened"), Map.of("door", name(kind), "player", player));
        if (kind == Kind.BLOOD) finish();
    }

    private void finish() {
        if (polling == null) return;
        finished = true;
        stop();
        step.set("done");
    }

    private void stop() {
        if (polling == null) return;
        polling.close();
        polling = null;
        if (watching != null) {
            watching.close();
            watching = null;
        }
        previous = null;
        fresh = false;
        stands = List.of();
        draw(List.of());
        known.clear();
        nearest.clear();
        at.clear();
        distance.clear();
        fromMap.clear();
    }

    private void reset() {
        stop();
        finished = false;
        book = new DoorBook();
        far = new MapDoors();
        ledger = new KeyLedger();
        approached.clear();
        wither.clear();
        blood.clear();
        step.clear();
    }

    private DoorGuide.Options options() {
        return new DoorGuide.Options(settings.get(DOORS), settings.get(KEYS),
                settings.get(GUIDE_LINE) && !values.get(SpeedrunRoles.LINE_SHOWN).orElse(false), settings.get(GUIDE_RANGE), settings.get(COLOR_READY),
                settings.get(COLOR_LOCKED), settings.get(COLOR_KEY));
    }

    private void poll() {
        // Acquire on the first scheduled poll, as in PersonalSecrets.
        if (watching == null) {
            var demand = mobs.need();
            var blocks = mobs.watchBlocks(Set.of(DoorScan.COAL, DoorScan.RED));
            var picture = maps.watch();
            watching = () -> {
                picture.close();
                blocks.close();
                demand.close();
            };
        }
        var player = mobs.player().orElse(null);
        if (player == null) return;
        boolean available = mobs.blocksAvailable();
        far.update(settings.get(MAP) && maps.available() ? maps.latest().orElse(null) : null,
                clock.floor(), player);
        if (fresh) {
            fresh = false;
            book.update(available ? DoorScan.find(mobs.blocks()) : List.of(), player, available);
            if (available) far.scanned(mobs.blocks(), player);
            stands = KeyStands.find(mobs.nameTags());
        }
        var near = available ? far.locked(book.locked()) : List.<Door>of();
        var guide = new DoorGuide(near, far.beyond(near), stands, ledger.witherKeys(),
                ledger.bloodKey(), player, options(), finished);
        if (guide.equals(previous) && previousAvailable == available) return;
        previousAvailable = available;
        previous = guide;
        draw(guide.shapes());
        step.set(guide.step());
        var doors = guide.doors();
        if (available || !doors.isEmpty()) known.set((long) doors.size());
        else known.clear();
        if (doors.isEmpty()) {
            nearest.clear();
            at.clear();
            distance.clear();
            fromMap.clear();
            return;
        }
        Door closest = doors.stream().min(DoorBook.byDistance(player)).orElseThrow();
        nearest.set(name(closest.kind()));
        at.set(closest.box().center());
        distance.set(Math.round(10 * player.distanceTo(closest.box().center())) / 10.0);
        fromMap.set(guide.mapped().contains(closest));
        for (Door door : guide.scanned()) {
            if (player.distanceTo(door.box().center()) <= NEAR && approached.stream().noneMatch(door::overlaps)) {
                approached.add(door);
                triggers.fire(Id.of("dungeon.door_near"), Map.of("door", name(door.kind()),
                        "has_key", Boolean.toString(guide.ready(door.kind()))));
            }
        }
    }

    private void draw(List<Shape> shapes) {
        if (!shapes.equals(drawn)) {
            drawn = shapes;
            handle.set(shapes);
            if (shapes.stream().anyMatch(Shape.Line.class::isInstance)) line.set(true);
            else line.clear();
        }
    }
}
