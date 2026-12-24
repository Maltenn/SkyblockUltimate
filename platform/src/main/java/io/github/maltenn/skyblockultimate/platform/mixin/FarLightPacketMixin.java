package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game applies light some frames after the chunk, so remembered light stays until then. */
@Mixin(ClientPacketListener.class)
abstract class FarLightPacketMixin implements FarTerrainHook.Applied {
    @Shadow private ClientLevel level;

    @Inject(method = "applyLightData", at = @At("RETURN"), require = 1)
    private void sbu$lit(int x, int z, ClientboundLightUpdatePacketData data, boolean rebuild, CallbackInfo ci) {
        FarTerrainHook.lit(level, x, z);
    }
}
