package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Unridden;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.WhipTrails;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ItemDisplays;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.NightVision;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stale;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Sky;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitRegistryTest {
    @Test
    void mergesStaleRulesAndReportsCounts() {
        assertEquals(Stale.NONE, vision(NightVision.NONE).stale());
        var tags = stale(new Stale(true, false, false, 20));
        var models = stale(new Stale(false, true, true, 100));
        assertEquals(tags, RenderLimitRegistry.strictest(tags, Limits.NONE));
        assertEquals(tags, RenderLimitRegistry.strictest(Limits.NONE, tags));
        assertEquals(new Stale(true, true, true, 100), RenderLimitRegistry.strictest(models, tags).stale());
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertFalse(registry.staleAvailable());
        registry.reportStale(true, 123, 3);
        assertTrue(registry.staleAvailable());
        assertEquals(123, registry.staleHidden());
        assertEquals(3, registry.staleNow());
    }

    private static Limits stale(Stale rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE,
                EndScene.NONE, Armor.NONE, NightVision.NONE, rule);
    }

    private static Limits sky(Sky rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE,
                EndScene.NONE, Armor.NONE, NightVision.NONE, Stale.NONE, rule);
    }

    @Test
    void mergesSkyAndReportsHooksIndependently() {
        assertFalse(Sky.NONE.active());
        assertThrows(IllegalArgumentException.class, () -> new Sky(false, -1));
        assertThrows(IllegalArgumentException.class, () -> new Sky(true, 101));
        var clouds = sky(new Sky(true, 75));
        var fog = sky(new Sky(false, 0));
        assertEquals(clouds, RenderLimitRegistry.strictest(clouds, Limits.NONE));
        assertEquals(fog, RenderLimitRegistry.strictest(Limits.NONE, fog));
        assertEquals(new Sky(true, 0), RenderLimitRegistry.strictest(clouds, fog).sky());
        assertEquals(new Sky(true, 0), RenderLimitRegistry.strictest(fog, clouds).sky());
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        registry.reportSky(true, false);
        assertTrue(registry.cloudsAvailable());
        assertFalse(registry.skyFogAvailable());
        registry.reportSky(false, true);
        assertFalse(registry.cloudsAvailable());
        assertTrue(registry.skyFogAvailable());
    }

    @Test
    void combinesNightVisionAndReportsDrawnStrength() {
        assertEquals(NightVision.NONE, armor(Armor.NONE).nightVision());
        var a = vision(new NightVision(30, "vanilla", 9));
        var b = vision(new NightVision(60, "hold", 3));
        var c = vision(new NightVision(100, "smooth", 5));
        assertEquals(a, RenderLimitRegistry.strictest(a, armor(Armor.NONE)));
        assertEquals(a, RenderLimitRegistry.strictest(armor(Armor.NONE), a));
        var both = RenderLimitRegistry.strictest(a, b);
        assertEquals(new NightVision(30, "hold", 9), both.nightVision());
        assertEquals(new NightVision(30, "smooth", 9), RenderLimitRegistry.strictest(c, both).nightVision());
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertFalse(registry.nightVisionAvailable());
        assertEquals(-1, registry.nightVisionShown());
        registry.reportNightVision(true, 24);
        assertTrue(registry.nightVisionAvailable());
        assertEquals(24, registry.nightVisionShown());
    }

    private static Limits vision(NightVision rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE, EndScene.NONE, Armor.NONE, rule);
    }
    @Test
    void armorCombinesPiecesAndTargetsOnlyForActiveRules() {
        var a = armor(new Armor(true, false, false, true, true, false, false, true));
        var b = armor(new Armor(false, true, true, false, false, true, true, false));
        var inactive = armor(new Armor(false, false, true, false, false, false, true, false));
        var both = armor(new Armor(true, true, true, true, true, true, true, false));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(a, RenderLimitRegistry.strictest(Limits.NONE, a));
        assertEquals(a, RenderLimitRegistry.strictest(inactive, a));
        assertEquals(a, RenderLimitRegistry.strictest(a, a));
        assertEquals(both, RenderLimitRegistry.strictest(a, b));
        assertEquals(both, RenderLimitRegistry.strictest(b, a));
    }

    private static Limits armor(Armor armor) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE, EndScene.NONE, armor);
    }

    @Test
    void reportsArmor() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertFalse(registry.armorAvailable());
        assertEquals(0, registry.armorPlayers());
        registry.reportArmor(true, 7);
        assertTrue(registry.armorAvailable());
        assertEquals(7, registry.armorPlayers());
    }

    @Test
    void cleanup() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertFalse(registry.propsAvailable());
        assertEquals(0, registry.propsHidden());
        assertEquals(0, registry.endSceneHidden());
        var first = registry.apply(cleanup(1, true, true));
        var second = registry.apply(cleanup(2, false, false));
        assertEquals(new Props(Set.of(1, 2), Set.of("w1", "w2"), Set.of("h1", "h2"), Set.of("A1", "A2"), true),
                registry.current().props());
        assertEquals(new EndScene(true, false, Set.of(1, 2), Set.of("t1", "t2")), registry.current().endScene());
        second.close();
        assertEquals(cleanup(1, true, true), registry.current());
        first.close();
        assertEquals(Limits.NONE, registry.current());
        registry.reportProps(true, 5, 6);
        assertTrue(registry.propsAvailable());
        assertEquals(5, registry.propsHidden());
        assertEquals(6, registry.endSceneHidden());
    }

    @Test
    void itemDisplaysMerge() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var one = shown(new ItemDisplays(Set.of("a"), Set.of("b"), 2));
        var first = registry.apply(one);
        var second = registry.apply(shown(new ItemDisplays(Set.of(), Set.of("c"), 4)));
        assertEquals(new ItemDisplays(Set.of("A"), Set.of("B", "C"), 4), registry.current().props().displays());
        second.close();
        assertEquals(one, registry.current());
        first.close();
        assertEquals(Limits.NONE, registry.current());
    }

    private static Limits shown(ItemDisplays displays) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE,
                new Props(Set.of(), Set.of(), Set.of(), Set.of(), false, displays), EndScene.NONE);
    }

    private static Limits cleanup(int id, boolean hide, boolean players) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE,
                new Props(Set.of(id), Set.of("w" + id), Set.of("h" + id), Set.of("a" + id), id == 2),
                new EndScene(hide, players, Set.of(id), Set.of("t" + id)));
    }

    @Test
    void treeDebris() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertEquals(TreeDebris.NONE, registry.current().treeDebris());
        assertFalse(registry.treeDebrisAvailable());
        assertEquals(0, registry.treeDebrisHidden());
        var first = registry.apply(trees(new TreeDebris(true, false, Set.of("a"))));
        var second = registry.apply(trees(new TreeDebris(false, true, Set.of("b"))));
        assertEquals(new TreeDebris(true, true, Set.of("a", "b")), registry.current().treeDebris());
        first.close();
        assertEquals(new TreeDebris(false, true, Set.of("b")), registry.current().treeDebris());
        second.close();
        assertEquals(Limits.NONE, registry.current());
        registry.reportTreeDebris(true, 42);
        assertTrue(registry.treeDebrisAvailable());
        assertEquals(42, registry.treeDebrisHidden());
        assertEquals(0, registry.axeTrailHidden());
        registry.reportTreeDebris(true, 43, 7);
        assertEquals(43, registry.treeDebrisHidden());
        assertEquals(7, registry.axeTrailHidden());

        var a = new TreeDebris(true, false, Set.of("a"), true, false, Set.of("axe"));
        var b = new TreeDebris(false, true, Set.of("b"), false, true, Set.of("other"));
        var both = new TreeDebris(true, true, Set.of("a", "b"), true, true, Set.of("axe", "other"));
        var left = registry.apply(trees(a));
        var right = registry.apply(trees(TreeDebris.NONE));
        assertEquals(a, registry.current().treeDebris());
        right.set(trees(b));
        assertEquals(both, registry.current().treeDebris());
        left.set(trees(TreeDebris.NONE));
        assertEquals(b, registry.current().treeDebris());
        left.set(trees(b));
        right.set(trees(a));
        assertEquals(both, registry.current().treeDebris());
        left.close();
        right.close();
    }

    private static Limits trees(TreeDebris rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, rule);
    }

    private static Limits lava(Lava lava) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE, Fire.NONE, StatusIcons.NONE, lava);
    }

    @Test
    void mergesLavaInHandleOrder() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertEquals(Lava.NONE, registry.current().lava());
        var a = lava(new Lava(false, 80, "red", true));
        var b = lava(new Lava(true, 30, "blue", false));
        var first = registry.apply(a);
        var second = registry.apply(b);
        assertEquals(new Lava(true, 30, "red", true), registry.current().lava());
        first.close();
        assertEquals(b, registry.current());
        second.close();
        assertEquals(Limits.NONE, registry.current());
        assertEquals(new Lava(true, 30, "blue", true), RenderLimitRegistry.strictest(b, a).lava());
    }

    private static Limits icons(StatusIcons rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE, Fire.NONE, rule);
    }

    @Test
    void mergesActiveIconRulesInEitherOrder() {
        var a = icons(new StatusIcons(30, true, Set.of("speed"), Set.of("haste"), false));
        var inactive = icons(new StatusIcons(0, false, Set.of(), Set.of("speed"), true));
        assertEquals(a, RenderLimitRegistry.strictest(a, inactive));
        assertEquals(a, RenderLimitRegistry.strictest(inactive, a));
        for (int seconds : List.of(0, 15)) {
            var b = icons(new StatusIcons(seconds, false, Set.of("jump"), Set.of("speed"), true));
            var expected = icons(new StatusIcons(seconds == 0 ? 30 : 15, true,
                    Set.of("speed", "jump"), Set.of("haste", "speed"), true));
            assertEquals(expected, RenderLimitRegistry.strictest(a, b));
            assertEquals(expected, RenderLimitRegistry.strictest(b, a));
        }
    }

    @Test
    void reportsIconsIndependently() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var stats = registry.stats();
        registry.reportStatusIcons(true, 2, 3);
        assertTrue(registry.statusIconsAvailable());
        assertEquals(2, registry.statusIconsShown());
        assertEquals(3, registry.statusIconsHidden());
        assertEquals(stats, registry.stats());
    }

    private static Limits fire(Fire rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE, rule);
    }

    @Test
    void combinesFireAdjustmentsIndependently() {
        var a = fire(new Fire(true, 10, 20));
        var b = fire(new Fire(false, 80, 90));
        var expected = new Fire(true, 80, 20);
        assertEquals(expected, RenderLimitRegistry.strictest(a, b).fire());
        assertEquals(expected, RenderLimitRegistry.strictest(b, a).fire());
    }

    @Test
    void olderReportsClearFireState() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var stats = registry.stats();
        registry.report(stats, false, true, true);
        assertTrue(registry.fireAvailable());
        assertTrue(registry.burning());
        assertFalse(registry.stats().available());
        registry.report(stats, true);
        assertTrue(registry.flashAvailable());
        assertFalse(registry.fireAvailable());
        assertFalse(registry.burning());
        registry.report(stats, false, true, true);
        registry.report(stats);
        assertFalse(registry.fireAvailable());
        assertFalse(registry.burning());
    }

    private static Limits clutter(Clutter rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, rule);
    }

    @Test
    void combinesEachClutterFlagIndependently() {
        var a = clutter(new Clutter(true, false, true, false));
        var b = clutter(new Clutter(false, true, false, true));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(b, RenderLimitRegistry.strictest(Limits.NONE, b));
        assertEquals(new Clutter(true, true, true, true), RenderLimitRegistry.strictest(a, b).clutter());
        assertEquals(a, RenderLimitRegistry.strictest(a, a));
    }

    private static Limits deaths(Dying rule) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, rule);
    }

    @Test
    void combinesDeathFlagsAndProtectsBothExceptionLists() {
        var a = deaths(new Dying(true, false, false, Set.of(1, 2)));
        var b = deaths(new Dying(false, true, true, Set.of(2, 3)));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(b, RenderLimitRegistry.strictest(Limits.NONE, b));
        assertEquals(new Dying(true, true, true, Set.of(1, 2, 3)), RenderLimitRegistry.strictest(a, b).dying());
    }

    @Test
    void independentHandlesRestoreEachOther() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var a = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, true,
                new FishingFocus(Set.of("a"), 6, Set.of("x"), 750));
        var b = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true, true, false,
                FishingFocus.NONE);
        var first = registry.apply(a);
        var second = registry.apply(b);
        assertTrue(registry.current().hideOtherBobbers());
        assertTrue(registry.current().hideChum());
        assertEquals(a.fishingFocus(), registry.current().fishingFocus());
        second.set(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true, true, false,
                new FishingFocus(Set.of("b"), 4, Set.of("y"), 500)));
        assertEquals(new FishingFocus(Set.of("a", "b"), 4, Set.of("x", "y"), 750), registry.current().fishingFocus());
        second.close();
        assertEquals(a, registry.current());
        first.close();
        assertTrue(registry.current().none());
    }

    @Test
    void legacyLimitsLeaveFishingAlone() {
        for (var limits : List.of(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true))) {
            assertFalse(limits.hideOtherBobbers());
            assertFalse(limits.hideChum());
            assertEquals(FishingFocus.NONE, limits.fishingFocus());
        }
        assertTrue(Limits.NONE.none());
    }

    @Test
    void readsAreRightAfterEveryChangeAndMergeOnce() throws Exception {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        var clouds = sky(new Sky(true, 100));
        var fog = sky(new Sky(false, 40));
        var first = registry.apply(clouds);
        assertEquals(1, registry.version(), "the version alone is a read too");
        var second = registry.apply(fog);
        assertEquals(new Sky(true, 40), registry.current().sky());
        assertEquals(2, registry.version());
        var merged = registry.current();
        assertTrue(merged == registry.current(), "nothing changed, nothing merged");

        second.set(Limits.NONE);
        assertEquals(clouds, registry.current());
        second.set(fog);
        second.set(Limits.NONE);
        assertEquals(3, registry.version(), "back to what was read last");
        first.close();
        first.set(fog);
        assertTrue(registry.current().none(), "a closed rule stays out");
        assertEquals(4, registry.version());

        second.set(fog);
        var elsewhere = new java.util.concurrent.atomic.AtomicReference<Limits>();
        var reader = new Thread(() -> elsewhere.set(registry.current()));
        reader.start();
        reader.join();
        assertTrue(elsewhere.get().none(), "another thread never merges");
        assertEquals(fog, registry.current(), "and does not take the change from the client thread");
        assertEquals(5, registry.version());
    }

    private static RenderLimitRegistry registry() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        return new RenderLimitRegistry(thread);
    }

    /** Whether the third point of a straight dust line at this distance is hidden. */
    private static boolean thinned(RenderLimitRegistry registry, boolean flay, double distance) {
        boolean hidden = false;
        for (int i = 0; i < 3; i++) {
            hidden = registry.whipDust().hide(0, 1, 1, 1, flay ? 1 : 59 / 255.0, flay ? 0 : 13 / 255.0, flay ? 0 : 8 / 255.0,
                    i, 0, 0, distance * distance, i);
        }
        return hidden;
    }

    @Test
    void theWidestWhipRangeCountsAndClosingTwiceLeavesTheOtherFeature() {
        var registry = registry();
        assertNull(registry.whipDust());
        var one = registry.hideWhipTrails(new WhipTrails(4, 0));
        var same = registry.hideWhipTrails(new WhipTrails(4, 0));
        assertFalse(thinned(registry, false, 1));
        var other = registry.hideWhipTrails(new WhipTrails(2, 3));
        assertTrue(thinned(registry, true, 4) && thinned(registry, false, 3));
        assertFalse(thinned(registry, true, 4.1) || thinned(registry, false, 3.1));
        one.close();
        one.close();
        assertTrue(thinned(registry, true, 4), "the second feature asked for the same");
        same.close();
        assertTrue(thinned(registry, true, 2));
        assertFalse(thinned(registry, true, 4));
        other.close();
        assertNull(registry.whipDust());
    }

    @Test
    void equalRulesOfTwoFeaturesEndOneByOne() {
        var registry = registry();
        var rule = new Unridden(Set.of("minecraft:minecart"), 5);
        var one = registry.hideUnridden(rule);
        var two = registry.hideUnridden(rule);
        one.close();
        one.close();
        assertEquals(List.of(rule), registry.unridden());
        two.close();
        assertTrue(registry.unridden().isEmpty());

        var first = registry.skipUnseenWork();
        var second = registry.skipUnseenWork();
        first.close();
        first.close();
        assertTrue(registry.skipsUnseenWork());
        second.close();
        assertFalse(registry.skipsUnseenWork());
    }

    @Test
    void frostStaysHiddenUntilTheLastOneEnds() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new RenderLimitRegistry(thread);
        assertFalse(registry.frostHidden());
        var first = registry.hideFrost();
        var second = registry.hideFrost();
        first.close();
        first.close();
        assertTrue(registry.frostHidden());
        second.close();
        assertFalse(registry.frostHidden());
    }
}
