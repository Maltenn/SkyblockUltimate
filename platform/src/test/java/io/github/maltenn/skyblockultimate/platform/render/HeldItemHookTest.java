package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class HeldItemHookTest {
    @Test
    void rightClickAbilityCanFollowOtherAbilities() {
        assertTrue(HeldItemHook.rightClick(List.of("Ability: Party Time!", "Ability: Wither Impact  RIGHT CLICK")));
        assertTrue(HeldItemHook.rightClick(List.of("⦾ Ability: Wither Impact  RIGHT CLICK")));
        assertTrue(HeldItemHook.rightClick(List.of("Ability: Mining Speed Boost  SNEAK RIGHT CLICK")));
        assertFalse(HeldItemHook.rightClick(List.of("Ability: Party Time!", "Ability: Wither Impact  LEFT CLICK",
                "Ability: Mining Speed Boost  SNEAK LEFT CLICK", "RIGHT CLICK")));
    }

    @Test
    void resentStackContinuesTheSwingAndAnotherItemEndsIt() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // The game binds default components when a world loads. Comparing stacks needs none of them.
        for (var item : List.of(Items.STICK, Items.STONE)) {
            ((Holder.Reference<Item>) BuiltInRegistries.ITEM.wrapAsHolder(item)).bindComponents(DataComponentMap.EMPTY);
        }
        var held = new ItemStack(Items.STICK, 2);
        var resent = held.copy();
        assertSame(held, HeldItemHook.follow(held, held));
        assertSame(resent, HeldItemHook.follow(held, resent));
        assertNull(HeldItemHook.follow(held, new ItemStack(Items.STICK, 1)));
        assertNull(HeldItemHook.follow(held, new ItemStack(Items.STONE, 2)));
        assertNull(HeldItemHook.follow(held, ItemStack.EMPTY));
    }
}
