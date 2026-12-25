package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Swaps an updated item into the hand without the lowering animation. Drawing only. */
public final class HeldStillHook {
    private static boolean seen;
    private static boolean failed;
    private static boolean on;
    private static long kept;

    private HeldStillHook() {}

    public static boolean available() {
        return seen && !failed;
    }

    /** Updates that did not move the hand. */
    public static long kept() {
        return kept;
    }

    public static void tick(HeldItemRegistry registry, boolean skyblock) {
        on = skyblock && !failed && registry.still();
    }

    public static boolean replace(boolean original, ItemStack drawn, ItemStack held) {
        seen = true;
        if (original || !on) return original;
        try {
            if (!sameItem(drawn, held)) return false;
            kept++;
            return true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            on = false;
            LoggerFactory.getLogger(HeldStillHook.class).warn("Using the vanilla hand animation for item updates", error);
            return false;
        }
    }

    /** Whether the hand shows this update at once. Otherwise vanilla draws the old stack until the hand is down. */
    static boolean follows(ItemStack before, ItemStack after) {
        return on && available() && sameItem(before, after);
    }

    /**
     * Whether both stacks are one SkyBlock item, before and after an update. With a unique id only a
     * change of look or stack size counts as another item; without one, everything but the lore must match.
     */
    static boolean sameItem(ItemStack before, ItemStack after) {
        if (before.isEmpty() || after.isEmpty() || !before.is(after.getItem())
                || before.getCount() != after.getCount()) return false;
        var oldData = before.get(DataComponents.CUSTOM_DATA);
        var newData = after.get(DataComponents.CUSTOM_DATA);
        if (oldData == null || newData == null) return false;
        var oldTag = oldData.copyTag();
        var newTag = newData.copyTag();
        String id = oldTag.getStringOr("id", "");
        if (id.isEmpty() || !id.equals(newTag.getStringOr("id", ""))) return false;
        String uuid = oldTag.getStringOr("uuid", "");
        if (!uuid.equals(newTag.getStringOr("uuid", ""))) return false;
        if (!uuid.isEmpty()) {
            return Objects.equals(before.get(DataComponents.ITEM_MODEL), after.get(DataComponents.ITEM_MODEL));
        }
        return ItemStack.matchesIgnoringComponents(before, after,
                type -> type.ignoreSwapAnimation() || type == DataComponents.LORE);
    }
}
