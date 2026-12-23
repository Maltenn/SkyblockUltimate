package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.item.CooldownShadeHook;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Reads which of four stacks on cooldown the game still shades, in the inventory and in the hotbar. */
record ShortbowOverlayGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                               SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.shortbow_overlay.enabled", true);
    private static final String INSTANT = "§5Shortbow: Instantly shoots!";
    private static final int SHORTBOW = 0;
    private static final int BOW = 1;
    private static final int PEARL = 2;
    private static final int PEARL_WITH_LINE = 3;
    private static final int COUNT = 4;

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var settings = mod.kernel().settings();
        boolean overridden = context.computeOnClient(c -> settings.isOverridden(ENABLED));
        boolean value = context.computeOnClient(c -> settings.get(ENABLED));
        var server = world.getServer();
        List<ItemStack> saved = server.computeOnServer(s -> {
            var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
            var stacks = new ArrayList<ItemStack>();
            for (int i = 0; i < COUNT; i++) stacks.add(inventory.getItem(i).copy());
            return stacks;
        });
        try {
            if (creative) server.runCommand("gamemode survival @a");
            server.runOnServer(s -> {
                var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
                inventory.setItem(SHORTBOW, SbuClientGameTest.skyblockItem(Items.BOW, "JUJU_SHORTBOW", "§5Juju Shortbow",
                        "§7Damage: §c+310", "", INSTANT, "", "§5§lEPIC BOW"));
                inventory.setItem(BOW, SbuClientGameTest.skyblockItem(Items.BOW, "RUNAANS_BOW", "§6Runaan's Bow",
                        "§7Shoots §b3§7 arrows at a time!", "", "§6§lLEGENDARY BOW"));
                inventory.setItem(PEARL, SbuClientGameTest.skyblockItem(Items.ENDER_PEARL, "ENDER_PEARL",
                        "§fEnder Pearl", "§f§lCOMMON"));
                inventory.setItem(PEARL_WITH_LINE, SbuClientGameTest.skyblockItem(Items.ENDER_PEARL, "TEST_PEARL",
                        "§fTest Pearl", INSTANT, "", "§f§lCOMMON"));
            });
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(8);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(3);
            shaded("On", Set.of(BOW, PEARL, PEARL_WITH_LINE));

            enable(false);
            shaded("Off", Set.of(SHORTBOW, BOW, PEARL, PEARL_WITH_LINE));
            enable(true);
            shaded("On again", Set.of(BOW, PEARL, PEARL_WITH_LINE));

            // The same stack objects with other lore: the answer follows.
            lore(SHORTBOW, "§5§lEPIC BOW");
            lore(BOW, INSTANT, "", "§6§lLEGENDARY BOW");
            shaded("Lore swapped", Set.of(SHORTBOW, PEARL, PEARL_WITH_LINE));

            context.runOnClient(c -> mod.session().accept(new Facts.Location("lobby", "LOBBY", null, null, null)));
            context.waitTicks(3);
            shaded("Outside SkyBlock", Set.of(SHORTBOW, BOW, PEARL, PEARL_WITH_LINE));
            check.accept("Cooldown shade hook works", context.computeOnClient(c -> CooldownShadeHook.status().equals("ok")));
        } finally {
            context.setScreen(() -> null);
            server.runOnServer(s -> {
                var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
                for (int i = 0; i < COUNT; i++) inventory.setItem(i, saved.get(i));
            });
            context.runOnClient(c -> {
                var cooldowns = c.player.getCooldowns();
                cooldowns.removeCooldown(cooldowns.getCooldownGroup(new ItemStack(Items.BOW)));
                cooldowns.removeCooldown(cooldowns.getCooldownGroup(new ItemStack(Items.ENDER_PEARL)));
                mod.session().accept(previous);
                if (overridden) settings.override(ENABLED, value);
                else settings.clearOverride(ENABLED);
                mod.kernel().features().refresh();
            });
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private void enable(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, on);
            mod.kernel().features().refresh();
        });
    }

    private void lore(int slot, String... lines) {
        context.runOnClient(c -> c.player.getInventory().getItem(slot).set(DataComponents.LORE,
                new ItemLore(java.util.Arrays.stream(lines).map(line -> (Component) Component.literal(line)).toList())));
    }

    private void shaded(String when, Set<Integer> expected) {
        Set<Integer> menu = context.computeOnClient(c -> {
            cooldowns(c);
            var shaded = new TreeSet<Integer>();
            for (var widget : SlotWidgets.of(c.gui.screen())) {
                int slot = widget.slot().getContainerSlot();
                if (widget.slot().container != c.player.getInventory() || slot >= COUNT) continue;
                var probe = new Probe(c);
                widget.extractRenderState(probe);
                if (probe.shaded) shaded.add(slot);
            }
            return shaded;
        });
        check.accept(when + ": shaded in the inventory " + menu, menu.equals(expected));
        // Hud.extractSlot draws its stacks through this same call.
        Set<Integer> hotbar = context.computeOnClient(c -> {
            cooldowns(c);
            var shaded = new TreeSet<Integer>();
            for (int slot = 0; slot < COUNT; slot++) {
                var probe = new Probe(c);
                probe.itemDecorations(c.font, c.player.getInventory().getItem(slot), 0, 0);
                if (probe.shaded) shaded.add(slot);
            }
            return shaded;
        });
        check.accept(when + ": shaded in the hotbar " + hotbar, hotbar.equals(expected));
    }

    private static void cooldowns(Minecraft client) {
        client.player.getCooldowns().addCooldown(new ItemStack(Items.BOW), 200);
        client.player.getCooldowns().addCooldown(new ItemStack(Items.ENDER_PEARL), 200);
    }

    /** Notes the game's half-transparent white fill without submitting a frame. */
    private static final class Probe extends GuiGraphicsExtractor {
        private boolean shaded;

        Probe(Minecraft client) {
            super(client, new GuiRenderState(), -1, -1);
        }

        @Override
        public void fill(GuiPipeline pipeline, int x0, int y0, int x1, int y1, int color) {
            if (color == Integer.MAX_VALUE) shaded = true;
        }
    }
}
