package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class SphinxPatterns {
    private static final String KEY = "chat.diana.sphinx.";
    private static final String START = "\\h*(?<letter>[ABC])\\)\\h+";

    /** Source: SBO SphinxChatHider.kt and Skysoft DianaSphinxAnswerHighlighter.kt; OBSERVED */
    static final TextPattern HEADER = TextPattern.anchored(KEY + "header", "Question",
            "\\h*Question\\h*", "Question", "  Question  ");
    /** Source: SBO SphinxSolver.kt and Skysoft DianaSphinxAnswerHighlighter.kt; OBSERVED */
    static final TextPattern OPTION = TextPattern.anchored(KEY + "option", ")",
            START + "(?<text>\\S.*?)\\h*", "   A) Slime", "   B) Mushroom Desert", "   C) 7", "A) Dark Auction");
    /** Source: SBO SphinxChatHider.kt and Skysoft DianaSphinxAnswerHighlighter.kt; OBSERVED */
    static final TextPattern FOOTER = TextPattern.anchored(KEY + "footer", "Click",
            "\\h*Click your response to answer!\\h*", "Click your response to answer!");
    /** Source: Skysoft DianaSphinxAnswerHighlighter.kt and SBO SphinxChatHider.kt (prefix); OBSERVED */
    static final TextPattern RESULT = TextPattern.anchored(KEY + "result", "answer!",
            "(?<verdict>Right|Wrong) answer!(?s:.*)",
            "Right answer! The Sphinx is intrigued by your superior intellect.", "Wrong answer!");

    record Entry(String slug, String label, String expected, TextPattern question, TextPattern answer) {}

    /** Source: SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt for both halves; OBSERVED */
    private static Entry pair(String slug, String label, String question, String answer) {
        return new Entry(slug, label, answer,
                TextPattern.anchored(KEY + "q_" + slug, "?", "(?i)\\h*" + Pattern.quote(question) + "\\h*", question),
                TextPattern.anchored(KEY + "a_" + slug, ")", START + Pattern.quote(answer) + "\\h*",
                        "   B) " + answer, "A) " + answer));
    }

    static final List<Entry> ENTRIES = List.of(
            pair("not_a_pet", "Pets", "Which of these is NOT a pet?", "Slime"),
            pair("fishing_festival", "Festival", "What type of mob is exclusive to the Fishing Festival?", "Shark"),
            pair("trevor", "Trevor", "Where is Trevor the Trapper found?", "Mushroom Desert"),
            pair("rod_parts", "Rod parts", "Who helps you apply Rod Parts?", "Roddy"),
            pair("gem_breaking_power", "Power", "Which type of Gemstone has the lowest Breaking Power?", "Ruby"),
            pair("after_mythic", "Rarity", "Which item rarity comes after Mythic?", "Divine"),
            pair("dark_purple_dye", "Dye", "How do you obtain the Dark Purple Dye?", "Dark Auction"),
            pair("chocolate_factory", "Chocolate", "Who runs the Chocolate Factory?", "Hoppity"),
            pair("catacombs_floors", "Floors", "How many floors are there in The Catacombs?", "7"),
            pair("first_slayer", "Slayer", "What is the first type of slayer Maddox offers?", "Zombie"),
            pair("pests", "Pests", "What item do you use to kill Pests?", "Vacuum"),
            pair("gold_essence", "Gold", "Who owns the Gold Essence Shop?", "Marigold"),
            pair("not_a_gemstone", "Gems", "Which of these is NOT a type of Gemstone?", "Prismite"),
            pair("junker_joel", "Joel", "What does Junker Joel collect?", "Junk"),
            pair("titanoboa", "Titanoboa", "Where is the Titanoboa found?", "Backwater Bayou"));

    static final List<TextPattern> ALL = Stream.concat(Stream.of(HEADER, OPTION, FOOTER, RESULT),
            ENTRIES.stream().flatMap(e -> Stream.of(e.question(), e.answer()))).toList();

    private SphinxPatterns() {}
}
