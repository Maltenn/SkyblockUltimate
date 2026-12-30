package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;

final class GuardianPatterns {
    private static final String KIND = "(?<kind>Healthy|Reinforced|Laser|Chaos)";
    private static final String NUMBER = "\\d+(?:,\\d{3})*(?:\\.\\d+)?[kKmMbB]?";
    private static final String HP = "(?<health>" + NUMBER + ")";
    private static final String ICONS = "[\\p{Co}\\s]*";
    private static final String PREFIX = "^" + ICONS + "(?:\\[Lv\\d+]" + ICONS + ")?";
    private static final String TAG_HP = HP + "(?:/(?<max>" + NUMBER + "))?\\s*[❤\uE010]";

    /**
     * Source: Skyblocker GuardianHealth.java for "<kind> Guardian <health>"; OBSERVED, minimal matching examples.
     * The four kinds are the sidebar's (see SIDEBAR).
     */
    static final TextPattern TAG = TextPattern.of("mob.dungeon.f3_guardian",
            PREFIX + KIND + " Guardian " + TAG_HP + "\\s*$",
            "Healthy Guardian 1.2M❤", "Reinforced Guardian 900k❤", "Laser Guardian 1M❤", "Chaos Guardian 120M❤");
    /**
     * Source: Skyblocker GuardianHealth.java; OBSERVED. Minimal matching examples. Livid had no brackets in Marc's
     * F5 run of 2026-12-29, with "BOSS" on a line of its own, so they may be missing here too.
     */
    static final TextPattern PROFESSOR = TextPattern.of("mob.dungeon.f3_professor",
            PREFIX + "﴾?" + ICONS + "The Professor " + TAG_HP + "\\s*﴿?\\s*$",
            "﴾ The Professor 3M❤ ﴿", "﴾ The Professor 600M❤ ﴿", "\uE07B\uE073 The Professor 3M❤");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt floor3guardians; OBSERVED */
    static final TextPattern SIDEBAR = TextPattern.of("sidebar.dungeon.f3_guardian",
            "^\\s*-\\s+" + KIND + "(?:\\s+" + HP + ")?\\s*❤?\\s*$",
            "- Chaos 1", "- Healthy 1.2M❤", "- Laser 850k", "- Reinforced");
    static final List<TextPattern> ALL = List.of(TAG, PROFESSOR, SIDEBAR);

    static long health(String text) {
        String number = text.replace(",", "").toLowerCase(Locale.ROOT);
        long scale = switch (number.charAt(number.length() - 1)) {
            case 'b' -> 1_000_000_000;
            case 'm' -> 1_000_000;
            case 'k' -> 1_000;
            default -> 1;
        };
        if (scale > 1) number = number.substring(0, number.length() - 1);
        return Math.round(Double.parseDouble(number) * scale);
    }

    private GuardianPatterns() {}
}
