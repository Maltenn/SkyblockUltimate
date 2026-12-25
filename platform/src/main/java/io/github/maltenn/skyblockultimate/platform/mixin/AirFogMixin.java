package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.VeilHook;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Air only: blindness, darkness, water, lava and powder snow have their own fog and never come here. */
@Mixin(AtmosphericFogEnvironment.class)
abstract class AirFogMixin implements VeilHook.AirApplied {
    @Inject(method = "setupFog", at = @At("RETURN"), require = 0)
    private void sbu$clearAir(FogData fog, Camera camera, ClientLevel level, float distance,
            DeltaTracker delta, CallbackInfo ci) {
        VeilHook.clearAir(fog, distance);
    }
}
