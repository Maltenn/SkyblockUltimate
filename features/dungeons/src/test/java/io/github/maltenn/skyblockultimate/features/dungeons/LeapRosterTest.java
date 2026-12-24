package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.LeapRoster.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LeapRosterTest {
    private final LeapRoster roster = new LeapRoster();
    private final List<DungeonClass> custom = order("mage, junk, archer, mage");
    private final Menu menu = new Menu("unknown", "Spirit Leap", Optional.empty(), 54, List.of(
            head(13, "§6[MVP+] §bBob§r"), head(10, "Amy", "Player is DEAD!"),
            head(11, "Zed", "Click to teleport!"), head(12, "Sam", "Dead", " Offline ")));

    private static MenuItem head(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    private Target bob() {
        return roster.targets(menu, Sort.MENU, custom, 14_000).getLast();
    }

    @Test
    void deathsAndRevival() {
        roster.tab(List.of("Bob (Mage XLII)"));
        roster.died("BOB", 2_000);
        roster.tab(List.of("bob (DEAD)", "Sam (DEAD)", "Zed (EMPTY)"));
        var targets = roster.targets(menu, Sort.MENU, custom, 14_000);
        assertEquals(List.of(Status.DEAD, Status.READY, Status.OFFLINE, Status.DEAD),
                targets.stream().map(Target::status).toList());
        assertTrue(targets.get(1).cls().isEmpty());
        assertEquals("Bob", bob().name());
        assertEquals(MAGE, bob().cls().orElseThrow());
        assertEquals(42, bob().level().orElseThrow());
        assertEquals(12, bob().deadSeconds().orElseThrow());
        roster.tab(List.of("Bob (Mage)"));
        assertEquals(Status.READY, bob().status());
        roster.tab(List.of("Bob (DEAD)"));
        assertTrue(bob().deadSeconds().isEmpty());
    }

    @Test
    void keysAndRunBoundary() {
        roster.key("Bob", "Wither", 0);
        roster.key("BOB", "Wither", 0);
        roster.key("Zed", "Wither", 0);
        roster.key("Bob", "Blood", 0);
        assertEquals(2, bob().witherKeys());
        assertTrue(bob().bloodKey());
        roster.witherUsed("bob");
        roster.bloodUsed();
        assertEquals(1, bob().witherKeys());
        assertFalse(bob().bloodKey());
        roster.witherUsed("Bob");
        roster.witherUsed("Bob");
        assertEquals(0, bob().witherKeys());
        roster.key("Bob", "Wither", 0);
        roster.key("Bob", "Blood", 0);
        roster.died("Bob", 500);
        roster.leaped("Bob", 200);
        assertTrue(bob().last());
        roster.reset();
        roster.tab(List.of("Bob (DEAD)"));
        assertTrue(bob().deadSeconds().isEmpty());
        assertFalse(bob().last());
        assertFalse(bob().bloodKey());
        assertEquals(0, bob().witherKeys());
    }

    @Test
    void sortsKeepEveryHead() {
        assertEquals(List.of(MAGE, ARCHER, HEALER, TANK, BERSERK), custom);
        roster.tab(List.of("Amy (Mage L)", "Bob (Archer)", "Sam (Mage)"));
        assertEquals(List.of("Amy", "Sam", "Bob", "Zed"), names(Sort.CLASS));
        assertEquals(List.of("Bob", "Zed", "Amy", "Sam"), names(Sort.READY_FIRST));
        assertEquals(List.of("Amy", "Zed", "Sam", "Bob"), names(Sort.MENU));
    }

    private List<String> names(Sort sort) {
        return roster.targets(menu, sort, custom, 0).stream().map(Target::name).toList();
    }

    @Test
    void laggingTabKeepsTheDeathTime() {
        roster.tab(List.of("Bob (Mage XLII)"));
        roster.died("Bob", 2_000);
        roster.tab(List.of("Bob (Mage XLII)", "Sam (Tank)"));
        roster.tab(List.of("Bob (DEAD)", "Sam (Tank)"));
        assertEquals(12, bob().deadSeconds().orElseThrow());
    }

    @Test
    void theTeamsKeyLeavesItsHolderWhenSomebodyElseOpensTheDoor() {
        roster.key("Bob", "Wither", 0);
        roster.witherUsed("Sam");
        assertEquals(0, bob().witherKeys());
        roster.key("Zed", "Wither", 0);
        roster.key("Bob", "Wither", 0);
        // Of several holders the one who found theirs first gives it.
        roster.witherUsed("Sam");
        assertEquals(1, bob().witherKeys());
    }
}
