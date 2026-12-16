package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.BossBarStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The boss bar in our palette and its name in Space Grotesk (design-language.md 9.10); optional, the game's look otherwise. */
@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayStyleMixin {
    @Inject(method = "extractBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/world/BossEvent;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$bar(GuiGraphicsExtractor graphics, int x, int y, BossEvent event, CallbackInfo ci) {
        if (BossBarStyle.bar(graphics, x, y, event)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            require = 0)
    private void sbu$name(GuiGraphicsExtractor graphics, Font font, Component name, int x, int y, int color,
            Operation<Void> original) {
        float center = x + Minecraft.getInstance().font.width(name) / 2f;
        if (!BossBarStyle.name(graphics, name, center, y)) {
            original.call(graphics, font, name, x, y, color);
        }
    }
}