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

@RegisterFeature(id = "dungeons.rooms", islands = {"dungeon"})
public final class DungeonRooms implements Feature {
    private static final String ID = "dungeons.rooms";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", false);
    public static final Setting<Boolean> MAP_NAMES = Setting.toggle(ID + ".map_names", true);
    public static final ValueKey<String> ROOM = ValueKey.of("dungeon.room", String.class);
    public static final ValueKey<String> TYPE = ValueKey.of("dungeon.room_type", String.class);
    public static final ValueKey<String> SHAPE = ValueKey.of("dungeon.room_shape", String.class);
    public static final ValueKey<Long> ROTATION = ValueKey.of("dungeon.room_rotation", Long.class);
    public static final ValueKey<Long> SECRETS = ValueKey.of("dungeon.room_secrets", Long.class);
    public static final ValueKey<Long> CRYPTS = ValueKey.of("dungeon.room_crypts", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("dungeon.rooms_identified", Long.class);
    public static final ValueKey<Long> CORE = ValueKey.of("dungeon.room_core", Long.class);
    public static final ValueKey<RoomInfo> INFO = ValueKey.of("dungeon.room_info", RoomInfo.class);
    record Table(Map<Integer, String> names) {
        Table { names = Map.copyOf(names); }
    }
    static final ValueKey<Table> TABLE = ValueKey.of("dungeon.rooms_table", Table.class);
    static final ValueKey<Element> CARD = ValueKey.of("dungeons.rooms_card", Element.class);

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
    private final Map<Integer, RoomCatalog.Room> catalog;
    private RoomScan scan;
    private Mobs mobs;
    private Subscription demand;
    private Settings settings;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<String> name, type, shape;
    private ValuePublisher<Long> rotation, secrets, crypts, count, core;
    private ValuePublisher<Table> table;
    private ValuePublisher<RoomInfo> info;
    private ValuePublisher<Element> card;
    private boolean boss, dirty;
    private String server, floor, previous;
    private RoomInfo displayed;
    private RoomCore.Core last;
    private int baseline;
    private long tick;

    public DungeonRooms() { this(RoomCatalog.CORES); }
    DungeonRooms(Map<Integer, RoomCatalog.Room> catalog) { this.catalog = catalog; }

    @Override public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        RUN.open(context);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        name = context.own(values.publish(ROOM));
        type = context.own(values.publish(TYPE));
        shape = context.own(values.publish(SHAPE));
        rotation = context.own(values.publish(ROTATION));
        secrets = context.own(values.publish(SECRETS));
        crypts = context.own(values.publish(CRYPTS));
        count = context.own(values.publish(COUNT));
        core = context.own(values.publish(CORE));
        info = context.own(values.publish(INFO));
        table = context.own(values.publish(TABLE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Dungeon room name")
                // Fit just above the map. The sideways offset keeps stack sizing from widening the map.
                .placement(new Placement(new Placement.Target.Widget(Id.of("dungeons.map")),
                        Anchor.TOP_LEFT, Anchor.BOTTOM_LEFT, -4, 0, 1f)).show(Show.ALWAYS)
                .content(v -> v.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, RoomCard.render("Altar", "L", 6)).build()));
        for (var setting : List.of(HUD, MAP_NAMES))
            context.own(settings.onChange(setting, ignored -> dirty = true));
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
        for (var output : List.of(name, type, shape, rotation, secrets, crypts, count, core, info, table, card))
            output.clear();
    }

    private boolean available() {
        return mobs.areasAvailable() && "dungeon".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void update() {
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
        var next = match == null ? null : match.info;
        if (!dirty && displayed == next) return;
        dirty = false;
        displayed = next;
        if (next != null) for (int cell : next.cells()) known.names.put(cell, next.name());
        if (settings.get(MAP_NAMES) && !known.names.isEmpty()) table.set(new Table(known.names));
        else table.clear();
        if (next == null) {
            for (var output : List.of(name, type, shape, rotation, secrets, crypts, info, card)) output.clear();
            return;
        }
        info.set(next);
        name.set(next.name());
        type.set(next.type());
        shape.set(next.shape());
        long degrees = next.frame() == null ? -1 : next.frame().degrees();
        if (degrees < 0) rotation.clear();
        else rotation.set(degrees);
        positive(secrets, match.room.secrets());
        positive(crypts, match.room.crypts());
        if (settings.get(HUD) && !next.type().equals("entrance"))
            card.set(RoomCard.render(next.name(), next.shape(), match.room.secrets()));
        else card.clear();
        if (known.entered.add(next.name())) {
            count.set((long) known.entered.size());
            if (!next.cells().contains(baseline))
                triggers.fire(Id.of("dungeons.room_entered"), Map.of("room", next.name(), "type", next.type(),
                        "rotation", degrees, "previous", previous));
        }
        previous = next.name();
    }

    private static void positive(ValuePublisher<Long> output, int n) {
        if (n > 0) output.set((long) n);
        else output.clear();
    }
}
