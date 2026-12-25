package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.State;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

class WeightReadersTest {
    private static Menu menu(String type, String id, String name, String... lore) {
        var icon = new MenuItem(4, "minecraft:stone", Optional.of(id), 1, name, List.of(lore));
        return new Menu(type, "", Optional.empty(), 54, List.of(icon));
    }

    @Test
    void collectionModes() {
        var solo = menu("collection_category", "COAL", "Ignored", "43,649/50k");
        assertEquals(43649, WeightReaders.menu(solo, "", 1).get("COAL").amount());
        var coop = menu("collection_category", "COAL", "", "2,012,418/3M", "Co-op Contributions:",
                "[MVP+] Steve: 1.4M", "[VIP] Alex: 612.4k");
        var own = WeightReaders.menu(coop, "steve", 1).get("COAL");
        assertEquals(1400000, own.amount());
        assertEquals(State.APPROX, own.state());
        assertEquals(State.MISSING, WeightReaders.menu(coop, "", 1).get("COAL").state());
        var page = menu("collection", "COAL", "", "Total Collected: 1,371,960", "Co-op Contributions:",
                "[MVP+] Steve: 1.4M", "[VIP] Alex: 0");
        var read = WeightReaders.menu(page, "Steve", 1);
        assertEquals(1371960, read.get("COAL").amount());
        assertEquals(State.KNOWN, read.get("COAL").state());
        assertEquals(read.get("COAL"), read.get("profile_COAL"));
        assertEquals(1371960, WeightReaders.menu(page, "Alex", 1).get("profile_COAL").amount());
        assertTrue(WeightReaders.menu(menu("collection", "COAL", "", "Total Collected: "), "", 1).isEmpty());
        assertTrue(WeightReaders.menu(menu("collection", "SULPHUR_ORE", "", "20/20"), "", 1).isEmpty());
        assertTrue(WeightReaders.menu(menu("other", "COAL", "", "20/20"), "", 1).isEmpty());
    }

    @Test
    void skills() {
        var skill = menu("your_skills", "", "Mining LIV", "    5,141,173.2/5.5M");
        var read = WeightReaders.menu(skill, "", 1);
        assertEquals(54, read.get("level").amount());
        assertEquals(79313598, read.get("xp").amount());
        assertFalse(WeightReaders.menu(menu("your_skills", "", "Mining LX", "Max Skill level reached!"),
                "", 1).containsKey("xp"));
        // As recorded on other maxed skills: all the XP stands alone on the next line.
        var maxed = WeightReaders.menu(menu("your_skills", "", "Mining LX", "Mine ores to earn Mining EXP!", "",
                "Max Skill level reached!", "                      123,456,789.1", "", "Click to view!"), "", 1);
        assertEquals(new WeightInputs.Reading(123456789, State.KNOWN, 1), maxed.get("xp"));
        var empty = OptionalDouble.empty();
        var percent = new SkillXpGained("Mining", 1.1, empty, empty, OptionalDouble.of(48.39));
        assertTrue(WeightReaders.xp(percent, -1, 1).isEmpty());
        assertEquals(State.APPROX, WeightReaders.xp(percent, 54, 1).orElseThrow().state());
        var bar = new SkillXpGained("Mining", 3.2, OptionalDouble.of(5141173.2), OptionalDouble.of(5500000), empty);
        assertEquals(read.get("xp"), WeightReaders.xp(bar, -1, 1).orElseThrow());
        for (long n : new long[]{5000000, 120000000}) {
            var max = new SkillXpGained("Mining", 5.1, OptionalDouble.of(n), OptionalDouble.of(0), empty);
            assertEquals(n >= 111672425, WeightReaders.xp(max, -1, 1).isPresent());
        }
    }
}
