package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import io.github.maltenn.skyblockultimate.core.render.SteadyBlockRegistry;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** The client publishes once per change. Chunk workers read only the published identity sets. */
public final class SteadyBlockHook {
    public interface Applied {}

    private record Snapshot(Set<Block> centered, Set<Block> steady) {}

    private static volatile Snapshot snapshot;
    private static Rule last;
    private static boolean failed;

    private SteadyBlockHook() {}

    public static Vec3 offset(BlockStateBase state, Vec3 original) {
        Snapshot current = snapshot;
        return current != null && current.centered.contains(state.getBlock()) ? Vec3.ZERO : original;
    }

    public static long seed(BlockStateBase state, long original) {
        Snapshot current = snapshot;
        return current != null && current.steady.contains(state.getBlock()) ? 0L : original;
    }

    public static void tick(SteadyBlockRegistry registry, boolean skyblock) {
        if (failed) return;
        try {
            Rule rule = skyblock ? registry.current() : Rule.NONE;
            if (rule.equals(last)) return;
            last = rule;
            boolean applied = Applied.class.isAssignableFrom(BlockStateBase.class);
            Snapshot next = applied && rule.active() ? resolve(rule) : null;
            if (!Objects.equals(next, snapshot)) {
                snapshot = next;
                if (next != null && !next.centered.isEmpty()) {
                    var state = next.centered.iterator().next().defaultBlockState();
                    if (!Vec3.ZERO.equals(state.getOffset(new BlockPos(1, 64, 1)))) {
                        throw new IllegalStateException("Tall flower offset hook missed");
                    }
                }
                RenderLimitHook.requestRebuild();
            }
            registry.report(applied);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            failed = true;
            snapshot = null;
            RenderLimitHook.requestRebuild();
            registry.report(false);
            LoggerFactory.getLogger("skyblockultimate").warn("Steady blocks unavailable: {}", e.toString());
        }
    }

    private static Snapshot resolve(Rule rule) {
        var centered = resolve(rule.centered(), true);
        var steady = resolve(rule.steady(), false);
        return centered.isEmpty() && steady.isEmpty() ? null : new Snapshot(centered, steady);
    }

    private static Set<Block> resolve(Set<String> ids, boolean center) {
        Set<Block> result = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String id : ids) {
            Identifier key = Identifier.tryParse(id);
            if (key == null) continue;
            Block block = BuiltInRegistries.BLOCK.getOptional(key).orElse(null);
            // Other shifted plants can use the offset for selection or even collision.
            if (block != null && (!center || block instanceof TallFlowerBlock)) result.add(block);
        }
        return Collections.unmodifiableSet(result);
    }
}
