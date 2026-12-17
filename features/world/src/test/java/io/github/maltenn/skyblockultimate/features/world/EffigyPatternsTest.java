package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class EffigyPatternsTest {
    @Test
    void examplesAreDistinct() {
        var standing = EffigyPatterns.STANDING;
        var broken = EffigyPatterns.RESPAWN;
        for (var pattern : List.of(standing, broken, EffigyPatterns.SIDEBAR))
            for (String text : pattern.examples()) assertTrue(pattern.compiled().matcher(text).matches());
        for (String text : broken.examples()) assertFalse(standing.compiled().matcher(text).matches());
        for (String text : standing.examples()) assertFalse(broken.compiled().matcher(text).matches());
        for (String text : EffigyPatterns.SIDEBAR.examples()) assertEquals(6, EffigyPatterns.glyphs(text));
        assertEquals(0, EffigyPatterns.glyphs("Effigies: none"));
    }
}
