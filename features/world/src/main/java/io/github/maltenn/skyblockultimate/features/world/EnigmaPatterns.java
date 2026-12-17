package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Candidate Rift Guide and chat forms, pending a recording. */
public final class EnigmaPatterns {
    private EnigmaPatterns() {}

    public static final TextPattern FOUND = TextPattern.anchored("chat.rift.soul_found", "SOUL!",
            "\\s*SOUL!\\s+You (?:have )?unlocked an Enigma Soul[!.]?\\s*",
            "SOUL! You unlocked an Enigma Soul!", "SOUL! You have unlocked an Enigma Soul!");
    public static final TextPattern COUNT = TextPattern.anchored("chat.rift.soul_count", "Souls",
            "\\s*You have found (?<found>\\d{1,4})\\s*/\\s*(?<total>\\d{1,4}) Souls in the Rift Dimension[!.]?\\s*",
            "You have found 31/52 Souls in the Rift Dimension!", "You have found 1/52 Souls in the Rift Dimension!");
    public static final TextPattern ALREADY = TextPattern.anchored("chat.rift.soul_already", "already",
            "(?i)\\s*(?:SOUL! )?(?:You(?: have|'ve)? already (?:found|unlocked) (?:this|that) (?:Enigma )?Soul"
                    + "|(?:This|That) (?:Enigma )?Soul (?:has been|was|is) already (?:found|unlocked))[!.]?\\s*",
            "You already found this Enigma Soul!", "You have already unlocked that Soul.");
    public static final TextPattern TITLE = TextPattern.of("menu.rift.enigma_souls",
            "(?i)\\s*(?:(?<zone>.+?)\\s*(?:[-:➜»›>]|\\s)\\s*)?Enigma Souls\\s*",
            "Wyld Woods ➜ Enigma Souls", "Enigma Souls");
    public static final TextPattern ITEM = TextPattern.of("menu.rift.soul_item",
            "\\s*[✔✓✖✗]?\\s*(?:[^:]{1,32}:\\s*)?(?<name>\\S(?:.*?\\S)?)\\s*",
            "✔ Enigma Soul: Tough Bark", "Tough Bark");
    public static final TextPattern DONE = TextPattern.of("menu.rift.soul_done",
            "(?i)\\s*(?:Status:\\s*)?[✔✓]?\\s*(?:completed?|found|unlocked|done)[!.]?\\s*",
            "✔ Completed!", "Status: Found");
    public static final TextPattern MISSING = TextPattern.of("menu.rift.soul_missing",
            "(?i)\\s*(?:Status:\\s*)?[✖✗✘]?\\s*(?:incomplete|not (?:yet )?(?:completed?|found|unlocked|done)|missing)[!.]?\\s*",
            "✖ Not completed", "Status: Not Found");

    public static final List<TextPattern> ALL = List.of(FOUND, COUNT, ALREADY, TITLE, ITEM, DONE, MISSING);
}
