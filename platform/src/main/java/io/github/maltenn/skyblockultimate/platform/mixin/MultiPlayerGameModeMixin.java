package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemTries;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Asks {@link ItemGuardHook} before drops and risky menu inputs (NPC sales, salvage and trades).
 * A stopped action is simply not sent. If this mixin does not apply, protection is off and
 * {@code /sbu status} says so; nothing else changes.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin implements ItemGuardHook.Applied {
    // Runs after the guard allowed the input. Vanilla's own copies are out of reach: its local variables
    // cannot be read at this call.
    @WrapOperation(method = "handleContainerInput", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"))
    private void sbu$predicted(AbstractContainerMenu menu, int slot, int button, ContainerInput input, Player player,
                               Operation<Void> original) {
        var before = SmoothSwapHook.before(menu, input);
        if (input == ContainerInput.PICKUP && player.containerMenu == menu) {
            io.github.maltenn.skyblockultimate.platform.WorldSignals.menuClick(player, slot, button);
        }
        original.call(menu, slot, button, input, player);
        SmoothSwapHook.predicted(player, input, before);
    }

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void sbu$dropItem(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
        boolean may = ItemGuardHook.mayDrop(player.getMainHandItem());
        ItemTries.told("drop", -1, player.getMainHandItem(), may);
        if (!may) ci.cancel();
    }

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void sbu$containerInput(int containerId, int slot, int button, ContainerInput input, Player player,
                                    CallbackInfo ci) {
        boolean may = ItemGuardHook.mayContainerInput(player, slot, button, input);
        ItemTries.clicked(player, slot, input, may);
        if (!may) ci.cancel();
    }
}
