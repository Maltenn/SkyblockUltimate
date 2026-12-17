package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle rules: a particle the limits filter out is still built, so {@code createParticle} returns
 * it as usual, but it is never added to the engine, so it never ticks or draws. Returning
 * {@code null} instead crashed the game: vanilla callers such as the firework starter use the
 * returned spark without a null check. If either hook does not apply, every particle is drawn as
 * usual.
 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin implements RenderLimitHook.Applied {
    /** Set while {@code createParticle} builds a particle the limits filter out; render thread only. */
    @Unique
    private boolean sbu$dropNext;

    @Inject(method = "createParticle", at = @At("HEAD"), require = 0)
    private void sbu$createParticle(ParticleOptions options, double x, double y, double z, double dx, double dy,
                                    double dz, CallbackInfoReturnable<Particle> cir) {
        WorldSignals.particle(options, x, y, z);
        sbu$dropNext = !RenderLimitHook.mayCreate(options, x, y, z);
    }

    @Inject(method = "createParticle", at = @At("RETURN"), require = 0)
    private void sbu$createdParticle(ParticleOptions options, double x, double y, double z, double dx, double dy,
                                     double dz, CallbackInfoReturnable<Particle> cir) {
        sbu$dropNext = false;
    }

    @Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true,
            require = 0)
    private void sbu$add(Particle particle, CallbackInfo ci) {
        if (sbu$dropNext) {
            sbu$dropNext = false;
            ci.cancel();
        }
    }
}
