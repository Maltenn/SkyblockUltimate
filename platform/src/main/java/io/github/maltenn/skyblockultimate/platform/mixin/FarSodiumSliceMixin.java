package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The same for Sodium: the section itself. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice")
abstract class FarSodiumSliceMixin implements FarTerrainHook.Applied {
    @WrapOperation(method = "prepare", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getChunk(II)Lnet/minecraft/world/level/chunk/LevelChunk;"), require = 1)
    private static LevelChunk sbu$farChunk(Level level, int x, int z, Operation<LevelChunk> original) {
        return FarTerrainHook.drawn(level, x, z, original.call(level, x, z));
    }
}
