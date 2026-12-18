package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Set;

enum PlantKind {
    LUSHLILAC("Lushlilac", "minecraft:flowering_azalea"),
    SEA_LUMIES("Sea Lumies", "minecraft:sea_pickle"),
    RUBY_VEILSHROOM("Ruby Veilshroom", "minecraft:crimson_fungus");

    private final String display;
    final String block;

    PlantKind(String display, String block) {
        this.display = display;
        this.block = block;
    }

    String display() { return display; }

    static PlantKind of(String blockId) {
        for (var kind : values()) if (kind.block.equals(blockId)) return kind;
        return null;
    }

    static Set<PlantKind> forIsland(String island) {
        return switch (island) {
            case "galatea", "foraging_2" -> Set.of(LUSHLILAC, SEA_LUMIES);
            case "torrhus_canyon", "foraging_3" -> Set.of(RUBY_VEILSHROOM);
            default -> Set.of();
        };
    }
}
