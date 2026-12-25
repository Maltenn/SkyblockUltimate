package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.maltenn.skyblockultimate.platform.capture.ShownItemHook;
import io.github.maltenn.skyblockultimate.platform.chat.ClickTarget;
import io.github.maltenn.skyblockultimate.platform.item.CooldownShadeHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws tooltips in our style (design-language.md 9.6). Optional: if it does not apply, or our
 * tooltip declines (custom tooltip style, our look off, an error), the game draws the tooltip.
 */
@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin {
    private static final String TEXT = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V";
    private static final String BLIT = "innerBlit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V";
    private static final String SPRITE = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V";

    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$tooltip(Font font, List<ClientTooltipComponent> lines, int xo, int yo,
            ClientTooltipPositioner positioner, Identifier style, int linesBeforeExtraSpace, CallbackInfo ci) {
        io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost.observe(lines);
        if (TooltipStyle.draw((GuiGraphicsExtractor) (Object) this, font, lines, xo, yo, positioner, style)) {
            ci.cancel();
        }
    }

    /** Optional: without it, clickable chat has only the tooltip its sender gave it. */
    @ModifyVariable(method = "componentHoverEffect", at = @At("HEAD"), argsOnly = true, require = 0)
    private Style sbu$clickTarget(Style style) {
        return ClickTarget.hovered(style);
    }

    /** Optional: without it, ItemStackMixin still gives the game the same bar in its 13 steps. */
    @Inject(method = "itemBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$movingBar(ItemStack stack, int x, int y, CallbackInfo ci) {
        if (ItemHooks.movingBar((GuiGraphicsExtractor) (Object) this, stack, x, y)) {
            ci.cancel();
        }
    }

    /** Optional: without it, the game shades every item on cooldown. */
    @ModifyExpressionValue(method = "itemCooldown", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;getCooldownPercent(Lnet/minecraft/world/item/ItemStack;F)F"))
    private float sbu$cooldownShade(float shade, @Local(argsOnly = true) ItemStack stack) {
        return CooldownShadeHook.shade(stack, shade);
    }

    /** Optional: without it, items shown in chat keep the game's lore. */
    @ModifyExpressionValue(method = "componentHoverEffect", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/HoverEvent$ShowText;value()Lnet/minecraft/network/chat/Component;"))
    private Component sbu$shownItem(Component text) {
        return ShownItemHook.draw(text);
    }

    // The game's own menus in our font and colours (MenuSkin).

    @ModifyVariable(method = TEXT, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Font sbu$textFont(Font font, Font same, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        return MenuSkin.textFont(font, color);
    }

    @ModifyVariable(method = TEXT, at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private int sbu$textColor(int color) {
        return MenuSkin.textColor(color);
    }

    @ModifyVariable(method = BLIT, at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int sbu$textureColor(int color, GuiPipeline pipeline, Identifier texture) {
        return MenuSkin.texture(texture, color);
    }

    @Inject(method = BLIT, at = @At("RETURN"), require = 0)
    private void sbu$textureDrawn(GuiPipeline pipeline, Identifier texture, int x0, int x1, int y0, int y1, float u0,
            float u1, float v0, float v1, int color, CallbackInfo ci) {
        MenuSkin.drawn(texture, (GuiGraphicsExtractor) (Object) this);
    }

    @ModifyVariable(method = SPRITE, at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int sbu$spriteColor(int color, GuiPipeline pipeline, Identifier sprite) {
        return MenuSkin.sprite(sprite, color);
    }

    @Inject(method = SPRITE, at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$toast(GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color,
            CallbackInfo ci) {
        GuiGraphicsExtractor self = (GuiGraphicsExtractor) (Object) this;
        if (MenuSkin.toast(sprite, x, y, width, height, self) || MenuSkin.instead(sprite, x, y, width, height, self)
                || MenuSkin.part(sprite, x, y, width, height, self)) {
            ci.cancel();
        }
    }

    @Inject(method = "centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void sbu$title(Font font, Component text, int x, int y, int color, CallbackInfo ci) {
        if (MenuSkin.title(text, x, y, (GuiGraphicsExtractor) (Object) this)) {
            ci.cancel();
        }
    }
}