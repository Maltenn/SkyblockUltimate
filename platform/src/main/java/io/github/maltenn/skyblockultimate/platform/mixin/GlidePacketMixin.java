package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ArrivalHook;
import io.github.maltenn.skyblockultimate.platform.render.TeleportHook;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class GlidePacketMixin {
    // After the network thread handoff, before vanilla applies absolute or relative coordinates.
    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;isPassenger()Z"), require = 0)
    private void sbu$beforeJump(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        TeleportHook.before();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"), require = 0)
    private void sbu$afterJump(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        TeleportHook.after();
        ArrivalHook.capture(packet);
    }
}
