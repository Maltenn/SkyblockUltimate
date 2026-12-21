package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item sounds: compares the item in hand before and after the game handled a slot click, so a click
 * that did nothing (or that our item guard stopped) stays silent. Reads only; optional.
 */
@Mixin(AbstractContainerScreen.class)
abstract class SlotSoundMixin {
    @Unique
    private ItemStack sbu$before = ItemStack.EMPTY;
    @Unique
    private boolean sbu$button;

    @Inject(method = "slotClicked", at = @At("HEAD"), require = 0)
    private void sbu$before(SlotWidget slot, int id, int mouse, ContainerInput input, CallbackInfo ci) {
        var screen = (AbstractContainerScreen<?>) (Object) this;
        sbu$before = screen.getMenu().getCarried().copy();
        sbu$button = slot != null && MenuSounds.isMenuButton(screen.getMenu(), slot.slot());
    }

    @Inject(method = "slotClicked", at = @At("RETURN"), require = 0)
    private void sbu$after(SlotWidget slot, int id, int mouse, ContainerInput input, CallbackInfo ci) {
        var screen = (AbstractContainerScreen<?>) (Object) this;
        MenuSounds.slot(sbu$before, screen.getMenu().getCarried(), sbu$button);
        sbu$before = ItemStack.EMPTY;
    }
}
