package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Role;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderPlanTest {
    private static Seen stand(int id, String name, double distance) {
        return new Seen(id, Kind.ARMOR_STAND, true, name, !name.isEmpty(), false, false, distance);
    }

    @Test
    void rolesFollowWhatTheEntityIs() {
        assertEquals(Role.DECORATIVE, RenderPlan.role(stand(1, "", 3)));
        assertEquals(Role.NAME_TAG, RenderPlan.role(stand(2, "[Lv5] Zombie 100/100❤", 3)));
        assertEquals(Role.DAMAGE_NUMBER, RenderPlan.role(stand(3, "✧12,345✧", 3)));
        assertEquals(Role.DAMAGE_NUMBER, RenderPlan.role(stand(4, "1,234", 3)));
        assertEquals(Role.OTHER, RenderPlan.role(new Seen(5, Kind.ARMOR_STAND, true, "", false, true, false, 3)),
                "a stand that wears a head is decoration someone sees");
        assertEquals(Role.OTHER, RenderPlan.role(new Seen(6, Kind.ARMOR_STAND, false, "", false, false, false, 3)));
        assertEquals(Role.OTHER_PLAYER, RenderPlan.role(new Seen(7, Kind.PLAYER, false, "", false, false, true, 3)));
        assertEquals(Role.OTHER, RenderPlan.role(new Seen(8, Kind.PLAYER, false, "", false, false, false, 3)), "NPC");
    }

    @Test
    void hidesByLimitsNearestKept() {
        List<Seen> all = List.of(stand(1, "", 2), stand(2, "Far Tag", 60), stand(3, "Near Tag", 4),
                stand(4, "Mid Tag", 10), stand(5, "Bank ✯ Tag", 70), stand(6, "100", 1), stand(7, "200", 9),
                new Seen(8, Kind.ITEM, false, "", false, false, false, 1), new Seen(9, Kind.ITEM, false, "", false, false, false, 5),
                new Seen(10, Kind.PLAYER, false, "", false, false, true, 5));
        Limits limits = new Limits(true, 48, 1, List.of("✯"), 1, 1, true, Set.of(), 100);
        assertEquals(Set.of(1, 2, 4, 7, 9, 10), RenderPlan.hidden(all, limits));
        assertTrue(RenderPlan.hidden(all, Limits.NONE).isEmpty());
    }

    @Test
    void particlesByTypeAndShare() {
        Limits limits = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of("minecraft:crit"), 50);
        assertFalse(RenderPlan.drawParticle("minecraft:crit", limits, 0));
        assertTrue(RenderPlan.drawParticle("minecraft:flame", limits, 0.2));
        assertFalse(RenderPlan.drawParticle("minecraft:flame", limits, 0.7));
    }

    @Test
    void markerHidingIsOptInAndMergesInEitherOrder() {
        Limits old = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100);
        Limits hide = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true);
        assertFalse(old.hideBiteMarker());
        assertEquals(hide, RenderLimitRegistry.strictest(old, hide));
        assertEquals(hide, RenderLimitRegistry.strictest(hide, old));
    }

    @Test
    void strictestWins() {
        Limits a = new Limits(true, 48, 0, List.of("boss"), 30, 0, false, Set.of("minecraft:crit"), 80);
        Limits b = new Limits(false, 32, 50, List.of("slayer"), 0, 100, true, Set.of("minecraft:flame"), 100);
        Limits m = RenderLimitRegistry.strictest(a, b);
        assertEquals(new Limits(true, 32, 50, List.of("boss", "slayer"), 30, 100, true,
                Set.of("minecraft:crit", "minecraft:flame"), 80), m);
    }
}
