package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class RarePatterns {
    private RarePatterns() {}

    /** Source: SkyHanni DianaApi.kt; OBSERVED */
    public static final TextPattern MOB = TextPattern.of("mob.diana.rare",
            "(?:[A-Z][a-zA-Z'-]* ){0,2}(?<kind>(?i:Minos Inquisitor|Sphinx|Manticore|King Minos))\\s*",
            "Minos Inquisitor", "Exalted Minos Inquisitor", "Sphinx", "Ancient Sphinx",
            "Manticore", "Fierce Manticore", "King Minos", "Ancient Royal King Minos");

    /** Source: SkyHanni GriffinBurrowHelper.kt; OBSERVED */
    public static final TextPattern DUG = TextPattern.anchored("chat.diana.creature_dug", "You dug out",
            "(?!RARE DROP!|Wow!)[A-Za-z'-]{1,16}(?: [A-Za-z'-]{1,16}){0,2}! You dug out (?:an? |the )?"
                    + "(?<name>[A-Za-z][A-Za-z'-]*(?: [A-Za-z][A-Za-z'-]*)*)!",
            "Uh oh! You dug out a Gaia Construct!", "Oi! You dug out a Minos Inquisitor!",
            "Oi! You dug out Siamese Lynxes!", "Woah! You dug out a Cretan Bull!",
            "Danger! You dug out a Cretan Bull!", "Uh oh! You dug out a Minos Inquisitor!",
            "Oh no! You dug out a Minos Inquisitor!", "Whoa! You dug out King Minos!",
            "Look out! You dug out a Gaia Construct!", "What a surprise! You dug out a Sphinx!");

    /** Source: SkyHanni DianaApi.kt, SkyHanni CurrentPetApi.kt; OBSERVED */
    static final TextPattern GRIFFIN = TextPattern.of("pet.diana.griffin",
            "(?i).*griffin.*", "Griffin", "[Lvl 100] Griffin");
    public static final List<TextPattern> ALL = List.of(MOB, DUG);
}
