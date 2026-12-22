package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import java.util.HashSet;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenderLimitsTest {
    @Test
    void itemDisplays() {
        assertFalse(RenderLimits.ItemDisplays.NONE.active());
        assertFalse(new RenderLimits.ItemDisplays(Set.of(), Set.of("a"), 0).active());
        var near = new RenderLimits.ItemDisplays(Set.of(), Set.of("a"), 2);
        assertTrue(near.active());
        assertEquals(Set.of("A"), near.near());
        assertTrue(new Props(Set.of(), Set.of(), Set.of(), Set.of(), false, near).active());
        assertThrows(IllegalArgumentException.class, () -> new RenderLimits.ItemDisplays(Set.of(), Set.of(), Double.NaN));
    }

    @Test
    void damageNumbersAloneActivateProps() {
        assertFalse(new Props(Set.of(), Set.of(), Set.of(), Set.of()).damageNumbers());
        assertTrue(new Props(Set.of(), Set.of(), Set.of(), Set.of(), true).active());
    }

    @Test
    void armorNeedsBothATargetAndAPiece() {
        assertFalse(Armor.NONE.active());
        assertFalse(new Armor(true, true, false, false, false, false, false, false).active());
        assertFalse(new Armor(false, false, true, true, true, true, true, false).active());
        assertTrue(new Armor(false, true, false, false, false, false, true, true).active());
        assertTrue(new Armor(true, false, true, false, false, false, false, true).active());
    }

    @Test
    void cleanup() {
        var props = new Props(Set.of(), Set.of(" AB "), Set.of("Cd"), Set.of("revive_stone", "Minecraft:Bone_Meal"));
        assertTrue(props.active());
        assertFalse(Props.NONE.active());
        assertEquals(Set.of("ab"), props.wornHeads());
        assertEquals(Set.of("cd"), props.heldHeads());
        assertEquals(Set.of("REVIVE_STONE", "minecraft:bone_meal"), props.groundItems());
        assertThrows(IllegalArgumentException.class, () -> new Props(Set.of(), Set.of(" "), Set.of(), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new EndScene(true, true, Set.of(), Set.of("")));
        assertEquals(Set.of("minecraft:guardian"), new EndScene(true, true, Set.of(), Set.of("Guardian")).keepTypes());
        var old = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE);
        assertEquals(Props.NONE, old.props());
        assertEquals(EndScene.NONE, old.endScene());
    }

    @Test
    void treeDebris() {
        var blocks = new HashSet<>(Set.of(" Oak_LEAVES ", "custom:LOG"));
        var rule = new TreeDebris(true, false, blocks);
        assertFalse(rule.ghosts());
        assertFalse(rule.trail());
        assertTrue(rule.axes().isEmpty());
        var ghost = new TreeDebris(false, false, Set.of(), true, false, Set.of(" axe "));
        assertEquals(Set.of("AXE"), ghost.axes());
        assertTrue(ghost.active());
        assertTrue(new TreeDebris(false, false, Set.of(), false, true, Set.of("axe")).active());
        assertFalse(new TreeDebris(false, false, blocks, true, true, Set.of()).active());
        assertThrows(IllegalArgumentException.class,
                () -> new TreeDebris(false, false, blocks, false, true, Set.of(" ")));
        blocks.clear();
        assertEquals(Set.of("minecraft:oak_leaves", "custom:log"), rule.blocks());
        assertThrows(UnsupportedOperationException.class, () -> rule.blocks().clear());
        assertThrows(IllegalArgumentException.class, () -> new TreeDebris(true, true, Set.of(" ")));
        assertFalse(new TreeDebris(true, true, Set.of()).active());
        assertEquals(TreeDebris.NONE, new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE).treeDebris());
    }

    @Test
    void validatesLavaAndDefaultsOldRequestsToVanilla() {
        assertEquals(Lava.NONE, new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE,
                OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE, Fire.NONE, StatusIcons.NONE).lava());
        assertFalse(Lava.NONE.active());
        assertTrue(new Lava(false, 10, "", true).active());
        assertThrows(IllegalArgumentException.class, () -> new Lava(true, 9, "red", false));
        assertThrows(IllegalArgumentException.class, () -> new Lava(true, 101, "water", false));
        assertThrows(IllegalArgumentException.class, () -> new Lava(true, 50, "", false));
        assertThrows(IllegalArgumentException.class, () -> new Lava(false, 50, "green", false));
    }

    @Test
    void statusIconRulesNormalizeIdsAndRequireSomethingToHide() {
        assertFalse(StatusIcons.NONE.active());
        assertFalse(new StatusIcons(0, true, Set.of(), Set.of("speed"), true).active());
        assertTrue(new StatusIcons(1, false, Set.of(), Set.of(), false).active());
        var rule = new StatusIcons(0, false, Set.of(" SPEED "), Set.of(" Mod:Jump "), false);
        assertTrue(rule.active());
        assertEquals(Set.of("minecraft:speed"), rule.hide());
        assertEquals(Set.of("mod:jump"), rule.keep());
        assertThrows(IllegalArgumentException.class, () -> new StatusIcons(-1, false, Set.of(), Set.of(), false));
        assertThrows(IllegalArgumentException.class, () -> new StatusIcons(0, false, Set.of(" "), Set.of(), false));
    }

    @Test
    void firePercentagesIncludeBothEndpoints() {
        assertFalse(Fire.NONE.active());
        assertTrue(new Fire(false, 100, 100).active());
        assertTrue(new Fire(false, 0, 0).active());
        assertTrue(new Fire(true, 0, 100).active());
        for (int invalid : List.of(-1, 101)) {
            assertThrows(IllegalArgumentException.class, () -> new Fire(false, invalid, 50));
            assertThrows(IllegalArgumentException.class, () -> new Fire(false, 50, invalid));
        }
    }

    @Test
    void oldConstructorsLeaveDeathsAndClutterAlone() {
        for (Limits limits : List.of(
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE,
                        Distances.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, FishingFocus.NONE, OtherHooks.NONE,
                        Distances.NONE, ParticleRules.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE, StatusIcons.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE),
                new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                        FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE,
                        Clutter.NONE, Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE, EndScene.NONE))) {
            assertEquals(Armor.NONE, limits.armor());
            assertEquals(StatusIcons.NONE, limits.statusIcons());
            assertEquals(Fire.NONE, limits.fire());
            assertEquals(Clutter.NONE, limits.clutter());
            assertEquals(Dying.NONE, limits.dying());
        }
        assertTrue(Limits.NONE.none());
        assertFalse(Clutter.NONE.active());
        assertEquals(0, new RenderLimits.Stats(0, 0, 0, 0, 0, 0, false, 0, 0, 0, false, 5).clutterHidden());
        assertEquals(0, new RenderLimits.Stats(0, 0, 0, 0, 0, 0, false, 0, 0, 0, false).dyingHidden());
    }

    @Test
    void copiesExceptionsAndOnlyBodyOrTagFlagsActivate() {
        var ids = new HashSet<>(Set.of(5));
        var rule = new Dying(false, false, true, ids);
        ids.clear();
        assertEquals(Set.of(5), rule.keepIds());
        assertFalse(rule.active());
        assertTrue(new Dying(true, false, false, ids).active());
        assertTrue(new Dying(false, true, false, ids).active());
    }
}
