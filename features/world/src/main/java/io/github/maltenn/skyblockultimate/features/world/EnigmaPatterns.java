package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class EnigmaPatterns {
    private EnigmaPatterns() {}

    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern FOUND = TextPattern.anchored("chat.rift.soul_found", "SOUL!",
            "\\s*SOUL!\\s+You (?:have )?unlocked an Enigma Soul[!.]?\\s*",
            "SOUL! You unlocked an Enigma Soul!", "SOUL! You have unlocked an Enigma Soul!");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern COUNT = TextPattern.anchored("chat.rift.soul_count", "Souls",
            "\\s*You have found (?<found>\\d{1,4})\\s*/\\s*(?<total>\\d{1,4}) Souls in the Rift Dimension[!.]?\\s*",
            "You have found 31/52 Souls in the Rift Dimension!", "You have found 1/52 Souls in the Rift Dimension!");
    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern ALREADY = TextPattern.anchored("chat.rift.soul_already", "already",
            "(?i)\\s*(?:SOUL! )?(?:You(?: have|'ve)? already (?:found|unlocked) (?:this|that) (?:Enigma )?Soul"
                    + "|(?:This|That) (?:Enigma )?Soul (?:has been|was|is) already (?:found|unlocked))[!.]?\\s*",
            "You have already found that Enigma Soul!", "You already found this Enigma Soul!", "You have already unlocked that Soul.");
    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern TITLE = TextPattern.of("menu.rift.enigma_souls",
            "(?i)\\s*(?:(?<zone>.+?)\\s*(?:[-:➜»›>]|\\s)\\s*)?Enigma Souls\\s*",
            "Rift Guide ➜ Enigma Souls", "Wyld Woods ➜ Enigma Souls", "Enigma Souls");
    // Only "Enigma: <name>" items are souls; the tick in front marks a found one (SkyHanni).
    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern ITEM = TextPattern.of("menu.rift.soul_item",
            "\\s*(?<done>[✔✓]\\s*)?Enigma(?: Soul)?:\\s*(?<name>\\S(?:.*?\\S)?)\\s*",
            "Enigma: Tough Bark", "✔ Enigma: Woods Flower Pot");
    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern MISSING = TextPattern.of("menu.rift.soul_missing",
            "(?i)\\s*(?:Status:\\s*)?[✖✗✘]?\\s*(?:incomplete|not (?:yet )?(?:completed?|found|unlocked|done)(?: yet)?|missing)[!.]?\\s*",
            "✖ Not completed yet!", "✖ Not completed", "Status: Not Found");

    /** Source: SkyHanni WoodenButtonsHelper.kt; OBSERVED */
    public static final TextPattern BUTTON = TextPattern.anchored("chat.rift.button_hit", "wooden buttons",
            "\\s*You have hit (?<count>\\d{1,2})\\s*/\\s*56 of the wooden buttons[!.]?\\s*",
            "You have hit 1/56 of the wooden buttons!", "You have hit 10/56 of the wooden buttons!");
    /** Source: SkyHanni WoodenButtonsHelper.kt; OBSERVED */
    public static final TextPattern BUTTONS_DONE = TextPattern.anchored("chat.rift.buttons_done", "wooden buttons",
            "\\s*You've hit all 56 wooden buttons[!.]?\\s*",
            "You've hit all 56 wooden buttons!");

    public static final List<TextPattern> ALL = List.of(FOUND, COUNT, ALREADY, TITLE, ITEM, MISSING, BUTTON, BUTTONS_DONE);
}
