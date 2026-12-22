package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin implements RenderLimitHook.ArmorApplied {
    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbuArmorPiece(PoseStack pose, SubmitNodeCollector nodes, ItemStack item, EquipmentSlot slot,
            int light, HumanoidRenderState state, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar && RenderLimitHook.skipArmor(avatar.id, slot)) ci.cancel();
    }
}
