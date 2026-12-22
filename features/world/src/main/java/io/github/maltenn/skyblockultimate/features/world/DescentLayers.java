package io.github.maltenn.skyblockultimate.features.world;

import java.util.List;

final class DescentLayers {
    // Fandom Deep Caverns, Skysoft SkyBlockLocationCatalog.kt and SkyHanni DiscordLocationKey.kt.
    static final List<String> NAMES = List.of("Gunpowder Mines", "Lapis Quarry", "Pigmen's Den",
            "Slimehill", "Diamond Reserve", "Obsidian Sanctuary");
    private int index;

    int index() { return index; }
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
