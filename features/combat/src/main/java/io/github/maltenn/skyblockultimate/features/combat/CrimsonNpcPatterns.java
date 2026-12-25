package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CrimsonNpcPatterns {
    private static final String NPC = "\\s*\\[NPC] ";
    private static final String CALL = ":\\s*(?:✆\\s*)?";
    private static final String NEED = "Are you available\\? I desperately need an? ";
    private static final String BRING = "Bring me that ";
    private static final String COULD = "Could you bring me an? ";
    private static final String SPARE = "I really need an? ";

    // Capture once, then check that the ending belongs to the same opening.
    /** Source: SkyHanni PabloHelper.kt crimson.pablo.helper; OBSERVED */
    static final TextPattern PABLO = TextPattern.anchored("chat.combat.npc_pablo_ask", "Pablo",
            NPC + "Pablo" + CALL + "(?=(?:" + String.join("|", NEED, BRING, COULD, SPARE)
                    + ")(?<flower>[A-Za-z0-9]+(?: [A-Za-z0-9]+)*?)(?: today[.,]| as soon|\\?))"
                    + "(?:" + NEED + "\\k<flower> today\\.|" + BRING + "\\k<flower> as soon as you can!|"
                    + COULD + "\\k<flower>\\?|" + SPARE + "\\k<flower> today, do you have one you could spare\\?)\\s*",
            "[NPC] Pablo: ✆ Bring me that Enchanted Dandelion as soon as you can!",
            "[NPC] Pablo: Are you available? I desperately need an Enchanted Dandelion today.",
            "[NPC] Pablo: Could you bring me an Enchanted Dandelion?",
            "[NPC] Pablo: I really need an Enchanted Dandelion today, do you have one you could spare?");

    /** Source: SkyHanni SirihHelper.kt crimson.sirih.helper.colorless; OBSERVED */
    static final TextPattern SIRIH = TextPattern.anchored("chat.combat.npc_sirih_oink", "Sirih",
            NPC + "Sirih" + CALL + "Oink[.?!]\\s*",
            "[NPC] Sirih: Oink.", "[NPC] Sirih: ✆ Oink?", "[NPC] Sirih: ✆ Oink.");

    /** Source: SkyHanni AvoriusHelper.kt crimson.avorius.helper; OBSERVED */
    static final TextPattern AVORIUS = TextPattern.anchored("chat.combat.npc_avorius_thirst", "Avorius",
            NPC + "Avorius: (?:I am quite thirsty all the time, it's a rare condition\\."
                    + "|There is no sunlight either, it would be quite accommodating for a Vampire\\."
                    + "|Why are you looking at me that way\\? I am not a Vampire, you are!)\\s*",
            "[NPC] Avorius: I am quite thirsty all the time, it's a rare condition.",
            "[NPC] Avorius: There is no sunlight either, it would be quite accommodating for a Vampire.",
            "[NPC] Avorius: Why are you looking at me that way? I am not a Vampire, you are!");

    /** Source: recording 2026-12-14 (not committed), SkyHanni data/model/TabWidget.kt REPUTATION; VERIFIED */
    static final TextPattern FACTION = TextPattern.anchored("tab.combat.npc_faction", " Reputation:",
            "\\s*(?<faction>Mage|Barbarian) Reputation:.*", "Mage Reputation:", "Barbarian Reputation:");

    static final List<TextPattern> ALL = List.of(PABLO, SIRIH, AVORIUS, FACTION);

    private CrimsonNpcPatterns() {}
}
