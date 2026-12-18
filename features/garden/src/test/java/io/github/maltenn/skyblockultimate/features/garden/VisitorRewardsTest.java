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
}
