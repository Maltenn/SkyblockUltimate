package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.SightedBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SightSurveyTest {
    private static final Vec3 EYE = new Vec3(8, 64, 8);

    private static final class Fake implements SightSurvey.World {
        final Map<Vec3, SightedBlock> blocks = new HashMap<>();
        final Set<Vec3> hidden = new HashSet<>();
        final Set<Long> unloaded = new HashSet<>();
        final List<Vec3> chunks = new ArrayList<>();
        int rays;

        Vec3 put(int x, int y, int z, int count) {
            var at = new Vec3(x, y, z);
            blocks.put(at, new SightedBlock("minecraft:sea_pickle", at, "minecraft:air", OptionalInt.of(count)));
            return at;
        }

        static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }

        @Override public boolean loaded(int x, int z) { return !unloaded.contains(key(x, z)); }

        @Override public boolean find(int x, int z, int minY, int maxY, List<Vec3> into) {
            chunks.add(new Vec3(x, 0, z));
            if (!loaded(x, z)) return false;
            for (Vec3 p : blocks.keySet()) {
                if ((int) p.x() >> 4 == x && (int) p.z() >> 4 == z && p.y() >= minY && p.y() <= maxY) into.add(p);
            }
            return true;
        }

        @Override public SightedBlock at(Vec3 corner) { return blocks.get(corner); }

        @Override public boolean clear(Vec3 corner) {
            rays++;
            return !hidden.contains(corner);
        }
    }

    private final Fake world = new Fake();

    private static void round(SightSurvey survey, Vec3 eye) {
        for (int i = 0; i < 400; i++) survey.tick(eye);
    }

    @Test
    void nearChunksFirstAndAFewPerTick() {
        var survey = new SightSurvey(world, 32, () -> {});
        survey.tick(EYE);
        assertEquals(SightSurvey.CHUNKS_PER_TICK, world.chunks.size());
        assertEquals(new Vec3(0, 0, 0), world.chunks.getFirst());
        for (int i = 0; i < 200; i++) world.put(i % 16, 64 + i / 16, 5, 1);
        world.rays = 0;
        round(survey, EYE);
        assertTrue(world.rays <= 400 * SightSurvey.RAYS_PER_TICK);
        world.rays = 0;
        survey.tick(EYE);
        assertEquals(SightSurvey.RAYS_PER_TICK, world.rays);
    }

    @Test
    void onlyWhatWasInSightAndItsLastSeenState() {
        var open = world.put(40, 64, 8, 4);
        var walled = world.put(-30, 64, 8, 2);
        world.hidden.add(walled);
        var survey = new SightSurvey(world, 96, () -> {});
        round(survey, EYE);
        assertEquals(List.of(world.blocks.get(open)), survey.sighted());
        assertSame(survey.sighted(), survey.sighted());

        // A change behind a wall stays unknown until the block is in sight again.
        var before = survey.sighted();
        world.hidden.add(open);
        world.put(40, 64, 8, 1);
        round(survey, EYE);
        assertSame(before, survey.sighted());
        assertEquals(400, survey.age(open).orElseThrow());
        assertTrue(survey.age(walled).isEmpty());
        world.hidden.clear();
        round(survey, EYE);
        assertEquals(Set.copyOf(world.blocks.values()), Set.copyOf(survey.sighted()));
        assertEquals(0, survey.age(open).orElseThrow());

        world.blocks.remove(open);
        world.hidden.add(open);
        round(survey, EYE);
        assertEquals(2, survey.sighted().size());
        world.hidden.clear();
        round(survey, EYE);
        assertEquals(List.of(world.blocks.get(walled)), survey.sighted());
    }

    @Test
    void rangeUnloadedChunksAndClosing() {
        var closed = new int[1];
        var near = world.put(20, 64, 8, 1);
        world.put(200, 64, 8, 1);
        world.put(8, 200, 8, 1);
        var survey = new SightSurvey(world, 48, () -> closed[0]++);
        round(survey, EYE);
        assertEquals(List.of(world.blocks.get(near)), survey.sighted());
        world.unloaded.add(Fake.key(1, 0));
        round(survey, EYE);
        assertEquals(1, survey.sighted().size());
        round(survey, new Vec3(-60, 64, 8));
        assertTrue(survey.sighted().isEmpty());
        world.unloaded.clear();
        round(survey, EYE);
        assertEquals(1, survey.sighted().size());
        survey.close();
        assertTrue(survey.sighted().isEmpty());
        assertEquals(1, closed[0]);
    }

    @Test
    void capped() {
        for (int i = 0; i < 400; i++) world.put(i % 16, 60 + i / 64, i / 16 % 4, 1);
        var survey = new SightSurvey(world, 32, () -> {});
        round(survey, EYE);
        assertEquals(SightSurvey.MAX_SIGHTED, survey.sighted().size());
    }
}
