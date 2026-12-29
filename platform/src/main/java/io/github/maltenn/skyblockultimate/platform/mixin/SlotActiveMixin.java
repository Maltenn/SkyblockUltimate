package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game's own switch for a slot that is not there: no drawing, hover, click, hotbar key, tooltip or keyboard focus.
 * Used for the empty 2x2 crafting grid only ({@link InventoryPartsHook#hides}). Optional: without it the grid stays.
 */
@Mixin(Slot.class)
abstract class SlotActiveMixin implements InventoryPartsHook.SlotApplied {
    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$craftingGrid(CallbackInfoReturnable<Boolean> cir) {
        if (InventoryPartsHook.hides((Slot) (Object) this)) cir.setReturnValue(false);
    }
}
