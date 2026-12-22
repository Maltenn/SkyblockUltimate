package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class EggWalkTest {
    static final List<String> STEPS = List.of("4,000: 50% for a Common Armadillo!",
            "10,000: 50% for an Uncommon Armadillo!", "100,000: 100% for a Legendary Armadillo!", "", "COMMON");

    static SkyblockItem egg(double count) {
        return ItemReader.read(Map.of("id", "PREHISTORIC_EGG", "blocks_walked", count), "", STEPS, 1).orElseThrow();
    }

    private String text(int count) {
        var edit = EggWalk.read(egg(count)).edit().orElseThrow();
        assertEquals(3, edit.from());
        assertEquals(3, edit.to());
        return edit.lines().getFirst().plain();
    }

    @Test
    void stepBoundaries() {
        assertEquals("0 walked · 4,000 to Common (50%)", text(0));
        assertEquals("3,999 walked · 1 to Common (50%)", text(3999));
        assertEquals("4,000 walked · 6,000 to Uncommon (50%)", text(4000));
        assertEquals("7,420 walked · 2,580 to Uncommon (50%)", text(7420));
        assertEquals("100,000 walked · last step reached", text(100000));
        assertEquals("100,001 walked · last step reached", text(100001));
    }

    @Test
    void missingLoreAndBadCounts() {
        var noSteps = ItemReader.read(Map.of("id", "PREHISTORIC_EGG", "blocks_walked", 23), "", List.of(), 1);
        assertEquals("23 walked", EggWalk.read(noSteps.orElseThrow()).footer().getFirst().text());
        assertSame(EggWalk.EMPTY, EggWalk.read(ItemReader.read(Map.of("id", "PREHISTORIC_EGG"), "", STEPS, 1).orElseThrow()));
        for (double n : List.of(-1d, 0.5, Double.NaN)) assertSame(EggWalk.EMPTY, EggWalk.read(egg(n)));
    }
}
