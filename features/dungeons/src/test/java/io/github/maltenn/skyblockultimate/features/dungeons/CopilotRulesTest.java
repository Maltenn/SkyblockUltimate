package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

class CopilotRulesTest implements ValueReader {
    final Map<ValueKey<?>, Object> data = new HashMap<>();
    boolean check = true;

    CopilotRulesTest() {
        data.put(SkyblockValues.ISLAND, "dungeon");
        data.put(DungeonRun.FLOOR, "F7");
        data.put(DungeonRun.SECONDS, 1L);
    }

    @Override public <T> Optional<T> get(ValueKey<T> key) {
        return Optional.ofNullable(key.type().cast(data.get(key)));
    }

    String line() {
        var options = new CopilotState.Options(true, true, true, false, check, 300, true, true, true);
        var state = CopilotState.read(this, options, true, Set.of(), false, "", "");
        var rule = CopilotRules.choose(state);
        return rule == null ? "" : rule.step(state).text();
    }

    /** The state while the key guide says this. */
    static CopilotState keys(String step, long keys) {
        var now = new CopilotRulesTest();
        now.data.put(DoorKeys.KEY_STEP, step);
        now.data.put(DoorKeys.WITHER_KEYS, keys);
        return CopilotState.read(now, new CopilotState.Options(true, true, true, false, true, 300, true, true, true), false, Set.of(), true, "", "");
    }

    @Test void ready() {
        data.remove(DungeonRun.SECONDS);
        assertEquals("Ready up", line());
    }

    @Test void pickup() {
        data.put(DoorKeys.KEY_STEP, "pick_up_key");
        assertEquals("Pick up the key", line());
    }

    @Test void bloodDoor() {
        data.put(DoorKeys.KEY_STEP, "open_blood_door");
        data.put(DoorKeys.NEAREST_DOOR, "wither");
        data.put(DoorKeys.NEAREST_DOOR_DISTANCE, 8.0);
        assertEquals("Open the Blood door", line());
    }

    private void puzzles() {
        data.put(PuzzleStatus.OPEN, 2L);
        data.put(PuzzleStatus.NAMES, "Ice Fill, Quiz");
    }

    @Test void witherDoor() {
        puzzles();
        data.put(DoorKeys.KEY_STEP, "open_wither_door");
        data.put(DoorKeys.NEAREST_DOOR, "wither");
        data.put(DoorKeys.NEAREST_DOOR_DISTANCE, 13.9);
        assertEquals("Open the Wither door · 14 m", line());
    }

    @Test void camp() {
        data.put(BloodCamp.PHASE, "spawned");
        data.put(BloodCamp.LEFT, 3L);
        assertEquals("", line());
        data.put(Teammates.MY_CLASS, "mage");
        assertEquals("Clear Blood · 3 left", line());
    }

    @Test void puzzle() {
        puzzles();
        data.put(DungeonCard.BLOOD_DONE, true);
        assertEquals("Solve Ice Fill +1", line());
    }

    @Test void aRoleKeepsToItsJob() {
        puzzles();
        data.put(DoorKeys.KEY_STEP, "open_wither_door");
        data.put(SpeedrunRoles.CURRENT, "big");
        assertEquals("Solve Ice Fill +1", line(), "the door is for those who rush");
        data.put(RoleStep.KEY, RoleStep.here("role_clear", "Clear Market"));
        assertEquals("Clear Market", line());
        data.remove(RoleStep.KEY);
        data.put(DoorKeys.KEY_STEP, "explore");
        data.put(SpeedrunRoles.CURRENT, "rush");
        assertEquals("", line(), "no puzzle during the rush");
        data.put(SpeedrunRoles.CURRENT, "camp");
        data.put(BloodCamp.PHASE, "spawning");
        data.put(BloodCamp.SUMMONS, 2L);
        assertEquals("Let 4 spawn first · 2/4", line());
        data.put(BloodCamp.SUMMONS, 4L);
        assertEquals("", line());
        data.put(BloodCamp.PHASE, "spawned");
        data.put(BloodCamp.LEFT, 3L);
        assertEquals("Clear Blood · 3 left", line());
    }

    private void prepare() {
        data.put(DungeonCard.BLOOD_DONE, true);
        data.put(DungeonRun.SCORE, 299L);
    }

    @Test void secrets() {
        prepare();
        data.put(DungeonRun.SECRETS_NEEDED, 4L);
        assertEquals("Find 4 more secrets", line());
        check = false;
        assertEquals("Enter the boss", line());
    }

    @Test void crypts() {
        prepare();
        data.put(DungeonRun.CRYPTS, 3L);
        assertEquals("Kill 2 more crypts", line());
        data.put(DungeonRun.SCORE, 300L);
        assertEquals("Enter the boss", line());
    }

    @Test void mimic() {
        prepare();
        data.put(DungeonSpecial.MIMIC_STATE, "open");
        for (String mode : List.of("M", "F")) for (int i = 1; i <= 7; i++) {
            data.put(DungeonRun.FLOOR, mode + i);
            assertEquals(i >= 6 ? "Find the Mimic" : "Enter the boss", line());
        }
    }

    @Test void enter() {
        prepare();
        assertEquals("Enter the boss", line());
        data.put(DungeonRun.FLOOR, "E");
        assertEquals("", line());
    }

    @Test void find() {
        data.put(DoorKeys.KEY_STEP, "find_key");
        assertEquals("Find the Wither key", line());
    }

    @Test void terminal() {
        data.put(DungeonCard.STAGE, "boss");
        assertEquals("", line());
        data.put(GoldorTasks.STATE, "working");
        data.put(GoldorTasks.NEAREST, "terminal");
        data.put(GoldorTasks.NEAREST_DISTANCE, 8.0);
        assertEquals("Terminal · 8 m", line());
        data.put(GoldorTasks.STATE, "waiting_gate");
        data.put(GoldorTasks.GATE, "closed");
        assertEquals("Gate opening", line());
    }

    @Test void dragon() {
        data.put(DungeonCard.STAGE, "boss");
        data.put(M7Dragons.PRIORITY, "red");
        assertEquals("Kill the Red dragon", line());
    }

    @Test void relic() {
        data.put(DungeonCard.STAGE, "boss");
        data.put(Relics.CURRENT, "red");
        assertEquals("Place the Red relic", line());
    }

    @Test void livid() {
        data.put(DungeonCard.STAGE, "boss");
        data.put(LividFinder.LIVID_COLOR, "red");
        assertEquals("Hit Red Livid", line());
        data.put(LividFinder.HIT_IN, 9L);
        assertNotEquals("Hit Red Livid", line(), "he cannot be hurt yet");
        data.remove(LividFinder.HIT_IN);
        assertEquals("Hit Red Livid", line());
        data.put(LividFinder.STATE, "done");
        assertNotEquals("Hit Red Livid", line(), "he is dead");
    }

    @Test void chest() {
        data.put(DungeonCard.STAGE, "done");
        data.put(ChestProfit.BEST, "Obsidian");
        data.put(ChestProfit.BEST_PROFIT, 1500L);
        assertEquals("Open the Obsidian chest · 1.5k profit", line());
    }

    @Test void leaped() {
        data.put(DungeonCard.STAGE, "boss");
        data.put(SpeedrunRoles.JOB, "Hold the left pad");
        assertEquals("Hold the left pad", line());
        data.put(LeapCount.COUNT, new LeapGather.Count(List.of("Alex", "Sam"), List.of("Kim")));
        assertEquals("Leaped to you 2/3", line());
    }
}
