package io.github.maltenn.skyblockultimate.platform.gametest.mixin;

import io.github.maltenn.skyblockultimate.platform.gametest.TerrainMeter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same with Sodium. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
abstract class TerrainSodiumCostMixin {
    @Inject(method = "createRebuildTask", at = @At("HEAD"))
    private void sbu$building(CallbackInfoReturnable<?> cir) {
        TerrainMeter.begin("build");
    }

    @Inject(method = "createRebuildTask", at = @At("RETURN"))
    private void sbu$built(CallbackInfoReturnable<?> cir) {
        TerrainMeter.end("build");
    }
}
