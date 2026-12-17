package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Candidate menu forms pending a live Guide capture. */
public final class RiftGuidePatterns {
    private RiftGuidePatterns() {}

    private static final String SEP = "\\s*(?:->|[➜➤→»›>:–-])\\s*";
    // Validate the position of "Rift Guide" before capturing either orientation in the same group.
    public static final TextPattern TITLE = TextPattern.of("menu.rift.guide",
            "(?i)\\s*(?:Rift Guide|(?=Rift Guide" + SEP + "|.+" + SEP + "Rift Guide\\s*$)"
                    + "(?:Rift Guide" + SEP + ")?(?<category>.+?)(?:" + SEP + "Rift Guide)?)\\s*",
            "Rift Guide", "Rift Guide ➜ The Beginning", "Village Plaza » Rift Guide");
    public static final TextPattern NAV = TextPattern.of("menu.rift.guide_nav",
            "(?i)\\s*(?:click (?:here )?to )?(?:(?:go )?back|return)?\\s*(?:to )?(?:the )?Rift Guide"
                    + "(?:" + SEP + "(?<category>.+?))?[!.]?\\s*",
            "Back to Rift Guide", "To The Rift Guide", "Return to Rift Guide: First Steps");
    public static final TextPattern DONE = TextPattern.of("menu.rift.guide_done",
            "(?i)\\s*(?:status:\\s*)?[✓✔]?\\s*(?:objective )?(?:completed?|done|finished)[.!]?\\s*",
            "✓ Objective Complete!", "Status: Completed");
    public static final TextPattern MISSING = TextPattern.of("menu.rift.guide_missing",
            "(?i)\\s*(?:status:\\s*)?[✗✘✖❌]?\\s*(?:objective )?(?:incomplete|unfinished|"
                    + "not (?:yet )?(?:completed?|done|finished)(?: yet)?)[.!]?\\s*",
            "Status: Incomplete", "✗ Not yet complete");
    public static final TextPattern PROGRESS = TextPattern.of("menu.rift.guide_progress",
            "(?i)\\s*(?:(?:chapter )?(?:progress|objectives(?: completed)?|completed):?\\s*)?"
                    + "(?:(?<done>\\d{1,6})\\s*/\\s*(?<total>\\d{1,6})(?:\\s*\\(\\d+(?:\\.\\d+)?%\\))?"
                    + "|(?<percent>100(?:\\.0+)?|\\d{1,2}(?:\\.\\d+)?)\\s*%)(?: completed?)?\\s*",
            "Objectives: 2 / 7", "Progress: 37.5%", "3/4 (75%)");
    public static final TextPattern LABEL = TextPattern.of("menu.rift.guide_label",
            "\\s*[✓✔✗✘✖❌]?\\s*(?<label>.+?)(?:\\s*[(\\[]\\d+(?:\\s*/\\s*\\d+|%)?[)\\]])?\\s*",
            "First Steps (3/5)", "✔ Visit the Wizard");

    public static final List<TextPattern> ALL = List.of(TITLE, NAV, DONE, MISSING, PROGRESS, LABEL);
}
