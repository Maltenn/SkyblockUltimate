package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.maltenn.skyblockultimate.platform.item.ItemLookHook;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
abstract class ItemLookMixin implements ItemLookHook.Applied {
    @ModifyVariable(method = "updateForTopItem", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private ItemStack sbu$picture(ItemStack stack, @Local(argsOnly = true) ItemDisplayContext context) {
        return ItemLookHook.picture(stack, context);
    }
}
