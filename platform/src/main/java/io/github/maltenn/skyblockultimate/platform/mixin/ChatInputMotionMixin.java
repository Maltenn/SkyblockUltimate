package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the input widget, between the sheet and the suggestions. */
@Mixin(ChatScreen.class)
abstract class ChatInputMotionMixin {
    private static final String INPUT_DRAW = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState("
            + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V";
    @Unique private boolean sbu$initialized;
    @Unique private boolean sbu$shiftInput;

    @Inject(method = "init()V", at = @At("RETURN"), require = 0)
    private void sbu$open(CallbackInfo ci) {
        if (sbu$initialized) ChatMotionHook.reset();
        else ChatMotionHook.open();
        sbu$initialized = true;
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = INPUT_DRAW), require = 0)
    private void sbu$beforeInput(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        float dy = ChatMotionHook.input();
        sbu$shiftInput = dy > 0;
        if (sbu$shiftInput) {
            graphics.enableScissor(2, graphics.guiHeight() - 14, graphics.guiWidth() - 2, graphics.guiHeight() - 2);
            graphics.pose().pushMatrix().translate(0, dy);
        }
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = INPUT_DRAW,
            shift = At.Shift.AFTER), require = 0)
    private void sbu$afterInput(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (sbu$shiftInput) {
            graphics.pose().popMatrix();
            graphics.disableScissor();
            sbu$shiftInput = false;
        }
    }
}
