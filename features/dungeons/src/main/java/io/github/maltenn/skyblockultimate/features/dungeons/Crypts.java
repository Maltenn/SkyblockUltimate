package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Where to find the crypts that are still missing for the score: how many the room you are in has, and once Blood is
 * done the nearest room you have been in with some left. Rooms come from {@link DungeonRooms}, so nothing is said about
 * a room before the player stood in it.
 */
@RegisterFeature(id = "dungeons.crypts", islands = {"dungeon"})
public final class Crypts implements Feature {
    public static final ValueKey<Long> HERE = ValueKey.of("dungeon.crypts_here", Long.class);
    public static final ValueKey<String> ROOM = ValueKey.of("dungeon.crypts_room", String.class);
    /** The words behind the count on the dungeon card. */
    static final ValueKey<String> HINT = ValueKey.of("dungeon.crypts_hint", String.class);

    private static final Map<String, Integer> PER_ROOM = RoomCatalog.CORES.values().stream()
            .collect(Collectors.toMap(RoomCatalog.Room::name, RoomCatalog.Room::crypts, Math::max));
    private static final KeptRun<CryptRooms> RUN = new KeptRun<>();

    private final RunClock run = new RunClock();
    private CryptRooms rooms = new CryptRooms();
    private Values values;
    private InstantSource clock;
    private PlayerPosition player;
    private ValuePublisher<Long> here;
    private ValuePublisher<String> room, hint;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        RUN.open(context);
        here = context.own(values.publish(HERE));
        room = context.own(values.publish(ROOM));
        hint = context.own(values.publish(HINT));
        context.on(SidebarChanged.class, event -> sidebar(DungeonText.lines(event.sidebar())));
        sidebar(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        context.own(values.observe(DungeonRooms.INFO, info -> {
            info.ifPresentOrElse(this::enter, rooms::leave);
            show();
        }));
        context.own(values.observe(DungeonRun.CRYPTS, count -> count.ifPresent(n -> {
            rooms.opened(n);
            show();
        })));
        values.get(DungeonRooms.INFO).ifPresent(this::enter);
        values.get(DungeonRun.CRYPTS).ifPresent(rooms::opened);
        context.scheduler().every(20, this::show);
    }

    private void enter(RoomInfo info) {
        rooms.enter(info.name(), info.cells(), PER_ROOM.getOrDefault(info.name(), 0));
    }

    private void sidebar(List<String> lines) {
        var before = rooms;
        if (run.update(lines)) rooms = new CryptRooms();
        rooms = RUN.sync(values, run, clock.millis(), rooms);
        if (rooms == before) return;
        rooms.pause();
        values.get(DungeonRooms.INFO).ifPresent(this::enter);
        values.get(DungeonRun.CRYPTS).ifPresent(rooms::opened);
        show();
    }

    private void show() {
        long left = rooms.here();
        boolean clearing = values.get(DungeonCard.STAGE).isEmpty();
        if (!clearing || !rooms.needed()) {
            here.clear();
            room.clear();
            hint.clear();
            return;
        }
        here.set(left);
        var next = player.feet().flatMap(rooms::next);
        next.ifPresentOrElse(room::set, room::clear);
        if (left > 0) hint.set(left + " here");
        // While the rooms are still being cleared everybody meets crypts on the way.
        else if (next.isPresent() && values.get(DungeonCard.BLOOD_DONE).orElse(false)) {
            hint.set(next.get() + " " + rooms.left(next.get()));
        } else hint.clear();
    }
}
