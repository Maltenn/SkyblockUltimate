package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ShurikenPatterns {
    /** Source: Feesh EntityUtils.kt, SBO OverlayExamples.kt and DianaMobDetect.kt; OBSERVED */
    static final TextPattern TAG = TextPattern.of("mob.combat.shuriken",
            ".*[0-9][kKmMbB]?(?: Hits?|[❤♥\uE010])? [^0-9A-Za-z﴿]*[✯\uE01A][^﴿]*(?: ﴿)?",
            "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯",
            "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯✯Ж",
            "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M❤ \uE01A");

    static final List<TextPattern> ALL = List.of(TAG);
}
