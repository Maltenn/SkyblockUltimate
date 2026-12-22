package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.BlockLookRegistry;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.LoggerFactory;

public final class BlockLookHook {
    public interface Applied {}

    private static volatile Map<BlockState, BlockState> replacements;
    private static Map<String, String> previous = Map.of();
    private static boolean failed;

    private BlockLookHook() {}

    /** Also called from section workers. Only the immutable snapshot crosses threads. */
    public static BlockState modelState(BlockState state) {
        var snapshot = replacements;
        return snapshot == null ? state : snapshot.getOrDefault(state, state);
    }

    public static boolean available() {
        return !failed && Applied.class.isAssignableFrom(BlockStateModelSet.class);
    }

    public static void tick(BlockLookRegistry registry, boolean onSkyblock) {
        if (failed) return;
        try {
            boolean working = available();
            registry.report(working);
            Map<String, String> rules = working && onSkyblock ? registry.current() : Map.of();
            if (previous == rules || previous.equals(rules)) return;
            previous = rules;
            var next = new IdentityHashMap<BlockState, BlockState>();
            rules.forEach((from, to) -> {
                BlockState source = carpet(from);
                BlockState target = carpet(to);
                if (source != null && target != null && source != target) next.put(source, target);
            });
            if (!Objects.equals(next.isEmpty() ? null : next, replacements)) {
                replacements = next.isEmpty() ? null : Collections.unmodifiableMap(next);
                RenderLimitHook.requestRebuild();
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            if (replacements != null) {
                replacements = null;
                RenderLimitHook.requestRebuild();
            }
            registry.report(false);
            LoggerFactory.getLogger("skyblockultimate").error("Block looks failed, restoring vanilla carpets", error);
        }
    }

    private static BlockState carpet(String name) {
        Identifier id = Identifier.tryParse(name);
        if (id == null) return null;
        var block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        return block instanceof WoolCarpetBlock ? block.defaultBlockState() : null;
    }
}
