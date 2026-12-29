package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import io.github.maltenn.skyblockultimate.platform.render.GameWindowHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Asked once per frame. */
@Mixin(FramerateLimitTracker.class)
abstract class FramerateLimitMixin {
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"), require = 0)
    private int sbu$unfocused(int original) {
        return GameWindowHook.framerate(original);
    }
}
