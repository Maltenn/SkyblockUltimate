package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ParticleStormBenchmarkTest {
    private static Limits limits(ParticleRules rules) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, rules);
    }

    private static final String HEART = "minecraft:heart";
    private static final String BOOM = "minecraft:explosion";
    private static final String HIT = "minecraft:crit";
    private static final String DUST = "minecraft:dust";
    private static final String SPELL = "minecraft:effect";
    private static final String BLOCK = "minecraft:block";
    private static final String PUFF = "minecraft:poof";

    private record Scene(String name, int count, int range, String[] types,
            Map<String, Integer> balanced, Map<String, Integer> strong, double expected, double severe) {}

    @Test
    void replay() {
        var rng = new java.util.Random(457);
        // Expected drops = share beyond four blocks times weighted rejection probability.
        replay(rng, new Scene("hub", 400_000, 40, new String[]{BOOM, BOOM, BOOM, HIT, HIT, DUST, DUST, SPELL, SPELL, HEART},
                Map.of(BOOM, 60, HIT, 50, DUST, 60, SPELL, 70, HEART, 0),
                Map.of(BOOM, 30, HIT, 20, DUST, 30, SPELL, 40, HEART, 0), .36 * 36 / 38, .63 * 36 / 38));
        replay(rng, new Scene("garden", 300_000, 12, new String[]{BLOCK, BLOCK, BLOCK, BLOCK, BLOCK, BLOCK, BLOCK, BLOCK, PUFF, HEART},
                Map.of(BLOCK, 30, PUFF, 60, HEART, 0), Map.of(BLOCK, 5, PUFF, 25, HEART, 0),
                .60 * .8, .835 * .8));
        replay(rng, new Scene("boss", 300_000, 30, new String[]{BOOM, BOOM, BOOM, BOOM, DUST, DUST, DUST, SPELL, SPELL, HEART},
                Map.of(BOOM, 90, HEART, 0), Map.of(BOOM, 75, HEART, 0), .04 * 26 / 28, .10 * 26 / 28));
    }

    private static void replay(java.util.Random rng, Scene scene) {
        int n = scene.count();
        String[] types = new String[n];
        double[] near = new double[n];
        double[] draws = new double[n];
        for (int i = 0; i < n; i++) {
            types[i] = scene.types()[rng.nextInt(scene.types().length)];
            near[i] = rng.nextDouble(2, scene.range());
            draws[i] = rng.nextDouble();
        }
        measure(scene.name(), "none", Limits.NONE, types, near, draws, 0);
        measure(scene.name(), "balanced", rules(scene.balanced()), types, near, draws, scene.expected());
        measure(scene.name(), "strong", rules(scene.strong()), types, near, draws, scene.severe());
    }

    private static Limits rules(Map<String, Integer> shares) {
        return limits(new ParticleRules(shares, Set.of(HEART), 4, 0, BlockBursts.KEEP, false));
    }

    private static void measure(String scene, String preset, Limits l, String[] types, double[] near,
            double[] draws, double expected) {
        int drops = 0;
        for (int i = 0; i < types.length; i++) {
            if (!RenderPlan.drawParticle(types[i], near[i], l, draws[i])) {
                assertTrue(near[i] > 4 && !HEART.equals(types[i]));
                drops++;
            }
        }
        double share = (double) drops / types.length;
        assertEquals(expected, share, expected == 0 ? 0 : .005);
        for (int pass = 0; pass < 3; pass++) assertEquals(drops, run(l, types, near, draws));
        long start = System.nanoTime();
        int measured = run(l, types, near, draws);
        double cost = (System.nanoTime() - start) / (double) types.length;
        assertEquals(drops, measured);
        System.out.printf(java.util.Locale.ROOT, "%s %s %.2f ns/decision %.2f%% dropped%n",
                scene, preset, cost, share * 100);
        assertTrue(cost < 2000);
    }

    private static int run(Limits l, String[] types, double[] near, double[] draws) {
        int drops = 0;
        for (int i = 0; i < types.length; i++) {
            if (!RenderPlan.drawParticle(types[i], near[i], l, draws[i])) drops++;
        }
        return drops;
    }

    @Test
    void oldOverload() {
        for (int share : List.of(0, 25, 50, 100)) {
            var legacy = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(HIT), share);
            for (double draw : new double[]{0, .24, .25, .5, .99}) {
                assertFalse(RenderPlan.drawParticle(HIT, legacy, draw));
                assertEquals(draw * 100 < share, RenderPlan.drawParticle(DUST, legacy, draw));
            }
        }
    }
}
