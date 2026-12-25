package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PromptPatterns {
    private static final String NPC = "(?:\\[NPC] [^:\\[]+:\\s*)?";
    private static final String START = "(?i)^\\s*" + NPC;
    private static final String GAP = "(?:\\s*[-–—]\\s*|\\s+)";
    private static final String OPTION = "\\[[^\\[\\]]{1,80}]";
    private static final String ARROW = "(?:[➜\\p{Co}]\\s*)?";
    private static final String YES_BRACKET = "\\[\\s*(?:yes|accept|confirm)\\s*]";
    private static final String NO_BRACKET = "\\[\\s*(?:no|decline|cancel)\\s*]";

    /** Source: Skyblocker ConfirmationPromptHelper.java; OBSERVED */
    static final TextPattern YES_NO = TextPattern.anchored("chat.prompt.yes_no", "[",
            START + "(?:(?<question>[^\\[]+?\\?)\\s*)?(?<choices>" + YES_BRACKET + GAP + NO_BRACKET + "|" + NO_BRACKET + GAP + YES_BRACKET + ")\\s*$",
            "[YES] - [NO]", "Take the hunt? [No] [Yes]");
    /** Source: SkyHanni TrevorFeatures.kt, CarnivalQuickStart.kt (one choice a line behind an arrow); OBSERVED */
    static final TextPattern OPTIONS = TextPattern.anchored("chat.prompt.options", "[",
            START + "(?:(?<question>[^\\[]+?\\?)\\s*)?(?:please )?(?:click|select|pick|choose) "
                    + "(?:on )?(?:one of )?(?:the following |the |an? |one )?(?:options?|choices?|answers?)(?: below)?"
                    + "[:.!]?\\s*(?<choices>" + ARROW + OPTION + "(?:" + GAP + ARROW + OPTION + "){1,63})\\s*$",
            "Click an option: [Forest] [Caves]", "Select one of the following options: [Trade] - [Leave]",
            "Click an option: [YES] - [NO]",
            "Select an option: \n  ➜ [Sure thing, partner!] \n  ➜ [Could ya tell me the rules again?] "
                    + "\n  ➜ [I'd like to do somthin' else fer now.] ");
    // The live ring line names no caller. The named-caller forms after it have no reference.
    /** Source: SkyHanni AbiphoneFeatures.kt (ring line); OBSERVED */
    static final TextPattern CALL = TextPattern.anchored("chat.prompt.call", "[",
            "(?i)^\\s*(?:✆\\s*(?:RING\\.{3}\\s*){1,3}|(?:☏\\s*)?(?:\\[Abiphone]\\s*)?"
                    + "(?=(?:incoming (?:Abiphone )?call from |[^\\[]+ is calling\\b))"
                    + "(?:incoming (?:Abiphone )?call from )?(?<caller>[\\w' -]{1,48}?)"
                    + "(?: is calling(?: you)?(?: on your Abiphone)?)?[!:.]*\\s*)"
                    + "(?<choices>\\[(?:click (?:here )?to )?(?:pick up|answer|accept call)])\\s*$",
            "[Abiphone] Trevor is calling! [Pick Up]", "Incoming Abiphone call from Maddox! [Answer]",
            "✆ RING...  [PICK UP]", "✆ RING... RING...  [PICK UP]", "✆ RING... RING... RING...  [PICK UP]");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern REQUEUE = TextPattern.anchored("chat.prompt.requeue", "[",
            "(?i)^\\s*(?=[^\\]]*\\b(?:re-?queue|queue again)\\b)"
                    + "(?:(?:click here to |would you like to |do you want to )?(?:re-?queue|queue again)(?: for (?<what>[^\\[!?:]+?))?[!?:.]?\\s*)?"
                    + "(?<choices>\\[(?:(?:click (?:here )?to )?(?:re-?queue|queue again)(?: for [^\\]]+)?|click here)])\\s*$",
            "Queue again for Kuudra? [Requeue]", "Requeue for The Catacombs? [Click here]");
    /** Source: SkyHanni AcceptLastPartyInvite.kt ("has invited you to join their party!"); OBSERVED. The other words: no reference. */
    static final TextPattern INVITE = TextPattern.of("chat.prompt.invite",
            "(?i)(?:.*has )?invited you to join(?: .*)?|party invit(?:e|ation)|join the party|trade request|duel (?:request|invite)",
            "[MVP+] Name has invited you to join their party!", "party invitation", "join the party", "trade request", "duel invite");
    /** Source: SkyHanni GardenVisitorChat.kt; OBSERVED */
    static final TextPattern SPEAKER = TextPattern.of("chat.prompt.npc", "\\[NPC] .+", "[NPC] Trevor: Ready?");
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern PLAYER = TextPattern.of("chat.prompt.player",
            "(?i)^(?:(?:party|guild|co-?op|officer)\\s*>|(?:from|to)\\s+|(?:\\[[^\\]]+]\\s*)*\\w{1,16}\\s*:)", "Party >", "From ", "[VIP] Steve:");
    /** Source: Skyblocker ConfirmationPromptHelper.java; OBSERVED */
    static final TextPattern BRACKET = TextPattern.of("chat.prompt.bracket",
            "\\[([^\\[\\]]+)]", "[YES]", "[Yes]", "[No]",
            "[Aye sure do!]", "[You guessed it!]", "[Sure thing, partner!]");
    /** Source: Skyblocker ConfirmationPromptHelper.java, SkyHanni AbiphoneFeatures.kt; OBSERVED */
    static final TextPattern YES = TextPattern.of("chat.prompt.answer_yes",
            "(?i)yes|aye sure do!|you guessed it!|sure thing, partner!|pick up",
            "YES", "Yes", "Aye sure do!", "You guessed it!", "Sure thing, partner!", "PICK UP");
    /** Source: Skyblocker ConfirmationPromptHelper.java, SkyHanni TrevorFeatures.kt; OBSERVED */
    static final TextPattern NO = TextPattern.of("chat.prompt.answer_no", "(?i)no", "NO", "No");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern YES_GUESS = TextPattern.of("chat.prompt.answer_yes_guess",
            "(?i)accept|confirm|answer|accept call|(?:click (?:here )?to )(?:answer|pick up|accept call)",
            "Accept", "Confirm", "Answer", "Click to answer", "Click here to pick up");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern NO_GUESS = TextPattern.of("chat.prompt.answer_no_guess",
            "(?i)decline|cancel", "Decline", "Cancel");
    // Only ever asks for a second press, so it is wide on purpose.
    /** Source: no reference; UNVERIFIED */
    static final TextPattern COSTLY = TextPattern.of("chat.prompt.costly",
            "(?i)\\b(?:coins?|trad(?:e|es|ing)|bits|gems|motes|brass|copper|costs?|price|pay|paid|buy|purchase|sell|sold|spend|"
                    + "donate|sacrifice|delete|destroy|reset|remove|lose|give|exchange|swap|fee)\\b|\\d[\\d,.]*\\s*[kmb]\\b",
            "coins", "trade", "Trade", "bits", "buy", "sell", "500k", "1.5M", "2,000 k");
    static final List<TextPattern> ALL = List.of(YES_NO, OPTIONS, CALL, REQUEUE);

    private PromptPatterns() {}
}
