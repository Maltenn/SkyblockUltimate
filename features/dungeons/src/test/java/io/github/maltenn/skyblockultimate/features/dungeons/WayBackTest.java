package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;
import org.junit.jupiter.api.*;

class WayBackTest implements ValueReader {
    private static final String BOSS = "You come back when the boss starts";
    private final Map<ValueKey<?>, Object> data = new HashMap<>();
    private final List<TeamBook.Mate> team = new ArrayList<>();

    @BeforeEach void dead() {
        data.put(SkyblockValues.ISLAND, "dungeon");
        data.put(DungeonRun.FLOOR, "F7");
        data.put(DungeonRun.SECONDS, 60L);
        data.put(MapMarks.ROSTER, new MapMarks.Roster(team));
        team.add(mate("Me", true, TeamBook.State.DEAD, 0));
        team.add(mate("Alex", false, TeamBook.State.ALIVE, 0));
    }

    private static TeamBook.Mate mate(String name, boolean self, TeamBook.State state, int stones) {
        return new TeamBook.Mate(name, Optional.of(DungeonClass.MAGE), OptionalInt.empty(), self, state,
                OptionalLong.empty(), OptionalLong.empty(), OptionalInt.empty(), OptionalLong.empty(), 0, 0,
                Optional.empty(), stones < 0 ? OptionalInt.empty() : OptionalInt.of(stones));
    }

    private void fairyRoom(MapColors.State state) {
        var room = new MapRoom(List.of(2), MapColors.Kind.FAIRY, state, "");
        data.put(RolePlanner.View.KEY, new RolePlanner.View(new MapDecoder(List.of(room), Map.of(2, room), Map.of()),
                List.of(), 0, Map.of()));
    }

    @Override public <T> Optional<T> get(ValueKey<T> key) {
        return Optional.ofNullable(key.type().cast(data.get(key)));
    }

    private String line() {
        var options = new CopilotState.Options(true, true, true, false, true, 300, true, true, true);
        var state = CopilotState.read(this, options, false, Set.of(), false, "", "");
        var rule = CopilotRules.choose(state);
        if (rule != null) assertTrue(CopilotRules.holds(rule, state));
        return rule == null ? "" : rule.step(state).text();
    }

    @Test void ownStoneComesFirst() {
        team.set(0, mate("Me", true, TeamBook.State.DEAD, 2));
        team.set(1, mate("Alex", false, TeamBook.State.ALIVE, 1));
        fairyRoom(MapColors.State.DISCOVERED);
        assertEquals("Your Revive Stone brings you back", line());
        team.set(1, mate("Alex", false, TeamBook.State.DEAD, 0));
        assertEquals("Your Revive Stone brings you back", line(), "alone too");
    }

    @Test void fairiesOnlyInAnOpenRoom() {
        fairyRoom(MapColors.State.UNOPENED);
        assertEquals(BOSS, line());
        fairyRoom(MapColors.State.DISCOVERED);
        assertEquals("Fairy room: kill a fairy to come back", line());
        data.put(DungeonCard.STAGE, "boss");
        assertEquals("", line());
    }

    @Test void fairiesRunOutFromFloorFour() {
        fairyRoom(MapColors.State.DISCOVERED);
        data.put(WayBack.Run.KEY, new WayBack.Run(4, false));
        for (String floor : List.of("F4", "F7", "M4")) {
            data.put(DungeonRun.FLOOR, floor);
            assertEquals(BOSS, line(), floor);
        }
        data.put(DungeonRun.FLOOR, "F3");
        assertEquals("Fairy room: kill a fairy to come back", line());
    }

    @Test void healerAndLowFloors() {
        data.put(Teammates.MY_CLASS, "healer");
        assertEquals("Use Revive when it is ready", line());
        data.remove(Teammates.MY_CLASS);
        for (String floor : List.of("E", "F1", "F2", "M1", "M2")) {
            data.put(DungeonRun.FLOOR, floor);
            assertEquals("You come back by yourself", line(), floor);
        }
        data.put(DungeonCard.STAGE, "boss");
        assertEquals("", line());
    }

    @Test void aMatesStone() {
        team.set(1, mate("Alex", false, TeamBook.State.LOW, 1));
        assertEquals("Ask Alex for a Revive Stone", line());
        data.put(DungeonCard.BLOOD_DONE, true);
        assertEquals(BOSS, line(), "free, and next");
        data.put(DungeonCard.STAGE, "boss");
        assertEquals("Ask Alex for a Revive Stone", line());
        team.set(1, mate("Alex", false, TeamBook.State.ALIVE, -1));
        assertEquals("", line(), "unknown is not a promise");
    }

    @Test void silentWhenTheRunIsOver() {
        team.set(1, mate("Alex", false, TeamBook.State.OFFLINE, 1));
        assertEquals("", line(), "nobody is left");
        team.set(1, mate("Alex", false, TeamBook.State.ALIVE, 1));
        data.put(WayBack.Run.KEY, new WayBack.Run(0, true));
        assertEquals("", line());
        data.remove(WayBack.Run.KEY);
        data.put(DungeonCard.STAGE, "done");
        assertEquals("", line());
    }

    @Test void nothingForTheLiving() {
        team.set(0, mate("Me", true, TeamBook.State.ALIVE, 1));
        fairyRoom(MapColors.State.DISCOVERED);
        assertEquals("", line());
    }

    @Test void onlyFairiesThatDied() {
        var fairy = WayBack.FAIRY.compiled();
        assertTrue(fairy.matcher("Yve the Fairy: You killed me! I'll revive your friend Alex so that my death is not in vain!").matches());
        assertFalse(fairy.matcher("Alex: Yve the Fairy: Have a great life!").matches());
        assertFalse(fairy.matcher("[NPC] Tia the Fairy: Hello!").matches());
    }
}
