package io.github.maltenn.skyblockultimate.platform;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * The item cards (design-language.md 9.6): items with lore in Hypixel's wording, hovered with the
 * real pointer, at GUI scales 2 to 4. Prices are fixed ones put into the price tables, the example of
 * docs/design/overhaul/estimated-value.md. {@code -PsbuTooltips} runs only this.
 */
final class TooltipGameTest {
    private static final int HYPERION = 0;
    private static final int CLEAN = 1;
    private static final int CHESTPLATE = 2;
    private static final int DRILL = 3;
    private static final int ACCESSORY = 4;
    private static final int PET = 5;
    private static final int MATERIAL = 6;
    private static final int MENU = 7;
    private static final int BOOK = 8;
    private static final String[] NAMES = {"hyperion-maxed", "hyperion-clean", "chestplate", "drill", "accessory", "pet",
        "material", "menu", "book"};
    /** The frame Hypixel's resource pack puts on each item (live, 2026-12-21); one has none. */
    private static final String[] FRAMES = {"mythic", null, "legendary", "legendary", "epic", "legendary", "rare",
        "common", "legendary"};

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    /** Where the pointer is, in window pixels. */
    private double[] pointer = new double[2];

    TooltipGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    /** @param every every item, look and scale; else the few shots of the full run */
    void run(boolean every) {
        int scaleBefore = context.computeOnClient(client -> client.options.guiScale().get());
        context.computeOnClient(client -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().settings().set(Appearance.LOOK, "lite");
            mod.kernel().settings().set(Appearance.LOOK, "overhaul");
            prices(mod);
            return null;
        });
        context.waitTicks(5);
        world.getServer().runCommand("gamerule show_advancement_messages false");
        open();
        context.runOnClient(client -> client.gui.toastManager().clear());

        for (int item = 0; item < NAMES.length; item++) {
            scale(3);
            hover(item);
            long before = VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS);
            context.waitTicks(3);
            check.accept("our tooltip draws the " + NAMES[item],
                    VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS) > before);
            if (every || item == HYPERION) {
                shot(NAMES[item]);
            }
        }
        hover(HYPERION);
        shift(() -> shot("hyperion-maxed-shift"));
        context.getInput().holdControl();
        context.waitTicks(10);
        shot("hyperion-maxed-ctrl");
        context.getInput().releaseControl();
        context.waitTicks(5);
        if (every) {
            hover(MATERIAL);
            shift(() -> shot("material-shift"));
            hover(DRILL);
            shift(() -> shot("drill-shift"));
            hover(PET);
            shift(() -> shot("pet-shift"));
            // The gold glint and the ultimate's glint: one loop in eight frames.
            hover(HYPERION);
            for (int i = 0; i < 8; i++) {
                shot("rainbow-" + i);
                context.waitTicks(9);
            }
            scale(2);
            for (int item : new int[] {HYPERION, DRILL, CHESTPLATE}) {
                hover(item);
                shot(NAMES[item] + "-scale2");
            }
        }
        // At GUI scale 4 the maxed sword is taller than the screen: the wheel scrolls its middle.
        scale(4);
        hover(HYPERION);
        shot("hyperion-maxed-scale4");
        boolean used = context.computeOnClient(client -> TooltipStyle.wheel(-40));
        check.accept("a tooltip taller than the screen scrolls", used);
        context.waitTicks(10);
        shot("hyperion-maxed-scale4-scrolled");
        if (every) {
            hover(DRILL);
            shot("drill-scale4");
            shift(() -> shot("drill-scale4-shift"));
        }
        hover(MATERIAL);
        check.accept("a tooltip that fits leaves the wheel to the screen",
                !context.computeOnClient(client -> TooltipStyle.wheel(-1)));

        scale(3);
        foreignFrame();
        look("lite");
        for (int item : every ? new int[] {HYPERION, CHESTPLATE, DRILL, PET, MATERIAL, MENU} : new int[] {HYPERION}) {
            hover(item);
            shot("lite-" + NAMES[item]);
        }
        if (every) {
            hover(HYPERION);
            shift(() -> shot("lite-hyperion-maxed-shift"));
        }
        look("classic");
        for (int item : every ? new int[] {HYPERION, CHESTPLATE, DRILL, PET, MATERIAL, MENU} : new int[] {HYPERION}) {
            hover(item);
            long before = VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS);
            context.waitTicks(3);
            // Round 11 (Marc): the item card is in all three looks; a menu icon keeps the game's tooltip.
            check.accept("Classic draws the " + NAMES[item] + (item == MENU ? " itself" : " as a card"),
                    VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS) > before == (item != MENU));
            check.accept("nothing is drawn over the " + NAMES[item] + "'s tooltip", covered());
            shot("classic-" + NAMES[item]);
        }
        look("overhaul");
        compare(every);
        check.accept("item tooltips never failed", !VanillaStyle.broken(VanillaStyle.Area.TOOLTIPS));
        context.computeOnClient(client -> {
            mod.kernel().settings().set(Appearance.LOOK, "overhaul");
            return null;
        });
        context.setScreen(() -> null);
        scale(scaleBefore);
    }

    /** Hold V over gear: what it changes against the worn chestplate, the sword and the drill of the hotbar. */
    private void compare(boolean every) {
        gear(item(Items.LEATHER_CHESTPLATE, "§6Necron's Chestplate",
                "{id:'POWER_WITHER_CHESTPLATE',uuid:'w1',enchantments:{growth:5,protection:7}}",
                "§7Gear Score: §d450 §8(1,480)", "§7Strength: §c+40 §8(+128.8)", "§7Crit Damage: §c+30% §8(+96.6%)",
                "§7Health: §a+335 §8(+1,078.7)", "§7Defense: §a+175 §8(+563.5)", "§7Intelligence: §a+10 §8(+32.2)", "",
                "§9Growth V§9, §9Protection VII", "", "§6Full Set Bonus: Witherborn §7(4/4)",
                "§6§lLEGENDARY DUNGEON CHESTPLATE"), hyperion(false),
                item(Items.PRISMARINE_SHARD, "§6Titanium Drill DR-X655", "{id:'TITANIUM_DRILL_4',uuid:'w2',"
                        + "enchantments:{efficiency:5,fortune:3}}", "§8Breaking Power 9", "", "§7Damage: §c+75",
                        "§7Mining Speed: §a+1,600", "§7Mining Fortune: §a+190", "", "§9Efficiency V", "§9Fortune III", "",
                        "§6§lLEGENDARY DRILL"));
        int[] items = every ? new int[] {CHESTPLATE, HYPERION, DRILL, MATERIAL} : new int[] {CHESTPLATE, HYPERION};
        hover(CHESTPLATE);
        check.accept("without the key a tooltip is the usual one", !told("Compared with"));
        context.getInput().holdKey(InputConstants.KEY_V);
        context.waitTicks(5);
        for (int item : items) {
            hover(item);
            check.accept("the " + NAMES[item] + (item == MATERIAL ? " is no gear to compare" : " is compared with yours"),
                    told("Compared with") == (item != MATERIAL));
            shot("compare-" + NAMES[item]);
        }
        hover(CHESTPLATE);
        context.getInput().holdShift();
        context.waitTicks(5);
        context.getInput().releaseShift();
        context.waitTicks(5);
        check.accept("Shift pins the item", told("Pinned to compare with"));
        shot("compare-pinned");
        context.getInput().holdShift();
        context.waitTicks(5);
        context.getInput().releaseShift();
        context.waitTicks(5);
        check.accept("Shift again takes the pin away", told("Compared with"));
        if (every) {
            for (String look : List.of("lite", "classic")) {
                look(look);
                for (int item : new int[] {CHESTPLATE, HYPERION}) {
                    hover(item);
                    shot(look + "-compare-" + NAMES[item]);
                }
            }
        }
        context.getInput().releaseKey(InputConstants.KEY_V);
        context.waitTicks(5);
        gear(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
    }

    private void gear(ItemStack chest, ItemStack sword, ItemStack drill) {
        // The mod reads what the player carries while no menu is open.
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.closeContainer();
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            player.getInventory().setItem(1, sword);
            player.getInventory().setItem(2, drill);
        });
        context.waitTicks(20);
        open();
        SbuClientGameTest.clearToasts(context);
    }

    /** Whether the tooltip of the hovered item says this. */
    private boolean told(String text) {
        return context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return false;
            var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
            return hovered != null && Screen.getTooltipFromItem(client, hovered.slot().getItem()).stream()
                    .anyMatch(line -> line.getString().contains(text));
        });
    }

    /** Another pack's frame is the game's to draw, and still nothing of ours goes on top of it. */
    private void foreignFrame() {
        frame(MATERIAL, Identifier.fromNamespaceAndPath("other_pack", "fancy"));
        hover(MATERIAL);
        long before = VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS);
        context.waitTicks(3);
        check.accept("a tooltip with another pack's frame stays the game's",
                VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS) == before);
        check.accept("nothing is drawn over another pack's tooltip", covered());
        check.accept("a tooltip of the game leaves the wheel to the screen",
                !context.computeOnClient(client -> TooltipStyle.wheel(-1)));
        frame(MATERIAL, Identifier.fromNamespaceAndPath("hypixel_skyblock", FRAMES[MATERIAL]));
    }

    private void frame(int item, Identifier frame) {
        world.getServer().runOnServer(server -> {
            var menu = server.getPlayerList().getPlayers().getFirst().containerMenu;
            ItemStack stack = menu.getSlot(slot(item)).getItem().copy();
            stack.set(DataComponents.TOOLTIP_STYLE, frame);
            menu.getSlot(slot(item)).set(stack);
            menu.broadcastChanges();
        });
        context.waitTicks(5);
    }

    /** Whether the tooltip's place, right of the pointer, is known to be covered. */
    private boolean covered() {
        return context.computeOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            return TooltipStyle.covers((int) (pointer[0] / scale) + 40, (int) (pointer[1] / scale), 1, 1);
        });
    }

    private void look(String look) {
        context.computeOnClient(client -> {
            mod.kernel().settings().set(Appearance.LOOK, look);
            return null;
        });
        context.waitTicks(5);
    }

    private void shot(String name) {
        context.takeScreenshot("tooltips-" + name);
    }

    private void shift(Runnable body) {
        context.getInput().holdShift();
        context.waitTicks(10);
        body.run();
        context.getInput().releaseShift();
        context.waitTicks(10);
    }

    private void scale(int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
            if (scale > 0 && client.getWindow().getGuiScale() != scale) {
                client.getWindow().setGuiScale(scale);
            }
        });
        context.waitTicks(5);
    }

    private void open() {
        SimpleContainer container = new SimpleContainer(27);
        ItemStack[] stacks = {hyperion(true), hyperion(false), chestplate(), drill(), accessory(), pet(), material(),
            menu(), book()};
        for (int i = 0; i < stacks.length; i++) {
            if (FRAMES[i] != null) {
                stacks[i].set(DataComponents.TOOLTIP_STYLE,
                        Identifier.fromNamespaceAndPath("hypixel_skyblock", FRAMES[i]));
            }
            container.setItem(slot(i), stacks[i]);
        }
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, container),
                    Component.literal("Ender Chest (1/9)")));
        });
        context.waitTicks(20);
    }

    /** Three to a row at the left, so the card has room beside the menu. */
    private static int slot(int item) {
        return item / 3 * 9 + item % 3;
    }

    private void hover(int item) {
        double[] at = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            for (var widget : io.github.maltenn.skyblockultimate.platform.item.SlotWidgets.of(screen)) {
                if (!(widget.slot().container instanceof Inventory) && widget.slot().getContainerSlot() == slot(item)) {
                    return new double[] {(widget.getX() + 9) * scale, (widget.getY() + 9) * scale};
                }
            }
            return null;
        });
        check.accept("the " + NAMES[item] + " is in a slot", at != null);
        if (at != null) {
            context.getInput().setCursorPos(at[0], at[1]);
            pointer = at;
        }
        context.waitTicks(8);
    }

    // ---- prices ----

    static void prices(SkyblockUltimateClient mod) {
        prices(mod, Map.of(), Map.of());
    }

    /** The fixed prices, and these for the ids they do not name. */
    static void prices(SkyblockUltimateClient mod, Map<String, double[]> moreBazaar, Map<String, Double> moreBins) {
        Map<String, double[]> bazaar = new HashMap<>();
        bazaar.put("RECOMBOBULATOR_3000", new double[] {7_600_000, 7_480_000});
        bazaar.put("HOT_POTATO_BOOK", new double[] {120_000, 112_000});
        bazaar.put("FUMING_POTATO_BOOK", new double[] {1_600_000, 1_550_000});
        bazaar.put("PERFECT_SAPPHIRE_GEM", new double[] {16_500_000, 16_100_000});
        bazaar.put("PERFECT_AMBER_GEM", new double[] {14_200_000, 13_900_000});
        bazaar.put("PERFECT_JADE_GEM", new double[] {13_800_000, 13_500_000});
        bazaar.put("PERFECT_TOPAZ_GEM", new double[] {15_100_000, 14_800_000});
        bazaar.put("FLAWLESS_JASPER_GEM", new double[] {3_100_000, 3_000_000});
        bazaar.put("FLAWLESS_AMETHYST_GEM", new double[] {2_400_000, 2_300_000});
        bazaar.put("WITHER_BLOOD", new double[] {2_400_000, 2_200_000});
        bazaar.put("ESSENCE_WITHER", new double[] {2_805.97, 2_700});
        for (String star : List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH")) {
            bazaar.put(star + "_MASTER_STAR", new double[] {32_000_000, 31_000_000});
        }
        for (String enchant : List.of("SHARPNESS_7", "CRITICAL_7", "GIANT_KILLER_7", "ENDER_SLAYER_7")) {
            bazaar.put("ENCHANTMENT_" + enchant, new double[] {19_000_000, 18_000_000});
        }
        for (String enchant : List.of("FIRST_STRIKE_4", "LUCK_7", "LOOTING_5", "SMITE_7", "EXECUTE_6", "VAMPIRISM_6",
                "VENOMOUS_6", "DRAGON_HUNTER_5", "LETHALITY_6", "PROSECUTE_6", "GROWTH_6", "PROTECTION_6", "GROWTH_7",
                "PROTECTION_7", "REJUVENATE_5", "CHAMPION_1", "CLEAVE_6", "CUBISM_6", "EXPERIENCE_5", "FIRE_ASPECT_3",
                "IMPALING_3", "SCAVENGER_5", "THUNDERLORD_7", "COMPACT_1", "EXPERIENCE_4", "SMELTING_TOUCH_1", "THORNS_3",
                "TRUE_PROTECTION_1", "FORTUNE_4", "PRISTINE_5", "EFFICIENCY_6", "EFFICIENCY_7")) {
            bazaar.put("ENCHANTMENT_" + enchant, new double[] {1_400_000, 1_350_000});
        }
        bazaar.put("ENCHANTMENT_ULTIMATE_WISE_5", new double[] {10_800_000, 10_100_000});
        bazaar.put("ENCHANTMENT_ULTIMATE_LEGION_5", new double[] {96_000_000, 94_000_000});
        bazaar.put("ENCHANTED_DIAMOND_BLOCK", new double[] {209_412.6, 201_873.4});
        Map<String, Double> bins = new HashMap<>();
        bins.put("HYPERION", 1_020_000_000d);
        bins.put("NECRON_CHESTPLATE", 48_000_000d);
        bins.put("POWER_WITHER_CHESTPLATE", 48_000_000d);
        bins.put("TITANIUM_DRILL_4", 410_000_000d);
        bins.put("MITHRIL_FUEL_TANK", 4_900_000d);
        bins.put("GOBLIN_OMELETTE_SUNNY_SIDE", 21_500_000d);
        bazaar.put("DWARVEN_GEODE", new double[] {2_100_000, 1_950_000});
        bins.put("PRECURSOR_GEAR", 610_000d);
        bins.put("THE_ART_OF_WAR", 18_000_000d);
        bins.put("IMPLOSION_SCROLL", 251_000_000d);
        bins.put("WITHER_SHIELD_SCROLL", 254_000_000d);
        bins.put("SHADOW_WARP_SCROLL", 249_000_000d);
        bins.put("MASTER_SKULL_TIER_5", 34_500_000d);
        bins.put("GOLDEN_DRAGON;4", 1_040_000_000d);
        bins.put("PET_SKIN_GOLDEN_DRAGON_ANUBIS", 310_000_000d);
        Map<String, double[]> averages = new HashMap<>();
        averages.put("HYPERION", new double[] {1_031_000_000d, 1_027_500_000d});
        averages.put("GOLDEN_DRAGON;4", new double[] {1_052_000_000d, 1_061_000_000d});
        averages.put("ASPECT_OF_THE_DRAGON", new double[] {4_000_000d, 4_000_000d});
        moreBazaar.forEach(bazaar::putIfAbsent);
        moreBins.forEach(bins::putIfAbsent);
        Prices service = mod.kernel().services().get(Prices.class);
        install(service, "bazaar", bazaarTable(bazaar));
        install(service, "lowestBin", bins);
        install(service, "averages", averages);
        // Read before the lowest BIN for what a craft costs, so live prices here would decide the test.
        install(service, "cleanBin", Map.of());
    }

    /** The Bazaar feed holds prices and order books together (since #861) with the time of the last rebuild; the test has prices only. */
    private static Object bazaarTable(Map<String, double[]> prices) {
        try {
            var type = Class.forName("io.github.maltenn.skyblockultimate.core.price.PriceTables$BazaarTable");
            var make = type.getDeclaredConstructor(Map.class, Map.class, Optional.class);
            make.setAccessible(true);
            return make.newInstance(Map.copyOf(prices), Map.of(), Optional.empty());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("The Bazaar table changed shape", e);
        }
    }

    /** A Bazaar with orders on both sides: item, best offer, best order, and how many are bought and sold a day at once. */
    static void market(SkyblockUltimateClient mod, String... rows) {
        var products = new StringBuilder("{\"lastUpdated\":").append(System.currentTimeMillis()).append(",\"products\":{");
        for (String row : rows) {
            String[] part = row.split(" ");
            if (products.charAt(products.length() - 1) == '}') products.append(',');
            products.append(String.format(Locale.ROOT, "\"%1$s\":{\"product_id\":\"%1$s\","
                    + "\"buy_summary\":[{\"amount\":71680,\"pricePerUnit\":%2$s,\"orders\":4}],"
                    + "\"sell_summary\":[{\"amount\":71680,\"pricePerUnit\":%3$s,\"orders\":4}],"
                    + "\"quick_status\":{\"buyMovingWeek\":%4$d,\"sellMovingWeek\":%5$d}}",
                    part[0], part[1], part[2], 7 * Long.parseLong(part[3]), 7 * Long.parseLong(part[4])));
        }
        try {
            var read = Class.forName("io.github.maltenn.skyblockultimate.core.price.PriceTables")
                    .getDeclaredMethod("bazaarTable", byte[].class);
            read.setAccessible(true);
            install(mod.kernel().services().get(Prices.class), "bazaar",
                    read.invoke(null, (Object) products.append("}}").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("The Bazaar table changed shape", e);
        }
    }

    /** Puts a table into a price feed and stops its downloads, so every run shows the same prices. */
    private static void install(Object service, String feedName, Object table) {
        try {
            var feedField = service.getClass().getDeclaredField(feedName);
            feedField.setAccessible(true);
            Object feed = feedField.get(service);
            // The feed keeps its table and time together in one Snapshot record (since #861).
            var snapshotType = Class.forName(feed.getClass().getName() + "$Snapshot");
            var make = snapshotType.getDeclaredConstructors()[0];
            make.setAccessible(true);
            Object snapshot = make.newInstance(table, Instant.now());
            for (var entry : Map.of("snapshot", snapshot, "cacheLoaded", true).entrySet()) {
                var field = feed.getClass().getDeclaredField(entry.getKey());
                field.setAccessible(true);
                field.set(feed, entry.getValue());
            }
            // Without a schedule the feed never downloads (since #1020).
            var schedule = feed.getClass().getDeclaredField("schedule");
            schedule.setAccessible(true);
            schedule.set(feed, null);
            var changed = feed.getClass().getDeclaredField("changed");
            changed.setAccessible(true);
            ((AtomicBoolean) changed.get(feed)).set(true);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("The price tables changed shape", e);
        }
    }

    // ---- items ----

    /** Twelve items of different kinds, for the pictures of every look (CritiquePanels). */
    static Map<String, ItemStack> samples() {
        Map<String, ItemStack> all = new LinkedHashMap<>();
        all.put("weapon-tall", hyperion(true));
        all.put("weapon", hyperion(false));
        all.put("armor-stars", chestplate());
        all.put("drill", drill());
        all.put("pet", pet());
        all.put("book", book());
        all.put("talisman", accessory());
        all.put("material", material());
        all.put("menu-item", menu());
        all.put("cake", item(Items.CAKE, "§dNew Year Cake (Year 441)", "{id:'NEW_YEAR_CAKE',uuid:'d1',new_years_cake:441}",
                "§7Given to every player as a", "§7celebration for the 441st SkyBlock", "§7year!", "", "§d§lMYTHIC"));
        all.put("shard", item(Items.PLAYER_HEAD, "§9Phanpyre Shard", "{id:'ATTRIBUTE_SHARD',uuid:'d2',attributes:{unlimited_power:1}}",
                "§8Attribute Shard", "", "§6Unlimited Power I", "§7Grants §c+1 ❁ Strength§7.", "",
                "§7You can Syphon this shard from", "§7your §aHunting Box§7.", "", "§9§lRARE SHARD §8(ID R42)"));
        all.put("bow", item(Items.BOW, "§6Rapid Runaan's Bow", "{id:'RUNAANS_BOW',uuid:'d3',modifier:'rapid',hot_potato_count:10,"
                + "enchantments:{power:6,snipe:3,flame:1,ultimate_soul_eater:3}}",
                "§7Damage: §c+180 §e(+20)", "§7Strength: §c+70 §e(+20)", "§7Shot Cooldown: §a0.5s", "",
                "§d§lSoul Eater III§9, §9Flame I§9, §9Power VI", "§9Snipe III", "", "§6Ability: Triple-Shot",
                "§7Shoots 3 arrows at a time! The 2", "§7extra arrows deal §a40% §7of the", "§7damage.", "", "§6§lLEGENDARY BOW"));
        return all;
    }

    private static ItemStack hyperion(boolean maxed) {
        if (!maxed) {
            return item(Items.IRON_SWORD, "§6Hyperion", "{id:'HYPERION',uuid:'c1'}",
                    "§7Gear Score: §d615 §8(1,980)", "§7Damage: §c+260 §8(+837.2)", "§7Strength: §c+150 §8(+483)",
                    "§7Intelligence: §a+350 §8(+1,127)", "§7Ferocity: §a+30 §8(+45)", " §8[§8✎§8] §8[§8⚔§8]", "",
                    "§7Deals +§c50% §7damage to Withers.", "§7Grants §c+1 §c❁ Damage §7and §a+2 §b✎",
                    "§bIntelligence §7per §cCatacombs §7level.", "", "§aScroll Abilities:", "§7No Scrolls applied!", "",
                    "§7§8This item can be reforged!", "§6§lLEGENDARY DUNGEON SWORD");
        }
        return item(Items.IRON_SWORD, "§dWithered Hyperion §6✪§6✪§6✪§6✪§6✪§c➎",
                "{id:'HYPERION',uuid:'c2',rarity_upgrades:1,upgrade_level:10,hot_potato_count:15,art_of_war_count:1,"
                + "modifier:'withered',ability_scroll:['IMPLOSION_SCROLL','WITHER_SHIELD_SCROLL','SHADOW_WARP_SCROLL'],"
                + "gems:{SAPPHIRE_0:'PERFECT',COMBAT_0:'PERFECT',COMBAT_0_gem:'SAPPHIRE'},champion_combat_xp:3200000.0,"
                + "enchantments:{ultimate_wise:5,critical:7,champion:10,cleave:6,cubism:6,dragon_hunter:5,ender_slayer:7,"
                + "experience:5,fire_aspect:3,first_strike:4,giant_killer:7,impaling:3,lethality:6,looting:5,luck:7,"
                + "prosecute:6,scavenger:5,sharpness:7,smite:7,thunderlord:7,vampirism:6,venomous:6,telekinesis:1}}",
                "§7Gear Score: §d1166 §8(5000)", "§7Damage: §c+325 §e(+30) §8(+1,901.3)",
                "§7Strength: §c+356 §e(+30) §6[+5] §9(+170) §8(+2,082.6)", "§7Crit Damage: §c+70% §8(+409.5%)",
                "§7Bonus Attack Speed: §c+7% §8(+10.85%)",
                "§7Intelligence: §a+447 §d(+40) §8(+2,614.9)", "§7Ferocity: §a+33 §8(+46.5)", " §6[§b✎§6] §6[§b⚔§6]", "",
                "§d§l§d§lUltimate Wise V§9, §9Champion X§9, §9Cleave VI", "§9Critical VII§9, §9Cubism VI§9, §9Dragon Hunter V",
                "§9Ender Slayer VII§9, §9Experience V§9, §9Fire Aspect III", "§9First Strike IV§9, §9Giant Killer VII§9, §9Impaling III",
                "§9Lethality VI§9, §9Looting V§9, §9Luck VII", "§9Prosecute VI§9, §9Scavenger V§9, §9Sharpness VII",
                "§9Smite VII§9, §9Thunderlord VII§9, §9Vampirism VI", "§9Venomous VI", "",
                "§7Deals +§c50% §7damage to Withers.", "§7Grants §c+1 §c❁ Damage §7and §a+2 §b✎",
                "§bIntelligence §7per §cCatacombs §7level.", "", "§aScroll Abilities:",
                "§6Ability: Wither Impact  §e§lRIGHT CLICK", "§7Teleport §a10 blocks§7 ahead of you.",
                "§7Then implode dealing §c109,088.2", "§c§7damage to nearby enemies. Also", "§7applies the wither shield scroll",
                "§7ability reducing damage taken and", "§7granting an absorption shield for §e5", "§e§7seconds.",
                "§8Mana Cost: §3150", "", "§9Withered Bonus", "§7Grants §a+1 §c❁ Strength §7per", "§7§cCatacombs §7level.", "",
                "§d§l§ka §d§l§d§lMYTHIC DUNGEON SWORD §d§l§ka");
    }

    private static ItemStack chestplate() {
        return item(Items.LEATHER_CHESTPLATE, "§dAncient Necron's Chestplate §6✪§6✪§6✪§6✪§6✪",
                "{id:'POWER_WITHER_CHESTPLATE',uuid:'c3',rarity_upgrades:1,upgrade_level:5,hot_potato_count:15,modifier:'ancient',"
                + "gems:{JASPER_0:'FLAWLESS',COMBAT_0:'FLAWLESS',COMBAT_0_gem:'AMETHYST'},"
                + "enchantments:{ultimate_legion:5,growth:6,protection:6,rejuvenate:5,thorns:3,true_protection:1}}",
                "§7Gear Score: §d1012 §8(3388)", "§7Strength: §c+83 §9(+35) §d(+12) §8(+278)",
                "§7Crit Chance: §c+15% §9(+15%) §8(+50.2%)", "§7Crit Damage: §c+63% §9(+33%) §8(+211%)",
                "§7Health: §a+407 §e(+60) §9(+7) §8(+1,363.4)", "§7Defense: §a+177 §e(+30) §9(+7) §8(+592.9)",
                "§7Intelligence: §a+35 §9(+25) §8(+117.2)", " §6[§d❁§6] §6[§5⚔§6]", "", "§d§l§d§lLegion V", "§9Growth VI",
                "§9Protection VI", "§9Rejuvenate V", "§9Thorns III", "§9True Protection I", "",
                "§7Reduces the damage you take from", "§7withers by §c10%§7.", "", "§6Full Set Bonus: Witherborn §7(4/4)",
                "§7Spawns a wither minion every §e30", "§e§7seconds up to a maximum §a1 §7wither.",
                "§7Your withers will travel to and", "§7explode on nearby enemies.", "", "§9Ancient Bonus",
                "§7Grants §a+1 §9☠ Crit Damage §7per", "§7§cCatacombs §7level.", "",
                "§d§l§ka §d§l§d§lMYTHIC DUNGEON CHESTPLATE §d§l§ka");
    }

    static ItemStack drill() {
        return item(Items.PRISMARINE_SHARD, "§dAuspicious Titanium Drill DR-X655",
                "{id:'TITANIUM_DRILL_4',uuid:'c4',rarity_upgrades:1,modifier:'auspicious',compact_blocks:4481,drill_fuel:5395,"
                + "drill_part_fuel_tank:'mithril_fuel_tank',drill_part_upgrade_module:'goblin_omelette_sunny_side',"
                + "gems:{AMBER_0:'PERFECT',JADE_0:'PERFECT',MINING_0:'PERFECT',MINING_0_gem:'TOPAZ'},"
                + "enchantments:{compact:4,efficiency:5,experience:4,fortune:4,pristine:5,smelting_touch:1}}",
                "§8Breaking Power 10", "", "§7Damage: §c+75", "§7Mining Speed: §a+1,810 §9[+50] §9(+60) §d(+100)",
                "§7Mining Fortune: §a+273 §9(+8) §d(+50)", "§7Pristine: §a+7 §d(+2)", "§7Mining Wisdom: §a+4",
                " §6[§6⸕§6] §6[§a☘§6] §6[§e✦§6]", "", "§9Compact IV §84,481", "§9Efficiency V", "§9Experience IV",
                "§9Fortune IV", "§9Pristine V", "§9Smelting Touch I", "", "§aMithril-Infused Fuel Tank",
                "§7Increases the fuel capacity to §210,000§7.", "", "§7Drill Engine: §cNot Installed",
                "§7§7Increases §6⸕ Mining Speed §7with part", "§7installed.", "", "§aSunny Side Goblin Egg Part",
                "§7Grants §a+50 §6☘ Mining Fortune§7, but fuel", "§7consumption is doubled.", "", "§7Fuel: §25,395§8/10k", "",
                "§6Ability: Mining Speed Boost  §e§lRIGHT CLICK", "§7Grants §a+§a300% §6⸕ Mining Speed §7for", "§7§a20s§7.",
                "§8Cooldown: §a120s", "", "§9Auspicious Bonus", "§7Grants §a+8 §6☘ Mining Fortune§7, which",
                "§7increases your chance for multiple", "§7drops.", "", "§d§l§ka §d§l§d§lMYTHIC DRILL §d§l§ka");
    }

    private static ItemStack accessory() {
        return head("MASTER_SKULL", item(Items.PLAYER_HEAD, "§6Master Skull - Tier 5",
                "{id:'MASTER_SKULL_TIER_5',uuid:'c5',rarity_upgrades:1}",
                "§7Reduces the damage taken in", "§7§cMaster Mode §7dungeons by §a10%§7.", "",
                "§7Upgrade this accessory by fusing", "§7it with others of its tier!", "",
                "§6§l§ka §6§l§6§lLEGENDARY DUNGEON ACCESSORY §6§l§ka"));
    }

    static ItemStack pet() {
        return head("GOLDEN_DRAGON", item(Items.PLAYER_HEAD, "§7[Lvl 183] §6Golden Dragon",
                "{id:'PET',uuid:'c6',petInfo:'{\"type\":\"GOLDEN_DRAGON\",\"active\":false,\"exp\":182770000.0,"
                + "\"tier\":\"LEGENDARY\",\"heldItem\":\"PET_ITEM_ANTIQUE_REMEDIES\",\"candyUsed\":0,"
                + "\"skin\":\"GOLDEN_DRAGON_ANUBIS\"}'}",
                "§8Combat Pet, Golden Dragon Anubis Skin", "", "§7Strength: §c+45", "§7Bonus Attack Speed: §c+45%",
                "§7Magic Find: §a+9.1", "", "§6Gold's Power", "§7Adds §c+91 §c❁ Strength §7to all §6golden", "§6§7weapons.", "",
                "§6Shining Scales", "§7Grants §c+10 §c❁ Strength §7and §b+2 §b✯", "§bMagic Find §7for each digit in your",
                "§7§6Gold Collection§7.", "", "§6Legendary Treasure", "§7Gain §c0.125% §7damage for every",
                "§7million coins in your bank.", "", "§6Held Item: §9Antique Remedies", "§7Increases §c❁ Strength §7by §a80%§7.", "",
                "§7Progress to Level 184: §e63.2%", "§2§m                 §f§m          §r §e1.2M§6/§e1.9M", "",
                "§7§eRight-click to add this pet to", "§eyour pet menu!", "", "§6§lLEGENDARY"));
    }

    private static ItemStack material() {
        ItemStack stack = item(Items.DIAMOND_BLOCK, "§5Enchanted Diamond Block", "{id:'ENCHANTED_DIAMOND_BLOCK'}",
                "§7§8Brewing Ingredient", "", "§eRight-click to view recipes!", "", "§5§lEPIC");
        stack.setCount(64);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static ItemStack menu() {
        ItemStack stack = item(Items.NETHER_STAR, "§aSkyBlock Menu §7(Click)", "{id:'SKYBLOCK_MENU'}",
                "§7View all of your SkyBlock progress,", "§7including your Skills, Collections,", "§7Recipes, and more!", "",
                "§eClick to open!");
        return stack;
    }

    private static ItemStack book() {
        return item(Items.ENCHANTED_BOOK, "§dEnchanted Book",
                "{id:'ENCHANTED_BOOK',uuid:'c8',enchantments:{feather_falling:10}}", "§9Feather Falling X",
                "§7Increases how high you can fall", "§7before taking fall damage by §a10§7 and", "§7reduces fall damage by §a50%§7.",
                "", "§7Applicable on: §9Boots", "§7§7Apply Cost: §3140 Exp Levels", "", "§7Use this on an item in an Anvil to",
                "§7apply it!", "", "§d§lMYTHIC");
    }

    static ItemStack item(Item type, String name, String data, String... lore) {
        ItemStack stack = new ItemStack(type);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of((CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE,
                JsonParser.parseString(data))));
        stack.set(DataComponents.CUSTOM_NAME, legacy(name));
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(legacy(line));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    /** Text with section-sign codes as the styled parts the server sends. */
    private static Component legacy(String text) {
        MutableComponent out = Component.empty();
        Style style = Style.EMPTY.withItalic(false);
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '§' && i + 1 < text.length()) {
                if (!run.isEmpty()) {
                    out.append(Component.literal(run.toString()).setStyle(style));
                    run.setLength(0);
                }
                ChatFormatting code = ChatFormatting.getByCode(text.charAt(++i));
                style = code == null || code == ChatFormatting.RESET ? Style.EMPTY.withItalic(false)
                        : code.ordinal() < 16 ? Style.EMPTY.withItalic(false).applyFormat(code) : style.applyFormat(code);
            } else {
                run.append(text.charAt(i));
            }
        }
        if (!run.isEmpty()) {
            out.append(Component.literal(run.toString()).setStyle(style));
        }
        return out;
    }

    /**
     * Head skins are Hypixel's and are not in the repository: {@code -PsbuHeads=<file>} names a local
     * properties file with texture values, else the head is the game's default one.
     */
    static ItemStack head(String key, ItemStack stack) {
        String file = System.getProperty("sbu.gametest.heads");
        if (file == null) {
            return stack;
        }
        Properties textures = new Properties();
        try (var in = Files.newBufferedReader(Path.of(file))) {
            textures.load(in);
        } catch (IOException e) {
            return stack;
        }
        String value = textures.getProperty(key);
        if (value != null) {
            stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(
                    UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)), "sbu_test",
                    new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value))))));
        }
        return stack;
    }
}
