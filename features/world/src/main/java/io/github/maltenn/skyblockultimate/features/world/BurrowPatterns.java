package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class BurrowPatterns {
    private BurrowPatterns() {}

    /** Source: SkyHanni GriffinBurrowHelper.kt; OBSERVED */
    public static final TextPattern DUG = TextPattern.anchored("chat.diana.markers_dug", "urrow",
            "(?i)You (?:have )?(?:dug(?: out| up)?|(?<finish>finished|completed)) "
                    + "(?:(?:the|your|an?) )?(?:(?:last|final) )?(?:Griffin )?Burrow(?: chain)?[!.]?"
                    + "\\s*(?:\\(\\s*(?<index>\\d+)\\s*/\\s*(?<length>\\d+)\\s*\\)[!.]?)?",
            "You dug out a Griffin Burrow! (1/4)", "You finished the Griffin Burrow chain! (4/4)",
            "You dug out a Griffin Burrow!", "You finished the Griffin burrow chain! (4/4)",
            "You finished the Griffin burrow chain! (8/8)", "You dug out a Griffin Burrow! (4/8)",
            "You completed a burrow chain!", "You dug up a Griffin Burrow!");
    /** Source: SkyHanni GriffinBurrowHelper.kt; OBSERVED */
    public static final TextPattern POOF = TextPattern.anchored("chat.diana.burrows_cleared", "Poof!",
            "Poof! You have cleared your (?i:griffin burrows)!", "Poof! You have cleared your griffin burrows!");
    /** Source: SBO BurrowDetector.kt, SkyHanni GriffinBurrowHelper.kt; OBSERVED */
    public static final TextPattern DEATH = TextPattern.anchored("chat.diana.own_death", "☠",
            "\\s*☠ You .+", " ☠ You were killed by Minos Hunter.", "☠ You were killed by Minos Champion.",
            " ☠ You burned to death.", " ☠ You fell into the void.");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern SPADE = TextPattern.of("item.diana.spade",
            "(?i)(?=.*spade).*(?:ancestral|archaic|deific).*", "Ancestral Spade", "Ancient Deific Spade");
    public static final List<TextPattern> ALL = List.of(DUG, POOF, DEATH);
}
