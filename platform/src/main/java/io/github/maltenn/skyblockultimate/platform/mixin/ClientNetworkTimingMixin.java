package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.NetworkCapture;
import io.github.maltenn.skyblockultimate.platform.capture.NetworkHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientNetworkTimingMixin implements NetworkHooks.ListenerApplied {
    @Inject(method = "handleSetTime", at = @At("HEAD"))
    private void sbu$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
        var client = Minecraft.getInstance();
        if (client.isSameThread()) NetworkCapture.clockUpdate(client.level, packet);
        else NetworkHooks.gameTime(packet.gameTime());
    }

    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void sbu$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        long rtt = Util.getMillis() - packet.time();
        if (rtt >= 0 && rtt < 30_000) NetworkHooks.pong(rtt);
    }
}
