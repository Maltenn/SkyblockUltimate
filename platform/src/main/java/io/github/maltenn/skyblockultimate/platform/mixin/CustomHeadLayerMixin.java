package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CustomHeadLayer.class)
abstract class CustomHeadLayerMixin implements RenderLimitHook.HeadsApplied {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void sbuCustomHead(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
            float yaw, float pitch, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar && RenderLimitHook.skipHeads(avatar.id)) ci.cancel();
    }
}
