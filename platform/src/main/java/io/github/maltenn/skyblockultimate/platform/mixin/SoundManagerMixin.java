package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional local playback filter. Leave relative sounds (including UI cues) alone. */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin implements RenderLimitHook.Applied {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$play(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> result) {
        try {
            if (WorldSignals.observeSound(sound)) {
                result.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WorldSignals.disableSound(e);
        }
        try {
            if (!sound.isRelative() && WorldSignals.quietPlay(sound)) {
                result.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WorldSignals.disableQuiet(e);
        }
        try {
            if (!sound.isRelative() && WorldSignals.quietWorn(sound)) {
                result.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            WorldSignals.disableWorn(e);
        }
        try {
            if (RenderLimitHook.filteringSounds() && !sound.isRelative()
                    && !RenderLimitHook.mayPlay(sound.getIdentifier().toString(), sound.getX(), sound.getY(), sound.getZ())) {
                result.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            }
        } catch (RuntimeException | LinkageError e) {
            RenderLimitHook.fail(e);
        }
    }
}
