package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.ArmorFade;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin implements RenderLimitHook.ArmorApplied {
    @WrapMethod(method = "renderArmorPiece", require = 0)
    private void sbuArmorPiece(PoseStack pose, SubmitNodeCollector nodes, ItemStack item, EquipmentSlot slot,
            int light, HumanoidRenderState state, Operation<Void> original) {
        if (!(state instanceof AvatarRenderState avatar) || !RenderLimitHook.skipArmor(avatar.id, slot)) {
            original.call(pose, nodes, item, slot, light, state);
            return;
        }
        int percent = RenderLimitHook.fadedArmor(avatar.id, slot);
        if (percent == 0) return;
        ArmorFade.begin(percent);
        try {
            original.call(pose, nodes, item, slot, light, state);
        } finally {
            ArmorFade.end();
        }
    }
}
