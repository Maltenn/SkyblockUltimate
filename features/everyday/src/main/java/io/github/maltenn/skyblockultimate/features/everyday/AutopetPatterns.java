package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The Autopet page of the Pets menu: one icon per rule. */
final class AutopetPatterns {
    private AutopetPatterns() {}

    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED. No recording has a counter in front. */
    static final TextPattern TITLE = TextPattern.anchored("menu.autopet.title", "Autopet",
            "(?:\\(\\d+/\\d+\\) )?Autopet(?: Rules)?", "Autopet");
    /** On the icon at the top. Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern USED = TextPattern.anchored("menu.autopet.used", "Rules used: ",
            "Rules used: (?<used>\\d{1,2})/(?<limit>\\d{1,2})", "Rules used: 4/4");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern NUMBER = TextPattern.anchored("menu.autopet.number", "Autopet Rule #",
            "Autopet Rule #(?<number>\\d{1,2})", "Autopet Rule #1");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern OFF = TextPattern.anchored("menu.autopet.off", "RULE IS DISABLED",
            "RULE IS DISABLED!?", "RULE IS DISABLED!");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern WHEN = TextPattern.anchored("menu.autopet.when", "When:", "When:", "When:");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern EQUIP = TextPattern.anchored("menu.autopet.equip", "Equip: ", "Equip: (?<pet>.+)",
            "Equip: [Lvl 94] Flying Fish", "Equip: [Lvl 100] Scatha ✦");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern HELD = TextPattern.anchored("menu.autopet.held", "Held Item: ", "Held Item: .+",
            "Held Item: Snake Eyes", "Held Item: Rare Mining Growth Boost");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern EDIT = TextPattern.anchored("menu.autopet.edit", "Click to edit rule",
            "Click to edit rule!", "Click to edit rule!");
    /** What follows is the exceptions. Source: Skyblocker ChoosePetLevelAdder.java; OBSERVED */
    static final TextPattern EXCEPT = TextPattern.anchored("menu.autopet.except", "Except if", "Except if:?", "Except if:");
    /**
     * An exception by island. The wiki names both kinds ("Except if in", "Except if NOT in"), the lines themselves are
     * in no recording and no reference; UNVERIFIED
     */
    static final TextPattern PLACE = TextPattern.of("menu.autopet.except_place",
            "(?i)(?:- )?(?:Except if )?(?:you(?:'re| are) )?(?<not>not )?(?:in|on) (?:the )?(?<place>[\\p{L}' -]+?)[.!]?",
            "You are not in the Garden.", "NOT in Hub", "in The Park");

    // The triggers a recording has. Any other is shown and never judged.
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern HOOK = TextPattern.of("menu.autopet.on_hook", "You throw a fishing hook\\.",
            "You throw a fishing hook.");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern ENTER = TextPattern.anchored("menu.autopet.on_enter", "You enter ", "You enter .+\\.",
            "You enter Glacite Tunnels.");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern QUEST = TextPattern.of("menu.autopet.on_quest", "You start a slayer quest\\.",
            "You start a slayer quest.");
    /** Source: live recording 2026-12-14 (Pets, Autopet); VERIFIED */
    static final TextPattern BOSS = TextPattern.of("menu.autopet.on_boss", "Any Slayer Boss spawns\\.",
            "Any Slayer Boss spawns.");
}
