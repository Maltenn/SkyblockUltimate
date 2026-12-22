package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.client.gui.components.debug.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({DebugEntryPosition.class, DebugEntrySectionPosition.class, DebugEntryLookingAt.class, DebugEntryLookingAtEntity.class})
abstract class DebugEntryMaskMixin implements DisplayMaskHook.Debug {
    @Inject(method = "display", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$maskDebugEntry(CallbackInfo ci) {
        if (DisplayMaskHook.blocks().debug().equals("coords")) ci.cancel();
    }
}
