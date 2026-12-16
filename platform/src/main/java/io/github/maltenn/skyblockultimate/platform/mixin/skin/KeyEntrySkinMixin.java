package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A key bind row's action name ("Jump") in Space Grotesk; the buttons and the conflict marker stay as they are. */
@Mixin(targets = "net.minecraft.client.gui.screens.options.controls.KeyBindsList$KeyEntry")
abstract class KeyEntrySkinMixin {
    @WrapWithCondition(method = "extractContent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private boolean sbu$name(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int colour) {
        return !VanillaSkin.listLabel(text, x, y, graphics);
    }
}
