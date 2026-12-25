package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Lines besides a drop that name a pet and tell its rarity only by colour. */
final class PetLinePatterns {
    private PetLinePatterns() {}

    /** Source: SkyHanni RareDropMessages.kt (raredrop.pet.fishedmessage); OBSERVED */
    static final TextPattern CAUGHT = TextPattern.anchored("chat.everyday.pet_caught", "[Lvl 1]",
            "(?:\\S )?(?:GOOD|GREAT|OUTSTANDING) CATCH! You caught an? \\[Lvl 1] (?<pet>[^(.!]+)!",
            "\uE025 GREAT CATCH! You caught a [Lvl 1] Squid!", "OUTSTANDING CATCH! You caught a [Lvl 1] Squid!");
    /** Source: SkyHanni RareDropMessages.kt (raredrop.pet.claimedmessage), our recording; OBSERVED */
    static final TextPattern CLAIMED = TextPattern.anchored("chat.everyday.pet_claimed", "You can manage your Pets",
            "You claimed (?<article>an?) (?<pet>[^(.!]+)! You can manage your Pets in the Pets Menu in your SkyBlock Menu\\.",
            "You claimed a Tarantula Pet! You can manage your Pets in the Pets Menu in your SkyBlock Menu.",
            "You claimed a Kuudra Pet! You can manage your Pets in the Pets Menu in your SkyBlock Menu.");
    /** Source: SkyHanni RareDropMessages.kt (raredrop.pet.obtainedmessage); OBSERVED */
    static final TextPattern OBTAINED = TextPattern.anchored("chat.everyday.pet_obtained", "has obtained [Lvl 1]",
            "(?:\\[[^\\]]+] ?)?\\w{1,16} has obtained \\[Lvl 1] (?<pet>[^(.!]+)!",
            "[MVP+] Finch has obtained [Lvl 1] Bal!");
    /** Source: SkyHanni RareDropMessages.kt (raredrop.pet.oringomessage); OBSERVED */
    static final TextPattern ORINGO = TextPattern.anchored("chat.everyday.pet_oringo", "[NPC] Oringo",
            "\\[NPC] Oringo: ✆ +• (?<pet>[^(.!]+) Pet",
            "[NPC] Oringo: ✆ • Blue Whale Pet", "[NPC] Oringo: ✆ • Giraffe Pet");

    static final List<TextPattern> ALL = List.of(CAUGHT, CLAIMED, OBTAINED, ORINGO);
}
