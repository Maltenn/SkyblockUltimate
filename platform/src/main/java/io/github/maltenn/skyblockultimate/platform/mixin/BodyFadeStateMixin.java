package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
abstract class BodyFadeStateMixin implements BodyFadeHook.State {
    @Unique private float sbu$fade = 1f;

    @Override public float sbu$fade() { return sbu$fade; }
    @Override public void sbu$fade(float opacity) { sbu$fade = opacity; }
}
