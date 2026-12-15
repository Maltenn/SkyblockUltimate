package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lists (options, key binds, worlds, servers): the background band and the selected row. */
@Mixin(AbstractSelectionList.class)
abstract class AbstractSelectionListSkinMixin {
    @Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
    private void sbu$background(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractWidget self = (AbstractWidget) (Object) this;
        if (VanillaSkin.listBackground(self.getX(), self.getY(), self.getWidth(), self.getHeight(), graphics)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true)
    private void sbu$selection(GuiGraphicsExtractor graphics, @Coerce LayoutElement entry, int outlineColor,
            CallbackInfo ci) {
        if (VanillaSkin.selection(entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight(), outlineColor == -1,
                graphics)) {
            ci.cancel();
        }
    }
}
