package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.CreatureWatch.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CreatureWatchTest {
    private final CreatureWatch watch = new CreatureWatch();
    private final Vec3 feet = new Vec3(0, 0, 0);
    private Options options = new Options(24, 2, 4, 15, true, Set.of("a"), Set.of("b"));
    private Optional<Look> look = Optional.of(new Look(0, 0));
    private long now;

    private HeadStand head(int id, String skin, double x, double y, double z) {
        return new HeadStand(id, Optional.of("CATALOG_ITEM"), skin, new Vec3(x, y, z), OptionalLong.empty());
    }

    private HeadStand bug(int id, double z) { return head(id, "b", 0, .57, z); }

    private Reading read(String tool, List<HeadStand> worn, List<HeadStand> held) {
        return watch.read(worn, held, feet, look, tool, options, now, true);
    }

    private Reading bottle(HeadStand... held) { return read(BOTTLE, List.of(), List.of(held)); }

    @Test
    void slotToolAndSkinMustAgree() {
        var worn = List.of(head(1, "a", 1, 0, 0));
        var held = List.of(bug(2, 2));
        assertEquals(1, read(HOOK, worn, held).marks().getFirst().id());
        assertEquals(2, read(BOTTLE, worn, held).marks().getFirst().id());
        assertTrue(read("OTHER", worn, held).marks().isEmpty());
        assertTrue(read(HOOK, held, worn).marks().isEmpty());
        assertTrue(read(BOTTLE, held, worn).marks().isEmpty());
        assertTrue(read(HOOK, List.of(), worn).marks().isEmpty());
        assertTrue(read(BOTTLE, held, List.of()).marks().isEmpty());
        options = new Options(24, 2, 4, 15, true, textures(" a, B, ,xyz"), textures("A,b"));
        assertEquals(Set.of("a", "b"), options.larvas());
        assertTrue(read(HOOK, worn, held).marks().isEmpty());
        assertTrue(read(BOTTLE, worn, held).marks().isEmpty());
    }

    @Test
    void capsAfterSortingAndMeasuresReachFromEyes() {
        var edge = head(1, "a", 24, 0, 0);
        var far = head(2, "a", 24.01, 0, 0);
        var reach = head(3, "a", 4.5, -.13, 0);
        var close = head(4, "a", 2, 0, 0);
        var outside = read(HOOK, List.of(far, edge), List.of());
        assertEquals(1, outside.marks().size());
        assertNull(outside.focus());
        assertEquals(3, read(HOOK, List.of(reach), List.of()).focus().id());
        var result = read(HOOK, List.of(edge, reach, far, close), List.of());
        assertEquals(List.of(4, 3), result.marks().stream().map(Mark::id).toList());
        assertEquals(4, result.focus().id());
        assertNull(read(HOOK, List.of(head(5, "a", 4.5, 0, 0)), List.of()).focus());
    }

    @Test
    void coneAndRangeUseTheBoxCentre() {
        assertEquals(1, bottle(bug(2, 3), bug(1, 2)).focus().id());
        assertNull(bottle(bug(1, -2), head(2, "b", 2, .57, 0)).focus());
        assertNotNull(bottle(bug(1, 4)).focus());
        assertNull(bottle(bug(1, 4.001)).focus());
        for (int sign : List.of(-1, 1)) {
            look = Optional.of(new Look(sign * 15, 0));
            assertNotNull(bottle(bug(1, 2)).focus());
            look = Optional.of(new Look(sign * 15.01f, 0));
            assertNull(bottle(bug(1, 2)).focus());
        }
        look = Optional.of(new Look(-90, 45));
        assertNotNull(bottle(head(2, "b", 2, -1.43, 0)).focus());
        look = Optional.empty();
        assertNull(bottle(bug(1, 2)).focus());
    }

    @Test
    void holdRequiresContinuousFacingOfOneStandAndCompletesOnce() {
        var one = bug(1, 2);
        var two = bug(2, 2);
        assertEquals(0, bottle(one).tenths());
        now = 1499;
        assertEquals(14, bottle(one).tenths());
        now = 2999;
        assertEquals(29, bottle(one).tenths());
        now++;
        assertTrue(bottle(one).completed());
        now += 5000;
        assertEquals(30, bottle(one).tenths());
        assertFalse(bottle(one).completed());
        assertEquals(0, bottle(two).tenths());
        now += 1000;
        assertNull(bottle(bug(2, -2)).focus());
        assertEquals(0, bottle(two).tenths());
        now += 1000;
        assertNull(bottle(bug(2, 5)).focus());
        assertEquals(0, bottle(two).tenths());
        now += 1000;
        read("", List.of(), List.of());
        assertEquals(0, bottle(two).tenths());
        now += 3000;
        assertTrue(bottle(two).completed());
        bottle(one);
        now += 3000;
        assertFalse(bottle(one).completed());
    }

    private List<HeadStand> group(int first, double shift) {
        return List.of(head(first, "c", shift, 0, 2), head(first + 1, "c", 1, 0, 3),
                head(first + 2, "c", 2, 0, 4));
    }

    @Test
    void spacedEvidenceCanChangeIdsButMovementNeedsOneSharedId() {
        assertTrue(read(BOTTLE, List.of(), group(1, 0)).learned().isEmpty());
        now = 4999;
        read(BOTTLE, List.of(), group(1, .3));
        now++;
        read(BOTTLE, List.of(), group(10, 0));
        now = 9999;
        assertTrue(read(BOTTLE, List.of(), group(20, 0)).marks().isEmpty());
        now++;
        var result = read(BOTTLE, List.of(), group(30, 0));
        assertEquals(List.of("c"), result.learned());
        assertEquals(2, result.marks().size());
        assertTrue(read(BOTTLE, List.of(), group(30, 0)).learned().isEmpty());
        assertTrue(read(HOOK, group(30, 0), List.of()).marks().isEmpty());
        watch.profile("new");
        assertTrue(watch.last(false).isEmpty());
        assertTrue(read(BOTTLE, List.of(), group(30, 0)).marks().isEmpty());
    }

    @Test
    void configuredSkinsAndDisabledLearningNeverVote() {
        for (int i = 0; i < 4; i++) {
            now += 5000;
            var heads = group(1, i);
            options = new Options(24, 2, 4, 15, true, Set.of("a"), Set.of("c"));
            assertTrue(read(BOTTLE, List.of(), heads).learned().isEmpty());
            assertTrue(read(HOOK, heads, List.of()).marks().isEmpty());
        }
        options = new Options(24, 2, 4, 15, false, Set.of(), Set.of());
        for (int i = 0; i < 4; i++) {
            now += 5000;
            assertTrue(read(BOTTLE, List.of(), group(1, i)).marks().isEmpty());
        }
        assertTrue(watch.last(false).isEmpty());
        assertTrue(watch.last(true).isEmpty());
    }

    @Test
    void decorationsAndReplacementIdsDoNotProveFlight() {
        for (int i = 0; i < 6; i++) {
            now += 5000;
            assertTrue(read(BOTTLE, List.of(), group(i < 3 ? 1 : i * 10, i < 3 ? 0 : i)).marks().isEmpty());
        }
    }

    @Test
    void larvasNeedThreeDistinctStandsWithoutKnownMatches() {
        var group = group(1, 0);
        var first = group.getFirst();
        for (int i = 0; i < 4; i++) {
            now += 5000;
            var two = List.of(first, first, group.get(1), head(4, "c", 25, 0, 0));
            assertTrue(read(HOOK, two, List.of()).marks().isEmpty());
        }
        for (int i = 0; i < 4; i++) {
            now += 5000;
            var mixed = new java.util.ArrayList<>(group);
            mixed.add(head(4, "a", 1, 0, 0));
            assertEquals(1, read(HOOK, mixed, List.of()).marks().size());
            assertTrue(watch.last(true).isEmpty());
        }
        for (int i = 0; i < 2; i++) {
            now += 5000;
            assertTrue(read(HOOK, group, List.of()).marks().isEmpty());
        }
        now += 5000;
        assertEquals(List.of("c"), read(HOOK, group, List.of()).learned());
        assertEquals("c", watch.last(true).orElseThrow());
    }
}
