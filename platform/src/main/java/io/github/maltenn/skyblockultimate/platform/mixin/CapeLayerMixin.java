package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CapeLayer.class)
abstract class CapeLayerMixin {
    @WrapWithCondition(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"), require = 0)
    private boolean sbuCapeOffset(PoseStack pose, float x, float y, float z,
            PoseStack stack, SubmitNodeCollector nodes, int light, AvatarRenderState avatar, float yaw, float pitch) {
        return !RenderLimitHook.skipArmor(avatar.id, EquipmentSlot.CHEST)
                || RenderLimitHook.fadedArmor(avatar.id, EquipmentSlot.CHEST) > 0;
    }
}
