package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Feature-local, pending a live search sign recording. */
public final class SearchPatterns {
    private SearchPatterns() {}

    // Skyblocker reads the Auction House search sign by its fourth line, "Enter query".
    /** Source: Skyblocker LocalPlayerMixin.java, AbstractSignEditScreenMixin.java (isInputSearchSign); OBSERVED */
    public static final TextPattern PROMPT = TextPattern.of("menu.ah_search.prompt",
            "(?i)(?!.*\\b(?:price|amount)\\b).{0,24}\\b(?:query|search)\\b.{0,24}",
            "Enter query");
    /** Source: Skyblocker AbstractSignEditScreenMixin.java, SkyHanni SignUtils.kt, Skysoft InputMath.kt; OBSERVED */
    public static final TextPattern MARKS = TextPattern.of("menu.ah_search.marks",
            " *(?:\\^ *)+", "^^^^^^", "^^^^^^^^^^^^^^^");
    public static final List<TextPattern> ALL = List.of(PROMPT, MARKS);
}
