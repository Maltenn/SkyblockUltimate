package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Arrays;
import java.util.Optional;

enum Crystal {
    JADE("Jade", "Mines of Divan", "Mithril Deposits", 0xff55ff55),
    AMBER("Amber", "Goblin Queen's Den", "Goblin Holdout", 0xffffaa00),
    AMETHYST("Amethyst", "Jungle Temple", "Jungle", 0xffaa55ff),
    SAPPHIRE("Sapphire", "Lost Precursor City", "Precursor Remnants", 0xff5599ff),
    TOPAZ("Topaz", "Khazad-dûm", "Magma Fields", 0xffffff55);

    final String display;
    final String structure;
    final String region;
    final int argb;

    Crystal(String display, String structure, String region, int argb) {
        this.display = display;
        this.structure = structure;
        this.region = region;
        this.argb = argb;
    }

    static Optional<Crystal> byName(String name) {
        return Arrays.stream(values()).filter(c -> c.display.equalsIgnoreCase(name)
                || (c.display + " Crystal").equalsIgnoreCase(name)).findFirst();
    }

    static Optional<Crystal> byStructure(String name) {
        if ("Khazad-dum".equalsIgnoreCase(name)) return Optional.of(TOPAZ);
        return Arrays.stream(values()).filter(c -> c.structure.equalsIgnoreCase(name)).findFirst();
    }
}
