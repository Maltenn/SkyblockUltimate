package io.github.maltenn.skyblockultimate.platform.menu;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * The one answer to "are this menu and these items SkyBlock's?". Hypixel's other games draw their menus with a resource
 * pack (Marc's Ravengard pictures of 2026-12-31 and 2027-01-01), so there the inventory, chests, their tooltips, sounds and
 * the held item's name stay the game's. Whatever of ours touches an inventory or a menu and is no feature with a SkyBlock
 * scope asks here. A world of the player's own keeps our look, and so do our own screens, everywhere.
 * Client thread only.
 */
public final class SkyblockMenus {
    private static Supplier<GameContext> context = () -> GameContext.NOWHERE;
    private static BooleanSupplier located = () -> false;
    private static boolean elsewhere;

    private SkyblockMenus() {
    }

    /** @param placed whether Hypixel has said where the player is since this connection began */
    public static void install(Supplier<GameContext> where, BooleanSupplier placed) {
        context = where;
        located = placed;
    }

    /** Once per client tick. */
    public static void tick(Minecraft client) {
        var server = client.hasSingleplayerServer() ? null : client.getCurrentServer();
        boolean remote = client.level != null && !client.hasSingleplayerServer();
        elsewhere = next(elsewhere, context.get(), located.getAsBoolean(), remote,
                server != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel"));
    }

    /**
     * Every warp is a new connection, and Hypixel names the place a moment later: until then the last answer holds, so that
     * nothing flashes on the way from one island to the next.
     */
    static boolean next(boolean last, GameContext where, boolean placed, boolean remote, boolean hypixel) {
        if (placed) {
            return !where.onSkyblock();
        }
        return remote && (last || !(where.onHypixel() || hypixel));
    }

    /** Whether the player is on a server, in something that is not SkyBlock. */
    public static boolean elsewhere() {
        return elsewhere;
    }

    /** Whether {@code screen} is an inventory or menu of something that is not SkyBlock: nothing of ours goes on it. */
    public static boolean theirs(Screen screen) {
        return elsewhere && screen instanceof AbstractContainerScreen<?> && !(screen instanceof ClientOnlyScreen);
    }
}
