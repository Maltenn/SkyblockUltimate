package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LavaFogEnvironment.class)
abstract class LavaFogMixin implements RenderLimitHook.LavaFogApplied {
    @Inject(method = "setupFog", at = @At("RETURN"), require = 0)
    private void sbu$clearFog(FogData fog, Camera camera, ClientLevel level, float distance,
            DeltaTracker delta, CallbackInfo ci) {
        if (!RenderLimitHook.clearLavaFog()) return;
        // FogRenderer fills renderDistanceStart/End only after this callback in 26.4.
        fog.environmentalStart = distance - Math.clamp(distance * 0.1f, 4f, 64f);
        fog.environmentalEnd = distance;
    }
}
