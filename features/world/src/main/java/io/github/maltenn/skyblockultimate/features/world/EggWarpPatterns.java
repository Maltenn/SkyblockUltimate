package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** The rabbits of Hoppity's Collection that ask for egg places on one island. */
final class EggWarpPatterns {
    /** Source: SkyHanni HoppityCollectionStats.kt page.current; OBSERVED */
    static final TextPattern TITLE = TextPattern.anchored("world.egg_places.title", "Hoppity's Collection",
            "(?:\\(\\d+/\\d+\\) )?Hoppity's Collection",
            "(1/17) Hoppity's Collection", "(12/17) Hoppity's Collection", "Hoppity's Collection");
    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.met and .notmet.amount; OBSERVED */
    static final TextPattern REQUIREMENT = TextPattern.anchored("world.egg_places.requirement", "Requirement",
            "\\s*(?:✔ Requirement|✖ Requirement (?<found>[\\d,]+)/(?<needed>[\\d,]+))\\s*",
            "✔ Requirement", "✖ Requirement 0/15", "✖ Requirement 6/20", "✖ Requirement 651/1,000");
    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.location, its lines joined; OBSERVED */
    static final TextPattern PLACES = TextPattern.anchored("world.egg_places.island", "unique egg locations",
            "Find (?<needed>\\d+) unique egg locations in (?:the )?(?<island>[^.]+)\\..*",
            "Find 15 unique egg locations in the Deep Caverns.");

    static final List<TextPattern> ALL = List.of(TITLE, REQUIREMENT, PLACES);

    private EggWarpPatterns() {}
}
