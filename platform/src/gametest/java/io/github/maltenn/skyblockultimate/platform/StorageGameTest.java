package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.ItemPagesPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.items.StorageBrowser;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ItemPagesScreen;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * The storage search beside a full menu, its page buttons and {@code /sbu storage}, on a wide and a small screen,
 * then a search over every other place too.
 */
record StorageGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                       BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var board = context.computeOnClient(c -> mod.session().scoreboard());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        var sent = new CopyOnWriteArrayList<String>();
        var sink = context.computeOnClient(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dynamic", "Private Island"));
            mod.session().accept(new Facts.Chat(GameText.of("You are playing on profile: Cherry"), false));
            mod.session().accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000946"), false));
            mod.kernel().features().refresh();
            return before;
        });
        GameType mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        world.getServer().runCommand("gamemode survival @a");
        context.waitTicks(5);
        try {
            for (int page = 1; page <= 9; page++) fill("Ender Chest (" + page + "/9)", page);
            for (int page = 1; page <= 17; page++) fill("Jumbo Backpack (Slot #" + page + ")", 9 + page);
            // The last backpack is only known from the Storage menu.
            var overview = new SimpleContainer(54);
            overview.setItem(27 + 17, SbuClientGameTest.skyblockItem(Items.CHEST, "", "§aBackpack Slot 18"));
            SbuClientGameTest.open(context, world, overview, 6, "Storage");
            for (int gui : new int[] {2, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                beside(gui, sent);
                everyPage(gui, sent);
                anywhere(gui, sent);
            }
            for (int gui : new int[] {1, 3}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                everyPage(gui, sent);
            }
            fillPlaces();
            context.waitTicks(120); // the game's own "new recipe" notes leave
            for (int gui : new int[] {1, 2, 3, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                places(gui, sent);
            }
        } finally {
            close();
            context.runOnClient(c -> {
                view(false);
                mod.services().menuSearch().clear();
                mod.commandKeys().sender.sink = sink;
                c.options.guiScale().set(scale);
                c.resizeGui();
                for (int i = 0; i < 2; i++) mod.services().modCommands().run("find forget all"); // it asks first
                previous.ifPresent(mod.session()::accept);
                mod.session().accept(board);
            });
            world.getServer().runCommand("clear @a");
            world.getServer().runCommand("gamemode " + mode.getName() + " @a");
            context.waitTicks(5);
        }
    }

    /** What the item list does not know is drawn as the plain item. */
    private static final List<net.minecraft.world.item.Item> ODDS = List.of(Items.BOW, Items.GOLDEN_APPLE, Items.BOOK,
            Items.EMERALD, Items.IRON_SWORD, Items.LEATHER_BOOTS, Items.WHEAT, Items.ENDER_PEARL, Items.SLIME_BALL,
            Items.PRISMARINE_SHARD, Items.GOLDEN_HOE, Items.BLAZE_ROD);

    private static ItemStack sword(int level) {
        return SbuClientGameTest.skyblockItem(Items.DIAMOND_SHOVEL, "ASPECT_OF_THE_VOID", "§6Heroic Aspect of the Void",
                "§7Damage: §c+120", "", "§9Sharpness " + List.of("I", "II", "III", "IV", "V", "VI", "VII").get(level - 1),
                "§7Increases melee damage.", "", "§6§lLEGENDARY SWORD");
    }

    private SimpleContainer chest(int page) {
        var chest = new SimpleContainer(54);
        for (int i = 0; i < (page % 4 == 0 ? 45 : 30); i++) {
            var gems = SbuClientGameTest.skyblockItem(Items.DIAMOND, "ENCHANTED_DIAMOND", "§aEnchanted Diamond",
                    "§a§lUNCOMMON");
            gems.setCount(64);
            var odd = ODDS.get((page * 7 + i) % ODDS.size());
            chest.setItem(9 + i, i % 7 == 1 ? SbuClientGameTest.skyblockItem(odd, "ODD_" + odd, "§9Something else", "§9§lRARE")
                    : i % 5 == 0 ? sword(1 + (page + i) % 7) : i % 3 == 0 ? gems
                    : SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "FLAWLESS_RUBY_GEM", "§5Flawless Ruby", "§5§lEPIC"));
        }
        return chest;
    }

    private void fill(String title, int page) {
        SbuClientGameTest.open(context, world, chest(page), page < 20 ? 6 : 2 + page % 4, title);
    }

    private void beside(int gui, List<String> sent) {
        String at = " at GUI scale " + gui;
        fill("Jumbo Backpack (Slot #4)", 13);
        search("");
        context.takeScreenshot("sbu-storage-pages-" + gui);
        check.accept("page buttons stand beside the menu" + at, clear());
        sent.clear();
        press("backpack 11", "sbu-storage-page-tip-" + gui);
        check.accept("a page button sends one command " + sent + at, sent.equals(List.of("backpack 11")));
        carrying(at, sent);

        search("aotv sharp 7");
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-search-" + gui);
        check.accept("what is found stands beside the menu" + at, clear());
        sent.clear();
        context.waitTicks(20);
        press("enderchest 1", "sbu-storage-search-tip-" + gui);
        check.accept("a found item opens its page " + sent + at, sent.equals(List.of("enderchest 1")));

        search("diamond");
        SbuClientGameTest.open(context, world, new SimpleContainer(54), 6, "SkyBlock Menu");
        check.accept("nothing in another menu" + at, bounds() == null);
        SbuClientGameTest.open(context, world, new SimpleContainer(54), 6, "Storage");
        context.takeScreenshot("sbu-storage-overview-" + gui);
        check.accept("the Storage menu shows results" + at, clear());
        search("");
        close();
    }

    /** Beside a menu a click throws the stack on the cursor: a press on one of our own parts must not. */
    private void carrying(String at, List<String> sent) {
        context.waitTicks(20);
        slot(9, InputConstants.MOUSE_BUTTON_LEFT);
        int held = carried();
        check.accept("a stack is on the cursor (" + held + ")" + at, held > 0);
        sent.clear();
        press("backpack 11", "sbu-storage-carrying-" + at.substring(at.length() - 1));
        check.accept("a page button keeps the stack on the cursor" + at, carried() == held && sent.isEmpty());
        context.computeOnClient(c -> mod.menuExtras().searchBox()).ifPresent(this::point);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("the search box keeps the stack on the cursor" + at, carried() == held);
        slot(9, InputConstants.MOUSE_BUTTON_LEFT);
        check.accept("the stack goes back into its slot" + at, carried() == 0);
    }

    private int carried() {
        return context.computeOnClient(c -> c.player.containerMenu.getCarried().getCount());
    }

    private Rect bounds() {
        return context.computeOnClient(c -> mod.menuExtras().panelBounds().orElse(null));
    }

    /** On the screen, and off the menu, whose slots stay free. */
    private boolean clear() {
        Rect card = bounds();
        return card != null && context.computeOnClient(c -> {
            var frame = io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.frame(c.gui.screen());
            var box = mod.menuExtras().searchBox();
            return card.x() >= 0 && card.y() >= 0 && card.right() <= c.getWindow().getGuiScaledWidth()
                    && card.bottom() <= c.getWindow().getGuiScaledHeight() && (frame == null || !frame.intersects(card))
                    && box.filter(card::intersects).isEmpty();
        });
    }

    private void search(String words) {
        context.runOnClient(c -> mod.services().menuSearch().set(words));
        context.waitTicks(4);
    }

    private void press(String command, String picture) {
        Rect card = bounds();
        var place = card == null ? null : context.computeOnClient(c -> {
            for (float y = 1; y < card.height(); y += 2) {
                for (float x = 1; x < card.width(); x += 2) {
                    if (mod.services().menuPanels().partAt(x, y).flatMap(PanelPart::click)
                            .filter(b -> b.command().equals(command)).isPresent()) return new Rect(card.x() + x, card.y() + y, 2, 2);
                }
            }
            return null;
        });
        if (place == null) return;
        point(place);
        context.waitTicks(4);
        context.takeScreenshot(picture);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    /** Opens /sbu storage as a list, or with every page at once as a player gets it. */
    private void view(boolean list) {
        if (list) mod.kernel().settings().set(StorageBrowser.GRID, false);
        else mod.kernel().settings().reset(StorageBrowser.GRID);
    }

    private ItemPagesPage all(net.minecraft.client.Minecraft client) {
        return client.gui.screen() instanceof ItemPagesScreen screen ? screen.page() : null;
    }

    private void type(String words) {
        for (char letter : words.toCharArray()) {
            context.getInput().pressKey(letter == ' ' ? InputConstants.KEY_SPACE
                    : letter == '7' ? InputConstants.KEY_7 : InputConstants.KEY_A + letter - 'a');
        }
        context.waitTicks(4);
    }

    /** All 27 pages: the pictures, their cost, the pointer, the search and the keys. */
    private void everyPage(int gui, List<String> sent) {
        String at = " at GUI scale " + gui;
        context.runOnClient(c -> view(false));
        context.getInput().setCursorPos(2, 2);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage"));
        context.waitTicks(20);
        context.takeScreenshot("sbu-storage-grid-" + gui);
        boolean open = context.computeOnClient(c -> all(c) != null && all(c).pages().pages().size() == 27);
        check.accept("/sbu storage shows every page at once" + at, open);
        if (!open) return;
        // Many frames in a row on a sheet of their own: the machine that runs this draws too few to warm up.
        var cost = context.computeOnClient(c -> {
            CostMeter meter = null;
            for (int frame = 0; frame < 900; frame++) {
                if (frame == 600) meter = CostMeter.start();
                c.gui.screen().extractRenderState(new GuiGraphicsExtractor(c, new GuiRenderState(), 0, 0));
            }
            CostMeter.stop(meter);
            return meter.costs("").stream().filter(sum -> sum.owner().equals(ItemPagesScreen.COST)).findFirst().orElseThrow();
        });
        System.out.println("Every page" + at + ": " + cost.nanos() / cost.calls() / 1000 + " µs and "
                + cost.bytes() / cost.calls() + " bytes a frame over " + cost.calls() + " frames, " + context.computeOnClient(c -> c.getFps()) + " fps on screen");
        sent.clear();
        point(context.computeOnClient(c -> {
            Rect page = all(c).pageRect(1);
            return new Rect(page.x() + 2, page.y() + 14, 10, 10);
        }));
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-grid-tip-" + gui);
        check.accept("pointing at an item shows its tooltip and sends nothing" + at, sent.isEmpty()
                && context.computeOnClient(c -> all(c).tip().isPresent()));
        type("aotv sharp 7");
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-grid-search-" + gui);
        check.accept("typing keeps the pages with matches" + at, context.computeOnClient(c -> {
            var pages = all(c).pages().pages();
            return pages.size() > 1 && pages.getLast().note().equals("Never opened") && pages.subList(0, pages.size() - 1)
                    .stream().allMatch(page -> page.found().filter(found -> !found.isEmpty()).isPresent());
        }));
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-grid-keys-" + gui);
        String title = context.computeOnClient(c -> all(c).pages().pages().getFirst().title());
        check.accept("Tab goes to the first match " + at, context.computeOnClient(c -> all(c).tip()
                .filter(tip -> tip.name().contains("Aspect of the Void")).isPresent() && all(c).label().startsWith(title)));
        context.waitTicks(20);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(4);
        check.accept("Enter opens that page by one command " + sent + at, sent.equals(List.of("enderchest 1"))
                && context.computeOnClient(c -> c.gui.screen() == null
                && mod.services().menuSearch().text().equals("aotv sharp 7")));
        search("");
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage"));
        context.waitTicks(6);
        point(context.computeOnClient(c -> all(c).children().getFirst().bounds()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check.accept("the button shows the list" + at, screen("Stored items"));
        slot(53, InputConstants.MOUSE_BUTTON_LEFT);
        check.accept("and back" + at, context.computeOnClient(c -> all(c) != null));
        context.waitTicks(20);
        sent.clear();
        point(context.computeOnClient(c -> all(c).pageRect(1)));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check.accept("a click opens the page by one command " + sent + at, sent.equals(List.of("enderchest 2")));
        context.waitTicks(20);
    }

    private static ItemStack gems(int count) {
        var gems = SbuClientGameTest.skyblockItem(Items.DIAMOND, "ENCHANTED_DIAMOND", "§aEnchanted Diamond", "§a§lUNCOMMON");
        gems.setCount(count);
        return gems;
    }

    /** Sacks, the wardrobe, the Accessory Bag, 256 chests and the inventory, each read as a player opens it. */
    private void fillPlaces() {
        var sack = new SimpleContainer(54);
        sack.setItem(10, SbuClientGameTest.skyblockItem(Items.DIAMOND, "ENCHANTED_DIAMOND", "§aEnchanted Diamond", "§7Stored: §e12.3k§7/20.1k"));
        sack.setItem(11, SbuClientGameTest.skyblockItem(Items.DIAMOND, "DIAMOND", "§fDiamond", "§7Stored: §e9,865§7/20.1k"));
        SbuClientGameTest.open(context, world, sack, 6, "Mining Sack");
        var wardrobe = new SimpleContainer(54);
        for (int column = 0; column < 9; column++) {
            String set = column == 3 ? "DIAMOND" : "YOUNG_DRAGON";
            var pieces = List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
            var parts = List.of("Helmet", "Chestplate", "Leggings", "Boots");
            for (int row = 0; row < 4; row++) {
                wardrobe.setItem(column + 9 * row, SbuClientGameTest.skyblockItem(pieces.get(row), set + "_" + parts.get(row).toUpperCase(java.util.Locale.ROOT),
                        (column == 3 ? "§fDiamond " : "§6Young Dragon ") + parts.get(row), "§7Defense: §a+80"));
            }
            wardrobe.setItem(36 + column, SbuClientGameTest.skyblockItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.withDefaultNamespace("pink_dye")), "", "§aSlot " + (column + 1) + ": Ready", "§7This slot is ready to be equipped.", "", "§eClick to equip!"));
        }
        SbuClientGameTest.open(context, world, wardrobe, 6, "Armor Sets (1/3)");
        var bag = new SimpleContainer(54);
        bag.setItem(10, SbuClientGameTest.skyblockItem(Items.DIAMOND, "DIAMOND_RING", "§aDiamond Ring", "§7Accessory Power: §a5", "§a§lUNCOMMON ACCESSORY"));
        SbuClientGameTest.open(context, world, bag, 6, "Accessory Bag (1/2)");
        context.waitTicks(25);
        close();
        world.getServer().runOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            inventory.setItem(2, gems(64));
            inventory.setItem(12, gems(20));
        });
        context.waitTicks(10);
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
            var feet = c.player.blockPosition();
            for (int i = 0; i < 256; i++) {
                // Too far to be looked at again: no real chest stands there, which would forget the sighting.
                var at = new Vec3(feet.getX() + 80 + i % 16 * 2, feet.getY(), feet.getZ() + i / 16 * 2);
                mod.kernel().events().post(new BlockUsed("minecraft:chest", at, System.currentTimeMillis(), java.util.Optional.empty()));
                mod.session().accept(new Facts.MenuOpened(99, GameText.of("Chest"), 27));
                var items = new java.util.ArrayList<SlotItem>();
                for (int slot = 0; slot < 27; slot++) {
                    boolean gem = slot == 4 && i % 9 == 0;
                    String id = gem ? "ENCHANTED_DIAMOND" : "STORED_" + (i * 5 + slot) % 700;
                    items.add(new SlotItem(slot, gem ? "minecraft:diamond" : "minecraft:stone", id, 32 + i % 32,
                            GameText.of(gem ? "Enchanted Diamond" : "Stored Thing " + (i * 5 + slot) % 700), List.of()));
                }
                mod.session().accept(new Facts.MenuContents(99, items));
                mod.session().accept(new Facts.MenuClosed(99));
            }
        });
        context.waitTicks(5);
    }

    /** One search over every place, at home: what stands there, what a press does, and what it costs. */
    private void places(int gui, List<String> sent) {
        String at = " at GUI scale " + gui;
        context.runOnClient(c -> view(false));
        context.getInput().setCursorPos(2, 2);
        sent.clear();
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage"));
        context.waitTicks(6);
        check.accept("without words only storage pages" + at, context.computeOnClient(c -> all(c) != null
                && all(c).pages().pages().stream().allMatch(page -> page.rows().isEmpty())));
        type("diamond");
        context.waitTicks(20);
        context.takeScreenshot("sbu-storage-places-" + gui);
        var titles = context.computeOnClient(c -> all(c).pages().pages().stream().limit(6).map(page -> page.title()).toList());
        check.accept("a search finds every place " + titles + at, titles.equals(List.of("With you", "Sacks", "Wardrobe",
                "Accessory Bag", "Island chests", "Ender Chest 1")));
        if (titles.size() < 6) return;
        check.accept("a long place shows its first lines and how many more" + at, context.computeOnClient(c -> {
            var rows = all(c).pages().pages().get(4).rows();
            return rows.size() == 7 && rows.getLast().name().equals("+23 more");
        }));
        long key = context.computeOnClient(c -> {
            long best = Long.MAX_VALUE;
            String words = "diamond";
            for (int round = 0; round < 8; round++) {
                all(c).field().state().setText("");
                long begin = System.nanoTime();
                for (char letter : words.toCharArray()) all(c).onChar(letter);
                best = Math.min(best, (System.nanoTime() - begin) / words.length());
            }
            return best / 1000;
        });
        long[] cost = context.computeOnClient(c -> {
            CostMeter meter = null;
            for (int frame = 0; frame < 900; frame++) {
                if (frame == 600) meter = CostMeter.start();
                c.gui.screen().extractRenderState(new GuiGraphicsExtractor(c, new GuiRenderState(), 0, 0));
            }
            CostMeter.stop(meter);
            var sum = meter.costs("").stream().filter(row -> row.owner().equals(ItemPagesScreen.COST)).findFirst().orElseThrow();
            return new long[] {sum.nanos() / sum.calls() / 1000, sum.bytes() / sum.calls()};
        });
        System.out.println("Every place" + at + ": " + key + " µs a key, " + cost[0] + " µs and " + cost[1] + " bytes a frame");
        point(line(1, 0));
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-places-tip-" + gui);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check.accept("a line of the sacks sends one command " + sent + at, sent.equals(List.of("sacks")));
        context.waitTicks(20);
        sent.clear();
        search("");
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage diamond"));
        context.waitTicks(6);
        context.getInput().setCursorPos(2, 2);
        for (int key2 : new int[] {InputConstants.KEY_TAB, InputConstants.KEY_TAB, InputConstants.KEY_TAB, InputConstants.KEY_TAB,
                InputConstants.KEY_TAB, InputConstants.KEY_DOWN}) context.getInput().pressKey(key2);
        context.waitTicks(6);
        context.takeScreenshot("sbu-storage-places-keys-" + gui);
        check.accept("the keys reach a chest and the narrator reads it" + at, context.computeOnClient(c ->
                all(c).label().startsWith("Island chests") && all(c).label().contains("Enchanted Diamond")
                        && all(c).label().endsWith("Enter: Outline the chest")));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(4);
        check.accept("Enter on it closes the view and outlines that chest" + at, sent.isEmpty() && context.computeOnClient(c ->
                c.gui.screen() == null && mod.services().worldShapes().shapes().stream()
                        .filter(io.github.maltenn.skyblockultimate.api.world.Shape.Outline.class::isInstance).count() == 1));
        search("");
        context.runOnClient(c -> mod.services().modCommands().run("find clear"));
        context.runOnClient(c -> view(true));
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage diamond"));
        context.waitTicks(6);
        context.takeScreenshot("sbu-storage-places-list-" + gui);
        search("");
        close();
    }

    private Rect line(int page, int row) {
        return context.computeOnClient(c -> {
            Rect at = all(c).pageRect(page);
            return new Rect(at.x() + 24, at.y() + 14 + row * 22, 40, 14);
        });
    }

    private void anywhere(int gui, List<String> sent) {
        String at = " at GUI scale " + gui;
        context.runOnClient(c -> view(true));
        context.runOnClient(c -> c.getConnection().sendCommand("sbu storage"));
        context.waitTicks(6);
        context.takeScreenshot("sbu-storage-all-" + gui);
        check.accept("/sbu storage opens" + at, screen("Stored items"));
        slot(12, InputConstants.MOUSE_BUTTON_RIGHT);
        context.takeScreenshot("sbu-storage-inside-" + gui);
        check.accept("a right click looks inside" + at, screen("Backpack 4"));
        slot(45, InputConstants.MOUSE_BUTTON_LEFT);
        point(context.computeOnClient(c -> ((ClientMenuScreen) c.gui.screen()).searchBox()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        type("aotv sharp 7");
        context.getInput().setCursorPos(2, 2);
        context.takeScreenshot("sbu-storage-typed-" + gui);
        context.waitTicks(20);
        sent.clear();
        pointSlot(0);
        context.waitTicks(4);
        context.takeScreenshot("sbu-storage-typed-tip-" + gui);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        // Ender Chest 8 is a full page with two of them; the others have one.
        check.accept("a click opens the page with the most by one command " + sent + at, sent.equals(List.of("enderchest 8")));
        check.accept("the screen closes and keeps the words" + at, context.computeOnClient(c -> c.gui.screen() == null
                && mod.services().menuSearch().text().equals("aotv sharp 7")));
        search("");
    }

    private boolean screen(String title) {
        return context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen menu
                && menu.getTitle().getString().equals(title));
    }

    private void slot(int index, int button) {
        pointSlot(index);
        context.getInput().pressMouse(button);
        context.waitTicks(4);
    }

    private void pointSlot(int index) {
        double[] at = SbuClientGameTest.slotCentre(context, index, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
    }

    private void point(Rect at) {
        double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        context.getInput().setCursorPos((at.x() + at.width() / 2) * scale, (at.y() + at.height() / 2) * scale);
        context.waitTicks(3);
    }

    private void close() {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(4);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }
}
