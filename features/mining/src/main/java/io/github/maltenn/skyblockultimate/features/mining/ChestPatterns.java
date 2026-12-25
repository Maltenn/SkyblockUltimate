package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChestPatterns {
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern FOUND = PayoutPatterns.FOUND;
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern OPENED = PayoutPatterns.OPENED;
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern LOOT = PayoutPatterns.LOOT;
    // Only indented loot may omit its quantity. Keep model numbers like FTX 3070 intact.
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern REWARD = PayoutPatterns.REWARD;
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern END = TextPattern.of("chat.mining.chest_end",
            "\\s*[-=─━–—▬|]{10,}\\s*", "────────────────", "▬".repeat(64));
    /** Source: SkyHanni PowderTracker.kt compactor, Skysoft ProfitDropMessages.kt; OBSERVED */
    static final TextPattern COMPACT = TextPattern.anchored("chat.mining.hard_stone", "COMPACT!",
            " *COMPACT! You found an? Enchanted Hard Stone! *", "COMPACT! You found an Enchanted Hard Stone!");
    static final List<TextPattern> ALL = List.of(FOUND, OPENED, LOOT, REWARD, END, COMPACT);

    private ChestPatterns() {}
}
