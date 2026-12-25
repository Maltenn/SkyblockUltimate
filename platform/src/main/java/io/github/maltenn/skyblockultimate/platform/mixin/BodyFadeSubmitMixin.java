package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class BodyFadeSubmitMixin implements BodyFadeHook.Submitted {
    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit"
                    + "(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
                    + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"), require = 0)
    private void sbu$fade(EntityRenderer<?, ?> renderer, EntityRenderState state, PoseStack poses,
                          SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> submit) {
        float opacity = BodyFadeHook.opacity(state);
        if (opacity >= 1) {
            submit.call(renderer, state, poses, collector, camera);
            return;
        }
        BodyFadeHook.begin(opacity);
        try {
            submit.call(renderer, state, poses, collector, camera);
        } finally {
            BodyFadeHook.end();
        }
    }
}
