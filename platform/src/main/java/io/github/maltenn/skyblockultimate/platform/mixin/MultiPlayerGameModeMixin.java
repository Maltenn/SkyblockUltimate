package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item protection: asks {@link ItemGuardHook} before the player's own drop is sent, from the hotbar
 * (drop key) or out of a menu (throw key, or clicking outside the window with an item on the
 * cursor). A stopped drop is simply not sent. If this mixin does not apply, protection is off and
 * {@code /sbu status} says so; nothing else changes.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin implements ItemGuardHook.Applied {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void sbu$dropItem(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
        if (!ItemGuardHook.mayDrop(player.getMainHandItem())) {
            ci.cancel();
        }
    }

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void sbu$containerInput(int containerId, int slot, int button, ContainerInput input, Player player,
                                    CallbackInfo ci) {
        if (!ItemGuardHook.mayContainerInput(player, slot, input)) {
            ci.cancel();
        }
    }
}
