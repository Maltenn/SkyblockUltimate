package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.HollowsPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import java.util.List;
import org.junit.jupiter.api.Test;

class HollowsPatternsTest {
    @Test
    void boundariesAndChannels() {
        for (var pattern : HollowsPatterns.ALL)
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        for (String zone : List.of("Jungle", "Goblin Holdout", "Crystal Nucleus", "Dwarven Mines"))
            assertFalse(HollowsPatterns.AREA.compiled().matcher(zone).matches());
        var share = NucleusPatterns.SHARE.compiled();
        for (String line : NucleusPatterns.SHARE.examples()) assertTrue(share.matcher(line).matches());
        for (String coords : List.of("x123 y12 z123", "x123, y12, z123", "123 12 123", "123 123 123",
                "123, 12, 123", "123,12,123", "123,123,123", "123, 123, 123"))
            assertTrue(share.matcher("Party > Bob: Khazad-dûm " + coords).matches(), coords);
        for (String coords : List.of("123 1234 123", "1234 12 123", "123 12 1234", "12 12 123",
                "123 1 123", "123 12 12", "12312123", "123123123", ".123 12 123", "123 12 123.0"))
            assertFalse(share.matcher("Party > Bob: Khazad-dum " + coords).matches(), coords);
        for (String word : List.of("of", "offer", "golden", "den"))
            assertFalse(share.matcher("Party > Bob: " + word + " 512 70 512").matches());
        for (String prefix : List.of("Guild > ", ""))
            assertFalse(share.matcher(prefix + "Bob: Divan 512 70 512").matches());
    }
}
