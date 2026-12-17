package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Provisional plain-text tag forms and glyphs, pending a ritual recording. */
public final class InfoPatterns {
    private InfoPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmMbB]?";
    private static final String NAME = "[A-Za-z][A-Za-z'-]*(?: +[A-Za-z][A-Za-z'-]*){0,6}";
    private static final String ICONS = "[\\p{S}\\p{Co}\\p{M} ]*";
    private static final String PREFIX = "(?:\\[Lv\\.? *(?<level>\\d+)\\] *)?(?<before>" + ICONS + ")";
    private static final String SUFFIX = "(?<after>" + ICONS + ")";

    // Bare names are ambiguous with NPCs. Allow known rares (especially the Sphinx question).
    public static final TextPattern TAG = TextPattern.of("mob.diana.tag",
            "(?=\\[Lv|[\\p{S}\\p{Co}]|.*[❤♥]|" + RarePatterns.MOB.regex() + "$)"
                    + PREFIX + "(?<name>" + NAME + ")"
                    + "(?: +(?<health>" + NUMBER + ")(?: */ *(?<max>" + NUMBER + "))? *[❤♥])?"
                    + SUFFIX,
            "[Lv250] ✿ Empyrean King Minos 42M/100M❤ ★", "Siamese Lynxes 250k/1M❤",
            "[Lv95] ❀ Sphinx", "Manticore 1.5M❤");

    public static final TextPattern HITS = TextPattern.of("mob.diana.hits",
            PREFIX + "(?:(?<name>" + NAME + ") +(?:[-:·] +)?)?(?<hits>\\d+) +(?i:Hits?)" + SUFFIX,
            "75 Hits", "King Minos - 20 Hits", "[Lv500] ✿ Ancient King Minos 1 Hit ★");

    public static final TextPattern SHURIKEN = TextPattern.of("mob.diana.shuriken",
            ".*[★✯✦✪].*", "★", " ✯", "✿ ✦");
    public static final TextPattern TYPE_ICON = TextPattern.of("mob.diana.type_icon",
            ".*[✿❀❁].*", "✿", "❀ ", "❁ ★");

    public static final List<TextPattern> ALL = List.of(TAG, HITS, SHURIKEN, TYPE_ICON);
}
