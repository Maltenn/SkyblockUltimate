package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The menu backdrop (blur stays the game's, the dark texture becomes our scrim) and list separators. */
@Mixin(Screen.class)
abstract class ScreenSkinMixin {
    @Shadow
    @Final
    @Mutable
    protected Font font;

    /** The game's screens measure and draw their text with our font. */
    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;)V",
            at = @At("RETURN"))
    private void sbu$font(CallbackInfo ci) {
        font = MenuSkin.screenFont((Screen) (Object) this, font);
    }

    @Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"),
            cancellable = true)
    private void sbu$backdrop(GuiGraphicsExtractor graphics, int x, int y, int width, int height, CallbackInfo ci) {
        if (VanillaSkin.backdrop((Screen) (Object) this, x, y, width, height, graphics)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractListSeparators(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIZ)V", at = @At("HEAD"),
            cancellable = true)
    private static void sbu$separators(GuiGraphicsExtractor graphics, int left, int top, int bottom, int width,
            int separatorHeight, boolean inWorld, CallbackInfo ci) {
        if (VanillaSkin.separators(left, top, bottom, width, graphics)) {
            ci.cancel();
        }
    }
}
