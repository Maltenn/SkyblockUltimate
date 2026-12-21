package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class InfoPatterns {
    private InfoPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmMbB]?";
    private static final String NAME = "[A-Za-z][A-Za-z'-]*(?: +[A-Za-z][A-Za-z'-]*){0,6}";
    private static final String ICONS = "[\\p{S}\\p{Co}\\p{M} ]*";
    private static final String PREFIX = "(?:\\[Lv\\.? *(?<level>\\d+)\\] *)?(?<before>" + ICONS + ")";
    private static final String SUFFIX = "(?<after>" + ICONS + ")";

    // Bare names are ambiguous with NPCs. Allow known rares (especially the Sphinx question).
    /** Source: SBO DianaMobDetect.kt; OBSERVED. Health may end in ❤ or the glyph U+E010. */
    public static final TextPattern TAG = TextPattern.of("mob.diana.tag",
            "(?=\\[Lv|[\\p{S}\\p{Co}]|.*[❤♥\\x{e010}]|" + RarePatterns.MOB.regex() + "$)"
                    + PREFIX + "(?<name>" + NAME + ")"
                    + "(?: +(?<health>" + NUMBER + ")(?: */ *(?<max>" + NUMBER + "))? *[❤♥\\x{e010}])?"
                    + SUFFIX,
            "[Lv250] ✿ Empyrean King Minos 42M/100M❤ ★", "Siamese Lynxes 250k/1M❤",
            "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M❤ \uE01A",
            "[Lv95] ❀ Sphinx", "Manticore 1.5M❤", "Manticore 0/100❤", "Manticore 0.0M / 100M ❤",
            "Manticore 1,000/10,000❤", "Empyrean Sphinx 20M/125M❤", "Sphinx 10 / 9,500,000 ❤",
            // Health glyph U+E010, as SkyHanni MobFilter.kt REGEX-TEST shows for other boss tags.
            "Manticore 1,000/10,000\uE010");

    /** Source: SBO DianaMobDetect.kt; OBSERVED */
    public static final TextPattern HITS = TextPattern.of("mob.diana.hits",
            PREFIX + "(?:(?<name>" + NAME + ") +(?:[-:·] +)?)?(?<hits>\\d+) +(?i:Hits?)" + SUFFIX,
            "75 Hits", "King Minos - 20 Hits", "[Lv500] ✿ Ancient King Minos 1 Hit ★");

    /** Source: SBO DianaMobDetect.kt; OBSERVED */
    public static final TextPattern SHURIKEN = TextPattern.of("mob.diana.shuriken",
            ".*[★✯✦✪\uE01A].*", "\uE01A", "★", " ✯", "✿ ✦");
    /** Source: SBO DianaMobDetect.kt; OBSERVED */
    public static final TextPattern TYPE_ICON = TextPattern.of("mob.diana.type_icon",
            ".*[✿❀❁\uE07E].*", "\uE07E", "✿", "❀ ", "❁ ★");

    public static final List<TextPattern> ALL = List.of(TAG, HITS, SHURIKEN, TYPE_ICON);
}
