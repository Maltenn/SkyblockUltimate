package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HeldStillHookTest {
    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (var item : List.of(Items.STICK, Items.STONE)) {
            ((Holder.Reference<Item>) BuiltInRegistries.ITEM.wrapAsHolder(item)).bindComponents(DataComponentMap.EMPTY);
        }
    }

    @Test
    void aUniqueItemMayChangeItsLoreCountersNameAndGlint() {
        var before = item(Items.STICK, "HOE", "a", 1, "Counter: 1");
        var after = item(Items.STICK, "HOE", "a", 2, "Counter: 2");
        after.set(DataComponents.CUSTOM_NAME, Component.literal("Blessed Hoe"));
        after.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        assertTrue(HeldStillHook.sameItem(before, after));
    }

    @Test
    void aCustomSwingGoesOnOnlyWhileTheHandStaysStill() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new HeldItemRegistry(thread);
        var before = item(Items.STICK, "HOE", "a", 1, "Counter: 1");
        var after = item(Items.STICK, "HOE", "a", 2, "Counter: 2");
        var still = registry.keepStill();
        try {
            HeldStillHook.tick(registry, true);
            assertTrue(HeldStillHook.replace(false, before, after));
            assertSame(after, HeldItemHook.follow(before, after));
            HeldStillHook.tick(registry, false);
            assertFalse(HeldStillHook.replace(false, before, after), "off SkyBlock");
            assertNull(HeldItemHook.follow(before, after));
        } finally {
            still.close();
            HeldStillHook.tick(registry, true);
        }
        assertFalse(HeldStillHook.replace(false, before, after), "switched off");
        assertNull(HeldItemHook.follow(before, after), "vanilla draws the old stack while the hand dips");
    }

    @Test
    void anotherItemOfTheSameTypeAnimates() {
        var held = item(Items.STICK, "HOE", "a", 1, "Counter: 1");
        assertFalse(HeldStillHook.sameItem(held, item(Items.STICK, "HOE", "b", 1, "Counter: 1")));
        assertFalse(HeldStillHook.sameItem(held, item(Items.STICK, "HOE", "", 1, "Counter: 1")));
        assertFalse(HeldStillHook.sameItem(held, item(Items.STICK, "AXE", "a", 1, "Counter: 1")));
        assertFalse(HeldStillHook.sameItem(held, item(Items.STONE, "HOE", "a", 1, "Counter: 1")));
        assertFalse(HeldStillHook.sameItem(held, ItemStack.EMPTY));
        assertFalse(HeldStillHook.sameItem(ItemStack.EMPTY, held));
    }

    @Test
    void aNewLookOrStackSizeAnimates() {
        var held = item(Items.STICK, "HOE", "a", 1, "Counter: 1");
        var look = held.copy();
        look.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("stone"));
        assertFalse(HeldStillHook.sameItem(held, look));
        var more = held.copy();
        more.setCount(2);
        assertFalse(HeldStillHook.sameItem(held, more));
    }

    @Test
    void withoutAUniqueIdOnlyTheLoreMayChange() {
        var held = item(Items.STICK, "WAND", "", 1, "Ready");
        assertTrue(HeldStillHook.sameItem(held, item(Items.STICK, "WAND", "", 1, "Cooldown: 3s")));
        assertFalse(HeldStillHook.sameItem(held, item(Items.STICK, "WAND", "", 2, "Ready")));
        var renamed = held.copy();
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Other"));
        assertFalse(HeldStillHook.sameItem(held, renamed));
    }

    @Test
    void vanillaItemsStayVanilla() {
        var held = new ItemStack(Items.STICK);
        var changed = held.copy();
        changed.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("new"))));
        assertFalse(HeldStillHook.sameItem(held, changed));
        assertTrue(HeldStillHook.replace(true, held, changed), "vanilla's own yes is kept");
    }

    private static ItemStack item(Item type, String id, String uuid, int counter, String lore) {
        var data = new CompoundTag();
        data.putString("id", id);
        if (!uuid.isEmpty()) data.putString("uuid", uuid);
        data.putInt("counter", counter);
        var stack = new ItemStack(type);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Hoe"));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(lore))));
        return stack;
    }
}
