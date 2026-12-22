package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** What the player sees on slots: recovering bars, corner names, and the words features add to /sbu. */
final class SlotMarksGameTest {
    private static final Setting<Boolean> TIMERS = Setting.toggle("everyday.cooldowns.enabled", true);
    private static final ValueKey<String> TIMER_B = ValueKey.of("timers.b_state", String.class);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    SlotMarksGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var settings = mod.kernel().settings();
        context.runOnClient(c -> {
            // The test supplies the timers, so the feature that reads them from play stays out of the way.
            settings.override(TIMERS, false);
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        var timers = context.computeOnClient(c -> mod.session().values().publish(AbilityCooldowns.COOLDOWNS));
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                    long now = System.currentTimeMillis();
                    timers.set(new AbilityCooldowns(List.of(
                            new AbilityCooldowns.Entry("Dragon Rage", "ASPECT_OF_THE_DRAGON", now - 3_000, now + 9_000),
                            new AbilityCooldowns.Entry("Speed Boost", "ROGUE_SWORD", now - 14_000, now + 16_000))));
                });
                open();
                context.takeScreenshot("sbu-slot-marks-" + gui);
                context.setScreen(() -> null);
                context.waitTicks(4);
            }
            commands();
        } finally {
            context.runOnClient(c -> {
                timers.close();
                settings.clearOverride(TIMERS);
                c.options.guiScale().set(scale);
                c.resizeGui();
                c.gui.setScreen(null);
                mod.kernel().features().refresh();
            });
        }
    }

    private void commands() {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu timer 4m"));
        context.waitTicks(3);
        check.accept("/sbu timer 4m starts the countdown", state().equals("running"));
        context.runOnClient(c -> c.getConnection().sendCommand("sbu timer pause b"));
        context.waitTicks(3);
        check.accept("/sbu timer pause b pauses it", state().equals("paused"));
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);
        context.getInput().typeChars("/sbu timer pause");
        context.waitTicks(20);
        context.takeScreenshot("sbu-command-suggestions");
        context.setScreen(() -> null);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu timer reset b"));
        context.waitTicks(3);
        check.accept("/sbu timer reset b clears it", state().equals("idle"));
    }

    private String state() {
        return context.computeOnClient(c -> mod.session().values().get(TIMER_B).orElse(""));
    }

    private void open() {
        var chest = new SimpleContainer(27);
        chest.setItem(1, item(Items.DIAMOND_SWORD, "§6Aspect of the Dragons", "{id:'ASPECT_OF_THE_DRAGON',uuid:'m1'}"));
        chest.setItem(3, item(Items.GOLDEN_SWORD, "§aRogue Sword", "{id:'ROGUE_SWORD',uuid:'m2'}"));
        chest.setItem(5, item(Items.IRON_SWORD, "§6Hyperion", "{id:'HYPERION',uuid:'m3'}"));
        chest.setItem(10, book("sharpness", 5));
        chest.setItem(12, book("ultimate_wise", 5));
        chest.setItem(14, book("growth", 6));
        chest.setItem(16, book("dragon_hunter", 1));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> ChestMenu.threeRows(id, inventory, chest),
                        Component.literal("Slot marks"))));
        context.waitTicks(20);
    }

    private static ItemStack book(String enchantment, int level) {
        return item(Items.ENCHANTED_BOOK, "§9Enchanted Book",
                "{id:'ENCHANTED_BOOK',enchantments:{" + enchantment + ":" + level + "}}");
    }

    private static ItemStack item(Item type, String name, String data) {
        var stack = new ItemStack(type);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("§6§lLEGENDARY SWORD"))));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of((CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE,
                JsonParser.parseString(data))));
        return stack;
    }
}
