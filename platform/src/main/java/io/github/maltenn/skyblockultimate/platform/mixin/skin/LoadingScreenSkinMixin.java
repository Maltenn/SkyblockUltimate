package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The bar while a world loads, in our colours. */
@Mixin(LevelLoadingScreen.class)
abstract class LoadingScreenSkinMixin {
    @Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true)
    private void sbu$bar(GuiGraphicsExtractor graphics, int left, int top, int width, int height, float progress,
            CallbackInfo ci) {
        if (VanillaSkin.loadingBar(left, top, width, progress, graphics)) {
            ci.cancel();
        }
    }
}
