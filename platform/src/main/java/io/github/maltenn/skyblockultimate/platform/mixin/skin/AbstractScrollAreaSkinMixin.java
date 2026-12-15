package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scroll bars: a thin thumb only (section 6.2). The game's hit strip and dragging are unchanged. */
@Mixin(AbstractScrollArea.class)
abstract class AbstractScrollAreaSkinMixin {
    @Shadow
    private boolean scrolling;

    @Shadow
    protected abstract int scrollBarX();

    @Shadow
    public abstract int scrollBarY();

    @Shadow
    protected abstract int scrollerHeight();

    @Shadow
    protected abstract boolean scrollable();

    @Shadow
    public abstract int scrollbarWidth();

    @Shadow
    protected abstract boolean isOverScrollbar(double x, double y);

    @Inject(method = "extractScrollbar", at = @At("HEAD"), cancellable = true)
    private void sbu$scrollbar(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractWidget self = (AbstractWidget) (Object) this;
        if (VanillaSkin.scrollbar(self.getX(), self.getY(), self.getWidth(), self.getHeight(), scrollBarX(),
                scrollbarWidth(), scrollBarY(), scrollerHeight(), scrollable(),
                isOverScrollbar(graphics.mouseX(), graphics.mouseY()), scrolling, graphics)) {
            ci.cancel();
        }
    }
}
