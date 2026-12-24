package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.terrain.FarColumns;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.SkyLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Light of remembered ground. The engine itself never spreads or changes it. */
@Mixin(LightEngine.class)
abstract class FarLightMixin implements FarTerrainHook.Applied, FarTerrainHook.Lit {
    @Unique private volatile FarColumns sbu$columns;

    @Override
    public void sbu$remembered(FarColumns columns) {
        sbu$columns = columns;
    }

    @ModifyReturnValue(method = "getDataLayerData", at = @At("RETURN"), require = 1)
    private DataLayer sbu$farLayer(DataLayer original, SectionPos pos) {
        var columns = sbu$columns;
        if (columns == null) return original;
        var remembered = columns.light((Object) this instanceof SkyLightEngine, pos.x(), pos.y(), pos.z());
        return remembered == null ? original : remembered;
    }

    @ModifyReturnValue(method = "getLightValue", at = @At("RETURN"), require = 1)
    private int sbu$farLight(int original, BlockPos pos) {
        var columns = sbu$columns;
        if (columns == null) return original;
        int remembered = columns.light((Object) this instanceof SkyLightEngine, pos);
        return remembered < 0 ? original : remembered;
    }
}
