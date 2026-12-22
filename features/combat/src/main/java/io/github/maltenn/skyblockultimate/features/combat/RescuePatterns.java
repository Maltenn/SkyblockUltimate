package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RescuePatterns {
    /** Source: SkyHanni crimson.rescue.recruiter; OBSERVED */
    static final TextPattern RECRUITER = literal("chat.combat.rescue_recruiter", "Rescue Recruiter",
            "[NPC] Rescue Recruiter: You want to help us rescue a hostage from those filthy brutes over there?");

    /** Source: SkyHanni crimson.rescue.start; OBSERVED */
    static final TextPattern START = literal("chat.combat.rescue_start", "Undercover Agent",
            "[NPC] Undercover Agent: Here's what you need to do.");

    /** Source: SkyHanni crimson.rescue.caught; OBSERVED */
    static final TextPattern CAUGHT = literal("chat.combat.rescue_caught", "guards captured",
            "The guards captured you and threw you out.");

    /** Source: SkyHanni crimson.rescue.cancel.timeout; OBSERVED */
    static final TextPattern TIMEOUT = literal("chat.combat.rescue_timeout", "found someone else",
            "You took too long and the agents found someone else.");

    /** Source: SkyHanni crimson.rescue.cancel.afraid; OBSERVED */
    static final TextPattern AFRAID = literal("chat.combat.rescue_afraid", "too dangerous",
            "[NPC] Undercover Agent: It's too dangerous for you?");

    /** Source: SkyHanni crimson.rescue.cancel.run-away; OBSERVED */
    static final TextPattern LEFT = literal("chat.combat.rescue_left", "failed your rescue",
            "You left the area and failed your rescue mission.");

    /** Source: SkyHanni crimson.reputationhelper.quest.chat.completed; OBSERVED */
    static final TextPattern DONE = TextPattern.anchored("chat.combat.faction_quest_done", "You completed your",
            "You completed your (?<type>\\w+) quest! Visit the Town Board to claim the rewards.*",
            "You completed your rescue quest! Visit the Town Board to claim the rewards,",
            "You completed your Dojo quest! Visit the Town Board to claim the rewards.");

    /** Source: SkyHanni crimson.rescue.menu; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.rescue_title", "Rescue", "Rescue");

    /** Source: SkyHanni crimson.rescue.tier; OBSERVED */
    static final TextPattern TIER = TextPattern.of("menu.combat.rescue_tier", "(?<tier>[ⓈⒶⒷⒸⒹ]) Rescue Mission",
            "Ⓒ Rescue Mission", "Ⓐ Rescue Mission", "Ⓢ Rescue Mission", "Ⓑ Rescue Mission", "Ⓓ Rescue Mission");

    /** Source: SkyHanni crimson.reputationhelper.tablist.quest-no-color; OBSERVED */
    static final TextPattern QUEST = TextPattern.of("tab.combat.rescue_quest",
            "\\s*(?<status>[✖✔]) Rescue Mission(?: x\\d+)?", " ✖ Rescue Mission", " ✔ Rescue Mission");

    static final List<TextPattern> ALL = List.of(RECRUITER, START, CAUGHT, TIMEOUT, AFRAID, LEFT, DONE, TITLE, TIER, QUEST);

    private static TextPattern literal(String key, String anchor, String line) {
        return TextPattern.anchored(key, anchor, "\\Q" + line + "\\E", line);
    }

    static String letter(String glyph) {
        return String.valueOf("SABCD".charAt("ⓈⒶⒷⒸⒹ".indexOf(glyph)));
    }

    private RescuePatterns() {}
}
