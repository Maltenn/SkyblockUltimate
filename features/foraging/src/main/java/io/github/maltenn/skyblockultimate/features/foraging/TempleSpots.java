package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class TempleSpots {
    static final Vec3 FLOOR = new Vec3(-612, 42, 227);
    static final Vec3 WHEEL = new Vec3(-612, 47, 233);
    static final Vec3 ROOM = new Vec3(-612, 46, 244.5);
    static final int STATUE_RANGE = 10;
    static final int VERTICAL = 8;

    record Statue(String name, Vec3 corner, Vec3 target) {}
    static final List<Statue> STATUES = List.of(
            new Statue("Bird", new Vec3(-618, 46, 248), new Vec3(-616, 46, 248)),
            new Statue("Snake", new Vec3(-607, 46, 249), new Vec3(-607, 46, 247)),
            new Statue("Frog", new Vec3(-606, 46, 240), new Vec3(-608, 46, 240)),
            new Statue("Fly", new Vec3(-617, 46, 241), new Vec3(-617, 46, 239)));

    // Iteration order breaks ties consistently around the wheel.
    static final Map<String, Vec3> BUTTONS;
    static final Map<String, String> GLASS;
    static {
        var ring = new LinkedHashMap<String, Vec3>();
        ring.put("brown", new Vec3(-611, 49, 232));
        ring.put("red", new Vec3(-612, 49, 232));
        ring.put("orange", new Vec3(-613, 49, 232));
        ring.put("yellow", new Vec3(-614, 48, 232));
        ring.put("lime", new Vec3(-614, 47, 232));
        ring.put("green", new Vec3(-614, 46, 232));
        ring.put("cyan", new Vec3(-613, 45, 232));
        ring.put("light_blue", new Vec3(-612, 45, 232));
        ring.put("blue", new Vec3(-611, 45, 232));
        ring.put("purple", new Vec3(-610, 46, 232));
        ring.put("magenta", new Vec3(-610, 47, 232));
        ring.put("pink", new Vec3(-610, 48, 232));
        BUTTONS = Collections.unmodifiableMap(ring);
        var colours = new ArrayList<>(ring.keySet());
        colours.addAll(List.of("white", "light_gray", "gray", "black"));
        var ids = new HashMap<String, String>();
        for (String colour : colours) ids.put("minecraft:" + colour + "_stained_glass", colour);
        GLASS = Map.copyOf(ids);
    }

    private TempleSpots() {}
}
