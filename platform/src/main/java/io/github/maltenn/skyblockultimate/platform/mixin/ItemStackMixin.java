package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leave placement and drawing to vanilla in every item surface. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$visible(CallbackInfoReturnable<Boolean> cir) {
        if (ItemHooks.bar((ItemStack) (Object) this).isPresent()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getBarWidth", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$width(CallbackInfoReturnable<Integer> cir) {
        Optional<ItemBar> bar = ItemHooks.bar((ItemStack) (Object) this);
        if (bar.isPresent()) {
            cir.setReturnValue(Math.round(13 * bar.get().fill()));
        }
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$color(CallbackInfoReturnable<Integer> cir) {
        Optional<ItemBar> bar = ItemHooks.bar((ItemStack) (Object) this);
        if (bar.isPresent()) {
            cir.setReturnValue(bar.get().rgb());
        }
    }
}
