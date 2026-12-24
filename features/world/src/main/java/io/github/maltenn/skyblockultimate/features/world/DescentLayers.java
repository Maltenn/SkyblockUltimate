package io.github.maltenn.skyblockultimate.features.world;

import java.util.List;

/** The sidebar's areas, top to bottom, since patch 0.28. Places inside a layer (Piglin's Den, Slimehold) leave it as it is. */
final class DescentLayers {
    // SkyHanni-REPO island_graphs/DEEP_CAVERNS.json (area nodes) and the Minecraft Wiki's Deep Caverns page.
    static final List<String> NAMES = List.of("Lapis Quarry", "Redstone Caverns", "Slimehill", "Diamond Reserve");
    private int index;

    int index() { return index; }
    /** Counted from one, as the card and the bundled ways do. */
    int number() { return index + 1; }
    String area() { return NAMES.get(index); }
    String next() { return bottom() ? "" : NAMES.get(index + 1); }
    boolean bottom() { return index == NAMES.size() - 1; }

    boolean update(String area) {
        int found = NAMES.indexOf(area);
        if (found < 0 || found == index) return false;
        index = found;
        return true;
    }
}
