package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BreakerPatterns {
    private BreakerPatterns() {}

    /** Source: Odin BreakerDisplay.kt chargesRegex; OBSERVED */
    static final TextPattern CHARGES = TextPattern.of("lore.dungeons.breaker_charges",
            "^Charges: (?<charges>[0-9]+)/(?<max>[0-9]+)(?: ?[⸕\uE015])?$",
            "Charges: 17/20⸕", "Charges: 20/20⸕", "Charges: 0/20⸕", "Charges: 17/20\uE015",
            "Charges: 5/20", "Charges: 5/20 ⸕", "Charges: 5/20 \uE015");

    /** Source: Skyblocker DungeonBreakerFilter.java; OBSERVED */
    static final TextPattern EMPTY = TextPattern.anchored("chat.dungeons.breaker_empty",
            "You don't have enough charges", "^You don't have enough charges to break this block right now!$",
            "You don't have enough charges to break this block right now!");

    /** Source: no reference; UNVERIFIED. Recording candidate only, never sets the estimate. */
    static final TextPattern RECHARGE = TextPattern.of("lore.dungeons.breaker_recharge",
            "^Regains 1 charge every (?<seconds>[1-9][0-9]*)s$", "Regains 1 charge every 2s");

    static final List<TextPattern> ALL = List.of(CHARGES, EMPTY, RECHARGE);
}
