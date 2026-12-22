package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;

/**
 * The stacks an open menu showed, kept while a feature draws earlier ones over it, so a remembered
 * head or glinting book looks as it did. Copies: nothing here reaches the real slots.
 */
final class SlotPictures {
    private static final int LIMIT = 256;

    private final Map<MenuItem, ItemStack> seen = new HashMap<>();
    private final Map<Integer, ItemStack> last = new HashMap<>();
    private String title = "";

    /** Remembers what this slot shows, once per stack. */
    void see(MenuItem item, Menu menu, ItemStack stack) {
        if (!menu.title().equals(title)) {
            clear();
            title = menu.title();
        }
        // The menu is read a moment after the slots change, so both must be about the same item.
        if (last.get(item.slot()) == stack || !name(stack).equals(item.name())) {
            return;
        }
        last.put(item.slot(), stack);
        if (seen.size() < LIMIT) {
            seen.putIfAbsent(item, stack.copyWithCount(1));
        }
    }

    /** The picture to draw, or an empty stack to leave the slot as it is. */
    ItemStack of(MenuItem item, Function<String, ItemStack> plain) {
        ItemStack stack = seen.get(item);
        if (stack != null) {
            return stack;
        }
        // Without its skin a head would be somebody else's.
        return item.itemId().endsWith("player_head") ? ItemStack.EMPTY : plain.apply(item.itemId());
    }

    void clear() {
        if (!seen.isEmpty() || !last.isEmpty()) {
            seen.clear();
            last.clear();
        }
        title = "";
    }

    private static String name(ItemStack stack) {
        return CleanText.clean(ItemBridge.plain(stack).name()).strip();
    }
}
