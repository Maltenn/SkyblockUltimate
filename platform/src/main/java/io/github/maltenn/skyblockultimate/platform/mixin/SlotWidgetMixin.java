package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import net.minecraft.client.gui.Font;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Slot drawing for {@link ContainerStyle} (design-language.md sections 6.2 and 9.5): the lit hover
 * well behind the item in place of vanilla's white highlight squares, and nothing at all for a
 * confirmed filler slot. Input is untouched: the widget still hovers, clicks and narrates as
 * vanilla. Each hook acts only in a frame whose panel we drew; optional, with vanilla as fallback.
 */
@Mixin(SlotWidget.class)
abstract class SlotWidgetMixin implements ContainerStyle.Applied, ItemHooks.MenuApplied {
    // Observe the actual stack (including drag previews). The original draw proceeds unless a feature shows an
    // earlier picture of this slot; the stack itself never changes.
    @WrapWithCondition(method = "extractWidgetRenderState", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;III)V")
    }, require = 0)
    private boolean sbu$background(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int seed) {
        ItemHooks.slotBackground((SlotWidget) (Object) this, stack, graphics, x, y);
        SlotWidget widget = (SlotWidget) (Object) this;
        if (ItemHooks.picture(widget, stack, graphics, x, y, seed)) return false;
        if (SmoothSwapHook.defer(widget, stack, graphics, x, y, seed)) return false;
        return widget.slot().isFake() || !HeadSizeHook.draw(graphics, null, stack, x, y, seed);
    }

    @WrapWithCondition(method = "extractWidgetRenderState", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    private boolean sbu$decorations(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y,
                                    String label) {
        return SmoothSwapHook.decorations((SlotWidget) (Object) this);
    }

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void sbu$hidden(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (ContainerStyle.hidden((SlotWidget) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
    private void sbu$hiddenTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (ItemHooks.hideTooltip((SlotWidget) (Object) this)) {
            ci.cancel();
            return;
        }
        if (ContainerStyle.hidden((SlotWidget) (Object) this)) {
            ci.cancel();
        }
    }

    @WrapWithCondition(method = "extractSlotHighlight", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private boolean sbu$highlight(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y,
                                  int width, int height) {
        return !ContainerStyle.highlight((SlotWidget) (Object) this, graphics,
                sprite.getPath().endsWith("slot_highlight_back"));
    }
}
