package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.BossJobs.Open;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import java.util.*;
import org.junit.jupiter.api.Test;

class SpeedrunRoleTest {
    static TeamBook.Mate mate(String name, DungeonClass cls, boolean self) {
        return new TeamBook.Mate(name, Optional.ofNullable(cls), OptionalInt.empty(), self, TeamBook.State.ALIVE,
                OptionalLong.empty(), OptionalLong.empty(), OptionalInt.empty(), OptionalLong.empty(), 0, 0,
                Optional.empty(), OptionalInt.empty());
    }

    /** Roles in the order of the classes. */
    private static List<SpeedrunRole> roles(String floor, DungeonClass... classes) {
        var team = new ArrayList<TeamBook.Mate>();
        for (int i = 0; i < classes.length; i++) team.add(mate("Player" + i, classes[i], i == 0));
        var roles = SpeedrunRole.assign(floor, team);
        var reversed = SpeedrunRole.assign(floor, team.reversed());
        assertEquals(roles, reversed, "the same for everybody in the party");
        return team.stream().map(m -> roles.get(m.name())).toList();
    }

    @Test void threeRushFromFloorSeven() {
        for (var floor : List.of("F7", "M1", "M7")) {
            assertEquals(List.of(SpeedrunRole.CAMP, SpeedrunRole.RUSH, SpeedrunRole.DOOR, SpeedrunRole.BIG, SpeedrunRole.SMALL),
                    roles(floor, MAGE, ARCHER, HEALER, BERSERK, TANK));
        }
        assertEquals(List.of(SpeedrunRole.CAMP, SpeedrunRole.NEAR, SpeedrunRole.BIG, SpeedrunRole.NEAR),
                roles("M6", ARCHER, ARCHER, BERSERK, BERSERK).stream().map(r -> r == SpeedrunRole.RUSH ? SpeedrunRole.NEAR : r).toList());
    }

    @Test void oneRushesBelow() {
        assertEquals(List.of(SpeedrunRole.RUSH, SpeedrunRole.NEAR, SpeedrunRole.NEAR, SpeedrunRole.BIG, SpeedrunRole.SMALL),
                roles("F6", MAGE, ARCHER, HEALER, BERSERK, TANK));
        for (var floor : List.of("E", "F1", "F3")) {
            assertEquals(List.of(SpeedrunRole.NEAR, SpeedrunRole.RUSH, SpeedrunRole.SMALL), roles(floor, MAGE, BERSERK, TANK));
        }
        assertEquals(List.of(SpeedrunRole.RUSH), roles("F7", TANK));
    }

    @Test void unknownGetsNone() {
        assertEquals(Map.of(), SpeedrunRole.assign("", List.of(mate("Player1", MAGE, true))));
        assertNull(SpeedrunRole.assign("F7", List.of(mate("Player1", null, true), mate("Player2", MAGE, false))).get("Player1"));
    }

    @Test void everyNameFitsTheCard() {
        for (var role : SpeedrunRole.values()) {
            assertSame(role, SpeedrunRole.of(role.id));
            assertTrue(role.title.length() <= 26, role.title);
        }
    }

    @Test void bossJobs() {
        assertEquals("Crush on yellow", BossJobs.job("F7", ARCHER, "Storm"));
        assertEquals("", BossJobs.job("M7", ARCHER, "Storm"), "no source says it");
        assertEquals("Take the Blue relic", BossJobs.job("M7", MAGE, "Dragons"));
        assertEquals("", BossJobs.job("F6", MAGE, "Storm"));
        for (var cls : DungeonClass.values()) for (var phase : List.of("Maxor", "Storm", "Dragons")) {
            assertTrue(BossJobs.job("M7", cls, phase).length() <= 26);
        }
    }

    @Test void ownTerminalInOrder() {
        var four = new Open(1, Kind.TERMINAL, 4, "Terminal 4", 30);
        var three = new Open(1, Kind.TERMINAL, 3, "Terminal 3", 5);
        assertEquals(four, BossJobs.mine(ARCHER, 1, List.of(three, four)));
        assertEquals(three, BossJobs.mine(ARCHER, 1, List.of(three)));
        assertNull(BossJobs.mine(TANK, 1, List.of(three, four)));
        var arrows = new Open(4, Kind.DEVICE, 0, "S4 Device", 60);
        assertEquals(arrows, BossJobs.mine(BERSERK, 1, List.of(three, arrows)));
        assertNull(BossJobs.mine(HEALER, 1, List.of(arrows)));
        var far = new Open(2, Kind.LEVER, 0, "Lever", 20);
        var near = new Open(2, Kind.LEVER, 0, "Lever", 4);
        assertEquals(near, BossJobs.mine(TANK, 2, List.of(far, near)));
        assertNull(BossJobs.mine(TANK, 0, List.of(near)));
    }

    /** Every assigned task exists in our list of places. */
    @Test void tasksExist() {
        for (int section = 1; section <= 4; section++) {
            for (var place : GoldorPlaces.ALL) assertTrue(place.number() <= (place.section() == 2 ? 5 : 4));
            for (var cls : DungeonClass.values()) {
                var open = new ArrayList<Open>();
                for (var p : GoldorPlaces.ALL) open.add(new Open(p.section(), p.kind(), p.number(), p.name(section), 1));
                if (cls == MAGE && section > 2) assertNull(BossJobs.mine(cls, section, open));
                else assertNotNull(BossJobs.mine(cls, section, open), cls + " " + section);
            }
        }
    }
}
