package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderPlanParticleRulesTest {
    private static Limits limits(ParticleRules rules) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, rules);
    }

    @Test
    void safetyThenDistanceAndShareThenLegacyRules() {
        var rules = new ParticleRules(Map.of("crit", 25, "smoke", 0), Set.of("heart"), 4, 16, BlockBursts.KEEP, false);
        var l = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of("minecraft:heart", "minecraft:note"),
                50, false, false, false, FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, rules);
        assertTrue(RenderPlan.drawParticle("minecraft:heart", 40, l, .99));
        assertFalse(RenderPlan.drawParticle("minecraft:note", 1, l, 0));
        assertTrue(RenderPlan.drawParticle("minecraft:smoke", 4, l, .49));
        assertFalse(RenderPlan.drawParticle("minecraft:smoke", 4, l, .5));
        assertFalse(RenderPlan.drawParticle("minecraft:smoke", Double.NaN, l, 0));
        assertTrue(RenderPlan.drawParticle("minecraft:crit", 16, l, .24));
        assertFalse(RenderPlan.drawParticle("minecraft:crit", 16, l, .25));
        assertFalse(RenderPlan.drawParticle("minecraft:crit", 17, l, 0));
        assertTrue(RenderPlan.drawParticle("minecraft:crit", Double.NaN, l, .24));
        assertTrue(RenderPlan.drawParticle("minecraft:crit", 4, limits(new ParticleRules(
                Map.of(), Set.of(), 4, 2, BlockBursts.KEEP, false)), .9));
    }

    @Test
    void clientEffects() {
        assertTrue(RenderPlan.drawBlockBurst(20, Limits.NONE));
        assertTrue(RenderPlan.drawCrack(Limits.NONE));
        var others = limits(new ParticleRules(Map.of(), Set.of(), 4, 0, BlockBursts.OTHERS, true));
        assertTrue(RenderPlan.drawBlockBurst(4, others));
        assertFalse(RenderPlan.drawBlockBurst(4.1, others));
        assertFalse(RenderPlan.drawCrack(others));
        assertFalse(RenderPlan.drawBlockBurst(0, limits(new ParticleRules(
                Map.of(), Set.of(), 4, 0, BlockBursts.ALL, false))));
    }
}
