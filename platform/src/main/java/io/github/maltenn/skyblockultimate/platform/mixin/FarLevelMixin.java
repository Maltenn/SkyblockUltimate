package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Far terrain: the last look at a chunk the game drops, and grass colours of remembered ones. */
@Mixin(ClientLevel.class)
abstract class FarLevelMixin implements FarTerrainHook.Applied, FarTerrainHook.Tinted {
    @Shadow @Final private Object2ObjectArrayMap<ColorResolver, BlockTintCache> tintCaches;

    @Inject(method = "unload", at = @At("HEAD"), require = 1)
    private void sbu$keepGround(LevelChunk chunk, CallbackInfo ci) {
        FarTerrainHook.unloading((ClientLevel) (Object) this, chunk);
    }

    /** Asked only where no chunk is loaded. */
    @ModifyReturnValue(method = "getUncachedBiome", at = @At("RETURN"), require = 1)
    private Holder<Biome> sbu$farBiome(Holder<Biome> original, int x, int y, int z) {
        return FarTerrainHook.biome((ClientLevel) (Object) this, x, y, z, original);
    }

    @Override
    public void sbu$freshTint(int chunkX, int chunkZ) {
        tintCaches.values().forEach(cache -> cache.invalidateForChunk(chunkX, chunkZ));
    }
}
