package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BarnPatterns {
    private static final String NPC = "\\s*\\[NPC] ";
    private static final String SPEECH = ":\\s*(?:✆\\s*)?";

    /** Source: Skyblocker TreasureHunter.java (ChatPatternListener); OBSERVED */
    static final TextPattern HINT = TextPattern.anchored("chat.world.treasure_hunter_hint", "Treasure Hunter",
            NPC + "Treasure Hunter" + SPEECH + "(?<hint>[A-Za-z, '.-]+?)\\s*",
            "[NPC] Treasure Hunter: There's a treasure chest somewhere in a small cave in the gorge.",
            "[NPC] Treasure Hunter: There are some small ruins out in the desert, might want to check them out.",
            "[NPC] Treasure Hunter: I saw some treasure by a cow skull near the village.",
            "[NPC] Treasure Hunter: ✆ I saw some treasure by a cow skull near the village.");

    /** Source: Skyblocker HungryHiker.java (ChatPatternListener); OBSERVED */
    static final TextPattern WANT = TextPattern.anchored("chat.world.hungry_hiker_want", "Hungry Hiker",
            NPC + "Hungry Hiker" + SPEECH + "(?<kind>The food I want is|I asked for food that is) "
                    + "(?<food>[A-Za-z, '-]+\\.)\\s*",
            "[NPC] Hungry Hiker: The food I want is from a cow.",
            "[NPC] Hungry Hiker: The food I want is red on the inside, green on the outside.",
            "[NPC] Hungry Hiker: I asked for food that is made of wheat.",
            "[NPC] Hungry Hiker: ✆ The food I want is a stew.");

    static final List<TextPattern> ALL = List.of(HINT, WANT);

    private BarnPatterns() {}
}
