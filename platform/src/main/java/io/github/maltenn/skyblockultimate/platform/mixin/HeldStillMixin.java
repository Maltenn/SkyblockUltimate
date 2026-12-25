package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.HeldStillHook;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Asked once per hand and tick: may the drawn item be replaced without lowering the hand? */
@Mixin(FirstPersonHandsAndItems.class)
abstract class HeldStillMixin {
    @ModifyReturnValue(method = "shouldInstantlyReplaceVisibleItem", at = @At("RETURN"), require = 0)
    private boolean sbu$still(boolean original, ItemStack drawn, ItemStack held, LocalPlayer player) {
        return HeldStillHook.replace(original, drawn, held);
    }
}
