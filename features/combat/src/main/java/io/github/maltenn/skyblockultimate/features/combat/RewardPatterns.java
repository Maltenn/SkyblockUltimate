package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Candidate wording until a kill, a call and a claim have been recorded. */
public final class RewardPatterns {
    private RewardPatterns() {}

    public static final TextPattern HINT = TextPattern.anchored("chat.combat.slayer_claim_hint", "Maddox",
            "\\s*[^\\w\\s]?\\s*(?i:(?:go (?:and )?)?talk to )Maddox(?: the Slayer)? to claim (?:your )?"
                    + SlayerLevel.WORD + " Slayer (?:XP|LVL|level(?: rewards?)?)[!.]*\\s*",
            "   ➜ Talk to Maddox to claim your Wolf Slayer XP!",
            "Go and talk to Maddox to claim your Zombie Slayer XP.");
    public static final TextPattern CANCELLED = TextPattern.of("chat.combat.slayer_cancelled",
            "(?i)\\s*(?:slayer quest (?:has been |was )?cancell?ed|you (?:have )?cancell?ed (?:your |the )?slayer quest)[!.]*\\s*",
            " SLAYER QUEST CANCELLED!", "You cancelled your Slayer Quest!");
    public static final TextPattern PHONE = TextPattern.anchored("chat.combat.maddox_phone", "Maddox",
            "\\s*\\[NPC] Maddox(?: the Slayer)?:\\s*✆.*",
            "[NPC] Maddox: ✆ Hello?", "[NPC] Maddox the Slayer: ✆ Hey, what do you need?");
    public static final TextPattern NO_ANSWER = TextPattern.of("chat.combat.maddox_no_answer",
            "(?i)\\s*(?:✆\\s*(?:no answer|(?:seems like |hey )?it['’]s not picking up(?: stop trying)?)"
                    + "|(?:✆\\s*)?(?:it['’]s too late now, )?the phone line is off[!.]?(?: call again)?)[!.]*\\s*",
            "✆ No answer.", "✆ Seems like it's not picking up!", "✆ HEY IT'S NOT PICKING UP STOP TRYING!",
            "It's too late now, the phone line is off! Call again!");
    public static final TextPattern NO_RECEPTION = TextPattern.of("chat.combat.maddox_no_reception",
            "(?i)\\s*(?:✆\\s*)?(?:there is )?no reception(?: (?:in )?here)?[!.]*\\s*",
            "There is no reception in here!", "✆ No reception here!");
    public static final TextPattern REWARDS = TextPattern.of("menu.combat.slayer_level_rewards",
            "\\s*" + SlayerLevel.WORD + "(?i:(?: Slayer)?\\s+(?:LVL|Level|Leveling) Rewards)\\s*",
            "Zombie Slayer LVL Rewards", "Wolf LVL Rewards");
    public static final TextPattern CLAIMABLE = TextPattern.of("menu.combat.slayer_reward_claimable",
            "(?i)\\s*(?:[➜▶»]\\s*)?click (?:here )?to claim\\b.*",
            "Click to claim!", "Click here to claim rewards!");

    public static final List<TextPattern> ALL = List.of(HINT, CANCELLED, PHONE, NO_ANSWER, NO_RECEPTION,
            REWARDS, CLAIMABLE);
}
