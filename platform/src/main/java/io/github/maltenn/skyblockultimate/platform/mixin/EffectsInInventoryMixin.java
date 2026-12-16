package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The effect boxes beside the inventory and the creative inventory are left out while potion
 * effects are hidden (round 5, {@link VanillaStyle#POTION_EFFECTS}); without them nothing hovers
 * there either. Optional: if it does not apply, the game draws the boxes.
 */
@Mixin(EffectsInInventory.class)
abstract class EffectsInInventoryMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$hide(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaStyle.effectsHidden()) {
            ci.cancel();
        }
    }

    @Inject(method = "canSeeEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$none(CallbackInfoReturnable<Boolean> cir) {
        if (VanillaStyle.effectsHidden()) {
            cir.setReturnValue(false);
        }
    }
}
