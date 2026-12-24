package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Far terrain: only listens to the chunk store. What it hands out stays the server's. */
@Mixin(ClientChunkCache.class)
abstract class FarChunksMixin implements FarTerrainHook.Applied, FarTerrainHook.Window {
    @Shadow @Final private ClientLevel level;
    @Unique private int sbu$centerX;
    @Unique private int sbu$centerZ;
    @Unique private int sbu$radius;

    @Shadow
    private static int calculateStorageRange(int viewRange) {
        throw new AssertionError();
    }

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void sbu$firstWindow(ClientLevel level, int viewRange, CallbackInfo ci) {
        sbu$radius = calculateStorageRange(viewRange);
    }

    @Inject(method = "updateViewCenter", at = @At("HEAD"), require = 1)
    private void sbu$windowMoves(int x, int z, CallbackInfo ci) {
        FarTerrainHook.window(level, x, z, sbu$radius);
        sbu$centerX = x;
        sbu$centerZ = z;
    }

    @Inject(method = "updateViewRadius", at = @At("HEAD"), require = 1)
    private void sbu$windowResizes(int viewRange, CallbackInfo ci) {
        int radius = calculateStorageRange(viewRange);
        if (radius == sbu$radius) return;
        FarTerrainHook.window(level, sbu$centerX, sbu$centerZ, radius);
        sbu$radius = radius;
    }

    @Inject(method = "replaceWithPacketData", at = @At("RETURN"), require = 1)
    private void sbu$arrived(int x, int z, ClientboundLevelChunkPacketData data, CallbackInfoReturnable<LevelChunk> cir) {
        FarTerrainHook.arrived(level, cir.getReturnValue());
    }

    @Override
    public int sbu$centerX() { return sbu$centerX; }

    @Override
    public int sbu$centerZ() { return sbu$centerZ; }

    @Override
    public int sbu$radius() { return sbu$radius; }
}
