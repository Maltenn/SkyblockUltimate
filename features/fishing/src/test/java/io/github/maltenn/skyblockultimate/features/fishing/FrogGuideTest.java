package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FrogGuideTest {
    @Test
    void everyFrogSaysHowToCatchItInOneLine() {
        for (var frog : FrogCatalog.all()) {
            String how = FrogGuide.how(frog);
            assertTrue(!how.isBlank() && how.length() <= 40, frog.name());
        }
    }
}
