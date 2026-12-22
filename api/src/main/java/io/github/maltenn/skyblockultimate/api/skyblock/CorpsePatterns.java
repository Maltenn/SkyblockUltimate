package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Mineshaft corpse loot. Source: SkyHanni CorpseLoot.kt, Skyblocker CorpseProfitTracker.java; OBSERVED */
@Experimental
public final class CorpsePatterns {
    public static final TextPattern HEADER = TextPattern.anchored("chat.mining.corpse_loot", "CORPSE LOOT!",
            "\\s*(?<type>[A-Z]+) CORPSE LOOT!\\s*", "  LAPIS CORPSE LOOT!", "  UMBER CORPSE LOOT! ",
            "  TUNGSTEN CORPSE LOOT!", "  VANGUARD CORPSE LOOT!");
    public static final TextPattern END = TextPattern.anchored("chat.mining.corpse_end", "▬".repeat(8),
            "\\s*▬{20,}\\s*", "▬".repeat(64));
    public static final TextPattern SAVED = TextPattern.anchored("chat.mining.corpse_key_saved", "Resourceful",
            "\\s*LUCKY! Your Resourceful perk saved your key from being consumed!\\s*",
            "LUCKY! Your Resourceful perk saved your key from being consumed!");
    // The dispatcher visits every matching pattern, including for indented control lines.
    public static final TextPattern REWARD = TextPattern.of("chat.mining.corpse_reward",
            "\\s{2,}+(?![A-Z]+ CORPSE LOOT!|▬{20,}|LUCKY! Your Resourceful)(?<item>.+?)(?: x(?<count>[\\d,]+))?\\s*",
            "    ☠ Fine Onyx Gemstone x2", "    \uE007 Fine Onyx Gemstone x2", "    Enchanted Book (Ice Cold I)", "    Glacite Powder x5,000",
            "    +1,000 HOTM Experience", "    Umber Plate x4");
    /** Source: SkyHanni CorpseFinder.kt mining.glacitemineshaft.tabwidgetcorpse; OBSERVED */
    public static final TextPattern STATUS = TextPattern.of("tab.mining.corpse_status",
            "\\s*(?<type>[A-Z][a-z]+): (?<state>NOT LOOTED|LOOTED)\\s*",
            " Lapis: NOT LOOTED", " Tungsten: NOT LOOTED", " Umber: NOT LOOTED", " Vanguard: NOT LOOTED",
            " Lapis: LOOTED", " Tungsten: LOOTED", " Umber: LOOTED", " Vanguard: LOOTED");

    // Chat listeners subscribe only to the loot block.
    public static final List<TextPattern> ALL = List.of(HEADER, END, SAVED, REWARD);

    private CorpsePatterns() {}
}
