package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class JerryPatterns {
    /** Source: Skyblocker JerryTimer.java; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.jerry.found", "☺",
            "^\\s*☺ .*?\\b(?<colour>Green|Blue|Purple|Golden) Jerry\\b.*",
            "☺ There is a Green Jerry!", "☺ You found a Golden Jerry!",
            "☺ Some Jerry was hiding, but now it's a Blue Jerry!", "☺ A Purple Jerry appeared!",
            " ☺ There is a Green Jerry!");

    /**
     * Source: SkyHanni MobFilter.kt jerryPattern and HighlightJerries.kt; OBSERVED.
     * Blue and Purple are observed colours in the switch and spawn messages. Only Green and
     * Golden have reference tags. A leading a is decoration only with the matching Jerrya tail.
     */
    static final TextPattern TAG = TextPattern.anchored("mob.jerry.tag", "Jerry",
            "(?:\\[Lv\\d+] *)?(?:[^\\p{L}\\p{N}\\[\\s]+ +)*(?:a(?=.* Jerrya ))?"
                    + "(?<owner>\\w{1,16})'s (?<colour>Green|Blue|Purple|Golden) Jerrya? (?<hits>\\d{1,3}) Hits?",
            "[Lv1]  Throwpo's Green Jerry 3 Hits", "[Lv1]  RecluseFang's Green Jerry 3 Hits",
            "[Lv1]  aThunderblade73's Green Jerrya 7 Hits", "[Lv1]  aThunderblade73's Golden Jerrya 7 Hits",
            "[Lv1] \uE080\uE088\uE07B Throwpo's Green Jerry 3 Hits",
            "[Lv1] \uE080\uE088\uE07B RecluseFang's Green Jerry 3 Hits",
            "[Lv1] \uE080\uE088\uE07B aThunderblade73's Green Jerrya 7 Hits",
            "[Lv1] \uE080\uE088\uE077 aThunderblade73's Golden Jerrya 7 Hits");
    static final List<TextPattern> ALL = List.of(FOUND, TAG);

    private JerryPatterns() {}

    static Optional<String> colour(TextMatch match) {
        return colour(match.group("colour"));
    }

    static Optional<String> colour(String raw) {
        return Optional.ofNullable(raw).map(c -> c.toLowerCase(Locale.ROOT))
                .filter(JerryClock.COLOURS::contains);
    }
}
