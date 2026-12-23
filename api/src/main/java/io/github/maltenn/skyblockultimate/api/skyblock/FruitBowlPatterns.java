package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Fruit Bowl chat and lore. Source: SkyHanni FruitBowlFeatures.kt, misc.fruit-bowl; OBSERVED. */
@Experimental
public final class FruitBowlPatterns {
    public static final TextPattern ASKED = TextPattern.anchored("chat.fruit_bowl.asked", "FRUIT BOWL!",
            "FRUIT BOWL! (?:.{1,40} )?(?<player>[A-Za-z0-9_]{1,16})'s? profile name is (?<name>[A-Za-z]+)!",
            "FRUIT BOWL! [MVP+] L1nker01's profile name is Grapes!");
    public static final TextPattern DUPLICATE = TextPattern.anchored("chat.fruit_bowl.duplicate", "in your bowl",
            "You already found this profile name in your bowl!", "You already found this profile name in your bowl!");
    public static final TextPattern ADDED = TextPattern.anchored("chat.fruit_bowl.added", "added to the fruit bowl",
            "(?<name>[A-Za-z]+) has been added to the fruit bowl!", "Grapes has been added to the fruit bowl!");
    public static final TextPattern COMPLETE = TextPattern.anchored("chat.fruit_bowl.complete", "FRUITALICIOUS!",
            "FRUITALICIOUS! You completed your fruit bowl!", "FRUITALICIOUS! You completed your fruit bowl!");
    /** The line before the names. */
    public static final TextPattern MISSING = TextPattern.of("lore.fruit_bowl.missing",
            "Names? missing:", "Names missing:", "Name missing:");
    /** One line of names. A comma at its end means the next line has more. */
    public static final TextPattern NAMES = TextPattern.of("lore.fruit_bowl.names",
            "[A-Za-z]+(?:, [A-Za-z]+)*(?<more>,)?",
            "Papaya", "Lime, Mango", "Blueberry, Cucumber, Grapes, Kiwi, Lime, Mango,");

    private FruitBowlPatterns() {}
}
