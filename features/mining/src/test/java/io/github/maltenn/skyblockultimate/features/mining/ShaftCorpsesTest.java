package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShaftCorpsesTest {
    private final ShaftCorpses corpses = new ShaftCorpses(List.of());
    private static final Vec3 PLAYER = new Vec3(0, 0, 0);

    private WornItem stand(int id, CorpseType type, double x, boolean sight) {
        return new WornItem(id, type.helmet(), new Vec3(x, 0, 0), sight, OptionalLong.empty());
    }

    @Test
    void onlyConsecutiveReadsAndOncePerRoundedSpot() {
        var first = stand(1, CorpseType.LAPIS, 2.1, true);
        assertTrue(corpses.read(List.of(first, first)).isEmpty());
        corpses.read(List.of(stand(1, CorpseType.LAPIS, 2, false)));
        assertTrue(corpses.read(List.of(first)).isEmpty());
        corpses.read(List.of());
        assertTrue(corpses.read(List.of(first)).isEmpty());
        var spot = corpses.read(List.of(stand(2, CorpseType.LAPIS, 2.2, true))).getFirst();
        assertTrue(corpses.foundLive(spot));
        assertTrue(corpses.read(List.of(first)).isEmpty());
        assertEquals(1, corpses.found());
        assertFalse(new ShaftCorpses(List.copyOf(corpses.rows())).foundLive(spot));
    }

    @Test
    void lootMatchesOnlyNearestSameTypeWithinSixEvenWithoutSight() {
        corpses.read(List.of(stand(1, CorpseType.LAPIS, 1, false), stand(2, CorpseType.UMBER, 6, false),
                stand(3, CorpseType.UMBER, 3, false), stand(4, CorpseType.VANGUARD, 7, false)));
        assertFalse(corpses.loot(CorpseType.VANGUARD, PLAYER, List.of()));
        assertTrue(corpses.loot(CorpseType.UMBER, PLAYER, List.of()));
        assertFalse(corpses.loot(CorpseType.UMBER, PLAYER, List.of()));
        assertEquals(1, corpses.found());
        assertEquals(3, corpses.rows().stream().filter(ShaftCorpses.Saved::looted).findFirst().orElseThrow().spot().feet().x());
        assertNull(corpses.next(PLAYER));
    }

    @Test
    void lootBeforeFirstEventUsesLatestEquipmentWithoutCountingASightRead() {
        assertTrue(corpses.loot(CorpseType.VANGUARD, PLAYER, List.of(stand(1, CorpseType.LAPIS, 1, true),
                stand(2, CorpseType.VANGUARD, 6, false))));
        assertEquals(1, corpses.looted());
        assertEquals(CorpseType.VANGUARD, corpses.rows().iterator().next().spot().type());
    }

    @Test
    void tabNeverRevealsHiddenOrChoosesBetweenTwo() {
        var rows = List.of(stand(1, CorpseType.UMBER, 2, true), stand(2, CorpseType.UMBER, 6, true));
        corpses.read(rows);
        assertFalse(corpses.reconcile(Map.of(CorpseType.UMBER, 1)));
        corpses.read(rows);
        assertFalse(corpses.reconcile(Map.of(CorpseType.UMBER, 1)));
        assertTrue(corpses.loot(CorpseType.UMBER, PLAYER, List.of()));
        assertFalse(corpses.reconcile(Map.of(CorpseType.UMBER, 1)));
        assertTrue(corpses.reconcile(Map.of(CorpseType.UMBER, 2)));
        assertEquals(2, corpses.looted());
    }
}
