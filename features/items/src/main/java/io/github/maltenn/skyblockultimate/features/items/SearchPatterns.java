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
    /** Source: Skyblocker LocalPlayerMixin.java (title contains "Bazaar"), SkyHanni BazaarApi.kt; OBSERVED */
    public static final TextPattern BAZAAR_TITLE = TextPattern.of("menu.search_sign.bazaar",
            "(?:Co-op )?Bazaar(?: .*)?", "Bazaar ➜ Farming", "Bazaar ➜ \"wheat\"");
    /** Source: Skyblocker LocalPlayerMixin.java (title contains "Museum"); the names after it are UNVERIFIED */
    public static final TextPattern MUSEUM_TITLE = TextPattern.of("menu.search_sign.museum",
            "(?:.* )?Museum(?: .*)?", "Your Museum", "Museum ➜ Weapons");
    public static final List<TextPattern> ALL = List.of(PROMPT, MARKS, BAZAAR_TITLE, MUSEUM_TITLE);
}
