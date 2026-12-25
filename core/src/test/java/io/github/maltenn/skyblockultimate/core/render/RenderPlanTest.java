package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Role;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderPlanTest {
    @Test
    void decoratedDamage() {
        assertTrue(RenderPlan.damageNumber("✧12,345✧"));
        assertTrue(RenderPlan.damageNumber("1,234"));
        assertTrue(RenderPlan.damageNumber("133,972⚔"));
        assertFalse(RenderPlan.damageNumber("Bonzo"));
        assertFalse(RenderPlan.damageNumber("[Lv5] Zombie"));
    }

    @Test
    void statusIconsRespectExplicitListsBeforeExemptionsAndExpiry() {
        var rule = new StatusIcons(30, true, Set.of("speed"), Set.of("speed"), true);
        assertTrue(RenderPlan.showIcon(true, false, true, true, -1, StatusIcons.NONE));
        assertTrue(RenderPlan.showIcon(true, true, true, true, -1, rule));
        assertFalse(RenderPlan.showIcon(true, false, false, false, 1, rule));
        assertTrue(RenderPlan.showIcon(false, false, false, true, -1, rule));
        assertFalse(RenderPlan.showIcon(false, false, false, true, -1,
                new StatusIcons(30, false, Set.of(), Set.of(), false)));
        assertTrue(RenderPlan.showIcon(false, false, true, false, 600, rule));
        assertFalse(RenderPlan.showIcon(false, false, true, false, 601, rule));
        assertFalse(RenderPlan.showIcon(false, false, true, true, -1, rule));
        var listed = new StatusIcons(0, false, Set.of("speed"), Set.of(), false);
        assertTrue(RenderPlan.showIcon(false, false, true, true, -1, listed));
        assertFalse(RenderPlan.showIcon(true, false, true, false, 1, listed));
    }

    private static Limits clutter(int radius, int gap) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, true, true,
                new FishingFocus(Set.of("splash"), radius, Set.of("throw"), gap));
    }

    @Test
    void onlyLocalHookSurvives() {
        Seen mine = new Seen(1, Kind.FISHING_HOOK, false, "", false, false, false, 2);
        Seen other = new Seen(2, Kind.FISHING_HOOK, false, "", false, false, true, 2);
        Seen unknown = new Seen(3, Kind.FISHING_HOOK, false, "", false, false, true, 3);
        assertEquals(Set.of(2, 3), RenderPlan.hidden(List.of(mine, other, unknown), clutter(6, 750)));
    }

    private static Seen part(int id, String name, double x, double z, String... worn) {
        return new Seen(id, Kind.ARMOR_STAND, true, name, !name.isEmpty(), worn.length > 0, false, 5,
                x, z, List.of(worn));
    }

    @Test
    void chumDependsOnOwnerAndBothCoordinatesRegardlessOfOrder() {
        var stands = List.of(part(1, "2/10 \u00a7aChums", 1, 2), part(2, "", 1.5, 2.5, "Empty Chumcap Bucket"),
                part(3, "Sam's Chumcap Bucket", 1, 2), part(4, "Alex's Chum Bucket", 2, 3),
                part(5, "1/10 Chums", 2, 3), part(6, "", 2, 3, "Empty Chum Bucket"),
                part(7, "9/10 Chums", 1, 2.51), part(8, "", 1, 2, "Helmet"));
        assertEquals(Set.of(1, 3), RenderPlan.hidden(stands, clutter(6, 750), "Alex"));
        assertEquals(Set.of(4, 5, 6), RenderPlan.hidden(stands, clutter(6, 750), "Sam"));
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), RenderPlan.hidden(stands, clutter(6, 750)));
        assertTrue(RenderPlan.hidden(stands, Limits.NONE, "Alex").isEmpty());
        assertEquals(Set.of(4, 5, 6), RenderPlan.hidden(stands, ownChum(false), "Alex"), "only the own one");
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), RenderPlan.hidden(stands, ownChum(true), "Alex"), "both");
    }

    private static Limits ownChum(boolean others) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, others,
                new FishingFocus(Set.of(), 0, Set.of(), 0, true));
    }

    @Test
    void protectsLocalEffectsAndOnlyThinsListedRepeats() {
        Limits limits = clutter(6, 750);
        assertFalse(RenderPlan.drawFishingParticle("splash", 10, limits));
        assertTrue(RenderPlan.drawFishingParticle("splash", 3, limits));
        assertTrue(RenderPlan.drawFishingParticle("flame", 10, limits));
        assertTrue(RenderPlan.drawFishingParticle("splash", 10, clutter(0, 750)));
        assertFalse(RenderPlan.playSound("throw", 800, 100, false, limits));
        assertTrue(RenderPlan.playSound("throw", 850, 100, false, limits));
        assertTrue(RenderPlan.playSound("throw", 800, 100, true, limits));
        assertTrue(RenderPlan.playSound("pling", 800, 100, false, limits));
        assertTrue(RenderPlan.playSound("throw", 100, Long.MIN_VALUE, false, limits));
        assertFalse(RenderPlan.playSound("throw", 900, 100, false, clutter(6, 0)));
        assertTrue(RenderPlan.playSound("throw", 900, 100, true, clutter(6, 0)));
    }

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

    private static Limits crowd(boolean noPlayers, int maxTags) {
        return new Limits(false, 0, maxTags, List.of("[lv", "slayer"), 0, 0, noPlayers, Set.of(), 100, false);
    }

    private static Seen player(int id, double x) {
        return new Seen(id, Kind.PLAYER, false, "", false, false, true, Math.abs(x), x, 0, List.of(), 70);
    }

    private static Seen floating(int id, String name, double x, double y, boolean worn) {
        return new Seen(id, Kind.ARMOR_STAND, true, name, !name.isEmpty(), worn, false, Math.abs(x), x, 0, List.of(), y);
    }

    @Test
    void petsGoWithHiddenPlayers() {
        var seen = List.of(player(1, 20), floating(2, "[Lv99] Ammonite", 22, 71.5, false), floating(3, "", 22.2, 70.5, true),
                floating(4, "\u00a78[\u00a77Lv100\u00a78] \u00a7dEndermite\u00a75 ✦", 18, 71, true),
                // Not pets, not near the pet, or not near anybody.
                floating(5, "", 26, 70.5, true), floating(6, "[Lv30] Crypt Ghoul 2,000/2,000❤", 21, 71.5, false),
                floating(7, "Bank", 21, 71.5, false), floating(8, "[Lv80] Wolf", 40, 71, false));
        assertEquals(Set.of(1, 2, 3, 4), RenderPlan.hidden(seen, crowd(true, 0)));
        assertEquals(Set.of(), RenderPlan.hidden(seen, crowd(false, 0)));
    }

    @Test
    void aHiddenPetTakesNoPlaceAmongTheNames() {
        var seen = List.of(player(1, 20), floating(2, "[Lv99] Ammonite", 21, 71, false), floating(3, "Bank", 30, 71, false));
        assertEquals(Set.of(1, 2), RenderPlan.hidden(seen, crowd(true, 1)));
    }

    @Test
    void yourPetStays() {
        // Beside you while somebody stands in it, and nearer to you than to them.
        var seen = List.of(player(1, 3), floating(2, "[Lv100] Ender Dragon", 3, 71, true),
                floating(3, "[Lv100] Tiger", -4.5, 71, true), player(4, -9.4));
        assertEquals(Set.of(1, 4), RenderPlan.hidden(seen, crowd(true, 0)));
    }

    @Test
    void aPetOfSomebodyStillDrawnStays() {
        var room = new io.github.maltenn.skyblockultimate.api.world.Box(
                new io.github.maltenn.skyblockultimate.api.world.Vec3(19, 60, -5),
                new io.github.maltenn.skyblockultimate.api.world.Vec3(21, 80, 5));
        var limits = Limits.of(new io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local(
                Set.of(room), Set.of(), Set.of(), Set.of()));
        var seen = List.of(player(1, 20), player(2, 23), floating(3, "[Lv5] Bee", 22.5, 71, true),
                floating(4, "[Lv5] Pig", 19, 71, true));
        assertEquals(Set.of(1, 4), RenderPlan.hidden(seen, limits));
    }

    @Test
    void theLevelKeepsMobsNotPets() {
        var seen = List.of(floating(1, "[Lv100] Wolf", 10, 71, false), floating(2, "[Lv100] Wolf", 20, 71, false),
                floating(3, "[Lv5] Zombie 100/100❤", 30, 71, false), floating(4, "[Lv100] Slayer Wolf", 31, 71, false));
        assertEquals(Set.of(2), RenderPlan.hidden(seen, crowd(false, 1)));
        assertEquals("Slayer Wolf", RenderPlan.petName("[Lv100] Slayer Wolf"));
    }
}
