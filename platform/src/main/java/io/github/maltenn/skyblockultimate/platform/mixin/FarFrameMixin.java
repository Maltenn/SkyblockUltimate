package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class FarFrameMixin implements FarTerrainHook.Applied {
    @Shadow private ClientLevel level;

    @Inject(method = "extract", at = @At("HEAD"), require = 1)
    private void sbu$farFrame(DeltaTracker delta, Camera camera, float partial, CallbackInfo ci) {
        FarTerrainHook.frame();
    }

    /** The renderer waits at the edge of what is loaded; remembered ground lets it go on. */
    @WrapOperation(method = "lambda$extract$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientChunkCache;hasChunk(II)Z"), require = 1)
    private boolean sbu$farExpected(ClientChunkCache chunks, int x, int z, Operation<Boolean> original) {
        return original.call(chunks, x, z) || FarTerrainHook.known(level, x, z);
    }
}
