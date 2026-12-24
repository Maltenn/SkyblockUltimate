package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class RiftGuidePatterns {
    private RiftGuidePatterns() {}

    private static final String SEP = "\\s*(?:->|[➜➤→»›>:–-])\\s*";
    // Validate the position of "Rift Guide" before capturing either orientation in the same group.
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern TITLE = TextPattern.of("menu.rift.guide",
            "(?i)\\s*(?:Rift Guide|(?=Rift Guide" + SEP + "|.+" + SEP + "Rift Guide\\s*$)"
                    + "(?:Rift Guide" + SEP + ")?(?<category>.+?)(?:" + SEP + "Rift Guide)?)\\s*",
            "Rift Guide", "Rift Guide ➜ The Beginning", "Village Plaza » Rift Guide");
    /** Source: SkyHanni EnigmaSoulWaypoints.kt; OBSERVED */
    public static final TextPattern NAV = TextPattern.of("menu.rift.guide_nav",
            "(?i)\\s*(?:click (?:here )?to )?(?:(?:go )?back|return)?\\s*(?:to )?(?:the )?Rift Guide"
                    + "(?:" + SEP + "(?<category>.+?))?[!.]?\\s*",
            "To Rift Guide ➜ Wyld Woods", "Back to Rift Guide", "To The Rift Guide", "Return to Rift Guide: First Steps");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern DONE = TextPattern.of("menu.rift.guide_done",
            "(?i)\\s*(?:status:\\s*)?[✓✔]?\\s*(?:objective )?(?:completed?|done|finished)[.!]?\\s*",
            "✓ Objective Complete!", "Status: Completed");
    /** Source: SkyHanni HighlightRiftGuide.kt; OBSERVED */
    public static final TextPattern MISSING = TextPattern.of("menu.rift.guide_missing",
            "(?i)\\s*(?:status:\\s*)?[✗✘✖❌]?\\s*(?:objective )?(?:incomplete|unfinished|"
                    + "not (?:yet )?(?:completed?|done|finished)(?: yet)?)[.!]?\\s*",
            "✖ Not completed yet!", "Status: Incomplete", "✗ Not yet complete");
    // The guide marks a finished entry with a tick in front of its name; seen on its Enigma Souls page.
    /** Source: SkyHanni EnigmaSoulWaypoints.kt ("✔ Enigma: Woods Flower Pot"); OBSERVED */
    public static final TextPattern TICK = TextPattern.of("menu.rift.guide_tick",
            "\\s*[✔✓]\\s*\\S.*", "✔ Enigma: Woods Flower Pot", "✔ Visit the Wizard");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern PROGRESS = TextPattern.of("menu.rift.guide_progress",
            "(?i)\\s*(?:(?:chapter )?(?:progress|objectives(?: completed)?|completed):?\\s*)?"
                    + "(?:(?<done>\\d{1,6})\\s*/\\s*(?<total>\\d{1,6})(?:\\s*\\(\\d+(?:\\.\\d+)?%\\))?"
                    + "|(?<percent>100(?:\\.0+)?|\\d{1,2}(?:\\.\\d+)?)\\s*%)(?: completed?)?\\s*",
            "Objectives: 2 / 7", "Progress: 37.5%", "3/4 (75%)");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern LABEL = TextPattern.of("menu.rift.guide_label",
            "\\s*[✓✔✗✘✖❌]?\\s*(?<label>.+?)(?:\\s*[(\\[]\\d+(?:\\s*/\\s*\\d+|%)?[)\\]])?\\s*",
            "First Steps (3/5)", "✔ Visit the Wizard");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern CLOSE = TextPattern.of("menu.rift.guide_close", "(?i)Close", "Close", "CLOSE");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ROOT = TextPattern.of("menu.rift.guide_root", "(?i)Rift Guide", "Rift Guide", "RIFT GUIDE");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ZONE = TextPattern.of("menu.rift.guide_zone",
            String.join("|", GuideBook.FOLDED_ZONES), GuideBook.FOLDED_ZONES.toArray(String[]::new));
    /** What an objective tells the player to do somewhere; the name of the place follows. Source: no reference; UNVERIFIED */
    static final TextPattern GO = TextPattern.of("menu.rift.guide_go",
            "(?i)\\b(?:(?:talk|speak|trade) (?:to|with)|(?:go|travel|return|climb) to|meet|visit|find|help|enter|explore|reach"
                    + "|discover|defeat)\\s+(?:the )?", "Talk to ", "Visit the ", "Defeat ");
    public static final List<TextPattern> ALL = List.of(TITLE, NAV, DONE, MISSING, TICK, PROGRESS, LABEL);
}
