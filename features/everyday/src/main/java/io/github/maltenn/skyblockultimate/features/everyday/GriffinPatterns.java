package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GriffinPatterns {
    /** Source: Skyblocker MythologicalRitual.java, SkyHanni GriffinBurrowHelper.kt and DianaProfitTracker.kt REGEX-TEST; OBSERVED */
    static final TextPattern DUG = TextPattern.anchored("chat.diana.burrow_dug", "urrow",
            "(?i)^You (?:have )?(?:dug (?:up |out )?|finished (?:the )?|completed (?:the )?)"
                    + "(?:a |an |the |your )?(?:last |final )?(?:griffin )?burrow(?: chain)?[!.]*"
                    + "(?:\\s*\\(\\s*(?<index>\\d{1,3})\\s*/\\s*(?<length>\\d{1,3})\\s*\\))?[!.]*$",
            "You dug out a Griffin Burrow! (1/4)", "You finished the Griffin Burrow chain! (4/4)",
            "You completed a burrow chain!",
            "You finished the Griffin burrow chain! (4/4)", "You dug out a Griffin Burrow!",
            "You finished the Griffin burrow chain! (8/8)", "You dug out a Griffin Burrow! (4/8)");
    /**
     * Source: SkyHanni DianaApi.kt (ritual-not-active REGEX-TEST "The mythological ritual isn't active!"); OBSERVED.
     * The other wordings are defensive variants nobody has captured.
     */
    static final TextPattern INACTIVE = TextPattern.anchored("chat.diana.ritual_inactive", "itual",
            "(?i)^(?:(?:the )?mythological ritual (?:is not|isn't) (?:currently )?active"
                    + "|(?:there is |there's )?no mythological ritual (?:is )?(?:currently )?active"
                    + "|you can only use (?:this|the [a-z]+ spade) (?:during (?:the )?mythological ritual"
                    + "|while (?:the )?mythological ritual is active))(?: right now)?[!.]*$",
            "The Mythological Ritual is not currently active!", "No Mythological Ritual is active!",
            "You can only use this during the Mythological Ritual!",
            "The mythological ritual isn't active!");
    /**
     * Item-name fallback for a spade without a SkyBlock id; the ids in GriffinJudge are the main check (as in
     * SkyHanni DianaApi.kt and Skyblocker MythologicalRitual.java, which compare ids only). Source: no reference; UNVERIFIED
     */
    static final TextPattern SPADE = TextPattern.of("chat.diana.spade",
            "(?i)(?:Ancestral|Archaic|Deific)\\b.* Spade", "Ancestral Spade");
    /** Source: SBO PetReader.kt; OBSERVED */
    static final TextPattern GRIFFIN = TextPattern.of("chat.diana.griffin",
            "(?i)(?:\\[Lvl\\s*\\d+\\]\\s*)?(?:\\[\\d+✦\\]\\s*)?✦?\\s*Griffin\\s*✦?", "[Lvl 100] Griffin", "Griffin ✦");
    static final List<TextPattern> ALL = List.of(DUG, INACTIVE);

    private GriffinPatterns() {}
}
