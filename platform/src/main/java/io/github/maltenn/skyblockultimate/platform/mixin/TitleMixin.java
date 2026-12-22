package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips a title whose words one of our cards already shows. Without the hook the title is drawn too. */
@Mixin(Hud.class)
abstract class TitleMixin implements RenderLimitHook.TitleApplied {
    @Shadow
    private Component title;
    @Shadow
    private Component subtitle;

    @Inject(method = "extractTitle", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$title(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (RenderLimitHook.hidesTitle(title, subtitle)) ci.cancel();
    }
}
