package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShurikenPatternsTest {
    @Test
    void statusAfterHealthOrHits() {
        var tag = ShurikenPatterns.TAG;
        for (String line : tag.examples()) assertTrue(tag.compiled().matcher(line).matches(), line);
        for (String line : List.of("☠ Voidgloom Seraph IV 94 Hits ✯", "﴾ [Lv400] Thunder 29M/35M\uE010 \uE01A ﴿",
                "Voidgloom Seraph IV 1 Hit ✯", "Bloodfiend III 312/1,800♥ ҉✯")) {
            assertTrue(tag.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void unrelatedStarsAndStatuses() {
        for (String line : List.of("✯ Zombie 10M❤", "\uE01A Skeleton Master 1.2M/2M❤",
                "[Lv600] ♆⚙♣ Lord Jawbus 69M/100M❤", "Bloodfiend III 312/1,800❤ ҉",
                "✧1,234✯", "[Lv1] Zombie ᛤ 2.1K/3k❤")) {
            assertFalse(ShurikenPatterns.TAG.compiled().matcher(line).matches(), line);
        }
    }
}
