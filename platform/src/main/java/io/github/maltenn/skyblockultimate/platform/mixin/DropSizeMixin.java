package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(ItemEntityRenderer.class)
abstract class DropSizeMixin implements DropSizeHook.Applied {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;"
            + "Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"), require = 0)
    private void sbu$extractSize(ItemEntity item, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
        DropSizeHook.extract(item, state);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;"
                    + "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;I"
                    + "Lnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;"
                    + "Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V"),
            locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
    private void sbu$scaleCluster(ItemEntityRenderState state, PoseStack poses, SubmitNodeCollector collector,
                                  CameraRenderState camera, CallbackInfo ci, AABB bounds) {
        DropSizeHook.apply(state, poses, bounds);
    }
}
