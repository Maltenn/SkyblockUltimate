package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.platform.render.ZoomHook;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity.SwingDescription;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HeldItemMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$zoomed(CallbackInfo info) {
        if (ZoomHook.hidesHand()) info.cancel();
    }

    // Slot 6 is the hand's draw progress. Vanilla already pushed a pose for this hand.
    @ModifyVariable(method = "submitArmWithItem", argsOnly = true, index = 6, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
                    shift = At.Shift.AFTER))
    private float sbu$held(float progress, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands,
                           float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                           float equip, PoseStack poses, SubmitNodeCollector nodes, int light) {
        return HeldItemHook.draw(player, hand, stack, poses, partial, progress);
    }

    // Only the value on the operand stack changes. Never write back to the avatar or player.
    @ModifyExpressionValue(method = "submitArmWithItem", require = 0, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;currentSwing:Lnet/minecraft/world/entity/LivingEntity$SwingDescription;"))
    private SwingDescription sbu$animation(SwingDescription original,
            @Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true) ItemStack stack) {
        return HeldItemHook.animation(original, hand, stack);
    }
}
