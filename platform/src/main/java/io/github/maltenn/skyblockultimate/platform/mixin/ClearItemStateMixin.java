package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.ClearItems;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** An item on the screen remembers how solid it was asked to be: it is drawn at the end of the frame. */
@Mixin(GuiItemRenderState.class)
abstract class ClearItemStateMixin implements ClearItems.State {
    @Unique
    private float sbu$opacity = ClearItems.now();

    @Override
    public float sbu$opacity() {
        return sbu$opacity;
    }
}
