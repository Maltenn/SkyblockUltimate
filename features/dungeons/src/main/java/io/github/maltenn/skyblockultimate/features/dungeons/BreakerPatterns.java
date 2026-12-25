package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BreakerPatterns {
    private BreakerPatterns() {}

    /** Source: Odin BreakerDisplay.kt chargesRegex; VERIFIED in our recording (Auctions Browser) */
    static final TextPattern CHARGES = TextPattern.of("lore.dungeons.breaker_charges",
            "^Charges: (?<charges>[0-9]+)/(?<max>[0-9]+)(?: ?[⸕\uE015])?$",
            "Charges: 17/20⸕", "Charges: 20/20⸕", "Charges: 0/20⸕", "Charges: 17/20\uE015",
            "Charges: 5/20", "Charges: 5/20 ⸕", "Charges: 5/20 \uE015");

    /** Source: Skyblocker DungeonBreakerFilter.java; OBSERVED */
    static final TextPattern EMPTY = TextPattern.anchored("chat.dungeons.breaker_empty",
            "You don't have enough charges", "^You don't have enough charges to break this block right now!$",
            "You don't have enough charges to break this block right now!");

    /** Source: Skyblocker DungeonBreakerFilter.java and its test; OBSERVED */
    static final TextPattern FORBIDDEN = TextPattern.anchored("chat.dungeons.breaker_forbidden",
            "A mystical force prevents you",
            "^A mystical force prevents you (?:from digging that block|digging in this room|digging there)!$",
            "A mystical force prevents you from digging that block!",
            "A mystical force prevents you digging in this room!",
            "A mystical force prevents you digging there!");

    /** Source: our recording (Auctions Browser); VERIFIED. The sentence wraps, "second." is on the next line. Never sets the estimate. */
    static final TextPattern RECHARGE = TextPattern.of("lore.dungeons.breaker_recharge",
            "^(?:.* )?(?<charges>[1-9][0-9]*)(?: ?[⸕\uE015])? charges? (?:is|are) regenerated each(?: second\\.)?$",
            "10s. 2⸕ charges are regenerated each");

    static final List<TextPattern> ALL = List.of(CHARGES, EMPTY, FORBIDDEN, RECHARGE);
}
