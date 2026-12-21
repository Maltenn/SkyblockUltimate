package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BloodfiendPatterns {
    /** Source: SkyHanni VampireSlayerFeatures.kt (twinclaws-name), Skyblocker TwinClawsIndicator.java; OBSERVED */
    static final TextPattern TWINCLAWS = TextPattern.of("mob.combat.vampire_twinclaws",
            "\\bTWINCLAWS\\b(?: +(?<seconds>\\d{1,2}(?:\\.\\d{1,2})?)s)?", "TWINCLAWS 1.2s", "TWINCLAWS");
    /** Source: Skyblocker ManiaIndicator.java; OBSERVED */
    static final TextPattern MANIA = TextPattern.of("mob.combat.vampire_mania", "\\bMANIA\\b", "MANIA");
    /** Source: SkyHanni VampireSlayerFeatures.kt (steak-health), Skyblocker StakeIndicator.java (only checks for
     * "҉"); OBSERVED. Rift name tags may carry the health glyph U+E010 instead of ❤ (SkyHanni BacteApi.kt
     * REGEX-TEST "800/1,000\uE010"), so both are accepted. */
    static final TextPattern STEAK = TextPattern.of("mob.combat.vampire_steak",
            "(?:.* )?Bloodfiend .* [\\d,]+/[\\d,]+[❤\\x{e010}] ҉", "Bloodfiend III 312/1,800❤ ҉", "☠ Bloodfiend V 580/3,000❤ ҉",
            "☠ Bloodfiend V 580/3,000\uE010 ҉");
    static final List<TextPattern> ALL = List.of(TWINCLAWS, MANIA, STEAK);
}
