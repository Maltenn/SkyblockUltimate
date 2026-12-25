package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionUpdateTracker.class)
abstract class FarNeighborsMixin implements FarTerrainHook.Applied {
    @ModifyReturnValue(method = "doesChunkExistAt", at = @At("RETURN"), require = 1)
    private boolean sbu$farNeighbor(boolean original, ClientLevel level, long section) {
        return original || FarTerrainHook.known(level, SectionPos.x(section), SectionPos.z(section));
    }

    /** A new section waits until the ground around it is unpacked, as it waits for chunks. Without this it is unpacked on demand. */
    @ModifyReturnValue(method = "hasAllNeighbors", at = @At("RETURN"), require = 0)
    private boolean sbu$farReady(boolean original, ClientLevel level, long section) {
        return original && FarTerrainHook.ready(level, section);
    }
}
