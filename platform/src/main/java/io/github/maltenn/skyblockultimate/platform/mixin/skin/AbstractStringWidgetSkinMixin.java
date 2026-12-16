package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Plain text labels (screen titles and one-line labels) in Space Grotesk. Multi-line text stays the game's. */
@Mixin(AbstractStringWidget.class)
abstract class AbstractStringWidgetSkinMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void sbu$draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Object self = this;
        if (self.getClass() == StringWidget.class && VanillaSkin.string((AbstractWidget) self, graphics)) {
            ci.cancel();
        }
    }
}
