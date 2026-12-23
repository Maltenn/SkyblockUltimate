package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** A stack that looks like a remembered item. It has no SkyBlock id, so nothing prices or protects it. */
public final class TipStack {
    private TipStack() {
    }

    public static ItemStack of(ItemTip tip, ItemStack picture) {
        ItemStack stack = picture.isEmpty() ? new ItemStack(Items.PAPER) : picture.copyWithCount(1);
        stack.remove(DataComponents.ATTRIBUTE_MODIFIERS); // the lore already says what the item does
        stack.set(DataComponents.CUSTOM_NAME, line(tip.name()));
        List<Component> lore = new ArrayList<>(tip.lore().size());
        for (String text : tip.lore()) {
            lore.add(line(text));
        }
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private static Component line(String text) {
        return Component.literal(text).withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
    }
}
