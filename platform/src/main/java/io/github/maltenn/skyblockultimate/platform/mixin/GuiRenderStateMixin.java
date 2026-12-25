package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.QuadBatch;
import io.github.maltenn.skyblockultimate.platform.ui.TextCopies;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets {@link QuadBatch} hand over its rectangles before anything else joins the frame, the
 * layer changes or the game reads the frame. {@code QuadBatch} tries every hook once and does not batch when one is missing.
 */
@Mixin(GuiRenderState.class)
abstract class GuiRenderStateMixin {
    @Inject(method = {"addGuiElement", "addText", "addItem", "addPicturesInPictureState", "nextStratum", "up",
            "blurBeforeThisStratum", "forEachItem", "forEachText", "forEachElement", "forEachPictureInPicture", "reset"}, at = @At("HEAD"), require = 0)
    private void sbu$beforeOther(CallbackInfo info) {
        QuadBatch.beforeOther();
    }

    @ModifyVariable(method = "addText", at = @At("HEAD"), argsOnly = true, require = 0)
    private GuiTextRenderState sbu$copy(GuiTextRenderState text) {
        TextCopies.joins(text);
        return text;
    }
}
