package io.github.maltenn.skyblockultimate.features.mining;

enum HollowsZone {
    JUNGLE(Crystal.AMETHYST), MITHRIL(Crystal.JADE), GOBLIN(Crystal.AMBER),
    PRECURSOR(Crystal.SAPPHIRE), MAGMA(Crystal.TOPAZ), NUCLEUS(ZonePatterns.CORE, 0xff55ffff);

    final String label;
    final int argb;

    HollowsZone(Crystal crystal) {
        this(crystal.region, crystal.argb);
    }

    HollowsZone(String label, int argb) {
        this.label = label;
        this.argb = argb;
    }

    static HollowsZone of(String area) {
        var match = ZonePatterns.ZONE.compiled().matcher(area);
        if (match.matches()) {
            for (var zone : values()) if (zone.label.equals(match.group("zone"))) return zone;
        }
        return null;
    }
}
