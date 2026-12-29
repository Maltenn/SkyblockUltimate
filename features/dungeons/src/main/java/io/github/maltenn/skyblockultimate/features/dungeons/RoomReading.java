package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Which room the player stands in, how it is turned and which ones they have been in, from its blocks. Runs for whoever
 * needs it, so the marks of a room and the news of a rare one do not depend on the switch of {@link DungeonRooms}.
 */
final class RoomReading implements Feature {
    static final SharedReading<RoomReading> READING = new SharedReading<>(RoomReading::new);
    /** The rooms this run by their squares. {@link DungeonRooms} decides whether the map shows them. */
    static final ValueKey<DungeonRooms.Table> SEEN = ValueKey.of("dungeons.rooms_seen", DungeonRooms.Table.class);
    /** Made-up rooms of a test, by its game. */
    static final Map<Values, Map<Integer, RoomCatalog.Room>> CATALOGS = Collections.synchronizedMap(new WeakHashMap<>());

    private final Map<RoomScan.Request, Subscription> watches = new HashMap<>();
    /** The rooms of this run. */
    private static final class Known {
        private final Set<String> entered = new HashSet<>();
        private final Map<Integer, String> names = new HashMap<>();
    }

    private static final KeptRun<Known> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private InstantSource clock;
    private Known known = new Known();
    private Map<Integer, RoomCatalog.Room> catalog;
    private RoomScan scan;
    private Mobs mobs;
    private Subscription demand;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<String> name, type, shape;
    private ValuePublisher<Long> rotation, secrets, crypts, count, core;
    private ValuePublisher<DungeonRooms.Table> table;
    private ValuePublisher<RoomInfo> info;
    private boolean boss, dirty;
    private String server, floor, previous;
    private RoomInfo displayed;
    private RoomCore.Core last;
    private int baseline;
    private long tick, inside;
    private static final long HOLD = 200;
    /** A made-up room of a test or a picture. */
    private RoomInfo shown;

    @Override public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        catalog = CATALOGS.getOrDefault(values, RoomCatalog.CORES);
        name = context.own(values.publish(DungeonRooms.ROOM));
        type = context.own(values.publish(DungeonRooms.TYPE));
        shape = context.own(values.publish(DungeonRooms.SHAPE));
        rotation = context.own(values.publish(DungeonRooms.ROTATION));
        secrets = context.own(values.publish(DungeonRooms.SECRETS));
        crypts = context.own(values.publish(DungeonRooms.CRYPTS));
        count = context.own(values.publish(DungeonRooms.COUNT));
        core = context.own(values.publish(DungeonRooms.CORE));
        info = context.own(values.publish(DungeonRooms.INFO));
        table = context.own(values.publish(SEEN));
        context.own(this::release);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.START, ignored -> reset(false)));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, ignored -> reset(true)));
        reset(false);
        var game = context.service(SkyblockState.class);
        run.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, event -> sidebar(DungeonText.lines(event.sidebar())));
        context.scheduler().every(5, this::update);
    }

    /** A rejoin brings back the rooms already entered in this run. */
    private void sidebar(List<String> lines) {
        boolean started = run.floor() != null;
        if (run.update(lines) && started) reset(false);
        else checkRun();
        var before = known;
        known = RUN.sync(values, run, clock.millis(), known);
        if (known == before) return;
        known.entered.addAll(before.entered);
        known.names.putAll(before.names);
        if (boss) return;
        if (!known.entered.isEmpty()) count.set((long) known.entered.size());
        dirty = true;
    }

    void show(RoomInfo room) {
        shown = room;
        reset(boss);
    }

    private void checkRun() {
        String now = values.get(SkyblockValues.SERVER).orElse(null);
        String level = values.get(DungeonRun.FLOOR).orElse(null);
        if ((server != null && now != null && !server.equals(now))
                || (floor != null && level != null && !floor.equals(level))) reset(false);
        if (now != null) server = now;
        if (level != null) floor = level;
    }

    private void release() {
        watches.values().forEach(Subscription::close);
        watches.clear();
        if (demand != null) demand.close();
        demand = null;
    }

    private void reset(boolean inBoss) {
        release();
        boss = inBoss;
        scan = scan == null ? new RoomScan(catalog) : scan.restart();
        server = values.get(SkyblockValues.SERVER).orElse(null);
        floor = values.get(DungeonRun.FLOOR).orElse(null);
        known = new Known();
        previous = "";
        baseline = -1;
        displayed = null;
        last = null;
        dirty = true;
        for (var output : List.of(name, type, shape, rotation, secrets, crypts, count, core, info, table))
            output.clear();
        if (shown != null) info.set(shown);
    }

    private boolean available() {
        return mobs.areasAvailable() && "dungeon".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void update() {
        if (shown != null) return;
        tick += 5;
        checkRun();
        if (boss) return;
        if (!available()) {
            if (demand != null) reset(false);
            return;
        }
        if (demand == null) demand = mobs.need();
        scan.step(tick, mobs.player().orElse(null), mobs.areas());
        if (baseline < 0) baseline = scan.cell();
        if (!watches.isEmpty()) watches.entrySet().removeIf(e -> {
            if (scan.requests().contains(e.getKey())) return false;
            e.getValue().close();
            return true;
        });
        if (watches.size() < scan.requests().size()) {
            for (var r : scan.requests()) watches.computeIfAbsent(r, key -> key.column()
                    ? mobs.watchArea(key.min(), key.max()) : mobs.watchBlock(key.min()));
        }
        if (last != scan.core()) {
            last = scan.core();
            if (last == null) core.clear();
            else core.set((long) last.hash());
        }
        var match = scan.current();
        var next = match == null ? held() : match.info;
        if (match != null) inside = tick;
        if (!dirty && displayed == next) return;
        dirty = false;
        displayed = next;
        if (next != null) for (int cell : next.cells()) known.names.put(cell, next.name());
        if (!known.names.isEmpty()) table.set(new DungeonRooms.Table(known.names));
        else table.clear();
        if (next == null) {
            for (var output : List.of(name, type, shape, rotation, secrets, crypts, info)) output.clear();
            return;
        }
        info.set(next);
        name.set(next.name());
        type.set(next.type());
        shape.set(next.shape());
        long degrees = next.frame() == null ? -1 : next.frame().degrees();
        if (degrees < 0) rotation.clear();
        else rotation.set(degrees);
        if (match != null) {
            positive(secrets, match.room.secrets());
            positive(crypts, match.room.crypts());
        }
        if (known.entered.add(next.name())) {
            count.set((long) known.entered.size());
            if (!next.cells().contains(baseline))
                triggers.fire(Id.of("dungeons.room_entered"), Map.of("room", next.name(), "type", next.type(),
                        "rotation", degrees, "previous", previous));
        }
        previous = next.name();
    }

    /**
     * The line of blocks between two squares belongs to none of them, also in the middle of a large room, and a jump can
     * end above the roof that was read. For that moment it is still the same room.
     */
    private RoomInfo held() {
        int cell = scan.cell();
        if (displayed == null || cell >= 0 && !displayed.cells().contains(cell) || tick - inside > HOLD) return null;
        return displayed;
    }

    private static void positive(ValuePublisher<Long> output, int n) {
        if (n > 0) output.set((long) n);
        else output.clear();
    }
}
