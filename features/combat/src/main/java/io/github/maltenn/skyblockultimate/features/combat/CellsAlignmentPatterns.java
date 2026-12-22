package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CellsAlignmentPatterns {
    private CellsAlignmentPatterns() {}

    /** Source: Coleweight gyroGui.js, OBSERVED. */
    static final TextPattern RECEIVED = TextPattern.of("chat.combat.alignment_received",
            "^(?:\\[[\\w+ -]+\\] +)?(?<name>\\w{1,16}) casted Cells Alignment on you!$",
            "Skirtwearer casted Cells Alignment on you!", "[MVP+] Name casted Cells Alignment on you!");

    /** Source: Coleweight gyroGui.js and SkyHanni ItemAbilityCooldown.kt, OBSERVED. */
    static final TextPattern SELF = TextPattern.of("chat.combat.alignment_self",
            "^You aligned yourself!$", "You aligned yourself!");

    /** Source: Coleweight gyroGui.js and SkyHanni ItemAbilityCooldown.kt, OBSERVED. */
    static final TextPattern OTHERS = TextPattern.of("chat.combat.alignment_others",
            "^You aligned (?<count>\\d{1,2}) other players!$", "You aligned 3 other players!",
            "You aligned 12 other players!");

    /** Source: SkyHanni ItemAbilityCooldown.kt ("other players?!"), OBSERVED. */
    static final TextPattern SINGULAR = TextPattern.of("chat.combat.alignment_singular",
            "^You aligned (?<count>1) other player!$", "You aligned 1 other player!");
}
