package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The page keys through real key presses. The test's menu is an ordinary container, so a click shows: it takes the page
 * button onto the cursor.
 */
record PageKeysGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.page_keys.enabled", false);
    private static final int NEXT = 53;
    private static final int PREVIOUS = 45;

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            context.getInput().setCursorPos(1, 1);
            open("(2/3) Pets", true);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(3);
            check.accept("Off: an arrow key clicks nothing", carried().isEmpty());

            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            open("(2/3) Pets", true);
            check.accept("Menu keys are ready", context.computeOnClient(c -> mod.services().menuKeys().available()));
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(3);
            check.accept("Right arrow clicks Next Page", carried().equals("Next Page") && slot(NEXT).isEmpty()
                    && !slot(PREVIOUS).isEmpty());
            check.accept("The mouse stays in charge after the key", context.computeOnClient(c ->
                    c.getLastInputType().isMouse() && c.gui.screen().getFocused() == null));
            context.getInput().pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(3);
            check.accept("Nothing is clicked with an item on the cursor", carried().equals("Next Page") && !slot(PREVIOUS).isEmpty());

            open("(2/3) Pets", true);
            context.getInput().pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(3);
            check.accept("Left arrow clicks Previous Page", carried().equals("Previous Page") && !slot(NEXT).isEmpty());

            open("(2/3) Pets", true);
            check.accept("A held key's repeat is kept from the game and clicks nothing",
                    !allowed(InputConstants.KEY_RIGHT, 0, true) && carried().isEmpty());
            check.accept("With Ctrl the key is the game's", allowed(InputConstants.KEY_RIGHT, InputConstants.MOD_CONTROL, false)
                    && carried().isEmpty());

            // On the last page the key does nothing, and going back still works after it.
            open("(3/3) Pets", false);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            check.accept("The last page has no next one", carried().isEmpty());
            context.getInput().pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(3);
            check.accept("Back from the last page", carried().equals("Previous Page"));

            open("(2/3) Pets", true);
            var box = context.computeOnClient(c -> mod.menuExtras().searchBox());
            check.accept("The search box is there", box.isPresent());
            if (box.isPresent()) {
                double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
                context.getInput().setCursorPos((box.get().x() + 6) * scale, (box.get().y() + 5) * scale);
                context.waitTicks(1);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(2);
                context.getInput().pressKey(InputConstants.KEY_RIGHT);
                context.waitTicks(3);
                check.accept("Typing in the search box turns no page", context.computeOnClient(c ->
                        mod.menuExtras().searchFocused()) && carried().isEmpty());
                context.getInput().setCursorPos(1, 1);
            }

            open("Large Chest", true);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(3);
            check.accept("A chest of the player is left alone", carried().isEmpty());

            var guard = context.computeOnClient(c -> mod.services().itemGuard().add(Id.of("items.page_keys_test"),
                    (item, action) -> action == ItemGuard.Action.MENU ? Optional.of("test") : Optional.empty()));
            try {
                open("(2/3) Pets", true);
                context.getInput().pressKey(InputConstants.KEY_RIGHT);
                context.waitTicks(3);
                check.accept("An item guard stops this click like a mouse click", carried().isEmpty() && !slot(NEXT).isEmpty());
            } finally {
                context.runOnClient(c -> guard.close());
            }
        } finally {
            context.runOnClient(c -> {
                c.player.closeContainer();
                settings.clearOverride(ENABLED);
                mod.kernel().features().refresh();
                mod.session().accept(location);
            });
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(5);
            world.getServer().runCommand("clear @a minecraft:arrow");
            context.waitTicks(2);
        }
    }

    private void open(String title, boolean next) {
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(3);
        world.getServer().runCommand("clear @a minecraft:arrow");
        var menu = new SimpleContainer(54);
        menu.setItem(PREVIOUS, button("Previous Page"));
        if (next) menu.setItem(NEXT, button("Next Page"));
        SbuClientGameTest.open(context, world, menu, 6, title);
    }

    private static ItemStack button(String name) {
        ItemStack stack = new ItemStack(Items.ARROW);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private String carried() {
        return context.computeOnClient(c -> {
            var stack = c.player.containerMenu.getCarried();
            return stack.isEmpty() ? "" : stack.getHoverName().getString();
        });
    }

    private ItemStack slot(int index) {
        return context.computeOnClient(c -> c.player.containerMenu.getSlot(index).getItem().copy());
    }

    /** What the screen's own listeners say to a key the test input cannot make. */
    private boolean allowed(int key, int modifiers, boolean repeat) {
        return context.computeOnClient(c -> ScreenKeyboardEvents.allowKeyPress(c.gui.screen()).invoker()
                .allowKeyPress(c.gui.screen(), new KeyEvent(key, 0, modifiers, repeat)));
    }
}
