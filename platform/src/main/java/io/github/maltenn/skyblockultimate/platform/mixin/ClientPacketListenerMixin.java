package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.PromptHook;
import net.minecraft.client.multiplayer.ClientPacketListener;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaHudRects;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetBorderWarningDelayPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks sidebar, tab list and menu data as changed after the packets that change them.
 *
 * <p>Each handler first moves itself onto the client thread (the network-thread call ends with an
 * exception before reaching the end), so these hooks at the end only ever run on the client
 * thread. Particle packets are observed at entry with a separate client-thread check.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin implements CaptureHooks.Applied {
    // Multiple returns. WorldSignals ignores the first invocation on the network thread.
    @Inject(method = "handleParticleEvent", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$particles(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        WorldSignals.particleSent(packet);
        RenderLimitHook.whipTrail(packet);
        if (RenderLimitHook.axeTrail(packet)) ci.cancel();
    }

    // End the count-zero attempt even when vanilla decided against creating the particle.
    // A primitive pass-through avoids another CallbackInfo allocation on every packet.
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "handleParticleEvent",
            at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;"
                    + "tryAddParticle(Lnet/minecraft/network/protocol/game/ClientboundLevelParticlesPacket;DDDDDD)Z"),
            require = 0)
    private boolean sbu$endWhip(boolean result, ClientboundLevelParticlesPacket packet) {
        RenderLimitHook.endWhip(packet);
        return result;
    }

    // After the packet moved to the client thread, and only for chat lines, not the action bar.
    @Inject(method = "handleSystemChat", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"),
            require = 0)
    private void sbu$serverLine(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        PromptHook.serverLine(packet.content());
    }

    @Inject(method = "handleInitializeBorder", at = @At("TAIL"), require = 0)
    private void sbu$initializeBorder(ClientboundInitializeBorderPacket packet, CallbackInfo ci) {
        CaptureHooks.border(true, packet.getWarningTime(), packet.getWarningBlocks());
    }

    @Inject(method = "handleSetBorderWarningDelay", at = @At("TAIL"), require = 0)
    private void sbu$borderDelay(ClientboundSetBorderWarningDelayPacket packet, CallbackInfo ci) {
        CaptureHooks.border(false, packet.getWarningDelay(), -1);
    }

    @Inject(method = {"handleSetScore", "handleResetScore", "handleAddObjective", "handleSetDisplayObjective", "handleSetPlayerTeamPacket"},
            at = @At("TAIL"))
    private void sbu$scoreboardChanged(CallbackInfo ci) {
        CaptureHooks.scoreboardChanged();
    }

    @Inject(method = {"handlePlayerInfoUpdate", "handlePlayerInfoRemove"}, at = @At("TAIL"))
    private void sbu$tabListChanged(CallbackInfo ci) {
        CaptureHooks.tabListChanged();
    }

    @Inject(method = "handleTabListCustomisation", at = @At("TAIL"))
    private void sbu$tabHeaderAndFooter(ClientboundTabListPacket packet, CallbackInfo ci) {
        CaptureHooks.tabHeaderAndFooter(packet.header(), packet.footer());
    }

    @Inject(method = "handleContainerContent", at = @At("TAIL"))
    private void sbu$fullContents(net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket packet,
                                  CallbackInfo ci) {
        CaptureHooks.fullContainer(packet.containerId());
    }

    @Inject(method = "handleContainerSetSlot", at = @At("TAIL"), require = 0)
    private void sbu$slotArrived(net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket packet,
                                 CallbackInfo ci) {
        CaptureHooks.containerSlot(packet.getContainerId(), packet.getSlot());
    }

    @Inject(method = {"handleContainerContent", "handleContainerSetSlot"}, at = @At("TAIL"))
    private void sbu$menuChanged(CallbackInfo ci) {
        CaptureHooks.menuChanged();
    }

    // Action bar and titles sent as their own packets (the /title command). Hypixel's action bar
    // comes as an overlay system-chat message instead, which VanillaHudRects gets from Fabric.
    // Only used to size the vanilla HUD rectangles; without these hooks they keep typical sizes.
    @Inject(method = "setActionBarText", at = @At("TAIL"))
    private void sbu$actionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        VanillaHudRects.actionBarPacket(packet.text());
    }

    @Inject(method = "setTitleText", at = @At("TAIL"))
    private void sbu$title(ClientboundSetTitleTextPacket packet, CallbackInfo ci) {
        VanillaHudRects.titlePacket(packet.text());
        CaptureHooks.title(packet.text(), false);
    }

    @Inject(method = "setSubtitleText", at = @At("TAIL"))
    private void sbu$subtitle(ClientboundSetSubtitleTextPacket packet, CallbackInfo ci) {
        VanillaHudRects.subtitlePacket(packet.text());
        CaptureHooks.title(packet.text(), true);
    }
}
