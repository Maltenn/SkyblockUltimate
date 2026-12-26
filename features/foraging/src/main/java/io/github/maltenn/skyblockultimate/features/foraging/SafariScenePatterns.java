package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/**
 * What the Safari says about its encounters. The wiki (hypixelskyblock.minecraft.wiki, 2026-12-25) quotes the same lines on the
 * page of each critter and Hunter; the mod named is the one that reads the line live.
 */
final class SafariScenePatterns {
    private SafariScenePatterns() {}

    private static final String ICON = "(?:\\p{Co} )?";
    private static final String NPC = ICON + "\\[NPC] ";
    private static final String THING = "(?:\\p{Co} )?(?<name>[A-Z][A-Za-z' -]{1,30}?)";

    /** Source: CritterMod EncounterAlerts.java, how the line begins; its four endings are on the wiki; OBSERVED */
    static final TextPattern CANDLE = TextPattern.anchored("foraging.safari.candle", "Soothing Incense",
            ICON + "You used the Soothing Incense to light the candle!(?: (?<sign>.+))?",
            "You used the Soothing Incense to light the candle! You begin to feel uneasy.",
            "You used the Soothing Incense to light the candle! Something is off about this place...",
            "You used the Soothing Incense to light the candle! Are you sure you wish to continue?",
            "You used the Soothing Incense to light the candle! The ground beneath your feet starts to shift...");
    /** Source: CritterMod EncounterAlerts.java; OBSERVED */
    static final TextPattern SUMMONED = TextPattern.anchored("foraging.safari.summoned", "Your ritual summoned",
            ICON + "Your ritual summoned a Doomspiral into this world\\.(?: Stay still\\.)?",
            "Your ritual summoned a Doomspiral into this world. Stay still.");
    /** What the others in the biome read. Source: Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern STIRS = TextPattern.anchored("foraging.safari.stirs", "Something stirs",
            ICON + "Something stirs in the Haunted Biome\\.\\.\\.", "Something stirs in the Haunted Biome...");
    /** Source: Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern ENRAGED = TextPattern.anchored("foraging.safari.enraged", "is enraged",
            ICON + "The (?<critter>Doomspiral|Wumpa) is enraged and can't be caught right now!",
            "The Doomspiral is enraged and can't be caught right now!",
            "The Wumpa is enraged and can't be caught right now!");
    /** Source: CritterMod EncounterAlerts.java (retreats) and Safari Patron ChatFilter.kt (fades); OBSERVED */
    static final TextPattern DOOM_OVER = TextPattern.of("foraging.safari.doomspiral_over",
            ICON + "(?:The Doomspiral retreats back underground|The darkness in the Haunted Biome fades away)\\.\\.\\.",
            "The Doomspiral retreats back underground...", "The darkness in the Haunted Biome fades away...");
    /** Source: CritterMod EncounterAlerts.java and Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern WUMPA_NEAR = TextPattern.anchored("foraging.safari.wumpa_near", "massive footsteps",
            ICON + "You hear the sound of massive footsteps echoing through the Icy Biome\\.\\.\\.(?: .+)?",
            "You hear the sound of massive footsteps echoing through the Icy Biome... What could it be?");
    /** Source: CritterMod EncounterAlerts.java and Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern WUMPA_AWAKE = TextPattern.anchored("foraging.safari.wumpa_awake", "The Wumpa",
            ICON + "The Wumpa has awoken\\.", "The Wumpa has awoken.");
    /** Source: CritterMod EncounterAlerts.java and Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern WUMPA_OVER = TextPattern.anchored("foraging.safari.wumpa_over", "The cave opens",
            ICON + "The cave opens up again\\.\\.\\.", "The cave opens up again...");
    /** Source: Safari Patron ObjectivesPanel.kt; OBSERVED */
    static final TextPattern GEM = TextPattern.anchored("foraging.safari.gem", "on its podium",
            ICON + "You placed the " + "(?:\\p{Co} )?(?<gem>Lime|Purple|Orange) Gem on its podium!",
            "You placed the Lime Gem on its podium!", "You placed the Purple Gem on its podium!",
            "You placed the Orange Gem on its podium!");
    /** Source: CritterMod EncounterAlerts.java and Safari Patron ChatFilter.kt; OBSERVED */
    static final TextPattern CHAMBER = TextPattern.anchored("foraging.safari.chamber", "A rumbling sound",
            ICON + "A rumbling sound can be heard, and the door at the back of the chamber opens\\.\\.\\.",
            "A rumbling sound can be heard, and the door at the back of the chamber opens...");
    /** The name over a Hunter who stands beside a curled Scrappy. Source: Safari Patron ScrappyFood.kt; OBSERVED */
    static final TextPattern GUIDE = TextPattern.of("foraging.safari.scrappy_hunter",
            "(?:\\p{Co} )?(?:\\[NPC] )?Hunter (?<name>Luigi|Jasper|Reeves)", "Hunter Luigi", "[NPC] Hunter Jasper", "Hunter Reeves");
    /** Four Hunters, each in their own words. Source: CritterMod TraderParser.java; OBSERVED */
    static final TextPattern OFFER = TextPattern.anchored("foraging.safari.trade_offer", "[NPC] Hunt",
            NPC + "(?<npc>Hunter Billy|Hunter Dennis|Hunter Harry|Huntress Melissa): "
                    + "(?:I found this really cool|I've got an?|Say, do you have a use for an?|Do you want this) "
                    + THING + " Shard\\b.*",
            "[NPC] Hunter Billy: I found this really cool Snoozle Shard on the floor around here.",
            "[NPC] Hunter Dennis: I've got a Mantis Shrimp Shard you can h-h-have, if you w-w-want it...",
            "[NPC] Hunter Harry: Say, do you have a use for a Gemzie Shard? I found it lying around...",
            "[NPC] Huntress Melissa: Do you want this Macaw Shard? I already maxed that Attribute...");
    /** Source: CritterMod TraderParser.java; OBSERVED */
    static final TextPattern PRICE = TextPattern.anchored("foraging.safari.trade_price", "[NPC] Hunt",
            NPC + "(?<npc>Hunter Billy|Hunter Dennis|Hunter Harry|Huntress Melissa): "
                    + "(?:I'll trade it to you in exchange for|I'll give you it in exchange for|How about I give you it in exchange for, say,"
                    + "|You can h-h-have it if you give m-m-me) an? " + THING + "[.!?…]+",
            "[NPC] Hunter Billy: I'll trade it to you in exchange for a Bag of Seeds.",
            "[NPC] Hunter Harry: I'll give you it in exchange for a Shining Coin!",
            "[NPC] Huntress Melissa: How about I give you it in exchange for, say, a Yogi Berry?",
            "[NPC] Hunter Dennis: You can h-h-have it if you give m-m-me a Purple Gem...");
    /** Two wordings, both seen in its logs. A loot share goes on after the shard. Source: CritterMod TraderWatch.java; OBSERVED */
    static final TextPattern TAKEN = TextPattern.anchored("foraging.safari.trade_taken", "You ",
            ICON + "You (?:have been given an? (?:\\p{Co} )?(?<given>[A-Z][A-Za-z -]{2,30})"
                    + "|received (?:an? |\\d+x )?(?:\\p{Co} )?(?<shard>[A-Z][A-Za-z -]{2,30}) Shard)!",
            "You have been given a Wumpa!", "You received a Billygoat Shard!");

    static final List<TextPattern> ALL = List.of(CANDLE, SUMMONED, STIRS, ENRAGED, DOOM_OVER, WUMPA_NEAR, WUMPA_AWAKE,
            WUMPA_OVER, GEM, CHAMBER, GUIDE, OFFER, PRICE, TAKEN);
}
