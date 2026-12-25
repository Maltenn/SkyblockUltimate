package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the world from the character in the inventory, which keeps no name above it. */
@Mixin(LevelExtractor.class)
abstract class OwnNameWorldMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void sbu$begin(CallbackInfo ci) {
        EntityLookHook.world(true);
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"))
    private void sbu$end(CallbackInfo ci) {
        EntityLookHook.world(false);
    }
}
