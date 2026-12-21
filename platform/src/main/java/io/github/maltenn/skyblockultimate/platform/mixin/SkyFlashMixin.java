package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class SkyFlashMixin implements RenderLimitHook.FlashApplied {
    @Shadow private int skyFlashTime;

    @Inject(method = "setSkyFlashTime(I)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbuFlash(int duration, CallbackInfo ci) {
        // Vanilla also calls the setter to count down an existing flash.
        if (duration > 0 && duration >= skyFlashTime && !RenderLimitHook.mayFlash()) ci.cancel();
    }
}
