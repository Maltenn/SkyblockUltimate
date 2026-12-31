package io.github.maltenn.skyblockultimate.platform.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The screen's own click on a slot. Only {@code SlotPress} may use it, from inside a key press or click of the player. */
@Mixin(AbstractContainerScreen.class)
public interface SlotClickInvoker {
    @Invoker("slotClicked")
    void sbu$slotClicked(SlotWidget widget, int slot, int button, ContainerInput input);
}
