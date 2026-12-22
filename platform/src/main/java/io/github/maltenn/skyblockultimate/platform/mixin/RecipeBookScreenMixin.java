package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractRecipeBookScreen.class)
abstract class RecipeBookScreenMixin implements InventoryPartsHook.ScreenAccess {
    @Shadow @Final private RecipeBookComponent<?> recipeBookComponent;

    @Override
    public RecipeBookComponent<?> sbu$book() {
        return recipeBookComponent;
    }

    @Inject(method = "init", at = @At("HEAD"), require = 0)
    private void sbu$inventorySnapshot(CallbackInfo ci) {
        InventoryPartsHook.begin(this);
    }

    @Inject(method = "initButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$inventoryButton(CallbackInfo ci) {
        if (InventoryPartsHook.omitButton(this)) ci.cancel();
    }
}
