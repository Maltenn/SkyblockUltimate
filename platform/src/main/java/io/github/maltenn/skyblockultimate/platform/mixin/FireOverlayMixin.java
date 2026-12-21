package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class FireOverlayMixin implements RenderLimitHook.FireApplied {
    @Unique
    private static final String SBU_SPRITE_QUAD = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;buildSpriteQuad("
            + "Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;"
            + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;FFFFFI)V";

    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbuSubmitFire(CallbackInfo ci) {
        if (!RenderLimitHook.mayBurn()) ci.cancel();
    }

    @ModifyArg(method = "buildFireQuad", at = @At(value = "INVOKE", target = SBU_SPRITE_QUAD), index = 4, require = 0)
    private static float sbuFireBottom(float y) {
        return RenderLimitHook.fireY(y);
    }

    @ModifyArg(method = "buildFireQuad", at = @At(value = "INVOKE", target = SBU_SPRITE_QUAD), index = 6, require = 0)
    private static float sbuFireTop(float y) {
        return RenderLimitHook.fireY(y);
    }

    @ModifyArg(method = "buildFireQuad", at = @At(value = "INVOKE", target = SBU_SPRITE_QUAD), index = 8, require = 0)
    private static int sbuFireTint(int argb) {
        return RenderLimitHook.fireColor(argb);
    }
}
