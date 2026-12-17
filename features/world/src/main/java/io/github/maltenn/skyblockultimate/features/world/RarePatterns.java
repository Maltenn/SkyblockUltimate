package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until a ritual recording includes the dig and the fighting tag. */
public final class RarePatterns {
    private RarePatterns() {}

    public static final TextPattern MOB = TextPattern.of("mob.diana.rare",
            "(?:[A-Z][a-zA-Z'-]* ){0,2}(?<kind>(?i:Minos Inquisitor|Sphinx|Manticore|King Minos))",
            "Minos Inquisitor", "Exalted Minos Inquisitor", "Sphinx", "Ancient Sphinx",
            "Manticore", "Fierce Manticore", "King Minos", "Ancient Royal King Minos");

    public static final TextPattern DUG = TextPattern.anchored("chat.diana.creature_dug", "You dug out",
            "[A-Za-z'-]{1,16}(?: [A-Za-z'-]{1,16}){0,2}! You dug out (?:an? |the )?"
                    + "(?<name>[A-Za-z][A-Za-z'-]*(?: [A-Za-z][A-Za-z'-]*)*)!",
            "Oh no! You dug out a Minos Inquisitor!", "Whoa! You dug out King Minos!",
            "Look out! You dug out a Gaia Construct!", "What a surprise! You dug out a Sphinx!");

    public static final List<TextPattern> ALL = List.of(MOB, DUG);
}
