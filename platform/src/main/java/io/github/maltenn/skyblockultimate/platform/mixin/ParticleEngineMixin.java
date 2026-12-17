package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle rules: a particle the limits filter out is not created, the same result as when the game
 * has no provider for a type (callers already handle {@code null}). If this does not apply, every
 * particle is drawn as usual.
 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin implements RenderLimitHook.Applied {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void sbu$createParticle(ParticleOptions options, double x, double y, double z, double dx, double dy,
                                    double dz, CallbackInfoReturnable<Particle> cir) {
        WorldSignals.particle(options, x, y, z);
        if (!RenderLimitHook.mayCreate(options, x, y, z)) {
            cir.setReturnValue(null);
        }
    }
}
