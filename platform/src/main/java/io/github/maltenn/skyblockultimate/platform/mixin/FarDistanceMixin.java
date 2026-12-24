package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** How far the client draws. What it asks the server for is not changed. */
@Mixin(Options.class)
abstract class FarDistanceMixin implements FarTerrainHook.Applied {
    @ModifyReturnValue(method = "getEffectiveRenderDistance", at = @At("RETURN"), require = 1)
    private int sbu$farDistance(int original) {
        return FarTerrainHook.distance(original);
    }
}
