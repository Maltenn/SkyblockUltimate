package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class KuudraCues {
    private KuudraCues() {}

    /** Source: SkyHanni KuudraApi.kt; OBSERVED */
    static final TextPattern TIER = TextPattern.of("sidebar.dungeon.kuudra_tier",
            "^\\s*(?:[^\\w\\s]\\s*)?Kuudra's Hollow \\(T(?<tier>[1-5])\\)\\s*$",
            " ⏣ Kuudra's Hollow (T5)", " ⏣ Kuudra's Hollow (T2)");
    /** Source: Skyblocker Kuudra.java; OBSERVED */
    static final TextPattern START = TextPattern.of("chat.dungeon.kuudra_start",
            "^\\[NPC] Elle: ARGH! All of the supplies fell into the lava!.*$",
            "[NPC] Elle: ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!");
    /** Source: Skyblocker Kuudra.java, Odin SplitsManager.kt; OBSERVED */
    static final TextPattern READY = TextPattern.of("chat.dungeon.kuudra_ready",
            "^\\[NPC] Elle: Phew! The Ballista is finally ready!.*$",
            "[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!");
    /** Source: Skyblocker Kuudra.java; OBSERVED */
    static final TextPattern LAIR = TextPattern.of("chat.dungeon.kuudra_lair",
            "^\\[NPC] Elle: What just happened!?\\?.*$",
            "[NPC] Elle: What just happened!? Is this Kuudra's real lair?",
            "[NPC] Elle: What just happened? Is this Kuudra's real lair?");
    /** Source: SkyHanni KuudraApi.kt chat.complete; OBSERVED */
    static final TextPattern DOWN = TextPattern.of("chat.dungeon.kuudra_down",
            "^\\s*KUUDRA DOWN!\\s*$", "KUUDRA DOWN!", "    KUUDRA DOWN!  ");
    /** Source: Odin SplitsManager.kt, KuudraUtils.kt; OBSERVED */
    static final TextPattern SUPPLIES = TextPattern.of("chat.dungeon.kuudra_supplies_done",
            "^\\[NPC] Elle: OMG! Great work collecting my supplies!.*$",
            "[NPC] Elle: OMG! Great work collecting my supplies!");
    /** Source: Odin SplitsManager.kt (the pods), Elle's line has no reference; OBSERVED */
    static final TextPattern STUN = TextPattern.of("chat.dungeon.kuudra_stunned",
            "^(?:(?:\\[NPC] Elle: )?That looks like it hurt!.*|(?:\\[[^\\]]+] )?\\w{1,16} destroyed one of Kuudra's pods!)$",
            "Player1 destroyed one of Kuudra's pods!",
            "[NPC] Elle: That looks like it hurt! Quickly, while Kuudra is distracted shoot him with the Ballista!",
            "That looks like it hurt! Quickly, while Kuudra is distracted shoot him with the Ballista!");

    static List<SplitCues.Step> route(int tier) {
        var supplies = new SplitCues.Step("Supplies", SUPPLIES);
        var build = new SplitCues.Step("Build", READY);
        var stun = new SplitCues.Step("Stun", STUN);
        var kill = new SplitCues.Step("Kill", DOWN);
        return switch (tier) {
            case 1, 2 -> List.of(supplies, build, kill);
            case 3, 4 -> List.of(supplies, build, stun, kill);
            case 5 -> List.of(supplies, build, stun, new SplitCues.Step("Damage", LAIR),
                    new SplitCues.Step("Lair", DOWN));
            default -> throw new IllegalArgumentException("Unknown tier " + tier);
        };
    }
}
