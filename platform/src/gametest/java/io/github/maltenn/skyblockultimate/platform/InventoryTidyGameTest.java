package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.items.InventoryTidy;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

record InventoryTidyGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                             SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.inventory_tidy.enabled", false);
    private static final RecipeBookType TYPE = RecipeBookType.CRAFTING;

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var player = context.computeOnClient(c -> c.player);
        boolean creative = context.computeOnClient(c -> player.getAbilities().instabuild);
        boolean open = context.computeOnClient(c -> player.getRecipeBook().isOpen(TYPE));
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, InventoryTidy.RECIPE_BOOK), restore(settings, InventoryTidy.CRAFTING_GRID)));
        try {
            if (creative) {
                world.getServer().runCommand("gamemode survival @a");
                context.waitTicks(5);
            }
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(InventoryTidy.RECIPE_BOOK, true);
                settings.override(InventoryTidy.CRAFTING_GRID, false);
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                player.getRecipeBook().setOpen(TYPE, true);
            });
            context.waitTicks(3);
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(3);
            check.accept("Inventory book starts open with button", vanilla());
            context.takeScreenshot("sbu-inventory-tidy-off");
            // Measure relative to the frame, which moves when the book closes.
            var offset = context.computeOnClient(c -> {
                var screen = c.gui.screen();
                var button = button(screen);
                var frame = ContainerStyle.frame(screen);
                return new double[] {button.getX() + button.getWidth() / 2.0 - frame.x(),
                        button.getY() + button.getHeight() / 2.0 - screen.height / 2.0};
            });
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(3);
            check.accept("Tidy inventory centred with no book or button", hidden());
            context.takeScreenshot("sbu-inventory-tidy-on");
            context.waitTicks(20);
            check.accept("Book preference survives ticking", hidden() &&
                    context.computeOnClient(c -> player.getRecipeBook().isOpen(TYPE)));
            var inventory = context.computeOnClient(c -> (InventoryScreen) c.gui.screen());
            var carried = context.computeOnClient(c -> inventory.getMenu().getCarried().copy());
            var point = context.computeOnClient(c -> {
                double scale = c.getWindow().getGuiScale();
                return new double[] {(ContainerStyle.frame(inventory).x() + offset[0]) * scale,
                        (inventory.height / 2.0 + offset[1]) * scale};
            });
            context.getInput().setCursorPos(point[0], point[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check.accept("Former button area leaves inventory and cursor alone", context.computeOnClient(c ->
                    c.gui.screen() == inventory && ItemStack.matches(carried, inventory.getMenu().getCarried()))
                    && hidden());
            context.runOnClient(c -> inventory.resize(inventory.width + 16, inventory.height + 8));
            check.accept("Resized inventory stays tidy", hidden());
            check.accept("The crafting grid stays until asked", grid(true));
            context.runOnClient(c -> {
                inventory.resize(inventory.width - 16, inventory.height - 8);
                settings.override(InventoryTidy.RECIPE_BOOK, false);
            });
            context.waitTicks(5);
            check.accept("Book setting waits for reopen", hidden() &&
                    context.computeOnClient(c -> player.getRecipeBook().isOpen(TYPE)));
            context.setScreen(() -> null);
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(3);
            check.accept("Reopening restores saved choice", vanilla());
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(InventoryTidy.CRAFTING_GRID, true));
            context.waitTicks(3);
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(3);
            check.accept("The open recipe book keeps the crafting grid", grid(true));
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(InventoryTidy.RECIPE_BOOK, true));
            context.waitTicks(3);
            craftingGrid(player);
            context.setScreen(() -> null);
            context.waitTicks(3);
            context.setScreen(() -> new CraftingScreen(new CraftingMenu(1, player.getInventory()),
                    player.getInventory(), Component.empty()));
            context.waitTicks(3);
            check.accept("Crafting table keeps book and button", vanilla());
            context.setScreen(() -> null);
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "LOBBY", null, null, null)));
            context.waitTicks(3);
            context.setScreen(() -> new InventoryScreen(player));
            context.waitTicks(3);
            check.accept("Outside SkyBlock keeps book and button", vanilla());
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                player.getRecipeBook().setOpen(TYPE, open);
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    /** The grid is empty, so it is gone; what lies in it brings it back at once. */
    private void craftingGrid(LocalPlayer player) {
        context.setScreen(() -> new InventoryScreen(player));
        context.waitTicks(3);
        check.accept("The empty crafting grid is hidden", grid(false));
        check.accept("Every other slot stays", context.computeOnClient(c -> player.inventoryMenu.slots.stream()
                .filter(slot -> slot.index > 4 && slot.index != InventoryMenu.SHIELD_SLOT).allMatch(Slot::isActive)));
        context.takeScreenshot("sbu-inventory-tidy-no-grid");
        var screen = context.computeOnClient(c -> (InventoryScreen) c.gui.screen());
        for (int index = 0; index <= 4; index++) {
            point(screen, index);
            int at = index;
            check.accept("No hover over hidden crafting slot " + at, context.computeOnClient(c ->
                    ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot() == null));
        }
        point(screen, 1);
        // Something on the cursor must not fall into a slot nobody sees, and a hotbar key must not put it there.
        carry(new ItemStack(Items.STICK));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check.accept("A click on the hidden grid keeps the item on the cursor", context.computeOnClient(c ->
                player.inventoryMenu.getCarried().is(Items.STICK) && gridEmpty(player)) && grid(false));
        carry(ItemStack.EMPTY);
        context.getInput().pressKey(InputConstants.KEY_1);
        context.waitTicks(2);
        check.accept("A hotbar key does nothing over the hidden grid", context.computeOnClient(c -> gridEmpty(player)));
        for (int index = 1; index <= 4; index++) {
            int at = index;
            context.runOnClient(c -> player.inventoryMenu.getSlot(at).set(new ItemStack(Items.STICK)));
            check.accept("An item in crafting slot " + at + " shows the grid at once", grid(true));
            context.waitTicks(1);
            point(screen, at);
            check.accept("The item in crafting slot " + at + " can be reached", context.computeOnClient(c -> {
                var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
                return hovered != null && hovered.slot().index == at;
            }));
            if (at == 1) context.takeScreenshot("sbu-inventory-tidy-grid-filled");
            context.runOnClient(c -> player.inventoryMenu.getSlot(at).set(ItemStack.EMPTY));
            check.accept("The grid goes again when it is empty " + at, grid(false));
        }
        // With a full inventory, what comes out of the grid has nowhere else to go back to.
        context.runOnClient(c -> player.inventoryMenu.getSlot(1).set(new ItemStack(Items.STICK)));
        check.accept("The grid shows what lies in it", grid(true));
        context.runOnClient(c -> {
            player.inventoryMenu.getSlot(1).set(ItemStack.EMPTY);
            player.inventoryMenu.setCarried(new ItemStack(Items.STICK));
        });
        check.accept("The grid stays while its last item is on the cursor", grid(true));
        context.runOnClient(c -> player.inventoryMenu.setCarried(ItemStack.EMPTY));
        check.accept("Then the grid goes", grid(false));
    }

    private void point(InventoryScreen screen, int index) {
        double[] at = context.computeOnClient(c -> {
            var widget = SlotWidgets.of(screen).stream().filter(slot -> slot.slot().index == index).findFirst().orElseThrow();
            double scale = c.getWindow().getGuiScale();
            return new double[] {(widget.getX() + 9) * scale, (widget.getY() + 9) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
    }

    /** The server hands it over: it takes back at the first click what only the client carries. */
    private void carry(ItemStack stack) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().inventoryMenu.setCarried(stack));
        context.waitTicks(4);
    }

    private static boolean gridEmpty(LocalPlayer player) {
        return player.inventoryMenu.slots.subList(0, 5).stream().noneMatch(Slot::hasItem);
    }

    private boolean grid(boolean shown) {
        return context.computeOnClient(c -> c.gui.screen() instanceof InventoryScreen screen
                && screen.getMenu().slots.subList(0, 5).stream().allMatch(slot -> slot.isActive() == shown)
                && InventoryPartsHook.gridHidden(screen) != shown);
    }

    private static ImageButton button(Screen screen) {
        return screen.children().stream().filter(ImageButton.class::isInstance).map(ImageButton.class::cast)
                .filter(b -> b.getClass().getSimpleName().equals("RecipeBookToggleButton")).findFirst().orElse(null);
    }

    private boolean vanilla() {
        return context.computeOnClient(c -> c.gui.screen() instanceof InventoryPartsHook.ScreenAccess access
                && button(c.gui.screen()) != null && access.sbu$book().isVisible());
    }

    private boolean hidden() {
        return context.computeOnClient(c -> {
            var screen = c.gui.screen();
            var frame = ContainerStyle.frame(screen);
            return screen instanceof InventoryScreen && button(screen) == null
                    && !((InventoryPartsHook.ScreenAccess) screen).sbu$book().isVisible()
                    && frame != null && frame.x() == (screen.width - (int) frame.width()) / 2;
        });
    }

    private static Runnable restore(SettingsStore settings, Setting<Boolean> key) {
        boolean previous = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, previous) : () -> settings.clearOverride(key);
    }
}
