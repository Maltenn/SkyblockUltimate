package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaHudRects;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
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
 * thread. They set a flag and nothing more; reading happens once per tick in {@code GameCapture}.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin implements CaptureHooks.Applied {
    @Inject(method = {"handleSetScore", "handleResetScore", "handleSetDisplayObjective", "handleSetPlayerTeamPacket"},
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
