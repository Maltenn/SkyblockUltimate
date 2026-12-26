package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DigTimerTest {
    private static final BlockPos POS = new BlockPos(1, 64, 2);

    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (var item : List.of(Items.STICK, Items.STONE)) {
            ((Holder.Reference<Item>) BuiltInRegistries.ITEM.wrapAsHolder(item)).bindComponents(DataComponentMap.EMPTY);
        }
    }

    @AfterEach
    void stop() {
        DigTimer.stop();
    }

    @Test
    void lessFuelInTheLoreStartsTheBlockAgain() {
        var stone = Blocks.STONE.defaultBlockState();
        DigTimer.dig(POS, stone, drill("Fuel: 3,000/3,000"), 1000);
        DigTimer.dig(POS, stone, drill("Fuel: 3,000/3,000"), 1050);
        assertEquals(1000, since(), "the same drill sent again");
        DigTimer.dig(POS, stone, drill("Fuel: 2,999/3,000"), 1100);
        assertEquals(1100, since());
        DigTimer.dig(POS, stone, drill("Fuel: 2,999/3,000"), 1150);
        assertEquals(1100, since());
        DigTimer.dig(POS, stone, new ItemStack(Items.STONE), 1200);
        assertEquals(1200, since());
        DigTimer.dig(POS, stone, ItemStack.EMPTY, 1250);
        assertEquals(1250, since());
    }

    @Test
    void anotherBlockStartsAgainWithTheSameTool() {
        var drill = drill("Fuel: 3,000/3,000");
        DigTimer.dig(POS, Blocks.STONE.defaultBlockState(), drill, 1000);
        DigTimer.dig(POS, Blocks.DIRT.defaultBlockState(), drill, 1050);
        assertEquals(1050, since());
        DigTimer.dig(POS.above(), Blocks.DIRT.defaultBlockState(), drill, 1100);
        assertEquals(1100, since());
        DigTimer.stop();
        assertEquals(Optional.empty(), DigTimer.read());
    }

    private static long since() {
        return DigTimer.read().orElseThrow().sinceMillis();
    }

    private static ItemStack drill(String lore) {
        var stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(lore))));
        return stack;
    }
}
