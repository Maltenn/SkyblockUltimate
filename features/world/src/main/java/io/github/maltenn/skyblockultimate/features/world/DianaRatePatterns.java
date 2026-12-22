package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.OptionalDouble;

final class DianaRatePatterns {
    private static final String NUMBER = "(?<value>[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?|[0-9]+(?:\\.[0-9]+)?)";

    /** Source: live 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.magic.find; VERIFIED */
    static final TextPattern MENU_MF = TextPattern.anchored("menu.diana.stat_magic_find", "Magic Find",
            "\\s*(?:\\x{e01a}\\s*)?Magic Find +" + NUMBER + "\\s*",
            "  Magic Find 68.9", " \uE01A Magic Find 68.9", "  Magic Find 1,204.5", "  Magic Find 300");

    /** Source: live 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.tracking; VERIFIED */
    static final TextPattern MENU_TRACKING = TextPattern.anchored("menu.diana.stat_tracking", "Tracking",
            "\\s*(?:\\x{e077}\\s*)?Tracking +" + NUMBER + "\\s*",
            "  Tracking 17.5", " \uE077 Tracking 17.5", "  Tracking 0", "  Tracking 83.05");

    /** Source: SkyHanni SkyblockStat.kt stats.tablist.no-color.magic.find; OBSERVED */
    static final TextPattern TAB_MF = TextPattern.anchored("tab.diana.stat_magic_find", "Magic Find:",
            "\\s*Magic Find: *(?:\\x{e01a})?" + NUMBER + "(?:\\s.*)?",
            " Magic Find: 68.9", " Magic Find: \uE01A68.9", "Magic Find: 1,204");

    /** Source: SkyHanni SkyblockStat.kt stats.tablist.no-color.tracking; OBSERVED */
    static final TextPattern TAB_TRACKING = TextPattern.anchored("tab.diana.stat_tracking", "Tracking:",
            "\\s*Tracking: *(?:\\x{e077})?" + NUMBER + "(?:\\s.*)?",
            " Tracking: 17.5", " Tracking: \uE07717.5", "Tracking: 30");

    static final List<TextPattern> ALL = List.of(MENU_MF, MENU_TRACKING, TAB_MF, TAB_TRACKING);

    static OptionalDouble read(TextPattern pattern, String line) {
        var match = pattern.compiled().matcher(line);
        if (!match.matches()) return OptionalDouble.empty();
        double value = Double.parseDouble(match.group("value").replace(",", ""));
        return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    private DianaRatePatterns() {}
}
