package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class BeachBallPatterns {
    private BeachBallPatterns() {}

    private static final String NUMBER = "[0-9][0-9,]{0,8}";
    /** The verdict in front, such as AW MAN! or INSANE!. No colon, so that nobody's chat message fits. */
    private static final String VERDICT = "^ *(?:[A-Z][A-Z' ]*! +)?";

    /** Source: SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.start; OBSERVED */
    static final TextPattern START = TextPattern.anchored("chat.beach_ball.start", "Bouncy Beach Ball in the air",
            "^ *BOUNCE BONANZA(?: EX)?! +Keep the (?<giant>Giant )?Bouncy Beach Ball in the air .*$",
            "BOUNCE BONANZA! Keep the Bouncy Beach Ball in the air for as long as you can by bouncing it on your head!",
            "BOUNCE BONANZA EX! Keep the Giant Bouncy Beach Ball in the air for 60 seconds by bouncing it on your"
                    + " and other players heads!");

    /** Source: SkyHanni BeachBallCatchHelper.kt event.year-of-the-seal.beachball.actionbar.bounces; OBSERVED */
    static final TextPattern BAR = TextPattern.anchored("action.beach_ball.bounces", "Bounces: ",
            "(?:.* )?Bounces: (?<bounces>" + NUMBER + ")(?: .*)?",
            "62,085/1,710     Bounces: 8     297/297 Mana");

    /** Source: SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.result.normal; OBSERVED */
    static final TextPattern RESULT = TextPattern.anchored("chat.beach_ball.result", "You kept the Bouncy Beach Ball",
            VERDICT + "You kept the Bouncy Beach Ball in the air for (?<bounces>" + NUMBER
                    + ") bounces? and earned (?<treats>" + NUMBER + ") Fishy Treat.*$",
            "AW MAN! You kept the Bouncy Beach Ball in the air for 0 bounces and earned 1 Fishy Treat!",
            "INSANE! You kept the Bouncy Beach Ball in the air for 187 bounces and earned 20 Fishy Treats!");

    /** Source: SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.result.giant; OBSERVED */
    static final TextPattern GIANT_RESULT = TextPattern.anchored("chat.beach_ball.giant_result",
            "Giant Bouncy Beach Ball was kept",
            VERDICT + "The Giant Bouncy Beach Ball was kept in the air for (?<bounces>" + NUMBER
                    + ") bounces? and " + NUMBER + " unique players? ha(?:ve|s) participated, rewarding you with (?<treats>"
                    + NUMBER + ") extra Fishy Treat.*$",
            "AW MAN! The Giant Bouncy Beach Ball was kept in the air for 0 bounces and 0 unique players have"
                    + " participated, rewarding you with 5 extra Fishy Treats!");
}
