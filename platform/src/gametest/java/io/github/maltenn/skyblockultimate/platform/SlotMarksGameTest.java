package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.AbilityTimers;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.features.items.Equipment;
import io.github.maltenn.skyblockultimate.platform.item.InventoryColumnHook;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.InteractionHand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** What the player sees on slots: recovering bars, corner names, and the words features add to /sbu. */
final class SlotMarksGameTest {
    private static final Setting<Boolean> TIMERS = Setting.toggle("everyday.cooldowns.enabled", true);
    private static final ValueKey<String> TIMER_B = ValueKey.of("timers.b_state", String.class);
    private static final Setting<Boolean> CRAFT_GUARD = Setting.toggle("items.quick_craft.enabled", false);
    private static final Setting<String> BULK_KEEP = io.github.maltenn.skyblockultimate.features.items.BulkSell.KEEP;
    private static final Setting<Long> CRAFT_MINIMUM = io.github.maltenn.skyblockultimate.features.items.QuickCraftGuard.MIN_VALUE;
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
        var timers = context.computeOnClient(c -> AbilityTimers.READING.running(mod.session().values()).orElseThrow());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                    long now = System.currentTimeMillis();
                    timers.show(new AbilityCooldowns(List.of(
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
            tiaRelays();
            fossils();
            scrapButton();
            chestReveal();
            drillShopping();
            equipment();
            garden();
            previews();
            narrowPanels();
            shops();
            sellEverything();
            egglocator();
            commands();
        } finally {
            context.runOnClient(c -> {
                timers.show(new AbilityCooldowns(List.of()));
                settings.clearOverride(TIMERS);
                c.options.guiScale().set(scale);
                c.resizeGui();
                c.gui.setScreen(null);
                mod.kernel().features().refresh();
            });
        }
    }

    /** The first click on the Bazaar's sell-all button is kept while the sale holds a listed item, the second passes. */
    private void sellEverything() {
        var chest = new SimpleContainer(54);
        chest.setItem(47, plain(Items.CHEST, "Sell Inventory Now", " 1x Recombobulator 3000 for 5,000,000 coins", "",
                "You earn: 4,950,000 coins", "", "Click to sell!"));
        openMenu(chest, "Bazaar ➜ Farming");
        context.runOnClient(c -> {
            mod.kernel().settings().override(BULK_KEEP, "Recombobulator 3000");
            check.accept("Sell Inventory Now asks first",
                    !ItemGuardHook.mayContainerInput(c.player, 47, ContainerInput.PICKUP));
            check.accept("A second click sells", ItemGuardHook.mayContainerInput(c.player, 47, ContainerInput.PICKUP));
            mod.kernel().settings().clearOverride(BULK_KEEP);
        });
        close();
    }

    private void egglocator() {
        context.runOnClient(c -> {
            var hand = InteractionHand.MAIN_HAND;
            var original = c.player.getItemInHand(hand);
            var uses = new java.util.ArrayList<String>();
            try (var _ = mod.kernel().events().subscribe(Id.of("test.egglocator"), ItemUsed.class,
                    EventPriority.NORMAL, use -> uses.add(use.item().id()))) {
                c.player.setItemInHand(hand, SbuClientGameTest.skyblockItem(Items.COMPASS, "EGGLOCATOR", "Egglocator"));
                UseItemCallback.EVENT.invoker().interact(c.player, c.level, hand);
                check.accept("Right click reports the Egglocator once", uses.equals(List.of("EGGLOCATOR")));
            } finally {
                c.player.setItemInHand(hand, original);
            }
        });
    }

    private void commands() {
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(
                GameText.of("Profile ID: 00000000-0000-0000-0000-000000000047"), false)));
        var tree = new SimpleContainer(54);
        tree.setItem(12, plain(Items.DIAMOND, "Mole", "Level 46/200"));
        openMenu(tree, "Heart of the Mountain");
        close();
        context.runOnClient(c -> {
            var sounds = mod.kernel().services().get(Sounds.class);
            String note = "minecraft:entity.experience_orb.pickup";
            try (var _ = sounds.watch(java.util.Set.of(note));
                    var _ = mod.kernel().events().subscribe(Id.of("test.chest"), SoundHeard.class,
                            EventPriority.NORMAL, play -> {
                                if (play.id().equals(note) && play.pitch() == 1f) sounds.quietCurrent(play);
                            })) {
                check.accept("One exact positional note stops", WorldSignals.sound(note, 1, 1, 0, 0, 0, false));
                check.accept("A different pitch plays", !WorldSignals.sound(note, 0.5f, 1, 0, 0, 0, false));
                check.accept("Relative cues play", !WorldSignals.sound(note, 1, 1, 0, 0, 0, true));
            }
            var goals = mod.services().trackers().tracker(Id.of("mining.hotm_cost"));
            c.getConnection().sendCommand("sbu perk Mole");
            check.accept("Local perk command pins the menu perk", goals.label("gemstone").orElse("").equals("Mole"));
            c.getConnection().sendCommand("sbu perk clear gemstone");
            check.accept("Local perk command clears the pin", goals.label("gemstone").isEmpty());
        });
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
        context.runOnClient(c -> {
            var store = mod.services().waypoints();
            var before = store.savedOn("hub");
            var square = List.of(new Waypoint("Test loop 1", 0, 70, 0, 1),
                    new Waypoint("Test loop 2", 10, 70, 10, 2),
                    new Waypoint("Test loop 3", 10, 70, 0, 3),
                    new Waypoint("Test loop 4", 0, 70, 10, 4));
            try {
                check.accept("Test loop is free", store.append("hub", square));
                c.getConnection().sendCommand("sbu route optimize Test loop");
                c.getConnection().sendCommand("sbu route structure Test loop 2");
                var saved = store.savedOn("hub");
                check.accept("Route commands keep the crossing", saved.containsAll(square));
                check.accept("Optimize renumbers the loop", saved.contains(new Waypoint("Test loop short 2", 10, 70, 0, 3)));
                check.accept("Structure averages stops", saved.contains(new Waypoint("Test loop check 1", 5, 70, 5, 1)));
            } finally {
                for (var point : store.savedOn("hub"))
                    if (point.name().startsWith("Test loop ") && !before.contains(point)) store.remove("hub", point.name());
            }
        });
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

    private void tiaRelays() {
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(
                GameText.of("[NPC] Tia the Fairy: The next relay is in the castle ruins!"), false)));
        var chest = new SimpleContainer(54);
        for (int i = 10; i <= 13; i++) {
            var stack = plain(Items.PAPER, "Chip", "Hear!");
            stack.setCount(8);
            chest.setItem(i, stack);
        }
        openMenu(chest, "Network Relay");
        context.runOnClient(c -> {
            var menu = c.player.containerMenu;
            var state = mod.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            var marks = mod.services().slotOverlays();
            for (int i = 10; i <= 11; i++) {
                c.gameMode.handleContainerInput(menu.containerId, i, 1,
                        net.minecraft.world.inventory.ContainerInput.PICKUP, c.player);
                WorldSignals.sound("minecraft:block.note_block.harp", i == 10 ? 1.5f : 1f, 1,
                        c.player.getX(), c.player.getY(), c.player.getZ(), false);
            }
            check.accept("Relay ranks the two right-clicked chips by pitch",
                    marks.menuSlotDecoration(state.item(10).orElseThrow(), state)
                            .flatMap(m -> m.text()).orElse("").equals("#2")
                    && marks.menuSlotDecoration(state.item(11).orElseThrow(), state)
                            .flatMap(m -> m.text()).orElse("").equals("#1"));
            check.accept("Relay highlights the next unheard chip",
                    marks.menuSlotDecoration(state.item(12).orElseThrow(), state)
                            .filter(m -> m.highlight().isPresent()).isPresent());
            mod.session().accept(new Facts.Chat(GameText.of("You completed the maintenance on the relay!"), false));
        });
        close();
    }

    /** The excavator early and late in a dig: one best tile, certain tiles, and a card that fits. */
    private void fossils() {
        island("mining_3", "Dwarven Mines");
        var settings = mod.kernel().settings();
        var shade = io.github.maltenn.skyblockultimate.features.mining.FossilSolver.SHADE;
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                fossil(gui, "start", "", "", 18, "0.0", 1, 0);
                fossil(gui, "late", "13 21 29", "40 14 19", 11, "25.0", 1, 0);
                context.runOnClient(c -> settings.override(shade, true));
                fossil(gui, "shade", "31", "30", 12, "8.3", 2, 1);
                context.runOnClient(c -> settings.clearOverride(shade));
                fossil(gui, "lost", "31", "30 23", 8, "8.3", 0, 0);
            }
        } finally {
            context.runOnClient(c -> {
                settings.clearOverride(shade);
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            island("hub", "Hub");
        }
    }

    private void fossil(int gui, String name, String white, String empty, int charges, String percent, int least, int hover) {
        var chest = new SimpleContainer(54);
        var found = List.of(white.split(" "));
        var missed = List.of(empty.split(" "));
        for (int slot = 0; slot < 54; slot++) {
            String key = Integer.toString(slot);
            var glass = Items.STAINED_GLASS_PANE;
            chest.setItem(slot, plain(found.contains(key) ? glass.white() : missed.contains(key) ? glass.black() : glass.brown(),
                    found.contains(key) ? "§fFossil" : "§6Dirt", "§7Fossil Excavation Progress: §e" + percent + "%", "",
                    "§7Chisel Charges Remaining: §a" + charges));
        }
        openMenu(chest, "Fossil Excavator");
        hover(hover, false);
        context.takeScreenshot("sbu-fossil-" + name + "-" + gui);
        String seen = context.computeOnClient(c -> {
            var menu = mod.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            long marked = menu.items().stream().filter(item -> mod.services().slotOverlays()
                    .menuSlotDecoration(item, menu).isPresent()).count();
            Rect card = mod.menuExtras().panelBounds().orElse(null);
            if (card == null || card.x() < 0 || card.y() < 0 || card.width() > 146
                    || card.bottom() > c.getWindow().getGuiScaledHeight()) return "card " + card;
            return least == 0 ? marked == 0 ? "" : marked + " marks" : marked >= least ? "" : marked + " marks";
        });
        check.accept("fossil board " + name + " has its marks and card at GUI scale " + gui + " " + seen, seen.isEmpty());
        close();
    }

    /** The button before a dig: on the screen, off the menu, one command for one click, and gone during a dig. */
    private void scrapButton() {
        var settings = mod.kernel().settings();
        var readers = java.util.stream.Stream.of("sack_contents", "sack_pins", "sack_watch", "kits", "clean_out")
                .map(feature -> Setting.toggle("items." + feature + ".enabled", true)).toList();
        var sent = new java.util.ArrayList<String>();
        var sink = context.computeOnClient(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            // The test supplies the sacks.
            readers.forEach(reader -> settings.override(reader, false));
            mod.kernel().features().refresh();
            return before;
        });
        island("mining_3", "Dwarven Mines");
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("clear @a");
        var stock = context.computeOnClient(c -> mod.session().values().publish(SackStock.STOCK));
        try {
            context.runOnClient(c -> stock.set(new SackStock(List.of(
                    new SackStock.Entry("Suspicious Scrap", java.util.Optional.of("SUSPICIOUS_SCRAP"), 1_234, true, 1)))));
            carry(0, SbuClientGameTest.skyblockItem(Items.IRON_NUGGET, "SUSPICIOUS_SCRAP", "§9Suspicious Scrap", "§9§lRARE"));
            var chest = new SimpleContainer(54);
            chest.setItem(31, plain(Items.EMERALD, "§aStart Excavator"));
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(20);
                openMenu(chest, "Fossil Excavator");
                context.waitTicks(25);
                String at = " at GUI scale " + gui;
                Rect button = context.computeOnClient(c -> mod.menuButtons.bounds("scrap_fetch").orElse(null));
                check.accept("the scrap button stands beside the excavator" + at, button != null && context.computeOnClient(c -> {
                    var frame = io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.frame(c.gui.screen());
                    return button.x() >= 0 && button.y() >= 0 && button.right() <= c.getWindow().getGuiScaledWidth()
                            && button.bottom() <= c.getWindow().getGuiScaledHeight()
                            && (frame == null || !frame.intersects(button));
                }));
                if (button != null) {
                    sent.clear();
                    context.getInput().setCursorPos(button.centerX() * gui, button.centerY() * gui);
                    context.waitTicks(3);
                    context.takeScreenshot("sbu-scrap-button-" + gui);
                    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                    context.waitTicks(4);
                    check.accept("one click takes scrap once " + sent + at, sent.equals(List.of("gfs SUSPICIOUS_SCRAP 63")));
                    context.waitTicks(4);
                    check.accept("and the button waits for it" + at, context.computeOnClient(c ->
                            mod.menuButtons.bounds("scrap_fetch").isEmpty()));
                }
                close();
                // The button is back five seconds after a click that brought nothing.
                context.waitTicks(110);
            }
            var dig = new SimpleContainer(54);
            dig.setItem(31, plain(Items.STAINED_GLASS_PANE.brown(), "§6Dirt"));
            openMenu(dig, "Fossil Excavator");
            check.accept("no scrap button during a dig", context.computeOnClient(c ->
                    mod.menuButtons.bounds("scrap_fetch").isEmpty()));
            close();
        } finally {
            context.runOnClient(c -> {
                stock.close();
                mod.commandKeys().sender.sink = sink;
                readers.forEach(settings::clearOverride);
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            world.getServer().runCommand("clear @a");
            world.getServer().runCommand("gamemode creative @a");
            island("hub", "Hub");
        }
    }

    private void chestReveal() {
        var enabled = Setting.toggle("dungeons.chest_reveal.enabled", false);
        var seconds = io.github.maltenn.skyblockultimate.features.dungeons.ChestReveal.SECONDS;
        var settings = mod.kernel().settings();
        var chest = new SimpleContainer(54);
        var drops = List.of(SbuClientGameTest.skyblockItem(Items.BOOK, "TEST_BOOK", "Reward Book", "COMMON"),
                SbuClientGameTest.skyblockItem(Items.EMERALD, "TEST_GEM", "Reward Gem", "RARE"),
                SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "TEST_SWORD", "Reward Sword", "LEGENDARY SWORD"));
        context.runOnClient(c -> {
            settings.override(enabled, true);
            settings.override(seconds, 3L);
        });
        try {
            island("dungeon", "Dungeon");
            openMenu(chest, "Bedrock Chest");
            // Park the cursor before the first contents arrive, as when opening a chest.
            hover(24, false);
            long before = context.computeOnClient(c -> ItemHooks.picturesDrawn());
            server(() -> {
                for (int i = 0; i < drops.size(); i++) chest.setItem(20 + i * 2, drops.get(i).copy());
                chest.setItem(31, plain(Items.CHEST, "Open Reward Chest", "Cost", "FREE"));
                chest.setItem(32, plain(Items.FEATHER, "Reroll Chest"));
            });
            // Not a number of ticks: the reveal lasts three seconds, which a slow machine spends in a few of them.
            for (int i = 0; i < 40 && context.computeOnClient(c -> ItemHooks.picturesDrawn() <= before); i++) {
                context.waitTick();
            }
            context.waitTicks(2);
            check.accept("the chest draws covers over unchanged loot", context.computeOnClient(c -> {
                if (ItemHooks.picturesDrawn() <= before) return false;
                for (int i = 0; i < drops.size(); i++) {
                    if (!ItemStack.matches(drops.get(i), c.player.containerMenu.getSlot(20 + i * 2).getItem())) return false;
                }
                return true;
            }));
            check.accept("the covered sword shows its own tooltip", context.computeOnClient(c -> {
                var menu = mod.kernel().services().get(SkyblockState.class).menu().orElseThrow();
                var stack = c.player.containerMenu.getSlot(24).getItem();
                return mod.services().slotOverlays().menuPicture(menu.item(24).orElseThrow(), menu).isPresent()
                        && TooltipStyle.lastShown(Pace.recent(200)) != null
                        && net.minecraft.client.gui.screens.Screen.getTooltipFromItem(c, stack)
                                .getFirst().getString().contains("Reward Sword");
            }));
            context.takeScreenshot("sbu-chest-reveal");
            for (int i = 0; i < 100 && context.computeOnClient(c -> mod.services().slotOverlays().hasMenuPictures()); i++) {
                context.waitTick();
            }
            check.accept("chest pictures unregister after the reveal", context.computeOnClient(c ->
                    !mod.services().slotOverlays().hasMenuPictures()));
        } finally {
            close();
            context.runOnClient(c -> {
                settings.clearOverride(enabled);
                settings.clearOverride(seconds);
            });
            island("hub", "Hub");
        }
    }

    private void turn(SimpleContainer chest, int slot, ItemStack card) {
        server(() -> chest.setItem(slot, card.copy()));
        server(() -> chest.setItem(slot, pane()));
    }

    /** Exercise the real inventory hit targets, including a second click after the list redraws. */
    private void drillShopping() {
        var settings = mod.kernel().settings();
        var list = Setting.text("items.shopping_list.items", "").main();
        var enchants = Setting.toggle("items.upgrade_audit.enchants", true);
        String original = context.computeOnClient(c -> settings.get(list));
        int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
        var before = context.computeOnClient(c -> c.player.getMainHandItem().copy());
        world.getServer().runCommand("gamemode survival @a");
        context.waitTicks(5);
        try {
            context.runOnClient(c -> {
                settings.set(list, "");
                settings.override(enchants, false);
            });
            carry(slot, SbuClientGameTest.skyblockItem(Items.PRISMARINE_SHARD, "TITANIUM_DRILL_4",
                    "§6Titanium Drill DR-X655", "§6§lLEGENDARY DRILL"));
            inventory();
            if (!clickGear(false)) return;
            if (!clickGear(true)) return;
            check.accept("one engine purchase on the shopping list", context.computeOnClient(c -> !settings.get(list).isEmpty()));
            if (!clickGear(true)) return;
            check.accept("the second click removes the purchase", context.computeOnClient(c -> settings.get(list).isEmpty()));
            clickGear(false);
        } finally {
            context.setScreen(() -> null);
            carry(slot, before);
            context.runOnClient(c -> {
                settings.set(list, original);
                settings.clearOverride(enchants);
            });
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private boolean clickGear(boolean engine) {
        double[] point = context.computeOnClient(c -> {
            var at = mod.menuExtras().panelBounds().orElse(null);
            if (at == null) return null;
            int scale = c.options.guiScale().get();
            for (int y = 0; y < at.height(); y++) {
                for (int x = (int) at.width() - 2; x >= 0; x -= 4) {
                    var part = mod.services().menuPanels().partAt(x, y).orElse(null);
                    if (part == null || part.local().isEmpty() || part.card().isPresent() != engine) continue;
                    if (engine && !part.card().orElseThrow().show(false).toString().contains("Drill Engine")) continue;
                    return new double[] {(at.x() + x) * scale, (at.y() + y + 2) * scale};
                }
            }
            return null;
        });
        check.accept(engine ? "engine row answers to clicks" : "gear button answers to clicks", point != null);
        if (point == null) return false;
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        return true;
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
        var settings = mod.kernel().settings();
        try {
            wornSlots(sent);
            sent.clear();
            context.runOnClient(c -> settings.override(Equipment.SLOTS, false));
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
                // The title and rows of 12 px; the second row holds the cloak. Gear upgrades stands below in the same panel.
                context.getInput().setCursorPos((card.x() + 24) * gui, (card.y() + 34) * gui);
                context.waitTicks(6);
                context.takeScreenshot("sbu-equipment-hover-" + gui);
                check.accept("a remembered piece shows its tooltip at GUI scale " + gui,
                        context.computeOnClient(c -> TooltipStyle.lastShown(Pace.recent(100)) != null));
                check.accept("the tooltip leaves its own card readable at GUI scale " + gui, context.computeOnClient(c -> {
                    int[] tip = TooltipStyle.lastShown(Pace.recent(200));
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
            context.runOnClient(c -> {
                mod.commandKeys().sender.sink = sink;
                settings.clearOverride(Equipment.SLOTS);
            });
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    /** The same pieces between player and crafting grid, and new ones after a swap in the Loadouts menu. */
    private void wornSlots(List<String> sent) {
        var settings = mod.kernel().settings();
        world.getServer().runCommand("clear @a");
        try {
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                inventory();
                check.accept("worn equipment stands in the inventory at GUI scale " + gui, worn("MOLTEN_NECKLACE"));
                check.accept("the off hand makes room at GUI scale " + gui, offHand(false));
                check.accept("no equipment card beside it too at GUI scale " + gui, context.computeOnClient(c ->
                        !mod.services().menuPanels().drawList().toString().contains("Molten Cloak")));
                point(1, gui);
                context.takeScreenshot("sbu-equipment-slots-" + gui);
                check.accept("a worn piece shows its tooltip at GUI scale " + gui, context.computeOnClient(c ->
                        TooltipStyle.lastShown(Pace.recent(200)) != null
                                && mod.menuExtras().shownTip().filter(tip -> tip.itemId().equals("MOLTEN_CLOAK")).isPresent()));
                context.setScreen(() -> null);
            }
            context.runOnClient(c -> {
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            var loadouts = new SimpleContainer(54);
            loadouts.setItem(10, piece(Items.PAPER, "HONEYCOMB_NECKLACE", "§5Marshy Honeycomb Necklace", "NECKLACE"));
            loadouts.setItem(19, piece(Items.PAPER, "DAVIDS_CLOAK", "§dMarshy David's Cloak", "CLOAK"));
            loadouts.setItem(37, piece(Items.PAPER, "VEILSHROOM_BRACELET", "§5Marshy Veilshroom Bracelet", "BRACELET"));
            loadouts.setItem(49, plain(Items.BARRIER, "§cClose"));
            openMenu(loadouts, "(1/3) Loadouts");
            close();
            inventory();
            check.accept("a loadout swap changes the equipment in the inventory", worn("HONEYCOMB_NECKLACE"));
            point(3, 3);
            context.takeScreenshot("sbu-equipment-slots-loadout");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            check.accept("one click on a worn piece sends one command " + sent, sent.equals(List.of("equipment")));
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(Appearance.MENU_LOOK, false));
            inventory();
            context.takeScreenshot("sbu-equipment-slots-vanilla");
            check.accept("the equipment stands in the game's own inventory too", worn("HONEYCOMB_NECKLACE"));
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.clearOverride(Appearance.MENU_LOOK));
            world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:stick");
            context.waitTicks(5);
            inventory();
            context.takeScreenshot("sbu-equipment-slots-offhand");
            check.accept("something in the off hand keeps its slot", offHand(true) && context.computeOnClient(c ->
                    InventoryColumnHook.place(c.gui.screen(), 0) == null && mod.menuExtras().panelBounds().isPresent()));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.clearOverride(Appearance.MENU_LOOK));
            world.getServer().runCommand("clear @a");
            context.waitTicks(5);
        }
    }

    private void inventory() {
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(8);
    }

    private boolean worn(String necklace) {
        return context.computeOnClient(c -> InventoryColumnHook.place(c.gui.screen(), 3) != null
                && mod.services().inventoryColumn().pieces().getFirst().itemId().equals(necklace));
    }

    private boolean offHand(boolean shown) {
        return context.computeOnClient(c -> c.player.inventoryMenu.getSlot(InventoryMenu.SHIELD_SLOT).isActive() == shown);
    }

    private void point(int piece, int gui) {
        Rect at = context.computeOnClient(c -> InventoryColumnHook.place(c.gui.screen(), piece));
        if (at == null) return;
        context.getInput().setCursorPos((at.x() + 9) * gui, (at.y() + 9) * gui);
        context.waitTicks(6);
    }

    /** Essence and NPC shops, quick craft, menu focus and the Bazaar key, with fixed prices. */
    private void shops() {
        context.runOnClient(c -> TooltipGameTest.prices(mod));
        context.waitTicks(5);
        world.getServer().runCommand("clear @a");
        world.getServer().runCommand("gamemode survival @a");
        var sent = new java.util.ArrayList<String>();
        var sink = context.computeOnClient(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            return before;
        });
        try {
            carry(0, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "§6Hyperion", "§6§lLEGENDARY DUNGEON SWORD"));
            carry(1, SbuClientGameTest.skyblockItem(Items.POTION, "POTION", "§fSpeed VIII Potion", "§f§lCOMMON"));
            carry(2, SbuClientGameTest.skyblockItem(Items.DIAMOND_BLOCK, "ENCHANTED_DIAMOND_BLOCK",
                    "§9Enchanted Diamond Block", "§9§lRARE"));
            carry(9, SbuClientGameTest.skyblockItem(Items.IRON_CHESTPLATE, "NECRON_CHESTPLATE", "§6Necron's Chestplate",
                    "§6§lLEGENDARY DUNGEON CHESTPLATE"));
            for (int gui : List.of(2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                essenceShop(gui, sent);
                npcShop(gui);
                couponShop(gui);
                craft(gui);
                focus(gui);
            }
            bazaarKey(sent);
            sackKey(sent);
            supercraftLoss();
        } finally {
            context.runOnClient(c -> mod.commandKeys().sender.sink = sink);
            world.getServer().runCommand("clear @a");
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private void carry(int slot, ItemStack stack) {
        world.getServer().runOnServer(server ->
                server.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, stack.copy()));
        context.waitTicks(2);
    }

    private void essenceShop(int gui, List<String> sent) {
        var chest = new SimpleContainer(54);
        chest.setItem(4, plain(Items.NETHER_STAR, "§dWither Essence Shop", "§7Your Wither Essence: §d2,275"));
        String[][] perks = {{"Forbidden Health III", "500"}, {"Forbidden Defense II", "250"}, {"Forbidden Speed II", "250"},
                {"Forbidden Intelligence V", "1,500"}, {"Forbidden Strength I", "100"}, {"Forbidden Blessing IV", "800"},
                {"Echos of the Lost II", "500"}};
        for (int i = 0; i < perks.length; i++) {
            chest.setItem(10 + i, plain(Items.ENCHANTED_BOOK, "§a" + perks[i][0], "§7Grants a permanent bonus.", "",
                    "§7Cost", "§d" + perks[i][1] + " Wither Essence", "", "§eClick to unlock!"));
        }
        openMenu(chest, "Wither Essence Shop");
        hover(10, false);
        context.takeScreenshot("sbu-essence-shop-" + gui);
        if (gui == 3) {
            Rect card = context.computeOnClient(c -> mod.menuExtras().panelBounds().orElse(null));
            check.accept("the essence card stands beside the shop", card != null);
            check.accept("recipe viewers are told where the card lies", card != null && context.computeOnClient(c ->
                    RecipeAccess.around(c.gui.screen()).contains(card)));
            if (card != null) {
                sent.clear();
                // Header, Owned, Next tiers, All tiers, then Instant buy.
                context.getInput().setCursorPos((card.x() + 30) * gui, (card.y() + card.height() * 0.37) * gui);
                context.waitTicks(6);
                context.takeScreenshot("sbu-essence-shop-buy");
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(4);
                check.accept("one click on the price sends one search " + sent, sent.equals(List.of("bz Wither Essence")));
            }
        }
        close();
    }

    private void couponShop(int gui) {
        var chest = new SimpleContainer(54);
        chest.setItem(10, SbuClientGameTest.skyblockItem(Items.BOOK, "HOT_POTATO_BOOK", "Hot Potato Book",
                "Cost", "Agatha's Coupon x10", "Click to buy!"));
        openMenu(chest, "Agatha's Shop");
        hover(10, false);
        check.accept("coupon shop leaves the item tooltip visible " + gui, context.computeOnClient(c -> {
            var card = mod.menuExtras().panelBounds().orElse(null);
            int[] tip = TooltipStyle.lastShown(Pace.recent(200));
            return tip != null && (card == null || !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3])));
        }));
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(6);
        double[] at = plot(gui, "Hot Potato Book");
        check.accept("coupon row at scale " + gui, at != null);
        if (at != null) {
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(6);
            check.accept("coupon breakdown at scale " + gui, context.computeOnClient(c ->
                    mod.menuExtras().shownTip().stream().flatMap(t -> t.lore().stream())
                            .anyMatch(line -> line.startsWith("Profit per coupon"))));
            context.takeScreenshot("sbu-coupon-tip-" + gui);
        }
        close();
    }

    private void npcShop(int gui) {
        var chest = new SimpleContainer(54);
        chest.setItem(10, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "RECOMBOBULATOR_3000", "§6Recombobulator 3000",
                "§6§lLEGENDARY", "", "§7Cost", "§d1,000 Wither Essence", "", "§eClick to trade!"));
        chest.setItem(11, SbuClientGameTest.skyblockItem(Items.BOOK, "HOT_POTATO_BOOK", "§5Hot Potato Book",
                "§5§lEPIC", "", "§7Cost", "§d5,000 Wither Essence", "", "§eClick to trade!"));
        chest.setItem(49, plain(Items.HOPPER, "§aSell Item", "§7Click items in your inventory to", "§7sell",
                "§7them to this Shop!"));
        openMenu(chest, "Test Merchant");
        hover(10, false);
        context.takeScreenshot("sbu-npc-shop-" + gui);
        close();
    }

    private void craft(int gui) {
        var chest = new SimpleContainer(54);
        for (int row = 1; row < 4; row++) for (int column = 1; column < 4; column++) chest.setItem(row * 9 + column, pane());
        chest.setItem(16, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "RECOMBOBULATOR_3000", "§6Recombobulator 3000",
                "§6§lLEGENDARY", "", "§eClick to craft!"));
        chest.setItem(25, SbuClientGameTest.skyblockItem(Items.BOOK, "HOT_POTATO_BOOK", "§5Hot Potato Book",
                "§5§lEPIC", "", "§eClick to craft!"));
        chest.setItem(34, plain(Items.BARRIER, "§cQuick Crafting Slot"));
        context.runOnClient(c -> {
            mod.kernel().settings().override(CRAFT_MINIMUM, 1_000_000L);
            mod.kernel().settings().override(CRAFT_GUARD, true);
            mod.kernel().features().refresh();
        });
        openMenu(chest, "Craft Item");
        hover(16, false);
        context.takeScreenshot("sbu-quick-craft-" + gui);
        String marks = context.computeOnClient(c -> {
            var menu = mod.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            var out = new StringBuilder();
            for (int slot : new int[] {16, 25, 34}) {
                out.append(mod.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                        .filter(mark -> mark.highlight().isPresent()).isPresent() ? 'x' : '-');
            }
            return out.toString();
        });
        check.accept("only the dear quick craft result is dark at GUI scale " + gui + " " + marks, marks.equals("x--"));
        context.runOnClient(c -> {
            mod.kernel().settings().clearOverride(CRAFT_MINIMUM);
            mod.kernel().settings().clearOverride(CRAFT_GUARD);
            mod.kernel().features().refresh();
        });
        close();
    }

    private void focus(int gui) {
        for (String title : List.of("Potion Bag", "Stats & Equipment", "Attribute Fusion")) {
            openMenu(new SimpleContainer(54), title);
            hover(0, true);
            if (gui == 3) context.takeScreenshot("sbu-menu-focus-" + title.toLowerCase(java.util.Locale.ROOT)
                    .replaceAll("[^a-z]+", "-"));
            close();
        }
    }

    /** One press of the key sends one command, also when the key is held into the next menu. */
    private void bazaarKey(List<String> sent) {
        context.runOnClient(c -> {
            c.options.guiScale().set(3);
            c.resizeGui();
        });
        openMenu(new SimpleContainer(54), "Large Chest");
        sent.clear();
        context.waitTicks(20);
        hover(2, true);
        context.getInput().holdKey(InputConstants.KEY_F8);
        context.waitTicks(30);
        check.accept("a held Bazaar key sends one command " + sent, sent.equals(List.of("bz Enchanted Diamond Block")));
        close();
        openMenu(new SimpleContainer(54), "Large Chest");
        hover(2, true);
        check.accept("and nothing more in the next menu " + sent, sent.size() == 1);
        context.getInput().releaseKey(InputConstants.KEY_F8);
        context.waitTicks(20);
        hover(0, true);
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitTicks(5);
        check.accept("an item without a Bazaar page goes to the auctions " + sent,
                sent.equals(List.of("bz Enchanted Diamond Block", "auctionsearch Hyperion")));
        close();
    }

    /** One press takes one amount from the sacks, over an item and with it in hand. */
    private void sackKey(List<String> sent) {
        // Sacks are kept per profile, so the key knows none before Hypixel has named the profile.
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(
                GameText.of("Profile ID: 00000000-0000-0000-0000-000000000047"), false)));
        context.waitTicks(3);
        var coal = SbuClientGameTest.skyblockItem(Items.COAL, "COAL", "§fCoal", "§f§lCOMMON");
        carry(3, coal);
        var sack = new SimpleContainer(54);
        sack.setItem(11, SbuClientGameTest.skyblockItem(Items.COAL, "COAL", "§fCoal", "§7Stored: §a1,204§7/20.1k"));
        openMenu(sack, "Mining Sack");
        for (int i = 0; i < 100 && context.computeOnClient(c ->
                mod.session().values().get(SackStock.STOCK).isEmpty()); i++) context.waitTicks(1);
        sent.clear();
        hover(11, false);
        context.getInput().holdKey(InputConstants.KEY_F7);
        context.waitTicks(40);
        check.accept("a held sack key sends one command " + sent, sent.equals(List.of("gfs COAL 64")));
        context.getInput().releaseKey(InputConstants.KEY_F7);
        context.waitTicks(3);
        context.getInput().holdKey(InputConstants.KEY_LSHIFT);
        context.waitTicks(6);
        context.takeScreenshot("sbu-sack-key");
        context.getInput().pressKey(InputConstants.KEY_F7);
        context.waitTicks(3);
        context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
        check.accept("Shift takes as much as fits " + sent, sent.size() == 2 && !sent.getLast().equals("gfs COAL 64"));
        context.waitTicks(120);
        sent.clear();
        Rect search = context.computeOnClient(c -> mod.menuExtras().searchBox().orElse(null));
        check.accept("the menu has a search box", search != null);
        if (search != null) {
            context.getInput().setCursorPos((search.x() + search.width() / 2) * 3, (search.y() + search.height() / 2) * 3);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            hover(11, false);
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitTicks(3);
            check.accept("the sack key is off while the search box has the keyboard " + sent,
                    context.computeOnClient(c -> mod.menuExtras().searchFocused()) && sent.isEmpty());
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitTicks(3);
            check.accept("and so is the Bazaar key " + sent, sent.isEmpty());
        }
        close();
        sent.clear();
        context.runOnClient(c -> c.player.getInventory().setSelectedSlot(3));
        context.waitTicks(120);
        context.getInput().pressKey(InputConstants.KEY_F7);
        context.waitTicks(5);
        check.accept("the item in hand is refilled " + sent, sent.equals(List.of("gfs COAL 64")));
        context.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
    }

    /** A losing Supercraft waits for a second left click; a right click passes. */
    private void supercraftLoss() {
        var chest = new SimpleContainer(54);
        chest.setItem(10, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "PERFECT_SAPPHIRE_GEM",
                "§6Perfect Sapphire Gemstone", "§6§lLEGENDARY"));
        chest.setItem(23, plain(Items.CRAFTING_TABLE, "§aCrafting Table"));
        chest.setItem(25, SbuClientGameTest.skyblockItem(Items.BOOK, "HOT_POTATO_BOOK", "§5Hot Potato Book", "§5§lEPIC"));
        chest.setItem(32, plain(Items.GOLDEN_PICKAXE, "§aSupercraft", "§a✔ §73/1 (3x) Perfect Sapphire Gemstone", "",
                "§7Crafting 1 item into your sacks!"));
        openMenu(chest, "Hot Potato Book Recipe");
        context.waitTicks(20);
        hover(32, false);
        context.takeScreenshot("sbu-supercraft-loss");
        context.runOnClient(c -> {
            check.accept("a right click sets the amount", ItemGuardHook.mayContainerInput(c.player, 32, 1, ContainerInput.PICKUP));
            check.accept("the first click on a losing craft waits",
                    !ItemGuardHook.mayContainerInput(c.player, 32, 0, ContainerInput.PICKUP));
            check.accept("the second one crafts", ItemGuardHook.mayContainerInput(c.player, 32, 0, ContainerInput.PICKUP));
        });
        close();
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
                        context.computeOnClient(c -> TooltipStyle.lastShown(Pace.recent(100)) != null));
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
                        && b.max().y() - b.min().y() < 1.1).count()
                + mod.services().worldShapes().shapes().stream()
                .filter(io.github.maltenn.skyblockultimate.api.world.Shape.Ghost.class::isInstance)
                .map(io.github.maltenn.skyblockultimate.api.world.Shape.Ghost.class::cast)
                .mapToLong(g -> (long) g.corners().size() * g.boxes().size()).sum());
        if (picture != null) SbuClientGameTest.frameShot(context, picture);
        check.accept(what + " marks " + least + " to " + most + " blocks (" + blocks + " blocks, " + boxes + " boxes)"
                + (boxes == blocks * parts ? "" : " " + mod.services().worldShapes().shapes().stream()
                        .filter(s -> !(s instanceof io.github.maltenn.skyblockultimate.api.world.Shape.Label)).limit(6).toList()),
                blocks >= least && blocks <= most && boxes == blocks * parts);
    }

    private void island(String mode, String map) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, map));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
    }

    private void narrowPanels() {
        var settings = mod.kernel().settings();
        var navigation = Setting.toggle("everyday.quicknav.enabled", true);
        var search = Setting.toggle("items.search.enabled", true);
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        var part = PanelPart.local(clicks::incrementAndGet);
        var row = Ui.row("Enchanted Diamond Block stack", "12.4M");
        var card = Ui.card(Ui.header("Value"), row, new Element.Spacer(228, 0));
        world.getServer().runCommand("gamemode survival @a");
        var subscription = context.computeOnClient(c -> {
            settings.override(navigation, true);
            settings.override(search, true);
            settings.override(QuickNav.BUTTONS, "");
            settings.override(QuickNav.LAYOUT, "top");
            mod.kernel().features().refresh();
            c.options.guiScale().set(4);
            c.resizeGui();
            return mod.services().menuPanels().add(Id.of("items.gametest"), contents -> card,
                    element -> java.util.Optional.ofNullable(element == row ? part : null));
        });
        try {
            context.waitTicks(5);
            for (int rows : List.of(6, 3)) {
                context.getInput().setCursorPos(0, 0);
                openMenu(new SimpleContainer(9 * rows), "Panel test");
                String what = rows + " rows at scale 4";
                try {
                    check.accept("narrow panel clears slots, tabs and search for " + what, context.computeOnClient(c -> {
                        Rect bounds = mod.menuExtras().panelBounds().orElse(null);
                        if (bounds == null || bounds.x() < 0 || bounds.y() < 0 || bounds.right() > 480
                                || bounds.bottom() > 270 || bounds.width() > 144
                                || c.getWindow().getGuiScaledWidth() != 480 || c.getWindow().getGuiScaledHeight() != 270
                                || mod.menuExtras().searchBox().filter(b -> !bounds.intersects(b)).isEmpty()
                                || mod.menuButtons.bounds("pets").isEmpty()) return false;
                        for (var slot : SlotWidgets.of(c.gui.screen())) {
                            if (bounds.intersects(new Rect(slot.getX(), slot.getY(), slot.getWidth(), slot.getHeight()))) {
                                return false;
                            }
                        }
                        var menu = mod.kernel().services().get(SkyblockState.class).menu();
                        return mod.services().menuButtons().buttons(menu).stream()
                                .allMatch(button -> mod.menuButtons.bounds(button.id())
                                        .filter(b -> !bounds.intersects(b)).isPresent());
                    }));
                    double[] point = context.computeOnClient(c -> {
                        var at = mod.menuExtras().panelBounds().orElseThrow();
                        for (int y = 0; y < at.height(); y++) {
                            if (mod.services().menuPanels().partAt(at.width() / 2, y).orElse(null) == part) {
                                return new double[] {at.centerX() * 4, (at.y() + y + 3) * 4};
                            }
                        }
                        return null;
                    });
                    check.accept("narrow row has a hit target for " + what, point != null);
                    if (point != null) {
                        int before = clicks.get();
                        context.getInput().setCursorPos(point[0], point[1]);
                        context.waitTicks(3);
                        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                        context.waitTicks(4);
                        check.accept("one local row click for " + what, clicks.get() == before + 1);
                    }
                    context.takeScreenshot("sbu-narrow-panel-" + rows);
                } finally {
                    close();
                }
            }
        } finally {
            context.runOnClient(c -> {
                subscription.close();
                settings.clearOverride(QuickNav.LAYOUT);
                settings.clearOverride(QuickNav.BUTTONS);
                settings.clearOverride(search);
                settings.clearOverride(navigation);
                mod.kernel().features().refresh();
                c.options.guiScale().set(scale);
                c.resizeGui();
            });
            if (creative) world.getServer().runCommand("gamemode creative @a");
        }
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
            int[] tip = TooltipStyle.lastShown(Pace.recent(200));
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
                new SimpleMenuProvider((id, inventory, player) -> chest.getContainerSize() == 27
                        ? ChestMenu.threeRows(id, inventory, chest) : ChestMenu.sixRows(id, inventory, chest),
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
