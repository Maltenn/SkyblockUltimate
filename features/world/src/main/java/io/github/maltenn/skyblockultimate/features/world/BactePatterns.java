package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BactePatterns {
    private BactePatterns() {}

    /** OBSERVED SkyHanni BacteApi.kt rift.colosseum.bacte.chat.name */
    static final TextPattern GROW = TextPattern.anchored("chat.rift.bacte_grow", " is growing into ",
            "^(?=[A-Za-z]+ is growing into (?<name>[A-Za-z]+)!$)"
                    + "(?:B is growing into Ba|Ba is growing into Bac|Bac is growing into Bact|Bact is growing into Bacte)!$",
            "Bac is growing into Bact!", "B is growing into Ba!");

    /** OBSERVED SkyHanni KillZoneWarning.kt rift.colosseum.bacte.chat.kill-zone */
    static final TextPattern ZONE = TextPattern.anchored("chat.rift.bacte_kill_zone", "Get back in the arena",
            "^⚠ Get back in the arena or you will DIE(?<marks>!+) ⚠$",
            "⚠ Get back in the arena or you will DIE! ⚠", "⚠ Get back in the arena or you will DIE!!! ⚠",
            "⚠ Get back in the arena or you will DIE!!!!!! ⚠", "⚠ Get back in the arena or you will DIE!!!!!!!!!!!! ⚠");

    /** OBSERVED SkyHanni BacteApi.kt rift.colosseum.bacte.name and IslandExceptions.kt */
    static final TextPattern NAME = TextPattern.of("mob.rift.bacte", "^(?:B|Ba|Bac|Bact|Bacte)$",
            "B", "Ba", "Bac", "Bact", "Bacte");

    static final List<TextPattern> ALL = List.of(GROW, ZONE, NAME);
}
