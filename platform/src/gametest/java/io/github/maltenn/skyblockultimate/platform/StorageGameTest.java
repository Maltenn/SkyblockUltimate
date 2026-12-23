package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The storage search beside a full menu, its page buttons and {@code /sbu storage}, on a wide and a small screen. */
record StorageGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                       BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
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
            for (int page = 1; page <= 18; page++) fill("Jumbo Backpack (Slot #" + page + ")", 9 + page);
            for (int gui : new int[] {2, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                beside(gui, sent);
                anywhere(gui, sent);
            }
        } finally {
            close();
            context.runOnClient(c -> {
                mod.services().menuSearch().clear();
                mod.commandKeys().sender.sink = sink;
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            world.getServer().runCommand("gamemode " + mode.getName() + " @a");
            context.waitTicks(5);
        }
    }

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
            chest.setItem(9 + i, i % 5 == 0 ? sword(1 + (page + i) % 7) : i % 3 == 0 ? gems
                    : SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "FLAWLESS_RUBY_GEM", "§5Flawless Ruby", "§5§lEPIC"));
        }
        return chest;
    }

    private void fill(String title, int page) {
        SbuClientGameTest.open(context, world, chest(page), 6, title);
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

    private void anywhere(int gui, List<String> sent) {
        String at = " at GUI scale " + gui;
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
        for (char letter : "aotv sharp 7".toCharArray()) {
            context.getInput().pressKey(letter == ' ' ? InputConstants.KEY_SPACE
                    : letter == '7' ? InputConstants.KEY_7 : InputConstants.KEY_A + letter - 'a');
        }
        context.waitTicks(4);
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
