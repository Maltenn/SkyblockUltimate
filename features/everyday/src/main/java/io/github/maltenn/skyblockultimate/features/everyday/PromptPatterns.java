package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Synthetic examples until we record the offers. All four require a bracket. */
final class PromptPatterns {
    private static final String NPC = "(?:\\[NPC] [^:\\[]+:\\s*)?";
    private static final String START = "(?i)^\\s*" + NPC;
    private static final String GAP = "(?:\\s*[-–—]\\s*|\\s+)";
    private static final String OPTION = "\\[[^\\[\\]]{1,80}]";
    private static final String YES = "\\[\\s*(?:yes|accept|confirm)\\s*]";
    private static final String NO = "\\[\\s*(?:no|decline|cancel)\\s*]";

    static final TextPattern YES_NO = TextPattern.anchored("chat.prompt.yes_no", "[",
            START + "(?:(?<question>[^\\[]+?\\?)\\s*)?(?<choices>" + YES + GAP + NO + "|" + NO + GAP + YES + ")\\s*$",
            "[YES] - [NO]", "Take the hunt? [No] [Yes]");
    static final TextPattern OPTIONS = TextPattern.anchored("chat.prompt.options", "[",
            START + "(?:(?<question>[^\\[]+?\\?)\\s*)?(?:please )?(?:click|select|pick|choose) "
                    + "(?:on )?(?:one of )?(?:the following |the |an? |one )?(?:options?|choices?|answers?)(?: below)?"
                    + "[:.!]?\\s*(?<choices>" + OPTION + "(?:" + GAP + OPTION + "){1,63})\\s*$",
            "Click an option: [Forest] [Caves]", "Select one of the following options: [Trade] - [Leave]");
    static final TextPattern CALL = TextPattern.anchored("chat.prompt.call", "[",
            "(?i)^\\s*(?:☏\\s*)?(?:\\[Abiphone]\\s*)?"
                    + "(?=(?:incoming (?:Abiphone )?call from |[^\\[]+ is calling\\b))"
                    + "(?:incoming (?:Abiphone )?call from )?(?<caller>[\\w' -]{1,48}?)"
                    + "(?: is calling(?: you)?(?: on your Abiphone)?)?[!:.]*\\s*"
                    + "(?<choices>\\[(?:click (?:here )?to )?(?:pick up|answer|accept call)])\\s*$",
            "[Abiphone] Trevor is calling! [Pick Up]", "Incoming Abiphone call from Maddox! [Answer]");
    static final TextPattern REQUEUE = TextPattern.anchored("chat.prompt.requeue", "[",
            "(?i)^\\s*(?=[^\\]]*\\b(?:re-?queue|queue again)\\b)"
                    + "(?:(?:click here to |would you like to |do you want to )?(?:re-?queue|queue again)(?: for (?<what>[^\\[!?:]+?))?[!?:.]?\\s*)?"
                    + "(?<choices>\\[(?:(?:click (?:here )?to )?(?:re-?queue|queue again)(?: for [^\\]]+)?|click here)])\\s*$",
            "Queue again for Kuudra? [Requeue]", "Requeue for The Catacombs? [Click here]");
    static final List<TextPattern> ALL = List.of(YES_NO, OPTIONS, CALL, REQUEUE);

    private PromptPatterns() {}
}
