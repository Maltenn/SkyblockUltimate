package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The title screen (section 9.1): our backdrop over the panorama (scrim, aurora, grain, footer
 * fade), the splash text hidden unless switched on, and the version line replaced by our footer.
 */
@Mixin(TitleScreen.class)
abstract class TitleScreenSkinMixin {
    @Inject(method = "extractRenderState", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER)})
    private void sbu$backdrop(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        VanillaMenus.titleBackdrop((Screen) (Object) this, graphics);
    }

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"), require = 0)
    private boolean sbu$logo(LogoRenderer logo, GuiGraphicsExtractor graphics, int width, float alpha) {
        return !VanillaMenus.hideLogo((Screen) (Object) this);
    }

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
    private boolean sbu$splash(SplashRenderer splash, GuiGraphicsExtractor graphics, int width, Font font, float alpha) {
        return !VanillaMenus.hideSplash((Screen) (Object) this);
    }

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
    private boolean sbu$version(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        return !VanillaMenus.replaceVersion((Screen) (Object) this);
    }
}
