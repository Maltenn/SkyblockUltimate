package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorRewards.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class VisitorRewardsTest {
    @Test
    void catalogue() {
        assertEquals(32, ALL.size());
        assertEquals(10, defaults().size());
        assertEquals(32, ALL.stream().map(Reward::id).distinct().count());
    }

    @Test
    void tiersAndCustomNames() {
        var names = parse(" Music Rune, ,Dedication IV, Secret prize ,");
        assertEquals(3, names.size());
        for (String rune : List.of("Music Rune I", "◆ Music Rune I", "music rune i")) {
            assertEquals(Optional.of("Music Rune"), match(rune, names));
        }
        assertTrue(match("Dedication III", names).isEmpty());
        assertTrue(match("dedication iv", names).isPresent());
        assertTrue(match("SECRET PRIZE", names).isPresent());
        assertEquals(Optional.of("Music Rune I"), match("◆ Music Rune I", parse("Music Rune, Music Rune I")));
    }

    /** Patch 0.28: a dye and a pet item of the default list have other names now, a saved list has the old ones. */
    @Test
    void renamedRewards() {
        var saved = parse("Copper Dye, Farming Exp Boost");
        for (var names : List.of(parse(String.join(", ", defaults())), saved)) {
            assertTrue(match("Brass Dye", names).isPresent());
            assertTrue(match("Epic Farming Growth Boost", names).isPresent());
            assertTrue(match("Rare Farming Growth Boost", names).isEmpty());
        }
        assertEquals(match("Brass Dye", saved), match("Copper Dye", saved));
    }
}
