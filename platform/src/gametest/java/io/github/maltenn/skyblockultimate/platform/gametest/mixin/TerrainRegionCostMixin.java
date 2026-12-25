package io.github.maltenn.skyblockultimate.platform.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.maltenn.skyblockultimate.platform.gametest.TerrainMeter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import org.spongepowered.asm.mixin.Mixin;

/** Each section the game sends to be built, and what gathering its blocks costs the client thread. */
@Mixin(RenderRegionCache.class)
abstract class TerrainRegionCostMixin {
    @WrapMethod(method = "createRegion")
    private RenderSectionRegion sbu$build(ClientLevel level, long section, Operation<RenderSectionRegion> original) {
        var made = new RenderSectionRegion[1];
        TerrainMeter.run("build", () -> made[0] = original.call(level, section));
        return made[0];
    }
}
