package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.items.SmoothSwap;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;

record SmoothSwapGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                          SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.smooth_swap.enabled", false);

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var player = context.computeOnClient(c -> c.player);
        boolean creative = context.computeOnClient(c -> player.getAbilities().instabuild);
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, SmoothSwap.DURATION), restore(settings, Appearance.REDUCE_MOTION)));
        int main = context.computeOnClient(c -> empty(player.inventoryMenu, 9, 36));
        int bar = context.computeOnClient(c -> empty(player.inventoryMenu, 36, 45));
        try {
            if (creative) world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("item replace entity @a inventory." + (main - 9) + " with minecraft:wooden_hoe");
            context.waitFor(c -> !c.player.isCreative()
                    && c.player.inventoryMenu.getSlot(main).getItem().is(Items.WOODEN_HOE), 100);
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(Appearance.REDUCE_MOTION, false);
                settings.override(SmoothSwap.DURATION, 720L);
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(5);
            check.accept("Vanilla shift-click immediate", context.computeOnClient(c ->
                    shift(c, main, bar) && SmoothSwapHook.active() == 0));
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
            long before = context.computeOnClient(c -> SmoothSwapHook.drawn());
            check.accept("Smooth shift-click immediate", context.computeOnClient(c ->
                    shift(c, bar, main) && SmoothSwapHook.active() == 1));
            context.waitFor(c -> SmoothSwapHook.drawn() > before, 40);
            check.accept("Moving picture drawn and clickable", context.computeOnClient(c ->
                    SmoothSwapHook.drawn() > before && SmoothSwapHook.active() == 1
                            && shift(c, main, bar) && SmoothSwapHook.active() == 1));
            context.waitFor(c -> SmoothSwapHook.active() == 0, 100);
            check.accept("Picture settles", context.computeOnClient(c -> SmoothSwapHook.active() == 0));
            check.accept("Reverse before closing", context.computeOnClient(c ->
                    shift(c, bar, main) && SmoothSwapHook.active() == 1));
            context.setScreen(() -> null);
            check.accept("Closing clears pictures", context.computeOnClient(c -> SmoothSwapHook.active() == 0));
        } finally {
            context.setScreen(() -> null);
            world.getServer().runCommand("item replace entity @a inventory." + (main - 9) + " with minecraft:air");
            world.getServer().runCommand("item replace entity @a hotbar." + (bar - 36) + " with minecraft:air");
            context.runOnClient(c -> {
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private static int empty(InventoryMenu menu, int start, int end) {
        for (int i = start; i < end; i++) if (!menu.getSlot(i).hasItem()) return i;
        throw new AssertionError("Need an empty survival slot in " + start + ".." + end);
    }

    private static boolean shift(Minecraft client, int from, int to) {
        var menu = client.player.inventoryMenu;
        client.gameMode.handleContainerInput(menu.containerId, from, 0, ContainerInput.QUICK_MOVE, client.player);
        return !menu.getSlot(from).hasItem() && menu.getSlot(to).getItem().is(Items.WOODEN_HOE);
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T previous = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, previous) : () -> settings.clearOverride(key);
    }
}
