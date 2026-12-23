package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.HeadSizeRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/** Only called from the slot icon instructions, inside any menu or pickup transform. */
public final class HeadSizeHook {
    private static boolean menuSeen;
    private static boolean hotbarSeen;
    private static boolean failed;
    private static int menus = 100;
    private static int hotbar = 100;

    private HeadSizeHook() {}

    public static boolean available() {
        return menuSeen && hotbarSeen && !failed;
    }

    public static void tick(HeadSizeRegistry registry, boolean skyblock) {
        registry.report(available());
        var sizes = registry.current();
        menus = skyblock && !failed ? sizes.menus() : 100;
        hotbar = skyblock && !failed ? sizes.hotbar() : 100;
    }

    /** True if we already drew this icon. Leave vanilla's call intact on the common path. */
    public static boolean draw(GuiGraphicsExtractor graphics, LivingEntity owner, ItemStack stack,
                               int x, int y, int seed) {
        if (owner == null) menuSeen = true;
        else hotbarSeen = true;
        int percent = owner == null ? menus : hotbar;
        if (percent == 100 || !stack.is(Items.PLAYER_HEAD)) return false;

        try {
            var pose = graphics.pose();
            pose.pushMatrix();
            try {
                pose.translate(x + 8f, y + 8f).scale(percent / 100f).translate(-x - 8f, -y - 8f);
                if (owner == null) graphics.item(stack, x, y, seed);
                else graphics.item(owner, stack, x, y, seed);
                return true;
            } finally {
                pose.popMatrix();
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            menus = hotbar = 100;
            LoggerFactory.getLogger(HeadSizeHook.class).warn("Using vanilla head sizes", error);
            return false;
        }
    }
}
