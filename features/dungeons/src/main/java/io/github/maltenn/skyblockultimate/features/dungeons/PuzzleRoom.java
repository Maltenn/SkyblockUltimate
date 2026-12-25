package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;

/**
 * The room of one puzzle, once {@link DungeonRooms} knows it. Its frame turns a place in the room into a
 * place in the world, so a solver need not search for it. Empty without room detection.
 */
final class PuzzleRoom {
    private final Set<String> names;
    private String name = "";
    private RoomFrame frame;
    private boolean here;

    PuzzleRoom(FeatureContext context, Runnable changed, String... names) {
        this.names = Set.of(names);
        var values = context.service(Values.class);
        context.own(values.observe(DungeonRooms.INFO, info -> {
            if (read(info.orElse(null))) changed.run();
        }));
        read(values.get(DungeonRooms.INFO).orElse(null));
    }

    private boolean read(RoomInfo info) {
        here = info != null && names.contains(info.name());
        if (!here) return false;
        boolean news = !name.equals(info.name());
        name = info.name();
        if (info.frame() != null && !info.frame().equals(frame)) {
            frame = info.frame();
            news = true;
        }
        return news;
    }

    /** The player is inside. */
    boolean here() {
        return here;
    }

    /** The name of the room, empty until it was entered in this run. */
    String name() {
        return name;
    }

    /** Null until the rotation is known. Stays after leaving the room. */
    RoomFrame frame() {
        return frame;
    }

    void forget() {
        name = "";
        frame = null;
    }

    /** From a place in the room, with the height as in the world. */
    static Vec3 world(RoomFrame frame, double x, double y, double z) {
        return frame.toWorld(new Vec3(x, y - frame.top(), z));
    }

    /** To a place in the room, with the height as in the world. */
    static Vec3 local(RoomFrame frame, Vec3 world) {
        return frame.toRelative(world).add(0, frame.top(), 0);
    }
}
