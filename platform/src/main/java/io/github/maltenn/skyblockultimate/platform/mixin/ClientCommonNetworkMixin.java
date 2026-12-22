package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.NetworkHooks;
import io.github.maltenn.skyblockultimate.platform.capture.PromptHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class ClientCommonNetworkMixin implements NetworkHooks.CommonApplied {
    @Inject(method = "handlePing", at = @At("HEAD"))
    private void sbu$heartbeat(ClientboundPingPacket packet, CallbackInfo ci) {
        // The game handles a packet twice: it arrives on the network thread, then runs on the client
        // thread in order with chat.
        if (Minecraft.getInstance().isSameThread()) NetworkHooks.heartbeat(packet.getId());
        else NetworkHooks.serverTick(packet.getId());
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), require = 0)
    private void sbu$sent(Packet<?> packet, CallbackInfo ci) {
        PromptHook.sent(packet);
    }
}
