package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.FrostedGlass;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moment between the finished world and the GUI, for glass cards; optional, they go unblurred without it. */
@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
    @Inject(method = "render()V", at = @At("HEAD"), require = 0)
    private void sbu$frost(CallbackInfo ci) {
        FrostedGlass.beforeGui();
    }
}
