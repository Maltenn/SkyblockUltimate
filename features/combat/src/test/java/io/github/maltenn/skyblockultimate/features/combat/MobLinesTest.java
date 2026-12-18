package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobLinesTest {
    @Test
    void wholeEntriesAndExclusions() {
        var index = Map.of("Revenant Horror|", "Crypt Ghoul|Revenant", "Sven Packmaster|", "Revenant");
        var learned = new MobLines(key -> Optional.ofNullable(index.get(key)));
        assertEquals(Set.of(ZOMBIE, WOLF), learned.lines("Revenant"));
        assertEquals(Set.of(ZOMBIE), learned.lines("Crypt Ghoul"));
        assertEquals(Set.of(SPIDER), learned.lines("Dasher Spider"));
        assertTrue(learned.lines("Ghoul").isEmpty());
        assertTrue(new MobLines(key -> Optional.empty()).lines("Revenant").isEmpty());
        for (String name : List.of("Revenant Sycophant", "☠ Zombie", "Alex42", "A_B", " ")) {
            assertTrue(new MobLines(key -> Optional.of(name)).lines(name).isEmpty());
        }
    }
}
