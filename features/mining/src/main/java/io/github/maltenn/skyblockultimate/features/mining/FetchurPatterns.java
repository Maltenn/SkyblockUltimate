package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FetchurPatterns {
    private static final String PREFIX = "[NPC] Fetchur: ";

    // Optional apostrophes and final punctuation tolerate a future wording tidy-up.
    /** Source: Skyblocker Fetchur.java, SkyOcean fetchur.json; OBSERVED */
    static final TextPattern RIDDLE = TextPattern.anchored("chat.mining.fetchur_riddle", PREFIX,
            "\\[NPC] Fetchur: (?<riddle>(?:its|it's|theyre|they're) [A-Za-z][A-Za-z ,'\\-]*?)[.!]?",
            FetchurBook.all().stream().map(r -> PREFIX + r.riddle()).toArray(String[]::new));

    /** Source: SkyOcean FetchurHelper.kt; OBSERVED */
    static final TextPattern THANKS = TextPattern.anchored("chat.mining.fetchur_thanks", PREFIX + "thanks",
            "\\[NPC] Fetchur: thanks thats probably what i needed", PREFIX + "thanks thats probably what i needed");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern TOMORROW = TextPattern.anchored("chat.mining.fetchur_tomorrow", PREFIX + "come back",
            "\\[NPC] Fetchur: come back another time, maybe tmrw", PREFIX + "come back another time, maybe tmrw");

    static final List<TextPattern> ALL = List.of(RIDDLE, THANKS, TOMORROW);

    private FetchurPatterns() {}
}
