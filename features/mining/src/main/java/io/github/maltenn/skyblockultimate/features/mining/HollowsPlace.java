package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

enum HollowsPlace {
    JUNGLE_TEMPLE(Crystal.AMETHYST, "Temple"),
    MINES_OF_DIVAN(Crystal.JADE, "Divan"),
    GOBLIN_QUEENS_DEN(Crystal.AMBER, "Goblin Queens Den", "Queen's Den", "Queens Den", "Goblin Queen"),
    LOST_PRECURSOR_CITY(Crystal.SAPPHIRE, "Precursor City", "Precursor", "City"),
    KHAZAD_DUM(Crystal.TOPAZ, "Khazad-dum", "Khazad"),
    FAIRY_GROTTO("Fairy Grotto", 0xffff55ff, true, "Grotto"),
    DRAGONS_LAIR("Dragon's Lair", 0xffffaa00, true, "Dragons Lair", "Lair"),
    CORLEONE("Corleone", 0xffaa00aa, false),
    KING_YOLKAR("King Yolkar", 0xffff5555, false, "Goblin King", "Yolkar"),
    ODAWA("Odawa", 0xffff55ff, false),
    XALX("Xalx", 0xff55ff55, false),
    KEY_GUARDIAN("Key Guardian", 0xffaaaaaa, false);

    final String name;
    final int argb;
    final boolean area;
    private final Optional<Crystal> crystal;
    private final String[] aliases;
    private static final Map<String, HollowsPlace> NAMES = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    static {
        for (var place : values()) {
            NAMES.put(place.name, place);
            for (String alias : place.aliases) NAMES.put(alias, place);
        }
    }

    HollowsPlace(Crystal gem, String... aliases) {
        this(gem.structure, gem.argb, true, aliases);
    }

    HollowsPlace(String name, int argb, boolean area, String... aliases) {
        this.name = name;
        this.argb = argb;
        this.area = area;
        this.aliases = aliases;
        crystal = Crystal.byStructure(name);
    }

    Optional<Crystal> crystal() { return crystal; }

    static HollowsPlace structureNpc(String npc) {
        return switch (npc) {
            case "King Yolkar" -> KING_YOLKAR;
            case "Kalhuiki Door Guardian" -> JUNGLE_TEMPLE;
            default -> MINES_OF_DIVAN;
        };
    }

    static Optional<HollowsPlace> byName(String name) {
        return Optional.ofNullable(NAMES.get(name.strip()));
    }
}
