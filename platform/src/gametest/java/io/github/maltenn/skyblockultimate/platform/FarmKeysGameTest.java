package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The farming keys through the game's real input: what a held key does, and that every way out of it lets go. */
record FarmKeysGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.farm_keys.enabled", false);
    /** J walks left with a tool. Without one it is the game's jump here, to see that only one of them happens. */
    private static final int LEFT = InputConstants.KEY_J;
    private static final int BREAK = InputConstants.KEY_K;

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
        int other = (slot + 1) % 9;
        var items = context.computeOnClient(c -> List.of(c.player.getInventory().getItem(slot).copy(),
                c.player.getInventory().getItem(other).copy()));
        var settings = mod.kernel().settings();
        boolean saved = context.computeOnClient(c -> settings.own(ENABLED));
        Map<KeyMapping, InputConstants.Key> bound = new HashMap<>();
        try {
            give(slot, SbuClientGameTest.skyblockItem(Items.DIAMOND_AXE, "MELON_DICER", "Melon Dicer", "LEGENDARY AXE"));
            give(other, new ItemStack(Items.STICK));
            context.runOnClient(c -> {
                for (KeyMapping mapping : c.options.keyMappings) bound.put(mapping, KeyMappingHelper.getBoundKeyOf(mapping));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
                settings.set(ENABLED, false);
                c.player.getInventory().setSelectedSlot(slot);
                // Free the two letters, then give J to the game's jump.
                for (KeyMapping mapping : c.options.keyMappings) {
                    var key = KeyMappingHelper.getBoundKeyOf(mapping);
                    if (key.equals(key(LEFT)) || key.equals(key(BREAK))) mapping.setKey(InputConstants.UNKNOWN);
                }
                c.options.keyJump.setKey(key(LEFT));
                KeyMapping.resetMapping();
            });
            context.setScreen(() -> null);
            context.waitTicks(3);
            context.getInput().holdKey(LEFT);
            context.waitTicks(2);
            check.accept("Without farming keys J jumps", jump() && !left());
            context.getInput().releaseKey(LEFT);
            context.waitTicks(2);

            context.runOnClient(c -> {
                mapping("farm_left").setKey(key(LEFT));
                mapping("farm_break").setKey(key(BREAK));
                KeyMapping.resetMapping();
            });
            context.waitTicks(3);
            check.accept("Setting a farming key turns the feature on", context.computeOnClient(c -> settings.get(ENABLED)));
            check.accept("The input hooks work", context.computeOnClient(c -> mod.services().toolKeys().available()
                    && mod.services().toolKeys().holding()));

            hold("A farming key walks left and does not jump");
            context.getInput().releaseKey(LEFT);
            context.waitTicks(1);
            check.accept("Letting go stops", still());

            hold("held before the tool goes");
            context.runOnClient(c -> c.player.getInventory().setSelectedSlot(other));
            context.waitTicks(1);
            check.accept("Another slot ends it, and J does not start jumping", still());
            context.runOnClient(c -> c.player.getInventory().setSelectedSlot(slot));
            context.waitTicks(3);
            check.accept("The tool back in hand needs a new press", still());
            context.getInput().releaseKey(LEFT);
            context.waitTicks(1);

            // The server may send the inventory at any time. That must not take the tool out of the hand.
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().inventoryMenu.sendAllDataToRemote());
            context.waitTicks(3);

            for (var screen : List.of("inventory", "chat")) {
                hold("held before the " + screen + " opens");
                context.setScreen(() -> screen.equals("chat") ? new ChatScreen("", false)
                        : new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(2);
                check.accept("The " + screen + " ends it", still());
                context.setScreen(() -> null);
                context.waitTicks(3);
                check.accept("After the " + screen + " J neither walks nor jumps while still held", still());
                context.getInput().releaseKey(LEFT);
                context.waitTicks(1);
            }

            hold("held before leaving the Garden");
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            context.waitTicks(3);
            check.accept("Leaving the Garden ends it", still());
            context.getInput().releaseKey(LEFT);
            context.getInput().holdKey(LEFT);
            context.waitTicks(2);
            check.accept("In the Hub J jumps again", jump() && !left());
            context.getInput().releaseKey(LEFT);
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden")));
            context.waitTicks(3);

            breaking();

            // Sneak by toggle keeps its own state when a farming key sneaks.
            context.runOnClient(c -> {
                mapping("farm_left").setKey(InputConstants.UNKNOWN);
                mapping("farm_sneak").setKey(key(LEFT));
                KeyMapping.resetMapping();
            });
            context.waitTicks(2);
            context.getInput().holdKey(LEFT);
            context.waitTicks(2);
            check.accept("The farming key for sneaking sneaks", context.computeOnClient(c ->
                    c.player.input.keyPresses.shift() && !c.options.keyShift.isDown()));
            context.getInput().releaseKey(LEFT);
            context.waitTicks(1);
            check.accept("and stops when it is let go", context.computeOnClient(c -> !c.player.input.keyPresses.shift()));
        } finally {
            context.getInput().releaseKey(LEFT);
            context.getInput().releaseKey(BREAK);
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                bound.forEach(KeyMapping::setKey);
                KeyMapping.resetMapping();
                c.player.getInventory().setSelectedSlot(slot);
                mod.session().accept(location);
            });
            give(slot, items.get(0));
            give(other, items.get(1));
            context.waitTicks(3);
            context.runOnClient(c -> {
                settings.set(ENABLED, saved);
                mod.kernel().features().refresh();
            });
            context.waitTicks(1);
        }
    }

    /** On both sides: an item only the client knows is gone as soon as the server sends the inventory. */
    private void give(int slot, ItemStack stack) {
        world.getServer().runOnServer(server ->
                server.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, stack.copy()));
        context.runOnClient(c -> c.player.getInventory().setItem(slot, stack.copy()));
    }

    /** The break key swings once for one press and is the attack key while it is held. */
    private void breaking() {
        var swings = new ArrayList<Boolean>();
        context.waitTicks(10);
        context.getInput().holdKey(BREAK);
        for (int i = 0; i < 3; i++) {
            context.waitTicks(1);
            swings.add(context.computeOnClient(c -> c.player.isSwinging()));
        }
        check.accept("The break key swings " + swings, swings.contains(true));
        check.accept("The game's own attack key is untouched", context.computeOnClient(c -> !c.options.keyAttack.isDown()));
        context.getInput().releaseKey(BREAK);
        context.waitTicks(1);
        check.accept("No click is left over", context.computeOnClient(c -> !ToolKeyHook.clicked(c.options.keyAttack)
                && !ToolKeyHook.breaking(c.options.keyAttack)));
    }

    private void hold(String name) {
        context.getInput().holdKey(LEFT);
        context.waitTicks(2);
        check.accept(name, left() && !jump());
    }

    private boolean still() {
        return !left() && !jump();
    }

    private boolean left() {
        return context.computeOnClient(c -> c.player.input.keyPresses.left());
    }

    private boolean jump() {
        return context.computeOnClient(c -> c.player.input.keyPresses.jump());
    }

    private static InputConstants.Key key(int code) {
        return InputConstants.Type.KEYBOARD.getOrCreate(code);
    }

    private static KeyMapping mapping(String name) {
        return Arrays.stream(Minecraft.getInstance().options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate." + name)).findFirst().orElseThrow();
    }
}
