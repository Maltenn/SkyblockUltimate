package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RecipeBookComponent.class)
abstract class RecipeBookVisibleMixin implements InventoryPartsHook.BookAccess {
    @Shadow @Final protected RecipeBookMenu menu;
    @Shadow private EditBox searchBox;
    @Unique private InventoryPartsHook.Snapshot sbu$parts;

    @Override
    public boolean sbu$typing() {
        return ((AbstractWidget) (Object) this).isVisible() && searchBox != null && searchBox.isFocused();
    }

    @Override
    public void sbu$snapshot(InventoryPartsHook.Snapshot snapshot) {
        sbu$parts = snapshot;
    }

    @Override
    public InventoryPartsHook.Snapshot sbu$snapshot() {
        return sbu$parts;
    }

    @Inject(method = "isVisibleAccordingToBookData", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$bookPreference(CallbackInfoReturnable<Boolean> cir) {
        if (InventoryPartsHook.hide(sbu$parts, menu)) cir.setReturnValue(false);
    }
}
