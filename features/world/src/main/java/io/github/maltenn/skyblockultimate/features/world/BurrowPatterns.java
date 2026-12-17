package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class BurrowPatterns {
    private BurrowPatterns() {}

    /** Source: SkyHanni GriffinBurrowHelper.kt; OBSERVED */
    public static final TextPattern DUG = TextPattern.anchored("chat.diana.markers_dug", "urrow",
            "(?i)You (?:have )?(?:dug(?: out| up)?|finished|completed) "
                    + "(?:(?:the|your|an?) )?(?:(?:last|final) )?(?:Griffin )?Burrow(?: chain)?[!.]?"
                    + "(?:\\s*\\(\\s*(?<index>\\d+)\\s*/\\s*(?<length>\\d+)\\s*\\)[!.]?)?",
            "You dug out a Griffin Burrow! (1/4)", "You finished the Griffin Burrow chain! (4/4)",
            "You dug out a Griffin Burrow!", "You finished the Griffin burrow chain! (4/4)",
            "You finished the Griffin burrow chain! (8/8)", "You dug out a Griffin Burrow! (4/8)",
            "You completed a burrow chain!", "You dug up a Griffin Burrow!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern SPADE = TextPattern.of("item.diana.spade",
            "(?i)(?=.*spade).*(?:ancestral|archaic|deific).*", "Ancestral Spade", "Ancient Deific Spade");
    public static final List<TextPattern> ALL = List.of(DUG);
}
