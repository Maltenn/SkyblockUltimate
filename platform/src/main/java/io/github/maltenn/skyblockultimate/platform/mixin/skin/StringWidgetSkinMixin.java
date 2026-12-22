package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractStringWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Text blocks measure and wrap with the font they are drawn in. */
@Mixin(AbstractStringWidget.class)
abstract class StringWidgetSkinMixin {
    @Shadow
    @Final
    @Mutable
    private Font font;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void sbu$font(CallbackInfo ci) {
        font = MenuSkin.fieldFont(font);
    }
}
