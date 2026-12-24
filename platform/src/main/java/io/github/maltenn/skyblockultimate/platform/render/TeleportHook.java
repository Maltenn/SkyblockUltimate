package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.platform.world.RealChunks;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.core.render.CameraGlide;
import io.github.maltenn.skyblockultimate.core.render.CameraGlideRegistry;
import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client thread. An attempt authorizes at most one position packet, never a predicted destination. */
public final class TeleportHook {
    public interface Movable {
        void sbu$place(Vec3 position);
    }

    private static final CameraGlide GLIDE = new CameraGlide(System::nanoTime);
    private static CameraGlideRegistry registry;
    private static ItemBridge items;
    private static BooleanSupplier skyblock;
    private static boolean beforeSeen, afterSeen, beginSeen, endSeen, failed;
    private static LocalPlayer owner;
    private static ClientLevel world;
    private static long revision;
    private static ItemUsed attempt;
    private static int range;
    private static long usedAt;
    private static Vec3 origin;
    private static Vec3 restore;

    private TeleportHook() {}

    public static void install(CameraGlideRegistry service, ItemBridge bridge, BooleanSupplier active) {
        registry = service;
        items = bridge;
        skyblock = active;
        service.listen(TeleportHook::used);
    }

    public static boolean applied() {
        return !failed && beforeSeen && afterSeen && beginSeen && endSeen && WorldSignals.itemUseAvailable()
                && Movable.class.isAssignableFrom(Camera.class);
    }

    public static void tick() {
        try {
            registry.report(applied());
            if (owner != null && (!valid(Minecraft.getInstance()) || !GLIDE.active() && !recent())) reset();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail();
        }
    }

    private static boolean recent() {
        return attempt != null && System.nanoTime() - usedAt <= 350_000_000L;
    }

    private static boolean eligible(Minecraft client) {
        var player = client.player;
        return player != null && client.level == player.level() && player == client.getCameraEntity()
                && client.options.getCameraType().isFirstPerson() && player.isAlive() && !player.isPassenger()
                && !player.isSleeping() && !player.isSpectator() && skyblock.getAsBoolean();
    }

    private static boolean valid(Minecraft client) {
        return owner != null && owner == client.player && world == client.level
                && registry.revision() == revision && eligible(client) && applied();
    }

    private static void used(ItemUsed use, int blocks) {
        try {
            attempt = null;
            if (!applied() || blocks == 0) return;
            var client = Minecraft.getInstance();
            if (!eligible(client)) return;
            if (!valid(client)) reset();
            owner = client.player;
            world = client.level;
            revision = registry.revision();
            range = blocks;
            attempt = use;
            usedAt = System.nanoTime();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail();
        }
    }

    public static void before() {
        beforeSeen = true;
        if (failed || owner == null) return;
        try {
            if (!valid(Minecraft.getInstance()) || !recent()
                    || items.read(owner.getMainHandItem()).filter(item -> item.id().equals(attempt.item().id())).isEmpty()) {
                reset();
                return;
            }
            origin = owner.position();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail();
        }
    }

    public static void after() {
        afterSeen = true;
        if (failed || origin == null) return;
        try {
            Vec3 delta = owner.position().subtract(origin);
            var movement = new io.github.maltenn.skyblockultimate.api.world.Vec3(delta.x, delta.y, delta.z);
            if (!valid(Minecraft.getInstance()) || !CameraGlide.matches(movement, attempt.look(), range)) {
                reset();
                return;
            }
            origin = null;
            attempt = null;
            var start = GLIDE.jump(movement, registry.duration());
            // Check the entire segment even when the first frame would have passed a thin wall.
            Vec3 eye = owner.getEyePosition();
            if (!clear(eye.add(start.x(), start.y(), start.z()), eye)) GLIDE.cancel();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail();
        }
    }

    public static void beginScene() {
        beginSeen = true;
        if (failed || !GLIDE.active()) return;
        try {
            var client = Minecraft.getInstance();
            var camera = client.gameRenderer.mainCamera();
            if (!valid(client) || camera.isDetached() || camera.getCapturedFrustum() != null
                    || camera.isPanoramicMode() || camera.entity() != owner) {
                reset();
                return;
            }
            var offset = GLIDE.offset();
            if (offset == CameraGlide.ZERO) return;
            Vec3 eye = camera.position();
            Vec3 picture = eye.add(offset.x(), offset.y(), offset.z());
            if (!clear(picture, eye)) {
                GLIDE.cancel();
                return;
            }
            restore = eye;
            place(camera, picture);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            endScene();
            fail();
        }
    }

    private static boolean clear(Vec3 picture, Vec3 eye) {
        // Bound chained jumps too. Never query blocks in missing chunks.
        double distance = picture.distanceTo(eye);
        if (!(distance <= 65)) return false;
        var level = owner.level();
        int steps = Math.max(1, (int) Math.ceil(distance * 2));
        var cell = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            cell.set(picture.x + (eye.x - picture.x) * t, picture.y + (eye.y - picture.y) * t,
                    picture.z + (eye.z - picture.z) * t);
            if (!RealChunks.has(level.getChunkSource(), cell.getX() >> 4, cell.getZ() >> 4)
                    || level.getBlockState(cell).canOcclude()) return false;
        }
        return level.clip(new ClipContext(picture, eye, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS;
    }

    private static void place(Camera camera, Vec3 point) {
        ((Movable) camera).sbu$place(point);
        camera.getCullFrustum().prepare(point.x, point.y, point.z);
    }

    public static void endScene() {
        endSeen = true;
        if (restore == null) return;
        try {
            var renderer = Minecraft.getInstance().gameRenderer;
            // CameraRenderState shares the camera's mutable block position in 26.4.
            var state = renderer.gameRenderState().levelRenderState.cameraRenderState;
            try {
                state.blockPos = state.blockPos.immutable();
            } finally {
                place(renderer.mainCamera(), restore);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail();
        } finally {
            restore = null;
        }
    }

    private static void reset() {
        GLIDE.cancel();
        origin = null;
        attempt = null;
        owner = null;
        world = null;
    }

    private static void fail() {
        failed = true;
        reset();
    }
}
