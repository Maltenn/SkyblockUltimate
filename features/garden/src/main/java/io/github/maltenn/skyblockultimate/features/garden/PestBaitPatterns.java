package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PestBaitPatterns {
    private PestBaitPatterns() {}

    /** Source: SkyHanni PestTrapApi.kt (inventoryNames), SkyOcean PestBaitType.kt; OBSERVED */
    static final TextPattern TRAP_MENU = TextPattern.of("menu.garden.pest_trap",
            "(?<trap>Pest|Mouse|Vermin) Trap", "Pest Trap", "Mouse Trap", "Vermin Trap");

    static final List<TextPattern> ALL = List.of(TRAP_MENU);
}
