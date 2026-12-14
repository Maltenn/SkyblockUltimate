package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaHudRects;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the game's boss bar overlay to {@link VanillaHudRects} when it is created, since the 26.4
 * GUI no longer exposes it. Optional like every hook: without it the boss bar area is sized for
 * one bar.
 */
@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void sbu$created(CallbackInfo ci) {
        VanillaHudRects.bossOverlay((BossHealthOverlay) (Object) this);
    }
}
