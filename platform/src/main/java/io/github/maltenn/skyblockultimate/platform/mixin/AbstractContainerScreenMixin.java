package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Container labels and frame for {@link ContainerStyle}: the title in Oxanium and no "Inventory"
 * label, only in a frame whose panel we drew; and the vanilla frame (position and size) our panels
 * take, read, never changed. Optional: without it containers stay vanilla.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin implements ContainerStyle.Frame {
    @Shadow
    protected int leftPos;
    @Shadow
    protected int topPos;
    @Shadow
    protected int titleLabelX;
    @Shadow
    protected int titleLabelY;
    @Shadow
    @Final
    protected int imageWidth;
    @Shadow
    @Final
    protected int imageHeight;

    /** Around the whole method: what another mod does on a close waits too when the menu stays open. */
    @WrapMethod(method = "onClose", require = 0)
    private void sbu$holdClose(Operation<Void> original) {
        if (ItemGuardHook.mayClose((AbstractContainerScreen<?>) (Object) this)) original.call();
    }

    @Inject(method = "extractSlots", at = @At("HEAD"), require = 0)
    private void sbu$startMoves(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        SmoothSwapHook.begin((AbstractContainerScreen<?>) (Object) this);
    }

    @Inject(method = "extractSlots", at = @At("RETURN"), require = 0)
    private void sbu$drawMoves(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        SmoothSwapHook.finish(graphics);
    }

    @Inject(method = "removed", at = @At("HEAD"), require = 0)
    private void sbu$clearMoves(CallbackInfo ci) {
        SmoothSwapHook.removed((AbstractContainerScreen<?>) (Object) this);
    }

    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void sbu$labels(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (ContainerStyle.labels((AbstractContainerScreen<?>) (Object) this, graphics)) {
            ci.cancel();
        }
    }

    @Override
    public int sbuLeft() {
        return leftPos;
    }

    @Override
    public int sbuTop() {
        return topPos;
    }

    @Override
    public int sbuTitleX() {
        return titleLabelX;
    }

    @Override
    public int sbuTitleY() {
        return titleLabelY;
    }

    @Override
    public int sbuWidth() {
        return imageWidth;
    }

    @Override
    public int sbuHeight() {
        return imageHeight;
    }
}
