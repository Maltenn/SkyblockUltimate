package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.InventoryColumnHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game's own switch for a slot that is not there: no drawing, hover, click, hotbar key, tooltip or keyboard focus.
 * Used for the empty 2x2 crafting grid ({@link InventoryPartsHook#hides}) and the empty off hand under the equipment
 * ({@link InventoryColumnHook#hides}) only. Optional: without it both stay.
 */
@Mixin(Slot.class)
abstract class SlotActiveMixin implements InventoryPartsHook.SlotApplied {
    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$craftingGrid(CallbackInfoReturnable<Boolean> cir) {
        Slot slot = (Slot) (Object) this;
        if (InventoryPartsHook.hides(slot) || InventoryColumnHook.hides(slot)) cir.setReturnValue(false);
    }
}
