package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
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
            context.runOnClient(c -> {
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            superpairs();
            equipment();
            garden();
            previews();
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

    /** A card turned face down keeps its picture, and its preview stays clear of the tooltip. */
    private void superpairs() {
        var chest = new SimpleContainer(54);
        for (int row = 1; row < 5; row++) {
            for (int column = 1; column < 8; column++) chest.setItem(row * 9 + column, pane());
        }
        chest.setItem(4, plain(Items.CLOCK, "§aRemaining Clicks: 14"));
        openMenu(chest, "Superpairs (Supreme)");
        var book = plain(Items.ENCHANTED_BOOK, "§aEnchanted Book", "", "§9Growth VI", "§7Grants §a+90 Health§7.");
        var bottle = plain(Items.EXPERIENCE_BOTTLE, "§aTitanic Experience Bottle", "", "§7Smash it to receive XP.");
        turn(chest, 20, book);
        turn(chest, 24, bottle);
        turn(chest, 29, book);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(4);
        context.takeScreenshot("sbu-superpairs-items");
        check.accept("the face-down slots still hold their panes", context.computeOnClient(c ->
                ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) c.gui.screen()).getMenu()
                        .getSlot(20).getItem().is(Items.STAINED_GLASS_PANE.cyan())));
        check.accept("remembered slot pictures have a provider and did not fail", context.computeOnClient(c ->
                mod.services().slotOverlays().hasMenuPictures() && ItemHooks.picturesDrawn() > 0));
        hover(20, false);
        apart("superpairs preview");
        context.takeScreenshot("sbu-superpairs-hover");
        close();
    }

    private void turn(SimpleContainer chest, int slot, ItemStack card) {
        server(() -> chest.setItem(slot, card.copy()));
        server(() -> chest.setItem(slot, pane()));
    }

    /** The four remembered pieces beside the inventory answer to the pointer with their own tooltip. */
    private void equipment() {
        var chest = new SimpleContainer(54);
        chest.setItem(10, piece(Items.LEATHER, "MOLTEN_NECKLACE", "§5Molten Necklace", "NECKLACE"));
        chest.setItem(19, piece(Items.LEATHER, "MOLTEN_CLOAK", "§6Molten Cloak", "CLOAK"));
        chest.setItem(28, piece(Items.LEATHER, "MOLTEN_BELT", "§5Molten Belt", "BELT"));
        chest.setItem(37, piece(Items.LEATHER, "MOLTEN_BRACELET", "§dMolten Bracelet", "BRACELET"));
        chest.setItem(49, plain(Items.BARRIER, "§cClose"));
        openMenu(chest, "Your Equipment and Stats");
        close();
        world.getServer().runCommand("gamemode survival @a");
        context.waitTicks(5);
        var sent = new java.util.ArrayList<String>();
        var sink = context.computeOnClient(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            return before;
        });
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(6);
                Rect card = context.computeOnClient(c -> mod.menuExtras().panelBounds().orElse(null));
                check.accept("equipment stands beside the inventory at GUI scale " + gui, card != null);
                if (card == null) continue;
                // Rows are 12 px or so apart; the second one holds the cloak.
                context.getInput().setCursorPos((card.x() + 24) * gui, (card.y() + card.height() * 0.55) * gui);
                context.waitTicks(6);
                context.takeScreenshot("sbu-equipment-hover-" + gui);
                check.accept("a remembered piece shows its tooltip at GUI scale " + gui,
                        context.computeOnClient(c -> TooltipStyle.lastShown(100) != null));
                check.accept("the tooltip leaves its own card readable at GUI scale " + gui, context.computeOnClient(c -> {
                    int[] tip = TooltipStyle.lastShown(200);
                    Rect at = mod.menuExtras().panelBounds().orElse(null);
                    return tip != null && at != null && !at.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
                }));
                check.accept("the card stays under its own pointer at GUI scale " + gui, context.computeOnClient(c ->
                        mod.menuExtras().panelBounds().filter(card::equals).isPresent()));
                if (gui == 3) {
                    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                    context.waitTicks(4);
                    check.accept("one click on the card sends one command " + sent, sent.equals(List.of("equipment")));
                }
                context.setScreen(() -> null);
            }
        } finally {
            context.runOnClient(c -> mod.commandKeys().sender.sink = sink);
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    /** The Garden: the plot map beside the inventory, and what a Builder's Wand and Ruler would do. */
    private void garden() {
        island("garden", "Garden");
        var plots = new SimpleContainer(54);
        String[][] table = {{"21", "13", "9", "14", "22"}, {"15", "5", "1", "6", "16"}, {"10", "2", "", "3", "11"},
            {"17", "7", "4", "8", "18"}, {"23", "19", "12", "20", "24"}};
        var icons = java.util.Map.of("13", Items.EMERALD, "5", Items.EMERALD, "2", Items.EMERALD, "9", Items.IRON_INGOT,
                "14", Items.RED_MUSHROOM_BLOCK, "6", Items.RED_MUSHROOM_BLOCK, "11", Items.POTATO, "4", Items.ROSE_BUSH);
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                String number = table[row][col];
                if (number.isEmpty()) continue;
                boolean locked = List.of("21", "22", "17", "23", "24").contains(number);
                Item icon = locked ? Items.OAK_BUTTON : icons.getOrDefault(number, Items.STAINED_GLASS_PANE.lime());
                plots.setItem(row * 9 + col + 2, locked ? plain(icon, "§ePlot §7- §b" + number, "§7Cost:", "§fCompost Bundle")
                        : plain(icon, "§aPlot §7- §b" + (number.equals("5") ? "CLEARED" : number), "§7Preset: §aFarm"));
            }
        }
        openMenu(plots, "Configure Plots");
        close();
        context.runOnClient(c -> {
            mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, java.util.stream.Stream.of(
                    "               Info", "Area: Garden", " Server: mini70CE", "Pests:", " Alive: 7", " Plots: 5, 11, 15",
                    " Spray: None").map(GameText::of).toList()));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("8:50am"),
                    GameText.of("Plot - 6"))));
            mod.session().accept(new Facts.Chat(GameText.of("SPRAYONATOR! You sprayed Plot - 6 with Compost!"), false));
        });
        world.getServer().runCommand("gamemode survival @a");
        context.waitTicks(25);
        var sent = new java.util.ArrayList<String>();
        var sink = context.computeOnClient(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            return before;
        });
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.getInput().setCursorPos(0, 0);
                context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(6);
                context.takeScreenshot("sbu-plot-map-" + gui);
                double[] at = plot(gui, "CLEARED");
                check.accept("the plot map stands beside the inventory at GUI scale " + gui, at != null);
                if (at == null) continue;
                context.getInput().setCursorPos(at[0], at[1]);
                context.waitTicks(6);
                context.takeScreenshot("sbu-plot-map-hover-" + gui);
                check.accept("a plot shows its tooltip at GUI scale " + gui,
                        context.computeOnClient(c -> TooltipStyle.lastShown(100) != null));
                if (gui == 3) {
                    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                    context.waitTicks(4);
                    check.accept("one click on a plot sends one teleport " + sent, sent.equals(List.of("tptoplot CLEARED")));
                    double[] locked = plot(gui, "Plot 21");
                    context.waitTicks(20); // past the shared pause between commands
                    context.getInput().setCursorPos(locked[0], locked[1]);
                    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                    context.waitTicks(4);
                    check.accept("a locked plot sends nothing " + sent, sent.size() == 1);
                }
                context.setScreen(() -> null);
            }
            context.runOnClient(c -> {
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            wand();
        } finally {
            context.runOnClient(c -> mod.commandKeys().sender.sink = sink);
            world.getServer().runCommand("gamemode creative @a");
            island("hub", "Hub");
        }
    }

    /** The middle of the tile whose tooltip title holds this text, in window pixels. */
    private double[] plot(int gui, String title) {
        return context.computeOnClient(c -> {
            Rect card = mod.menuExtras().panelBounds().orElse(null);
            if (card == null) return null;
            for (float y = 0; y < card.height(); y += 4) {
                for (float x = 0; x < card.width(); x += 4) {
                    var part = mod.services().menuPanels().partAt(x, y);
                    if (part.flatMap(p -> p.tip()).filter(tip -> tip.name().contains(title)).isPresent()) {
                        return new double[] {(card.x() + x + 2) * gui, (card.y() + y + 2) * gui};
                    }
                }
            }
            return null;
        });
    }

    private void wand() {
        var server = world.getServer();
        boolean anywhere = io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer.drawAnywhere;
        io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer.drawAnywhere = true;
        try {
            server.runCommand("fill -4 -60 0 4 -52 12 air");
            server.runCommand("fill -2 -60 2 2 -60 6 oak_slab");
            server.runCommand("setblock 1 -59 4 stone");
            server.runCommand("setblock 0 -59 0 stone");
            look("0.5 -58 0.5 0 45");
            hold("BUILDERS_WAND", "§6Builder's Wand");
            shapes("a slab floor", "sbu-wand-slabs", 20, 24, 1);
            server.runCommand("setblock 1 -59 4 air");
            server.runCommand("fill -2 -60 2 2 -60 6 oak_stairs");
            shapes("a stair floor", "sbu-wand-stairs", 25, 25, 2);
            server.runCommand("fill -2 -60 2 2 -60 6 stone");
            hold("BUILDERS_RULER", "§6Builder's Ruler");
            shapes("the ruler's free line", "sbu-ruler-place", 45, 45, 1);
            context.getInput().holdKey(options -> options.keyShift);
            shapes("the ruler's line to collect", "sbu-ruler-collect", 5, 5, 1);
            context.getInput().releaseKey(options -> options.keyShift);
            island("hub", "Hub");
            shapes("the ruler outside the Garden", null, 0, 0, 1);
        } finally {
            server.runCommand("fill -4 -60 0 4 -52 12 air");
            server.runCommand("clear @a");
            io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer.drawAnywhere = anywhere;
            context.waitTicks(5);
        }
    }

    private void look(String at) {
        world.getServer().runCommand("tp @a " + at);
        context.waitTicks(5);
    }

    private void hold(String id, String name) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(player.getInventory().getSelectedSlot(),
                    SbuClientGameTest.skyblockItem(Items.BLAZE_ROD, id, name, "§6§lLEGENDARY"));
        });
        context.waitTicks(5);
    }

    /** The count the preview publishes and its own boxes, told from plot borders and pests by their size. */
    private void shapes(String what, String picture, int least, int most, int parts) {
        context.waitTicks(10);
        var key = io.github.maltenn.skyblockultimate.api.value.ValueKey.of("items.wand_preview_blocks", Long.class);
        long blocks = context.computeOnClient(c -> mod.session().values().get(key).orElse(0L));
        long boxes = context.computeOnClient(c -> mod.services().worldShapes().shapes().stream()
                .filter(io.github.maltenn.skyblockultimate.api.world.Shape.Outline.class::isInstance)
                .map(s -> ((io.github.maltenn.skyblockultimate.api.world.Shape.Outline) s).box())
                .filter(b -> b.max().x() - b.min().x() < 1.1 && b.max().z() - b.min().z() < 1.1
                        && b.max().y() - b.min().y() < 1.1).count());
        if (picture != null) SbuClientGameTest.frameShot(context, picture);
        check.accept(what + " marks " + least + " to " + most + " blocks (" + blocks + " blocks, " + boxes + " boxes)",
                blocks >= least && blocks <= most && boxes == blocks * parts);
    }

    private void island(String mode, String map) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, map));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
    }

    /** A tall preview, a standing panel and a wide tooltip share the screen at every GUI scale. */
    private void previews() {
        var owner = Id.of("items.gametest");
        var rows = new java.util.ArrayList<Element>();
        for (int i = 1; i <= 9; i++) rows.add(Ui.itemRow("DIAMOND", "Enchanted Diamond", i + ",240"));
        var preview = Ui.card(Ui.header("Mining Sack"), rows);
        var panel = Ui.card(Ui.header("Value"), List.of(Ui.row("Base", "12.4M"), Ui.row("Total", "18.9M")));
        var subs = context.computeOnClient(c -> List.of(
                mod.services().menuPanels().addHover(owner, (menu, item, shift) -> preview),
                mod.services().menuPanels().add(owner, contents -> contents.menu().isPresent() ? panel : Element.EMPTY)));
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                var chest = new SimpleContainer(54);
                for (int slot : new int[] {0, 4, 8, 22, 45, 49, 53}) chest.setItem(slot, sack());
                openMenu(chest, "Sack of Sacks");
                for (int slot : new int[] {0, 4, 8, 22, 45, 53}) {
                    hover(slot, false);
                    apart("preview for slot " + slot + " at GUI scale " + gui);
                    if (slot == 0 || slot == 8 || slot == 22) context.takeScreenshot("sbu-preview-" + gui + "-" + slot);
                }
                close();
            }
        } finally {
            context.runOnClient(c -> subs.forEach(io.github.maltenn.skyblockultimate.api.event.Subscription::close));
        }
    }

    private void apart(String what) {
        String clash = context.computeOnClient(c -> {
            Rect card = mod.menuExtras().hoverBounds().orElse(null);
            int[] tip = TooltipStyle.lastShown(200);
            if (card == null || tip == null) return "card " + card + ", tooltip " + java.util.Arrays.toString(tip);
            boolean inside = card.x() >= 0 && card.y() >= 0 && card.right() <= c.getWindow().getGuiScaledWidth()
                    && card.bottom() <= c.getWindow().getGuiScaledHeight();
            return inside && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3])) ? ""
                    : card + " and " + java.util.Arrays.toString(tip);
        });
        check.accept(what + " and the tooltip can both be read " + clash, clash.isEmpty());
    }

    private void hover(int slot, boolean own) {
        double[] at = SbuClientGameTest.slotCentre(context, slot, own);
        check.accept("slot " + slot + " is on screen", at != null);
        if (at == null) return;
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(6);
    }

    private void server(Runnable change) {
        world.getServer().runOnServer(server -> change.run());
        context.waitTicks(8);
    }

    private void openMenu(SimpleContainer chest, String title) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest),
                        Component.literal(title))));
        context.waitTicks(20);
    }

    private void close() {
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(4);
    }

    private static ItemStack pane() {
        return plain(Items.STAINED_GLASS_PANE.cyan(), "§aClick any button!");
    }

    private static ItemStack plain(Item type, String name, String... lore) {
        var stack = new ItemStack(type);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore)
                .map(line -> (Component) Component.literal(line)).toList()));
        return stack;
    }

    private static ItemStack piece(Item type, String id, String name, String kind) {
        String colour = name.substring(0, 2);
        return SbuClientGameTest.skyblockItem(type, id, name, "§7Health: §a+55", "§7Defense: §a+35", "",
                "§9Mana Regeneration V, Blazing Resistance V", "",
                "§7Grants §c+5 Strength§7 while on the §cCrimson Isle§7.", "",
                colour + "§l" + (colour.equals("§6") ? "LEGENDARY " : colour.equals("§d") ? "MYTHIC " : "EPIC ") + kind);
    }

    private static ItemStack sack() {
        return SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "LARGE_MINING_SACK", "§5Large Mining Sack",
                "§7Item pickups go directly into your", "§7sacks.", "", "§7Items: §aCobblestone, Coal, Iron Ingot,",
                "§aGold Ingot, Diamond, Emerald, Redstone,", "§aLapis Lazuli, Quartz, Obsidian", "",
                "§7Capacity: §e20,160 per item", "", "§eClick to open sack!", "", "§5§lEPIC");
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
