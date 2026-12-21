package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.RaidState.Edge.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RaidStateTest {
    private final RaidState raid = new RaidState();

    private TabList tab(String name, String... lines) {
        return new TabList(List.of(), List.of(new TabWidget("Mining Event", "Mining Event: " + name,
                List.of(lines), false)), List.of());
    }

    @Test
    void chatAndEventShareOneRaid() {
        raid.event("Goblin Raid", 0);
        assertTrue(raid.active());
        raid.chatStarted(0);
        assertFalse(raid.midRaid());
        assertEquals(Set.of(STARTED), raid.sidebar(List.of(" Zone: Goblin Burrows "), 1000));
        assertEquals("Goblin Burrows", raid.zone());
        assertTrue(raid.sidebar(List.of("Zone: Goblin Burrows"), 2000).isEmpty());
        assertEquals(Set.of(ENDED), raid.chatEnded(3000));
        assertTrue(raid.chatEnded(3000).isEmpty());
        raid.sidebar(List.of("Kill goblins!"), 3100);
        assertFalse(raid.active());
    }

    @Test
    void midRaidSidebarAndPace() {
        raid.sidebar(List.of("Event: GOBLIN RAID", "Remaining: 1,240 goblins"), 0);
        assertTrue(raid.active());
        assertTrue(raid.midRaid());
        assertEquals(Set.of(STARTED, GOAL), raid.sidebar(List.of("Remaining: 620 goblins",
                "Your kills: 25 ☠ (+1)"), 60_000));
        assertEquals(1240, raid.highestRemaining());
        assertEquals(620, raid.remaining());
        assertEquals(0.5, raid.progress());
        assertEquals(25, raid.kills());
        assertEquals(25, raid.perMinute());
        assertTrue(raid.sidebar(List.of("Your kills: 26 ☠"), 61_000).isEmpty());
    }

    @Test
    void hintAndQuietEnd() {
        raid.sidebar(List.of("Kill goblins!"), 0);
        raid.sidebar(List.of(), 500);
        raid.tick(29999);
        assertTrue(raid.active());
        assertTrue(raid.tick(30000).contains(ENDED));
        assertFalse(raid.active());
    }

    @Test
    void eventInsideTheEventWidget() {
        // SkyHanni MiningEventsApi reads the event as lines of the "Event:" widget.
        var nested = new TabList(List.of(), List.of(new TabWidget("Event", "Event:",
                List.of("Mining Event: Goblin Raid", "Ends in: 2m"), false)), List.of());
        raid.tab(nested, 0);
        assertTrue(raid.active());
        assertEquals(120, raid.secondsLeft().orElseThrow());
    }

    @Test
    void bothTabShapesAndOneWarning() {
        raid.tab(tab("Goblin Raid", "Ends in: 5m 30s"), 0);
        assertTrue(raid.active());
        assertEquals(330, raid.secondsLeft().orElseThrow());
        raid.sidebar(List.of("Your kills: 17 ☠"), 0);
        var split = new TabList(List.of(), List.of(tab("Goblin Raid").widgets().getFirst(),
                new TabWidget("Ends in", "Ends in: 31s", List.of(), false)), List.of());
        raid.tab(split, 1000);
        assertEquals(Set.of(ENDING), raid.tick(2000));
        assertEquals(30, raid.secondsLeft().orElseThrow());
        assertTrue(raid.tab(split, 3000).isEmpty());
        raid.tab(TabList.EMPTY, 4000);
        assertTrue(raid.secondsLeft().isEmpty());
    }

    @Test
    void explicitTabEndAndNoGuessedTimer() {
        for (String name : List.of("Not announced", "2x Powder")) {
            raid.chatStarted(0);
            raid.sidebar(List.of("Your kills: 5 ☠"), 8000);
            assertEquals(Set.of(STARTED), raid.tick(10000));
            assertEquals(Set.of(ENDED), raid.tab(tab(name), 11000));
        }
    }

    @Test
    void disabledGoalSuppressesBothEdges() {
        raid.configure(0, 30);
        raid.tab(tab("Goblin Raid", "Ends in: 15s"), 0);
        assertTrue(raid.sidebar(List.of("Your kills: 40 ☠"), 1).isEmpty());
    }
}
