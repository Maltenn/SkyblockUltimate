package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tabs (Create World and other tabbed screens): label and signature underline, no box. */
@Mixin(targets = "net.minecraft.client.gui.components.tabs.MenuTabBar$MenuTabButton")
abstract class MenuTabButtonSkinMixin extends TabButton {
    private MenuTabButtonSkinMixin(TabManager tabManager, Tab tab, int width, int height, Component label) {
        super(tabManager, tab, width, height, label);
    }

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void sbu$draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaSkin.tab(this, isSelected(), graphics)) {
            handleCursor(graphics);
            ci.cancel();
        }
    }
}
