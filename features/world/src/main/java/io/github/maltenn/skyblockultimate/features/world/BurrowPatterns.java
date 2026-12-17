package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified. Independent override key from the Griffin pet reminder. */
public final class BurrowPatterns {
    private BurrowPatterns() {}

    public static final TextPattern DUG = TextPattern.anchored("chat.diana.markers_dug", "urrow",
            "(?i)You (?:have )?(?:dug(?: out| up)?|finished|completed) "
                    + "(?:(?:the|your|an?) )?(?:(?:last|final) )?(?:Griffin )?Burrow(?: chain)?[!.]?"
                    + "(?:\\s*\\(\\s*(?<index>\\d+)\\s*/\\s*(?<length>\\d+)\\s*\\)[!.]?)?",
            "You dug out a Griffin Burrow! (1/4)", "You finished the Griffin Burrow chain! (4/4)",
            "You completed a burrow chain!", "You dug up a Griffin Burrow!");
    public static final List<TextPattern> ALL = List.of(DUG);
}
