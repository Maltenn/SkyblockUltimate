package io.github.maltenn.skyblockultimate.platform;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.items.Wardrobe;
import io.github.maltenn.skyblockultimate.features.performance.PlayerArmor;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.GameType;

/** The Wardrobe's sets on the player's model: dye, trim, a skull with a skin, another page, the armor filter. */
record WardrobeGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> FILTER = Setting.toggle("performance.armor.enabled", false);

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        GameType mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        world.getServer().runCommand("gamemode survival @a");
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.session().accept(new Facts.Chat(GameText.of("You are playing on profile: Cherry"), false));
            mod.session().accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000001161"), false));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            for (int gui : new int[] {2, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                long before = builds();
                page(2);
                page(1);
                String at = " at GUI scale " + gui;
                String[] names = {"dyed", "trim", "skull", "mixed"};
                context.getInput().setCursorPos(2, 2);
                context.waitTicks(15);
                context.takeScreenshot("sbu-wardrobe-page-" + gui);
                check.accept("the page's sets stand side by side on the model" + at, drawing() && panel(146));
                for (int col = 0; col < names.length; col++) {
                    hover(9 + col);
                    context.takeScreenshot("sbu-wardrobe-" + names[col] + "-" + gui);
                    check.accept("the " + names[col] + " set shows on the model" + at,
                            drawing() && inside(gui == 2 ? 176 : 146)); // whole names where there is room, wrapped at 4
                }
                long made = builds() - before;
                check.accept("each set is prepared once, also after a refresh: " + made + at, made <= 6);
                // The list itself does not fit beside the menu at GUI scale 4 (issue #1130).
                if (gui == 2) {
                    context.runOnClient(c -> mod.kernel().settings().set(Wardrobe.VIEW, "all"));
                    row(4, "sbu-wardrobe-other-page-" + gui, at);
                    context.runOnClient(c -> mod.kernel().settings().set(Wardrobe.VIEW, "page"));
                }
            }
            settings(true);
            hover(10);
            context.takeScreenshot("sbu-wardrobe-armor-filter");
            check.accept("the set shows with our own armor hidden", drawing());
            settings(false);
            context.runOnClient(c -> mod.kernel().settings().set(Wardrobe.MODEL, false));
            hover(10);
            context.takeScreenshot("sbu-wardrobe-icons");
            check.accept("icons with the model off", !drawing() && inside(146));
        } finally {
            settings(false);
            context.runOnClient(c -> {
                mod.kernel().settings().set(Wardrobe.MODEL, true);
                mod.kernel().settings().set(Wardrobe.VIEW, "page");
            });
            close();
            context.runOnClient(c -> {
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            world.getServer().runCommand("gamemode " + mode.getName() + " @a");
            context.waitTicks(5);
        }
    }

    private void settings(boolean on) {
        context.runOnClient(c -> {
            var settings = mod.kernel().settings();
            settings.set(PlayerArmor.WHO, on ? "self" : "others");
            settings.set(PlayerArmor.WHERE, on ? "everywhere" : "busy");
            settings.set(PlayerArmor.HEADS, on);
            settings.set(FILTER, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
    }

    private void page(int page) {
        var chest = world.getServer().computeOnServer(server -> chest(server.registryAccess(), page));
        SbuClientGameTest.open(context, world, chest, 6, "Armor Sets (" + page + "/2)");
        context.waitTicks(3);
    }

    static SimpleContainer chest(RegistryAccess registries, int page) {
        var chest = new SimpleContainer(54);
        if (page == 1) {
            set(chest, 0, "Ancient Strong Dragon", new Item[] {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS}, 0xD91E41, 0xE09419, 0xF0D124, 0x2EA053);
            set(chest, 1, "Fierce Sorrow", new Item[] {Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS, Items.GOLDEN_BOOTS});
            for (int row = 1; row < 4; row++) {
                var stack = chest.getItem(9 * row + 1);
                stack.set(DataComponents.TRIM, new ArmorTrim(
                        registries.lookupOrThrow(Registries.TRIM_MATERIAL).get(Identifier.withDefaultNamespace("redstone")).orElseThrow(),
                        registries.lookupOrThrow(Registries.TRIM_PATTERN).get(Identifier.withDefaultNamespace("silence")).orElseThrow()));
                stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, row == 1);
            }
            set(chest, 2, "Ancient Necron's", new Item[] {Items.PLAYER_HEAD, Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS}, -1, 0xE7413C, 0xE75C3C, 0xE76E3C);
            chest.getItem(2).set(DataComponents.PROFILE, skin());
            chest.setItem(3, item(Items.GOLD_BLOCK, "Crown of Avarice"));
            chest.setItem(12, item(Items.ELYTRA, "Loving Aurora Chestplate"));
            chest.setItem(30, item(Items.CHAINMAIL_BOOTS, "Farmer Boots"));
        } else {
            set(chest, 0, "Heroic Glacite", new Item[] {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                    Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS});
        }
        for (int col = 0; col < 9; col++) {
            boolean used = !chest.getItem(9 + col).isEmpty();
            String color = page == 1 && col == 1 ? "lime_dye" : used ? "pink_dye" : "gray_dye";
            var dye = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(color)));
            String state = page == 1 && col == 1 ? "Equipped" : used ? "Ready" : "Empty";
            dye.set(DataComponents.CUSTOM_NAME, Component.literal("Slot " + (9 * (page - 1) + col + 1) + ": " + state));
            chest.setItem(36 + col, dye);
        }
        return chest;
    }

    private static void set(SimpleContainer chest, int col, String name, Item[] items, int... dyes) {
        String[] words = {" Helmet ✪✪✪✪✪", " Chestplate ✪✪✪✪✪", " Leggings ✪✪✪✪✪", " Boots ✪✪✪✪✪"};
        for (int row = 0; row < 4; row++) {
            var stack = item(items[row], name + words[row]);
            if (row < dyes.length && dyes[row] >= 0) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(dyes[row]));
            chest.setItem(9 * row + col, stack);
        }
    }

    private static ItemStack item(Item item, String name) {
        return SbuClientGameTest.skyblockItem(item, name.replaceAll("[^A-Za-z ]", "").strip().replace(' ', '_').toUpperCase(java.util.Locale.ROOT),
                name, "Health: +320", "Defense: +110 (+20)", "Strength: +25", "Crit Damage: +35%", "Intelligence: +60",
                "Speed: +10", "Ferocity: +5", "", "LEGENDARY DUNGEON ARMOR");
    }

    /** A head with a skin from the game's own files: no download in a test. */
    private static ResolvableProfile skin() {
        return ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"name\":\"sbu_test\",\"texture\":\"minecraft:entity/player/wide/makena\",\"model\":\"wide\"}")).getOrThrow();
    }

    private long builds() {
        return context.computeOnClient(c -> mod.hud().painter().figureCounts()[0]);
    }

    private boolean drawing() {
        long before = context.computeOnClient(c -> mod.hud().painter().figureCounts()[1]);
        context.waitTicks(25); // past the second at which panels ask again
        return context.computeOnClient(c -> mod.hud().painter().figureCounts()[1]) > before;
    }

    /** Whether the panel beside the menu is on the screen and narrow enough. */
    private boolean panel(float widest) {
        return context.computeOnClient(c -> {
            Rect panel = mod.menuExtras().panelBounds().orElse(null);
            return panel != null && panel.width() <= widest && panel.x() >= 0 && panel.y() >= 0
                    && panel.right() <= c.getWindow().getGuiScaledWidth()
                    && panel.bottom() <= c.getWindow().getGuiScaledHeight();
        });
    }

    /** Whether the hover card stands on the screen, off the list, and is narrow enough. */
    private boolean inside(float widest) {
        return context.computeOnClient(c -> {
            Rect card = mod.menuExtras().hoverBounds().orElse(null);
            Rect panel = mod.menuExtras().panelBounds().orElse(null);
            return card != null && card.width() <= widest && card.x() >= 0 && card.y() >= 0
                    && card.right() <= c.getWindow().getGuiScaledWidth()
                    && card.bottom() <= c.getWindow().getGuiScaledHeight() && (panel == null || !card.intersects(panel));
        });
    }

    private void hover(int slot) {
        double[] at = SbuClientGameTest.slotCentre(context, slot, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(4);
    }

    /** The panel once it has kept its place for half a second: names and prices that arrive late widen it. */
    private Rect settledPanel() {
        Rect last = null;
        for (int tries = 0; tries < 20; tries++) {
            Rect now = context.computeOnClient(c -> mod.menuExtras().panelBounds().orElse(null));
            if (now != null && now.equals(last)) return now;
            last = now;
            context.waitTicks(10);
        }
        return last;
    }

    /** Points at the panel's row for the set on the page that is not open. */
    private void row(int index, String picture, String at) {
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(15);
        Rect panel = settledPanel();
        double[] spot = panel == null ? null : context.computeOnClient(c -> {
            Object last = null;
            int seen = -1;
            for (float y = 1; y < panel.height(); y++) {
                var part = mod.services().menuPanels().partAt(panel.width() / 2, y).filter(p -> p.card().isPresent()).orElse(null);
                if (part != null && part != last && ++seen == index) {
                    double gui = c.getWindow().getGuiScale();
                    return new double[] {(panel.x() + panel.width() / 2) * gui, (panel.y() + y + 3) * gui};
                }
                if (part != null) last = part;
            }
            return null;
        });
        if (spot != null) {
            context.getInput().setCursorPos(spot[0], spot[1]);
            context.waitTicks(4);
            context.takeScreenshot(picture);
        }
        boolean drawn = spot != null && drawing();
        boolean fits = spot != null && inside(200);
        String seen = drawn && fits ? "" : context.computeOnClient(c -> " (row at " + (spot == null ? "none" : (int) spot[0] + " " + (int) spot[1])
                + ", drawn " + drawn + ", fits " + fits + ", card " + mod.menuExtras().hoverBounds() + ", panel " + mod.menuExtras().panelBounds()
                + ", panel when aimed " + panel + ")");
        check.accept("a set of another page shows from its row" + at + seen, drawn && fits);
    }

    private void close() {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(4);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }
}
