package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import org.junit.jupiter.api.Test;

class AreaPatternsTest {
    @Test
    void extractsOnlyAnnouncements() {
        for (var pattern : AreaPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var regex = AreaPatterns.DROP.compiled();
        var match = regex.matcher("\uE025 VERY RARE DROP! (2x Radioactive Vial) (+123% ✯ Magic Find)");
        assertTrue(match.matches());
        assertEquals("Radioactive Vial", match.group("item"));
        assertEquals("2", match.group("count"));
        var plain = regex.matcher("PET DROP! [Baby Yeti] (+1% Magic Find)");
        assertTrue(plain.matches());
        assertNull(plain.group("count"));
        assertEquals("Baby Yeti", plain.group("item"));
        assertFalse(regex.matcher("Party > Name: RARE DROP! x").matches());
        assertFalse(regex.matcher(LootsharePatterns.SHARE.examples().getFirst()).matches());
        for (String line : FishingPatterns.CATCH.examples()) assertFalse(regex.matcher(line).matches());
    }
}
