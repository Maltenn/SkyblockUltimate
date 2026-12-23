package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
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
    // Vanilla has already copied these stacks for its packet diff, after the guard allowed input.
    @Inject(method = "handleContainerInput", require = 0, locals = LocalCapture.CAPTURE_FAILSOFT,
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"))
    private void sbu$predicted(int id, int slot, int button, ContainerInput input, Player player, CallbackInfo ci,
                               AbstractContainerMenu menu, NonNullList<Slot> slots, int size,
                               @Coerce List<ItemStack> before) {
        SmoothSwapHook.predicted(player, input, before);
    }

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void sbu$dropItem(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
        if (!ItemGuardHook.mayDrop(player.getMainHandItem())) {
            ci.cancel();
        }
    }

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void sbu$containerInput(int containerId, int slot, int button, ContainerInput input, Player player,
                                    CallbackInfo ci) {
        if (!ItemGuardHook.mayContainerInput(player, slot, button, input)) {
            ci.cancel();
        }
    }
}
