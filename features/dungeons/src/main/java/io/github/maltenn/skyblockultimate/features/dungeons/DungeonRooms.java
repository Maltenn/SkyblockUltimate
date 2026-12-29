package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.List;
import java.util.Map;

/** The name of the room, as a line and on the map. {@link RoomReading} finds it, also for others while this is off. */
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

    private Settings settings;
    private Values values;
    private ValuePublisher<Table> table;
    private ValuePublisher<Element> card;

    @Override public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        RoomReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        table = context.own(values.publish(TABLE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Dungeon room name")
                // Fit just above the map. The sideways offset keeps stack sizing from widening the map.
                .placement(new Placement(new Placement.Target.Widget(Id.of("dungeons.map")),
                        Anchor.TOP_LEFT, Anchor.BOTTOM_LEFT, -4, 0, 1f)).show(Show.ALWAYS)
                .content(v -> v.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, RoomCard.render("Altar", "L", 6)).build()));
        for (var setting : List.of(HUD, MAP_NAMES)) context.own(settings.onChange(setting, _ -> draw()));
        context.own(values.observe(INFO, _ -> draw()));
        context.own(values.observe(SECRETS, _ -> draw()));
        context.own(values.observe(RoomReading.SEEN, _ -> draw()));
        draw();
    }

    /** Names this room instead of the one that was found, until null: for tests and pictures. */
    @Internal
    public static void show(Values values, RoomInfo room) {
        var reading = RoomReading.READING.running(values);
        if (room == null) reading.ifPresent(r -> r.show(null));
        else reading.orElseThrow().show(room);
    }

    private void draw() {
        var seen = values.get(RoomReading.SEEN).filter(_ -> settings.get(MAP_NAMES)).orElse(null);
        if (seen == null) table.clear();
        else table.set(seen);
        var room = values.get(INFO).filter(info -> settings.get(HUD) && !info.type().equals("entrance")).orElse(null);
        if (room == null) card.clear();
        else card.set(RoomCard.render(room.name(), room.shape(), values.get(SECRETS).orElse(0L).intValue()));
    }
}
