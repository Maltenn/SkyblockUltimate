package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.menu.CursorKeeper;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.items.SlotLock;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.everyday.ChatFormat;
import io.github.maltenn.skyblockultimate.features.everyday.ChatMarkdown;
import io.github.maltenn.skyblockultimate.domain.chat.ChatFold;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

/**
 * Player input through the real keys and mouse (audit 2026-12-21, input-and-live.md): the slot
 * lock key on the hotbar and over a menu slot, a locked slot keeping a drop and a click, a command
 * key and the Share key reaching the shared command gate (and staying quiet with a screen open), the wiki key over a
 * menu item, the menu search box typed from key presses (a click to focus, letters, the inventory key kept
 * from the menu), the chat and sign calculators on Enter, and copying a chat line with a right
 * click. Each step restores what it changed.
 */
final class InputGameTest {
    private static final Facts.Location HUB = new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub");

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    InputGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                  BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        world.getServer().runCommand("gamemode survival @a");
        context.runOnClient(c -> mod.session().accept(HUB));
        context.waitTicks(3);
        try {
            slotLock();
            commandKey();
            new ShareKeyGameTest(context, mod, check).run();
            new ChatPeekGameTest(context, mod, check).run();
            chatMotion();
            new SightGameTest(context, world, mod, check).run();
            new LeashGameTest(context, world, mod, check).run();
            itemWiki();
            menuSearch();
            chatCalculator();
            signCalculator();
            listingSign();
            chatCopy();
            chatMarks(false);
            keepCursor();
        } finally {
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.runOnClient(c -> mod.session().accept(previous));
            context.waitTicks(5);
        }
    }

    private long locked() {
        return context.computeOnClient(c -> mod.session().values().get(SlotLock.COUNT).orElse(-1L));
    }

    private ItemStack serverSlot(int slot) {
        return world.getServer().computeOnServer(server ->
                server.getPlayerList().getPlayers().getFirst().getInventory().getItem(slot).copy());
    }

    /** H on the hotbar locks the held slot; Q and a click then keep the item; H over the slot unlocks it. */
    private void slotLock() {
        var enabled = Setting.toggle("items.slot_lock.enabled", true);
        var settings = mod.kernel().settings();
        context.runOnClient(c -> {
            settings.override(enabled, true);
            mod.kernel().features().refresh();
            settings.set(SlotLock.SLOTS, "");
        });
        world.getServer().runOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            inventory.clearContent();
            inventory.setItem(0, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "SBU_LOCK_PROBE", "Lock Probe", "RARE SWORD"));
        });
        context.waitTicks(5);
        try {
            context.getInput().pressKey(InputConstants.KEY_1);
            context.waitTicks(2);
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitTicks(3);
            check.accept("the slot lock key locks the held hotbar slot (" + locked() + ")", locked() == 1);

            context.getInput().pressKey(InputConstants.KEY_Q);
            context.waitTicks(6);
            check.accept("a locked hotbar slot keeps its item on the drop key",
                    serverSlot(0).getHoverName().getString().equals("Lock Probe")
                            && context.computeOnClient(c -> !c.player.getInventory().getItem(0).isEmpty()));

            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(6);
            double[] at = SbuClientGameTest.slotCentre(context, 0, true);
            check.accept("the locked slot is on screen", at != null);
            if (at == null) return;
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            check.accept("a click on a locked slot does not pick the item up", context.computeOnClient(c ->
                    c.player.containerMenu.getCarried().isEmpty() && !c.player.getInventory().getItem(0).isEmpty()));
            context.takeScreenshot("sbu-input-slot-locked");
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitTicks(3);
            check.accept("the slot lock key over a menu slot unlocks it (" + locked() + ")", locked() == 0);
            check.accept("the lock key in a menu leaves the menu open", context.computeOnClient(c ->
                    c.gui.screen() instanceof InventoryScreen));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                settings.reset(SlotLock.SLOTS);
                settings.clearOverride(enabled);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
        }
    }

    /** A bound command key sends its command through the gate once; with a screen open it sends nothing. */
    private void commandKey() {
        var settings = mod.kernel().settings();
        var sent = new CopyOnWriteArrayList<String>();
        var original = context.computeOnClient(c -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            settings.set(KeyBook.commandSetting(1), "/pets");
            KeyMapping key = KeyMapping.get("key.skyblockultimate.command_1");
            key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
            KeyMapping.resetMapping();
            return sink;
        });
        try {
            context.waitTicks(2);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("a bound command key sends its command without the slash " + sent, sent.equals(List.of("pets")));
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(10); // past the gate's minimum gap
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("a command key with a screen open sends nothing " + sent, sent.size() == 1);
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.commandKeys().sender.sink = original;
                settings.reset(KeyBook.commandSetting(1));
                KeyMapping.get("key.skyblockultimate.command_1").setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
            });
            context.waitTicks(2);
        }
    }

    private void openChest(String title, SimpleContainer chest) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.closeContainer();
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, chest),
                    Component.literal(title)));
        });
        context.waitTicks(10);
    }

    /** The wiki key (F4) over a SkyBlock item in a menu asks to open its page. */
    private void itemWiki() {
        var chest = new SimpleContainer(27);
        chest.setItem(13, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "Hyperion", "LEGENDARY SWORD"));
        openChest("Auctions Browser", chest);
        try {
            double[] at = SbuClientGameTest.slotCentre(context, 13, false);
            check.accept("the wiki item is on screen", at != null);
            if (at == null) return;
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_F4);
            context.waitTicks(5);
            String screen = context.computeOnClient(c -> c.gui.screen() == null ? "none" : c.gui.screen().getClass().getSimpleName());
            report.accept("wiki key screen: " + screen);
            check.accept("the wiki key over a menu item asks to open the page (" + screen + ")",
                    context.computeOnClient(c -> c.gui.screen() instanceof ConfirmLinkScreen));
        } finally {
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(3);
        }
    }

    /** Ctrl+F focuses the menu search; letters type from key presses; E is kept from the menu. */
    private void menuSearch() {
        var chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.TORCH, 16));
        chest.setItem(1, new ItemStack(Items.COAL, 8));
        openChest("Chest", chest);
        try {
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(3);
            // Fabric's test input sends every key with no modifier bits, so Ctrl+F cannot be pressed
            // here; a click on the box focuses it the same way.
            double[] box = context.computeOnClient(c -> mod.menuExtras().searchBox().map(r -> new double[] {
                    r.centerX() * c.getWindow().getGuiScale(), r.centerY() * c.getWindow().getGuiScale()}).orElse(null));
            check.accept("the menu search box is drawn", box != null);
            if (box == null) return;
            context.getInput().setCursorPos(box[0], box[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check.accept("a click on the menu search focuses it", context.computeOnClient(c -> mod.menuExtras().searchFocused()));
            for (int key : new int[] {InputConstants.KEY_T, InputConstants.KEY_O, InputConstants.KEY_R,
                    InputConstants.KEY_C, InputConstants.KEY_H, InputConstants.KEY_E}) {
                context.getInput().pressKey(key);
                context.waitTicks(1);
            }
            context.waitTicks(2);
            String typed = context.computeOnClient(c -> mod.menuExtras().searchText());
            check.accept("letters type into the menu search from key presses (" + typed + ")", "torche".equals(typed));
            check.accept("typing e in the search keeps the menu open", context.computeOnClient(c ->
                    c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen));
            context.takeScreenshot("sbu-input-menu-search");
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            context.waitTicks(1);
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(2);
            check.accept("Backspace and Enter edit and leave the search", context.computeOnClient(c ->
                    "torch".equals(mod.menuExtras().searchText()) && !mod.menuExtras().searchFocused()));
            context.getInput().pressKey(InputConstants.KEY_E);
            context.waitTicks(4);
            check.accept("with the search left, the inventory key closes the menu again",
                    context.computeOnClient(c -> c.gui.screen() == null));
        } finally {
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(3);
        }
    }

    /** "=12*3" then Enter puts the result in the chat field without sending anything. */
    private void chatCalculator() {
        var history = context.computeOnClient(c -> List.copyOf(c.gui.hud.getChat().getRecentChat()));
        context.setScreen(() -> new ChatScreen("=12*3", false));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        String field = context.computeOnClient(c -> c.gui.screen() instanceof ChatScreen chat
                && chat.getFocused() instanceof EditBox box ? box.getValue() : "<closed>");
        check.accept("Enter on =12*3 writes 36 into the chat field (" + field + ")", "36".equals(field));
        check.accept("the calculator sends nothing", context.computeOnClient(c ->
                history.equals(List.copyOf(c.gui.hud.getChat().getRecentChat()))));
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private void numberSign() {
        context.setScreen(() -> {
            var client = Minecraft.getInstance();
            var sign = new SignBlockEntity(client.player.blockPosition(), Blocks.OAK_SIGN.defaultBlockState());
            sign.setLevel(client.level);
            // Hypixel's amount sign (SkyHanni SignUtils.kt, Skyblocker LocalPlayerMixin.java).
            List<Component> lines = List.of(Component.empty(), Component.literal("^^^^^^^^^^^^^^^"),
                    Component.literal("Enter amount"), Component.empty());
            sign.setText(new SignText(lines, lines, DyeColor.BLACK, false), SignTextSlot.FRONT);
            return new SignEditScreen(sign, SignTextSlot.FRONT, false);
        });
    }

    private void listingSign() {
        numberSign();
        try {
            context.waitTicks(4);
            context.runOnClient(c -> {
                var session = mod.session();
                session.accept(new Facts.MenuOpened(1, GameText.of("Create BIN Auction"), 54));
                session.accept(new Facts.MenuContents(1, List.of(new SlotItem(33, "minecraft:clock", null, 1,
                        GameText.of("Duration: 6 Hours"), List.of(GameText.of("Extra fee: +45 coins"))))));
                var item = ItemReader.read(java.util.Map.of("id", "GEM"), "Gem", List.of(), 1).orElseThrow();
                var menu = mod.kernel().services().get(SkyblockState.class).menu();
                mod.services().menuPanels().update(new MenuContents(menu, List.of(item)), Themes.MODERN,
                        new ElementLayout(new FixedWidthMeasurer()));
                session.accept(new Facts.MenuClosed(1));
            });
            context.getInput().typeChars("74000");
            context.waitTicks(2);
            String hint = context.computeOnClient(c -> {
                if (!(c.gui.screen() instanceof AbstractSignEditScreenAccessor sign)) return "<closed>";
                var lines = List.of(sign.sbu$messages());
                return mod.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.SIGN, lines.getFirst(),
                        lines, 0)).map(TextInputs.Hint::label).orElse("");
            });
            check.accept("Price sign includes the clock fee (" + hint + ")",
                    "You keep 73,215 · fee to list 785".equals(hint));
        } finally {
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
    }

    /** On Hypixel's number sign, typing 12*3 then Enter writes 36 on the first line. */
    private void signCalculator() {
        numberSign();
        try {
            context.waitTicks(4);
            context.getInput().typeChars("12*3");
            context.waitTicks(2);
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(3);
            String first = context.computeOnClient(c -> c.gui.screen() instanceof AbstractSignEditScreenAccessor sign
                    ? sign.sbu$messages()[0] : "<closed>");
            check.accept("Enter on a number sign writes the result (" + first + ")", "36".equals(first));
        } finally {
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
    }

    void chatMarks(boolean markdownOnly) {
        var markdown = Setting.toggle("everyday.chat_markdown.enabled", false);
        var enabled = Setting.toggle("everyday.chat_format.enabled", false);
        var settings = mod.kernel().settings();
        var presence = ChatStyle.foldSetting(ChatFold.PRESENCE);
        String probe = "Party > Name: hello" + " wrapped".repeat(12);
        String previous = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        try {
            context.runOnClient(c -> {
                settings.override(markdown, true);
                settings.override(ChatMarkdown.UNDERLINE, true);
                settings.override(ChatMarkdown.SPOILERS, true);
                settings.override(ChatFormat.PREVIEW, false);
                settings.override(ChatFormat.PREFIX, "icon");
                settings.override(ChatFormat.TIME, "24h");
                settings.override(ChatStyle.TAB_SENDS, false);
                settings.override(ChatStyle.TABS, true);
                settings.override(ChatStyle.MERGE, true);
                settings.override(presence, false);
                settings.override(enabled, true);
                mod.kernel().features().refresh();
                var chat = c.gui.hud.getChat();
                chat.clearMessages(false);
                ChatStyle.reset();
                markdownFonts(c);
                chat.clearMessages(false);
                if (markdownOnly) return;
                ChatStyle.select(ChatStyle.Tab.GUILD);
                chat.addClientSystemMessage(Component.literal(probe).withStyle(net.minecraft.ChatFormatting.BLUE));
                var view = (ChatStyle.View) chat;
                var message = view.sbu$messages().getFirst();
                long stamp = ChatHistory.stamp(message);
                check.accept("hidden party arrival stamped before tab filter", stamp > 0 && view.sbu$lines().isEmpty());
                // Party is part of Chat since round five.
                ChatStyle.select(ChatStyle.Tab.CHAT);
                var rows = view.sbu$lines();
                check.accept("party visible with time and icon in Chat", rows.size() > 1
                        && rows.getLast().parent() == message && ChatStyle.plain(rows.getLast().content()).indexOf("☻ ") == 6);
                settings.override(ChatFormat.TIME, "off");
                check.accept("time disappears from old party line", ChatStyle.plain(rows.getLast().content()).startsWith("☻ "));
                settings.override(ChatFormat.TIME, "24h");
                check.accept("old stamp survives toggling", ChatHistory.stamp(message) == stamp);
            });
            if (markdownOnly) return;
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(4);
            context.runOnClient(c -> {
                var chat = c.gui.hud.getChat();
                var view = (ChatStyle.View) chat;
                String first = ChatStyle.plain(view.sbu$lines().getLast().content()).stripTrailing();
                int bottom = c.getWindow().getGuiScaledHeight() - 40;
                int y = bottom;
                for (; y > bottom - 150; y -= 2) {
                    if (first.equals(rightClick(c, y, InputConstants.MOD_CONTROL))) break;
                }
                check.accept("Ctrl copies just the visible row including time and icon",
                        y > bottom - 150 && first.contains("☻ ") && !first.contains("Party >"));
                check.accept("right click copies full original party line", probe.equals(rightClick(c, y, 0)));
                check.accept("Shift copies original colours", ("§9" + probe).equals(rightClick(c, y, InputConstants.MOD_SHIFT)));
                ChatStyle.select(ChatStyle.Tab.ALL);
                chat.clearMessages(false);
                chat.addClientSystemMessage(Component.literal("--------\nExample\n--------"));
                check.accept("decorated separator rows still fold", view.sbu$lines().size() == 1
                        && ChatStyle.plain(view.sbu$lines().getFirst().content()).endsWith("Example"));
                for (int i = 0; i < 3; i++) chat.addClientSystemMessage(Component.literal("Party > Name: hi"));
                check.accept("repeat retains channel and merges", view.sbu$messages().size() == 2
                        && ChatStyle.plain(view.sbu$lines().getFirst().content()).contains("☻ Name: hi  ×3"));
                for (String line : List.of("Guild > Name: hi", "Officer > Name: hi", "Friend > Name joined.",
                        "Co-op > Name: hi", "[NPC] Jacob: Hello!")) chat.addClientSystemMessage(Component.literal(line));
            });
            for (boolean smooth : List.of(false, true)) {
                context.runOnClient(c -> {
                    settings.override(ChatStyle.SMOOTH, smooth);
                    check.accept("channel screenshot font", ChatStyle.smooth() == smooth);
                    var rows = ((ChatStyle.View) c.gui.hud.getChat()).sbu$lines();
                    for (String icon : List.of("☻", "⚑", "★", "♥", "⌂", "»")) {
                        check.accept("channel mark " + icon, rows.stream().anyMatch(row -> ChatStyle.plain(row.content()).contains(icon)));
                    }
                });
                context.waitTicks(4);
                context.takeScreenshot("sbu-chat-marks-" + (smooth ? "oxanium" : "vanilla"));
            }
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                c.keyboardHandler.setClipboard(previous);
                ChatStyle.select(ChatStyle.Tab.ALL);
                c.gui.hud.getChat().clearMessages(false);
                settings.clearOverride(markdown);
                settings.clearOverride(ChatMarkdown.UNDERLINE);
                settings.clearOverride(ChatMarkdown.SPOILERS);
                for (var key : List.of(enabled, ChatFormat.PREFIX, ChatFormat.TIME, ChatFormat.PREVIEW, presence,
                        ChatStyle.SMOOTH, ChatStyle.TAB_SENDS, ChatStyle.TABS, ChatStyle.MERGE)) settings.clearOverride(key);
                mod.kernel().features().refresh();
            });
        }
    }

    private void markdownFonts(Minecraft client) {
        var chat = client.gui.hud.getChat();
        var hover = new HoverEvent.ShowText(Component.literal("details"));
        var click = new net.minecraft.network.chat.ClickEvent.SuggestCommand("/party ");
        var source = Component.literal("Party > Name: p **")
                .append(Component.literal("x").setStyle(Style.EMPTY.withColor(0x123456)
                        .withHoverEvent(hover).withClickEvent(click)))
                .append("** *i* ~~s~~ __u__ ||z||");
        String original = source.getString();
        chat.addClientSystemMessage(source);
        for (boolean smooth : List.of(true, false, true)) {
            mod.kernel().settings().override(ChatStyle.SMOOTH, smooth);
            var row = ((ChatStyle.View) chat).sbu$lines().getFirst();
            var styles = new java.util.HashMap<Integer, Style>();
            row.content().accept((index, style, code) -> {
                styles.put(code, style);
                return true;
            });
            String text = ChatStyle.plain(row.content());
            Style plain = styles.getOrDefault((int) 'p', Style.EMPTY);
            Style bold = styles.getOrDefault((int) 'x', Style.EMPTY);
            int normalWidth = client.font.width(Component.literal("xxxxxxxx").setStyle(plain));
            int boldWidth = client.font.width(Component.literal("xxxxxxxx").setStyle(bold));
            String detail = " smooth=" + smooth + " text=" + text + " plain=" + plain + " bold=" + bold
                    + " widths=" + normalWidth + "/" + boldWidth;
            check.accept("party Markdown bold, hover, click, colour and original marks for copy" + detail,
                    ChatStyle.smooth() == smooth && text.endsWith("☻ Name: p x i s u █")
                            && row.parent().content().getString().equals(original)
                            && !plain.isBold() && bold.isBold() && boldWidth > normalWidth
                            && plain.getFont().equals(bold.getFont())
                            && FontDescription.DEFAULT.equals(plain.getFont()) == !smooth
                            && hover.equals(bold.getHoverEvent()) && click.equals(bold.getClickEvent())
                            && bold.getColor() != null && bold.getColor().getValue() == 0x123456);
            check.accept("party Markdown italic, strike, underline and spoiler" + detail + " styles=" + styles,
                    styles.getOrDefault((int) 'i', Style.EMPTY).isItalic()
                            && styles.getOrDefault((int) 's', Style.EMPTY).isStrikethrough()
                            && styles.getOrDefault((int) 'u', Style.EMPTY).isUnderlined()
                            && new HoverEvent.ShowText(Component.literal("z")).equals(
                                    styles.getOrDefault((int) '█', Style.EMPTY).getHoverEvent()));
        }
    }

    private static String rightClick(Minecraft client, int y, int modifiers) {
        client.keyboardHandler.setClipboard("");
        client.gui.screen().mouseClicked(new MouseButtonEvent(24, y,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, modifiers)), false);
        return client.keyboardHandler.getClipboard();
    }

    private void chatMotion() {
        var saved = context.computeOnClient(c -> c.gui.hud.getChat().storeState());
        var previous = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        var motion = mod.services().chatMotion();
        try {
            context.runOnClient(c -> {
                c.gui.setScreen(new ChatScreen("", false));
                check.accept("chat input starts settling on open", motion.input() > 0);
                var chat = c.gui.hud.getChat();
                chat.clearMessages(false);
                chat.resetChatScroll();
                for (int i = 0; i < 80; i++) chat.addClientSystemMessage(Component.literal("Scroll row " + i));
                chat.addClientSystemMessage(Component.literal("Moving copy target"));
                check.accept("chat burst stays still", motion.lines() == 0);
            });
            context.waitTicks(2);
            context.runOnClient(c -> {
                var chat = c.gui.hud.getChat();
                var graphics = new net.minecraft.client.gui.GuiGraphicsExtractor(c,
                        new net.minecraft.client.renderer.state.gui.GuiRenderState(), -1, -1);
                chat.addClientSystemMessage(Component.literal("Newest chat row"));
                chat.extractRenderState(graphics, c.font, c.gui.hud.getGuiTicks(),
                        net.minecraft.client.gui.components.ChatComponent.DisplayMode.FOREGROUND, false);
                float offset = io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook.drawnOffset();
                check.accept("new chat row begins displaced", offset > 0);
                float scale = (float) ChatStyle.scale(c.options.chatScale().get());
                int row = (int) (9 * (1 + ChatStyle.spacing(c.options.chatLineSpacing().get())));
                int bottom = (int) ((graphics.guiHeight() - 40) / scale);
                int y = Math.round((bottom - row * 1.5f + offset) * scale);
                check.accept("copy follows the moving previous row", rightClick(c, y, 0).contains("Moving copy target"));
            });
            context.waitFor(c -> motion.lines() == 0, 100);
            context.runOnClient(c -> {
                var chat = c.gui.hud.getChat();
                check.accept("chat settles", motion.lines() == 0);
                chat.scrollChat(4);
                chat.addClientSystemMessage(Component.literal("While scrolled up"));
                check.accept("scrollback stays still", motion.lines() == 0);
            });
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                c.gui.hud.getChat().restoreState(saved);
                c.keyboardHandler.setClipboard(previous);
            });
        }
    }

    /** A right click on a chat line copies that message. */
    private void chatCopy() {
        String probe = "SBU copy probe 4821";
        world.getServer().runCommand("tellraw @a \"" + probe + "\"");
        context.waitTicks(5);
        context.runOnClient(c -> c.keyboardHandler.setClipboard(""));
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(5);
        try {
            double scale = context.computeOnClient(c -> c.getWindow().getGuiScale());
            int height = context.computeOnClient(c -> c.getWindow().getGuiScaledHeight());
            String copied = "";
            int hitAt = -1;
            for (int y = height - 16; y > height - 140 && !copied.contains(probe); y -= 3) {
                context.getInput().setCursorPos(24 * scale, y * scale);
                context.waitTicks(1);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.waitTicks(1);
                copied = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
                hitAt = y;
            }
            report.accept("chat copy hit at " + hitAt + " gp of " + height + ": " + copied);
            check.accept("a right click on a chat line copies it (" + copied + ")", copied.contains(probe));
        } finally {
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
    }

    /**
     * A menu closed and reopened at once (how Hypixel turns a page) keeps the cursor; a menu opened
     * after the reopen window starts centred as in vanilla. Fabric's test harness stops the game from
     * moving the real pointer, and since 26.4 opening a screen ends by reading the real pointer, so
     * the position after it is wherever the mouse of this PC is. The check therefore reads the spot
     * our hook asked for ({@link CursorKeeper#lastSpot}), which is what the game then warps to. With
     * the real mouse this was checked by hand on 2026-12-21.
     */
    private void keepCursor() {
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(4);
        double[] size = context.computeOnClient(c ->
                new double[] {c.getWindow().getScreenWidth(), c.getWindow().getScreenHeight()});
        double x = Math.round(size[0] * 0.71);
        double y = Math.round(size[1] * 0.37);
        context.getInput().setCursorPos(x, y);
        context.waitTicks(2);
        double[] after = context.computeOnClient(c -> {
            boolean grabbed;
            c.gui.setScreen(null);
            grabbed = c.mouseHandler.isMouseGrabbed();
            c.gui.setScreen(new InventoryScreen(c.player));
            var window = c.getWindow();
            double[] spot = CursorKeeper.lastSpot();
            return new double[] {grabbed ? 1 : 0, spot == null ? -1 : MouseHandler.getScaledXPos(window, spot[0]),
                    spot == null ? -1 : MouseHandler.getScaledYPos(window, spot[1]),
                    MouseHandler.getScaledXPos(window, x), MouseHandler.getScaledYPos(window, y)};
        });
        context.waitTicks(2);
        if (after[0] == 0) {
            report.accept("keep cursor: window not focused, the mouse was never grabbed (inconclusive)");
            context.setScreen(() -> null);
            return;
        }
        check.accept("a menu reopened at once keeps the cursor (" + Math.round(after[1]) + "," + Math.round(after[2])
                + " want " + Math.round(after[3]) + "," + Math.round(after[4]) + ")",
                Math.abs(after[1] - after[3]) < 1.5 && Math.abs(after[2] - after[4]) < 1.5);
        context.setScreen(() -> null);
        context.waitTicks(20);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(2);
        boolean centred = context.computeOnClient(c -> CursorKeeper.lastSpot() == null); // left where vanilla puts it
        check.accept("a menu opened after the reopen window starts centred", centred);
        context.setScreen(() -> null);
    }
}
