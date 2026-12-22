package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiEntityRenderer.class)
abstract class GuiEntityPreviewMixin {
    @Unique
    private static final String SBU_PREVIEW = "renderToTexture("
            + "Lnet/minecraft/client/renderer/state/gui/pip/GuiEntityRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V";

    @Inject(method = SBU_PREVIEW, at = @At("HEAD"), require = 0)
    private void sbuBeginPreview(GuiEntityRenderState state, PoseStack pose, SubmitNodeCollector nodes, CallbackInfo ci) {
        RenderLimitHook.armorPreview(true);
    }

    @Inject(method = SBU_PREVIEW, at = @At("RETURN"), require = 0)
    private void sbuEndPreview(GuiEntityRenderState state, PoseStack pose, SubmitNodeCollector nodes, CallbackInfo ci) {
        RenderLimitHook.armorPreview(false);
    }
}
