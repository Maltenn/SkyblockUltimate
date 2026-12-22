package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.DungeonTags;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.CleanupPlan.Options;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CleanupPlanTest {
    private static final Options ALL = new Options(true, true, true, true, true, true, true);
    private static final Vec3 ORIGIN = new Vec3(0, 0, 0);
    private final CleanupPlan plan = new CleanupPlan();

    private static HeadStand head(int id, double x, double y, double z) {
        return new HeadStand(id, Optional.empty(), "hash", new Vec3(x, y, z), OptionalLong.empty());
    }

    private Limits sample(Options options, Vec3 position) {
        return plan.sample("dungeon", options,
                List.of(new NameTag(1, "Revive Stone", ORIGIN), new NameTag(2, "DEFENSE +10", ORIGIN)),
                List.of(), List.of(new BlockSeen(CleanupPlan.SKULL, position, BlockSeen.Holder.WORN,
                        OptionalInt.of(3))), EndScene.NONE);
    }

    @Test
    void onlyLiveDungeonAndFiveTicksStill() {
        assertEquals(Set.of(1, 2), sample(ALL, ORIGIN).props().ids());
        assertEquals(Set.of(1, 2, 3), sample(ALL, ORIGIN).props().ids());
        assertEquals(Set.of(1, 2), sample(ALL, ORIGIN.add(0, 0.01, 0)).props().ids());
        for (String island : List.of("dungeon_hub", "hub", "")) {
            assertEquals(Limits.NONE, plan.sample(island, ALL, List.of(), List.of(), List.of(),
                    new EndScene(true, false, Set.of(), Set.of())));
            assertEquals(Set.of(1, 2), sample(ALL, ORIGIN).props().ids());
        }
    }

    @Test
    void pairOnlyBelowAndWithinHorizontalRadius() {
        for (HeadStand stand : List.of(head(5, .5, -2.5, 0), head(6, 0, 0, 0), head(7, .4, -1, .4),
                head(8, 0, .01, 0), head(9, 0, -2.51, 0))) {
            var result = plan.sample("dungeon", ALL, List.of(new NameTag(1, "Blessing of Power V", ORIGIN)),
                    List.of(stand), List.of(), EndScene.NONE);
            assertEquals(stand.id() <= 6 ? Set.of(1, stand.id()) : Set.of(1), result.props().ids());
        }
    }

    @Test
    void switchesAreIndependent() {
        for (int off = -1; off < 7; off++) {
            var options = new Options(off != 0, off != 1, off != 2, off != 3, off != 4, off != 5, off != 6);
            sample(options, ORIGIN);
            var result = sample(options, ORIGIN);
            var props = result.props();
            assertEquals(options.props(), props.ids().contains(1));
            assertEquals(options.healer(), props.ids().contains(2));
            assertEquals(options.skulls(), props.ids().contains(3));
            assertEquals(options.props(), props.groundItems().contains("JOURNAL_ENTRY"));
            assertEquals(options.props(), props.groundItems().contains("REVIVE_STONE"));
            assertEquals(options.archer(), props.groundItems().contains("minecraft:bone_meal"));
            assertEquals(options.healer(), props.heldHeads().contains(CleanupPlan.FAIRY));
            assertEquals(options.soulweaver(), props.wornHeads().contains(CleanupPlan.SOUL));
            assertEquals(options.tentacle(), props.wornHeads().contains(CleanupPlan.TENTACLE));
            assertEquals(options.explosions() ? Map.of("minecraft:explosion", 0, "minecraft:explosion_emitter", 0)
                    : Map.of(), result.particles().percent());
        }
    }

    @Test
    void examplesAndGlyphTails() {
        var reader = new CleanupPatterns();
        reader.begin();
        for (var pattern : List.of(DungeonTags.SUPERBOOM, DungeonTags.BLESSING, DungeonTags.STONE,
                DungeonTags.FLESH, DungeonTags.ORB)) {
            assertTrue(pattern.key().value().startsWith("tag.dungeon.cleanup."));
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                assertEquals(pattern == DungeonTags.ORB ? CleanupPatterns.Kind.ORB : CleanupPatterns.Kind.PROP,
                        reader.read(example));
            }
        }
        assertEquals(CleanupPatterns.Kind.ORB, reader.read("ABILITY DAMAGE +1,000\uE010"));
        assertEquals(CleanupPatterns.Kind.PROP, reader.read("Superboom TNT x2"));
        assertFalse(DungeonTags.FLESH.compiled().matcher("Premium Flesh x2").matches());
        assertFalse(DungeonTags.STONE.compiled().matcher("Found Revive Stone").matches());
    }
}
