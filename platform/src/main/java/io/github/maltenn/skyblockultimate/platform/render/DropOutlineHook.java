package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.core.render.DropOutlineRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import org.slf4j.LoggerFactory;

public final class DropOutlineHook {
    public interface Changes {}

    private static final DropSight SIGHT = new DropSight();
    private static DropOutlineRegistry registry;
    private static DropOutlines.Rules rules;
    private static ClientLevel level;
    private static boolean collected;
    private static boolean finished;
    private static boolean failed;

    private DropOutlineHook() {}

    public static boolean available() {
        return !failed && collected && finished && Changes.class.isAssignableFrom(ClientLevel.class);
    }

    public static void tick(Minecraft client, DropOutlineRegistry service, boolean skyblock) {
        if (failed) return;
        registry = service;
        try {
            service.report(available());
            var next = skyblock && client.level instanceof Changes ? service.current() : null;
            var world = next == null || next.colors().isEmpty() ? null : client.level;
            if (world != level) {
                SIGHT.clear();
                DropSizeHook.releaseCache();
                level = world;
            }
            rules = world == null ? null : next;
            if (rules != null) SIGHT.tick();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void collect(ItemEntity item, EntityRenderState state) {
        collected = true;
        if (rules == null) return;
        try {
            if (!(state instanceof ItemEntityRenderState) || state.outlineColor != 0
                    || state.isInvisible || state.distanceToCameraSq > rules.range() * rules.range()) return;
            if (item.level() != level || item.isCurrentlyGlowing() || item.isRemoved()) return;
            int color = rules.outline(DropSizeHook.cachedRarity(item));
            if (color != 0) SIGHT.collect(item.getId(), state, color);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void finish(Camera camera) {
        finished = true;
        if (rules == null || SIGHT.empty()) return;
        try {
            SIGHT.finish(camera.position(), rules.range(), rules.maxItems(), DropOutlineHook::clear);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void changed(BlockPos pos) {
        if (rules == null) return;
        try {
            SIGHT.invalidate(pos);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static boolean clear(DropSight.Entry e) {
        return DropSight.clear(e.from, e.to, DropOutlineHook::air);
    }

    private static boolean air(BlockPos pos) {
        var chunk = level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4,
                net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
        return chunk != null && chunk.getBlockState(pos).isAir();
    }

    private static void fail(Throwable error) {
        failed = true;
        rules = null;
        level = null;
        SIGHT.clear();
        DropSizeHook.releaseCache();
        if (registry != null) registry.report(false);
        LoggerFactory.getLogger(DropOutlineHook.class).warn("Using vanilla drop outlines", error);
    }
}
