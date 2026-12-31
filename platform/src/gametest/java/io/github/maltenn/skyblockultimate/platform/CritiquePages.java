package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.core.price.ValuationPolicy;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTags;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonRooms;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomFrame;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomInfo;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomMarks;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.features.everyday.Todos;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.features.everyday.WarpPicture;
import io.github.maltenn.skyblockultimate.features.items.RecipeBook;
import io.github.maltenn.skyblockultimate.features.items.ShoppingList;
import io.github.maltenn.skyblockultimate.features.items.StorageBrowser;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ItemPagesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.StudioScreen;
import io.github.maltenn.skyblockultimate.platform.ui.StylesScreen;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * The pages a command or a button opens, empty, filled, searched and with something chosen, for
 * {@link CritiqueSheets}. Pictures only; every name and item in them is made up.
 */
final class CritiquePages {
    /** {@code -PsbuPages=dyes,storage}: only these groups of pages, and nothing else of the critique. */
    static final Set<String> ONLY = System.getProperty("sbu.gametest.pages", "").isBlank() ? Set.of()
            : Set.of(System.getProperty("sbu.gametest.pages").split(","));
    /** Names that begin with {@code panel-}: sample menus of {@code critique/menus.txt} instead of pages. */
    static final Set<String> PANELS = ONLY.stream().filter(name -> name.startsWith("panel-")).map(name -> name.substring(6))
            .collect(java.util.stream.Collectors.toSet());
    private static final List<Setting<String>> LISTS = List.of(Todos.TASKS, WarpAlias.CUSTOM, WarpAlias.OFF, QuickNav.BUTTONS,
            Radial.SLICES, PlayerTags.ENTRIES);
    private static final Setting<Boolean> ROOMS = Setting.toggle("dungeons.rooms.enabled", true);
    private static final List<Waypoint> POINTS = List.of(new Waypoint("Forge", 9, 150, -5, 0xFF5B8CFF),
            new Waypoint("Outline of the old mine", 9, 150, -2, 0xFFA66BFF, Waypoint.Mark.OUTLINE),
            new Waypoint("Half box", 9, 150, 1, 0x805BFFB0, Waypoint.Mark.BOX),
            new Waypoint("Beam", -184, 78, 1204, 0xFFFFB05B, Waypoint.Mark.BEAM),
            new Waypoint("Name", 9, 150, 7, 0xFFFFFFFF, Waypoint.Mark.NAME));

    /** For {@link TooltipGameTest#market}, as they stood on 2026-12-31. */
    private static final String[] CRAFTS = {
            "SULPHURIC_COAL 7377.8 6424.9 220257 247136", "ENCHANTED_COAL 1335.7 1201.0 1750886 11643930",
            "ENCHANTED_SULPHUR 8204.8 8201.3 257954 863274", "SILVER_FANG 17999.0 15989.4 56395 26688",
            "ENCHANTED_GHAST_TEAR 597.6 515.7 174676 599240", "ENCHANTED_HARD_STONE 711.2 560.8 253560 7581690",
            "HOT_BAIT 299.8 70.1 613141 674464", "BLAZE_ASHES 299.8 4.1 41784 153766",
            "MAGMA_FISH 93.2 43.5 71851 4817333", "MANGCORE 475532.5 375788.3 10148 5442",
            "ENCHANTED_MANGROVE_LOG 2876.3 2121.2 225194 992634", "FLAWLESS_JADE_GEM 2881163.4 2803089.5 2417 1468",
            "FINE_JADE_GEM 34771.0 33457.0 112942 166409", "ENCHANTED_COMPOST 1240201.0 1150000.6 3704 420",
            "COMPOST 7052.0 6184.0 159564 243179", "REFINED_TUNGSTEN 2736845.8 2707878.8 4892 4442",
            "ENCHANTED_TUNGSTEN 14389.1 12990.2 307492 2086116", "REFINED_UMBER 2906631.2 2847212.4 4622 4312",
            "ENCHANTED_UMBER 15996.4 15754.0 290227 1760978", "REFINED_MITHRIL 909999.7 871353.2 23608 17449",
            "ENCHANTED_MITHRIL 2444.7 2379.7 3356432 5982453", "REFINED_DIAMOND 991149.8 941432.5 12373 6926",
            "ENCHANTED_DIAMOND_BLOCK 206154.1 203286.3 113196 220228", "GOLDEN_PLATE 2540036.6 2401366.7 5343 3224",
            "ENCHANTED_GOLD_BLOCK 77840.7 76095.4 110233 132123", "GLACITE_JEWEL 86463.8 82003.4 48407 77117",
            "FUEL_TANK 449997.8 402505.5 1569 864", "ENCHANTED_COAL_BLOCK 29115.8 26661.4 13765 31731"};

    /** What the page for more damage asks for, about as it stood on 2026-12-31. */
    private static final String[] ALIVE = {
            "HOT_POTATO_BOOK 51530 48000 90000 80000", "FUMING_POTATO_BOOK 1534000 1420000 9000 8000",
            "ENCHANTMENT_GROWTH_6 3500000 3200000 900 800", "ENCHANTMENT_PROTECTION_6 4550000 4200000 900 800",
            "ENCHANTMENT_SHARPNESS_6 1900000 1700000 900 800", "SHARD_GROVE 14100 9000 40000 40000", "SHARD_BRAMBLE 18400 12000 40000 40000",
            "THE_ART_OF_PEACE 50900000 47000000 90 80", "THE_ART_OF_WAR 14000000 13000000 190 180", "GIANT_TOOTH 330000 280000 900 800"};

    private record Thing(Item item, String id, String name, int count, String... lore) {
        ItemStack stack() {
            var stack = SbuClientGameTest.skyblockItem(item, id, name, lore);
            stack.setCount(count);
            return stack;
        }
    }

    private static final List<Thing> THINGS = List.of(
            new Thing(Items.DIAMOND, "ENCHANTED_DIAMOND", "§aEnchanted Diamond", 64, "§a§lUNCOMMON"),
            new Thing(Items.DIAMOND_SHOVEL, "ASPECT_OF_THE_VOID", "§6Heroic Aspect of the Void", 1, "§7Damage: §c+120", "",
                    "§9Sharpness VII", "§7Increases melee damage.", "", "§6§lLEGENDARY SWORD"),
            new Thing(Items.PRISMARINE_SHARD, "ENCHANTED_PRISMARINE_SHARD", "§aEnchanted Prismarine Shard", 48, "§a§lUNCOMMON"),
            new Thing(Items.IRON_SWORD, "HYPERION", "§dWithered Hyperion §6✪✪✪✪✪§c➎", 1, "§7Damage: §c+295",
                    "§7Intelligence: §a+392", "", "§d§lMYTHIC DUNGEON SWORD"),
            new Thing(Items.ENDER_PEARL, "ENCHANTED_ENDER_PEARL", "§aEnchanted Ender Pearl", 16, "§a§lUNCOMMON"),
            new Thing(Items.BOW, "JUJU_SHORTBOW", "§5Rapid Juju Shortbow", 1, "§7Damage: §c+310", "", "§5§lEPIC BOW"),
            new Thing(Items.BLAZE_ROD, "ENCHANTED_BLAZE_ROD", "§9Enchanted Blaze Rod", 23, "§9§lRARE"),
            new Thing(Items.GOLDEN_CARROT, "ENCHANTED_GOLDEN_CARROT", "§9Enchanted Golden Carrot", 7, "§9§lRARE"),
            new Thing(Items.EMERALD, "ENCHANTED_EMERALD", "§aEnchanted Emerald", 64, "§a§lUNCOMMON"),
            new Thing(Items.ENDER_EYE, "SUMMONING_EYE", "§5Summoning Eye", 1, "§5§lEPIC"));

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final Consumer<String> shot;
    private AssertionError failed;

    /** @param shot takes the picture under the name it is given */
    CritiquePages(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod, Consumer<String> shot) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.shot = shot;
    }

    /** All of them once for each look, which {@code wear} puts on. */
    void run(Consumer<String> wear) {
        var location = client(c -> mod.session().location());
        var board = client(c -> mod.session().scoreboard());
        var rewrites = client(c -> mod.services().textRewrites().rules());
        var sink = client(c -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent -> { };
            return before;
        });
        try {
            island("dynamic", "Private Island");
            profile("Cherry", 946);
            fillStorage();
            fillPlaces();
            for (String look : Looks.LEVELS) {
                wear.accept(look);
                groups(look).forEach((name, pages) -> {
                    if (ONLY.isEmpty() || ONLY.contains(name)) each(pages);
                });
            }
        } finally {
            close();
            context.runOnClient(c -> {
                mod.commandKeys().sender.sink = sink;
                LISTS.forEach(settings()::reset);
                mod.services().textRewrites().save(rewrites);
                mod.services().modCommands().run("find forget all");
                location.ifPresent(mod.session()::accept);
                mod.session().accept(board);
                mod.kernel().features().refresh();
            });
            world.getServer().runCommand("clear @a");
            context.waitTicks(5);
        }
        if (failed != null) throw failed;
    }

    private Map<String, Runnable> groups(String look) {
        var groups = new LinkedHashMap<String, Runnable>();
        groups.put("storage", this::storage);
        groups.put("profiles", this::profiles);
        groups.put("recipes", this::recipes);
        groups.put("odds", this::odds);
        groups.put("crafts", this::crafts);
        groups.put("accessories", this::accessories);
        groups.put("damage", this::damage);
        groups.put("dyes", this::dyes);
        groups.put("colors", this::colors);
        groups.put("earned", this::paid);
        groups.put("minions", () -> { page("minions", "minions"); close(); });
        groups.put("sources", this::sources);
        groups.put("skills", () -> {
            page("skill alchemy 50", "skill-alchemy");
            page("skill carpentry 30", "skill-carpentry");
            close();
        });
        groups.put("areas", this::areas);
        groups.put("warps", this::warps);
        groups.put("marks", this::marks);
        groups.put("waypoints", this::waypoints);
        groups.put("keys", this::keys);
        groups.put("lists", this::lists);
        groups.put("studio", this::studio);
        groups.put("sounds", this::sounds);
        groups.put("language", this::language);
        groups.put("look", this::itemLook);
        groups.put("auctions", this::auctions);
        groups.put("more", this::more);
        groups.put("rooms", this::rooms);
        groups.put("styles", () -> styles(look));
        if (!ONLY.stream().allMatch(name -> name.startsWith("panel-") || groups.containsKey(name))) throw new AssertionError("No such pages: " + ONLY + ", there are " + groups.keySet());
        return groups;
    }

    /** A page that does not open costs its own pictures, not those of the pages after it; the run still fails in the end. */
    private void each(Runnable pages) {
        try {
            pages.run();
        } catch (AssertionError | RuntimeException e) {
            if (failed == null) failed = new AssertionError("A page could not be shown", e);
            else failed.addSuppressed(e);
            close();
        }
    }

    // ---- what the player owns ---------------------------------------------------------------------

    private void fillStorage() {
        for (int page = 1; page <= 9; page++) menu("Ender Chest (" + page + "/9)", chest(page));
        for (int page = 1; page <= 11; page++) menu("Jumbo Backpack (Slot #" + page + ")", chest(9 + page));
        var overview = new SimpleContainer(54);
        overview.setItem(27 + 11, SbuClientGameTest.skyblockItem(Items.CHEST, "", "§aBackpack Slot 12"));
        menu("Storage", overview);
    }

    private static SimpleContainer chest(int page) {
        var chest = new SimpleContainer(54);
        for (int i = 0; i < 20 + page * 7 % 26; i++) {
            if ((page + i) % 11 != 0) chest.setItem(9 + i, THINGS.get((page * 3 + i * 7 + i / 5) % THINGS.size()).stack());
        }
        return chest;
    }

    private void fillPlaces() {
        var sack = new SimpleContainer(54);
        sack.setItem(10, SbuClientGameTest.skyblockItem(Items.DIAMOND, "ENCHANTED_DIAMOND", "§aEnchanted Diamond",
                "§7Stored: §e12.3k§7/20.1k"));
        sack.setItem(11, SbuClientGameTest.skyblockItem(Items.DIAMOND, "DIAMOND", "§fDiamond", "§7Stored: §e9,865§7/20.1k"));
        sack.setItem(12, SbuClientGameTest.skyblockItem(Items.EMERALD, "ENCHANTED_EMERALD", "§aEnchanted Emerald",
                "§7Stored: §e640§7/20.1k"));
        menu("Mining Sack", sack);
        menu("Armor Sets (1/2)", world.getServer().computeOnServer(s -> WardrobeGameTest.chest(s.registryAccess(), 1)));
        var bag = new SimpleContainer(54);
        bag.setItem(10, SbuClientGameTest.skyblockItem(Items.DIAMOND, "DIAMOND_RING", "§aDiamond Ring",
                "§7Accessory Power: §a5", "§a§lUNCOMMON ACCESSORY"));
        menu("Accessory Bag (1/2)", bag);
        context.waitTicks(25);
        close();
        world.getServer().runOnServer(s -> SbuClientGameTest.fillInventory(s.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(10);
        context.runOnClient(c -> {
            purse();
            var skills = new TabWidget("Skills", "Skills", List.of(" Farming 50: 1.2M/4M", " Mining 44: 822,922/1.9M",
                    " Combat 38: 12.4%", " Fishing 27: 60,100/800k", " Foraging 23: 14,220/300k"), true);
            mod.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(skills)));
            var feet = c.player.blockPosition();
            for (int i = 0; i < 12; i++) {
                // Too far to be looked at again: no real chest stands there, which would forget the sighting.
                var at = new Vec3(feet.getX() + 80 + i * 2, feet.getY(), feet.getZ());
                mod.kernel().events().post(new BlockUsed("minecraft:chest", at, System.currentTimeMillis(), Optional.empty()));
                mod.session().accept(new Facts.MenuOpened(99, GameText.of("Chest"), 27));
                var items = new ArrayList<SlotItem>();
                for (int slot = 0; slot < 27; slot++) {
                    var thing = THINGS.get((i + slot * 3) % THINGS.size());
                    items.add(new SlotItem(slot, BuiltInRegistries.ITEM.getKey(thing.item()).toString(), thing.id(), thing.count(),
                            GameText.of(thing.name().replaceAll("§.", "")), List.of()));
                }
                mod.session().accept(new Facts.MenuContents(99, items));
                mod.session().accept(new Facts.MenuClosed(99));
            }
        });
        context.waitTicks(5);
    }

    private void purse() {
        mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 4,218,305"),
                GameText.of("Bits: 12,480"))));
    }

    // ---- item pages -------------------------------------------------------------------------------

    private void storage() {
        island("dynamic", "Private Island");
        profile("Lemon", 7);
        page("storage", "storage-empty");
        profile("Cherry", 946);
        page("storage", "storage");
        var item = client(c -> c.gui.screen() instanceof ItemPagesScreen all ? all.page().pageRect(1) : null);
        if (item != null) {
            point(new Rect(item.x() + 2, item.y() + 14, 10, 10));
            shot.accept("storage-tip");
        }
        page("storage diamond", "storage-search");
        page("storage no such thing", "storage-none");
        context.runOnClient(c -> settings().set(StorageBrowser.GRID, false));
        page("storage", "storage-list");
        slot(12, InputConstants.MOUSE_BUTTON_RIGHT);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(4);
        shot.accept("storage-list-inside");
        page("storage diamond", "storage-list-search");
        slot(0, -1);
        shot.accept("storage-list-tip");
        context.runOnClient(c -> settings().reset(StorageBrowser.GRID));
        close();
    }

    /** How things are marked: the area the player is on, one with things that may not show through walls, and the last. */
    private void marks() {
        island("foraging_3", "Torrhus Canyon");
        page("marks", "marks");
        press("Floor Drops: With its name");
        shot.accept("marks-picked");
        press("Crystal Hollows");
        shot.accept("marks-hollows");
        close();
        context.runOnClient(c -> settings().reset(io.github.maltenn.skyblockultimate.features.foraging.FloorDrops.MARK));
    }

    /** The islands with their warps: nothing known, some locked and kept at the top, a search, and the pointer on one. */
    private void warps() {
        island("hub", "Hub");
        page("warps", "warps");
        var travel = new SimpleContainer(54);
        List<String> open = List.of("hub", "garden", "barn", "park", "spider", "golem", "deep", "dwarves", "museum", "castle", "dungeon_hub");
        List<String> locked = List.of("crypts", "da", "end", "void", "nether", "kuudra", "nucleus", "rift", "lotus", "jungle", "desert");
        int slot = 9;
        for (String warp : open) travel.setItem(slot++, SbuClientGameTest.skyblockItem(Items.PAPER, "", "§aPlace", "§8/warp " + warp, "", "§eClick to warp!"));
        for (String warp : locked) travel.setItem(slot++, SbuClientGameTest.skyblockItem(Items.PAPER, "", "§aPlace", "§8/warp " + warp, "", "§cWarp not unlocked!"));
        menu("Fast Travel", travel);
        context.runOnClient(c -> settings().set(WarpPicture.FAVORITES, "garden museum crypt hub"));
        page("warps", "warps-locked");
        type("cr");
        shot.accept("warps-search");
        page("warps zzz", "warps-none");
        page("warps", null);
        context.getInput().pressKey(InputConstants.KEY_DOWN);
        context.waitTicks(4);
        shot.accept("warps-keyboard");
        close();
        context.runOnClient(c -> settings().reset(WarpPicture.FAVORITES));
    }

    private void areas() {
        island("hub", "Hub");
        page("area", "area");
        type("museum");
        shot.accept("area-search");
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(6);
        shot.accept("area-chosen");
        page("area", null);
        type("zzz");
        shot.accept("area-none");
        close();
        context.runOnClient(c -> mod.services().modCommands().run("area off"));
    }

    /** On the bag page that the panels before this have opened. */
    private void accessories() {
        page("ap", "accessory-power");
        close();
    }

    /** More damage and staying alive: before the stats are known, both lists, and a step that costs damage. */
    private void damage() {
        var carried = world.getServer().computeOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            var before = new LinkedHashMap<Integer, ItemStack>();
            before.put(inventory.getSelectedSlot(), inventory.getItem(inventory.getSelectedSlot()).copy());
            for (int slot = 36; slot < 40; slot++) before.put(slot, inventory.getItem(slot).copy());
            inventory.setItem(inventory.getSelectedSlot(), SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGON",
                    "§6Aspect of the Dragons", "§7Damage: §c+225", "§7Strength: §c+100", "", "§8This item can be reforged!", "§6§lLEGENDARY SWORD"));
            String[] kinds = {"Boots", "Leggings", "Chestplate", "Helmet"};
            for (int i = 0; i < kinds.length; i++) {
                inventory.setItem(36 + i, SbuClientGameTest.skyblockItem(Items.LEATHER, "UNSTABLE_DRAGON_" + kinds[i].toUpperCase(Locale.ROOT),
                        "§6Unstable Dragon " + kinds[i], "§7Health: §a+100", "§7Defense: §a+130", "§7Crit Chance: §c+5%", "§7Crit Damage: §c+15%",
                        "", "§8This item can be reforged!", "§6§lLEGENDARY " + kinds[i].toUpperCase(Locale.ROOT)));
            }
            return before;
        });
        try {
            context.runOnClient(c -> TooltipGameTest.market(mod, ALIVE));
            profile("Lemon", 7);
            context.waitTicks(15);
            page("damage alive", "damage-alive-unknown");
            profile("Cherry", 946);
            var stats = new SimpleContainer(54);
            String[] lines = {"§c❤ Health 1,420", "§a❈ Defense 670", "§c❁ Strength 310", "§9☣ Crit Chance 72%", "§9☠ Crit Damage 184%"};
            for (int i = 0; i < lines.length; i++) stats.setItem(10 + i, SbuClientGameTest.skyblockItem(Items.PAPER, "", lines[i]));
            menu("Your Stats Breakdown", stats);
            context.waitTicks(25);
            page("damage", "damage");
            page("damage alive", "damage-alive");
            boolean there = client(c -> {
                if (!(c.gui.screen() instanceof PageScreen<?> screen) || !(screen.page() instanceof RankedListPage list)) return false;
                for (String id : list.shown()) {
                    if (id.startsWith("alive/") && id.endsWith(" reforge")) {
                        list.pick(id);
                        return true;
                    }
                }
                return false;
            });
            if (!there) throw new AssertionError("The list for staying alive has no reforge");
            context.waitTicks(4);
            shot.accept("damage-alive-reforge");
        } finally {
            profile("Cherry", 946);
            context.runOnClient(c -> TooltipGameTest.prices(mod));
            world.getServer().runOnServer(server -> carried.forEach((slot, stack) ->
                    server.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, stack)));
            context.waitTicks(5);
            close();
        }
    }

    /** With a slayer already played for, the years of its boosts, and what each kind of source says. */
    private void dyes() {
        page("dyes", "dyes");
        for (String dye : List.of("DYE_AQUAMARINE", "DYE_BYZANTIUM", "DYE_ARCHFIEND", "DYE_NADESHIKO")) {
            boolean there = client(c -> {
                if (!(c.gui.screen() instanceof PageScreen<?> screen) || !(screen.page() instanceof RankedListPage list)) return false;
                list.pick(dye);
                return list.picked().equals(dye);
            });
            if (!there) throw new AssertionError("The page has no " + dye);
            context.waitTicks(4);
            shot.accept("dyes-" + dye.substring(4).toLowerCase(Locale.ROOT));
        }
        close();
    }

    /** Rare colors of each kind, Seymour's pieces with a duplicate, and what the three palettes lack. */
    private void colors() {
        island("dynamic", "Private Island");
        var page = new SimpleContainer(54);
        Object[][] pieces = {{Items.LEATHER_BOOTS, "REAPER_BOOTS", "Reaper Boots", 0x1F0030}, {Items.LEATHER_LEGGINGS, "REAPER_LEGGINGS", "Reaper Leggings", 0xA875BD},
                {Items.LEATHER_CHESTPLATE, "STRONG_DRAGON_CHESTPLATE", "Strong Dragon Chestplate", 0xFF66B2},
                {Items.LEATHER_CHESTPLATE, "FAIRY_CHESTPLATE", "Fairy's Polo", 0x45004D}, {Items.LEATHER_BOOTS, "SHARK_SCALE_BOOTS", "Shark Scale Boots", 0xFFDC51},
                {Items.LEATHER_CHESTPLATE, "WISE_DRAGON_CHESTPLATE", "Wise Dragon Chestplate", 0x3D6B1F}, {Items.LEATHER_BOOTS, "YOUNG_DRAGON_BOOTS", "Young Dragon Boots", 0x7FFFD6},
                {Items.LEATHER_HELMET, "VELVET_TOP_HAT", "Velvet Top Hat", 0x9A6A20}, {Items.LEATHER_HELMET, "VELVET_TOP_HAT", "Velvet Top Hat", 0x9A6A20},
                {Items.LEATHER_CHESTPLATE, "CASHMERE_JACKET", "Cashmere Jacket", 0xE8403D}, {Items.LEATHER_LEGGINGS, "SATIN_TROUSERS", "Satin Trousers", 0x9B6B24},
                {Items.LEATHER_BOOTS, "OXFORD_SHOES", "Oxford Shoes", 0x30C8A0}};
        for (int i = 0; i < pieces.length; i++) {
            var stack = SbuClientGameTest.skyblockItem((Item) pieces[i][0], (String) pieces[i][1], "§6" + pieces[i][2], "§6§lLEGENDARY");
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor((int) pieces[i][3]));
            page.setItem(9 + i, stack);
        }
        menu("Ender Chest (9/9)", page);
        context.waitTicks(25);
        page("colors", "colors");
        tab(1);
        shot.accept("colors-seymour");
        tab(2);
        shot.accept("colors-collect");
        close();
    }

    /** What pays best, with a goal, a lucky find, something too short and coins without an hour. */
    private void paid() {
        context.runOnClient(c -> {
            var trackers = mod.kernel().services().get(Trackers.class);
            String day = java.time.LocalDate.now() + " 0 ";
            trackers.tracker(Id.of("everyday.earnings")).setLabel("paid", String.join("\n",
                    day + "slayer 46000000 12000 4100000", day + "farming 31000000 9400 400000", day + "fishing 98000000 7200 61000000",
                    day + "dungeons 12000000 5400 2600000", day + "ghosts 2100000 900 1000000"));
            trackers.tracker(Id.of("everyday.earnings")).setLabel("goal", "1200000000");
            if (trackers.tracker(Id.of("items.bazaar_flip")).total("profit") == 0) {
                trackers.tracker(Id.of("items.bazaar_flip")).add("profit", 5_400_000);
            }
        });
        context.waitTicks(45);
        page("earned", "earned");
        close();
    }

    private void recipes() {
        page("recipe", "recipe");
        page("recipe enchanted", "recipe-search");
        page("recipe", null);
        type("zzzz");
        shot.accept("recipe-none");
        page("recipe hyperion", null);
        int found = client(c -> {
            if (!(c.gui.screen() instanceof ClientMenuScreen book)) return -1;
            for (int i = 0; i < 45; i++) {
                if (book.getMenu().getSlot(i).getItem().getHoverName().getString().equalsIgnoreCase("Hyperion")) return i;
            }
            return -1;
        });
        if (found >= 0 && found != 25) slot(found, InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(4);
        shot.accept("recipe-item");
        slot(20, -1);
        shot.accept("recipe-item-tip");
        page("recipe summoning eye", "recipe-sources");
        close();
    }

    /** An Ironman's shopping list: trips, a rate of their own, a minion. Then the same page for a player who can buy. */
    private void sources() {
        context.runOnClient(c -> {
            settings().set(ValuationPolicy.SETTING, "npc");
            settings().set(ShoppingList.ITEMS, "ENCHANTED_COAL_BLOCK:2,SUPER_COMPACTOR_3000,ASPECT_OF_THE_END,ENCHANTED_BREAD:64,"
                    + "ENCHANTED_LAPIS_LAZULI:32,TITANIUM_DRILL_1");
            var crops = mod.services().trackers().tracker(Id.of("garden.milestones"));
            if (crops.total("Wheat.rate") == 0) crops.add("Wheat.rate", 900_000);
        });
        context.waitTicks(45); // the list is worked out once a second
        page("buy sources", "sources");
        close();
        context.runOnClient(c -> settings().set(ValuationPolicy.SETTING, "market"));
        context.waitTicks(45);
        page("buy sources", "sources-market");
        close();
        context.runOnClient(c -> {
            settings().reset(ValuationPolicy.SETTING);
            settings().reset(ShoppingList.ITEMS);
        });
        context.waitTicks(45);
    }

    /** The chance of a drop with a Magic Find of 156, in the recipe book and in the collection log. */
    private void odds() {
        context.runOnClient(c -> settings().set(MagicFind.YOURS, 156.0));
        page("recipe ghost", null);
        int sorrow = client(c -> {
            if (!(c.gui.screen() instanceof ClientMenuScreen book)) return -1;
            for (int i = 0; i < 45; i++) {
                if (book.getMenu().getSlot(i).getItem().getHoverName().getString().equals("Sorrow")) return i;
            }
            return -1;
        });
        if (sorrow < 0) throw new AssertionError("The page of the Ghost has no Sorrow");
        slot(sorrow, -1);
        shot.accept("odds-mob");
        page("log sorrow", null);
        point(client(c -> ((CollectionLogScreen) c.gui.screen()).page().slotBounds(0)));
        shot.accept("odds-log");
        page("log scythe blade", null);
        point(client(c -> ((CollectionLogScreen) c.gui.screen()).page().slotBounds(0)));
        shot.accept("odds-log-meter");
        close();
        context.runOnClient(c -> settings().reset(MagicFind.YOURS));
    }

    /** Crafts that pay: with nothing that does, sold at once, with orders, in the Forge, and one of them opened. */
    private void crafts() {
        context.runOnClient(c -> TooltipGameTest.market(mod, "DIRT 2 1 100 100"));
        page("recipe @profit", "crafts-none");
        context.runOnClient(c -> TooltipGameTest.market(mod, CRAFTS));
        page("recipe @profit", "crafts");
        slot(0, -1);
        shot.accept("crafts-tip");
        slot(46, InputConstants.MOUSE_BUTTON_LEFT);
        slot(0, -1);
        shot.accept("crafts-orders-tip");
        page("recipe @profit @forge", "crafts-forge");
        slot(0, -1);
        shot.accept("crafts-forge-tip");
        slot(0, InputConstants.MOUSE_BUTTON_LEFT);
        slot(40, -1);
        shot.accept("crafts-item-tip");
        close();
        context.runOnClient(c -> {
            settings().reset(RecipeBook.PRICE);
            TooltipGameTest.prices(mod);
        });
    }

    /** Every tab of the profile viewer that has something to show. */
    private void profiles() {
        context.runOnClient(c -> savedPages());
        page("pv", null);
        for (int tab : new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 46, 47, 51, 52}) {
            int at = tab;
            String name = client(c -> c.gui.screen() instanceof ClientMenuScreen screen
                    && !screen.getMenu().getSlot(at).getItem().isEmpty()
                    ? screen.getMenu().getSlot(at).getItem().getHoverName().getString() : "");
            if (name.isEmpty()) continue;
            slot(tab, InputConstants.MOUSE_BUTTON_LEFT);
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(4);
            shot.accept("profile-" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-"));
        }
        slot(9, -1);
        shot.accept("profile-tip");
        close();
    }

    /** What the museum, bestiary, garden and minion features would have saved, for the pages made from it. */
    private void savedPages() {
        var trackers = mod.kernel().services().get(Trackers.class);
        long now = System.currentTimeMillis();
        trackers.tracker(Id.of("items.museum")).setLabel("museum", "{\"seen\":{\"a\":{\"seenAt\":" + now
                + ",\"category\":\"Weapons\",\"status\":\"DONATED\"},\"b\":{\"seenAt\":" + now + ",\"category\":\"Weapons\",\"status\":\"MISSING\"},"
                + "\"c\":{\"seenAt\":" + now + ",\"category\":\"Armor Sets\",\"status\":\"DONATED\"}},"
                + "\"done\":212,\"total\":441,\"milestone\":14,\"xp\":61,\"xpTotal\":100,\"special\":37}");
        var bestiary = trackers.tracker(Id.of("bestiary"));
        bestiary.setLabel("milestone", "21.4");
        bestiary.setLabel("index", "a;b;c");
        bestiary.setLabel("family.a", "1;" + now + ";12;8420;0;0;10000;0;0;false;false;The End;Zealot");
        bestiary.setLabel("family.b", "1;" + now + ";15;25000;0;0;25000;0;0;true;false;The End;Enderman");
        bestiary.setLabel("family.c", "1;" + now + ";4;310;0;0;4000;0;0;false;false;Crimson Isle;Magma Cube");
        trackers.tracker(Id.of("garden_level")).setLabel("level", "XII");
        trackers.tracker(Id.of("garden_level")).setLabel("total", "v1:24310");
        for (int i = 1; i <= 24; i++) {
            trackers.tracker(Id.of("garden.plot_cost")).setLabel("state_" + i, i < 18 ? "OPEN" : "LOCKED");
        }
        var minions = trackers.tracker(Id.of("items.minion_helper"));
        minions.setLabel("crafted", "snow,wheat");
        minions.setLabel("crafted.snow", "Snow Minion\t2047\t4095");
        minions.setLabel("crafted.wheat", "Wheat Minion\t4095\t4095");
        if (trackers.tracker(Id.of("garden_visitors")).total("accepted") > 0) return;
        trackers.tracker(Id.of("garden_visitors")).add("accepted", 1_382);
        trackers.tracker(Id.of("garden_visitors")).add("refused", 41);
        trackers.tracker(Id.of("garden.milestones")).add("Wheat", 1_250_001);
        trackers.tracker(Id.of("garden.milestones")).add("Wheat.tier", 25);
    }

    private void auctions() {
        var page = new SimpleContainer(54);
        String[][] offers = {{"HYPERION", "§dWithered Hyperion", "910,000,000", "Moss_Lantern", "3h"},
                {"HYPERION", "§6Heroic Hyperion", "1,150,000,000", "Quillfin", "11h"},
                {"JUJU_SHORTBOW", "§5Rapid Juju Shortbow", "14,500,000", "Tern_", "42m"}};
        for (int i = 0; i < 12; i++) {
            var offer = offers[i % 3];
            page.setItem(11 + i % 6 + i / 6 * 9, SbuClientGameTest.skyblockItem(i % 3 == 2 ? Items.BOW : Items.IRON_SWORD,
                    offer[0], offer[1], "§7Damage: §c+295", "", "§6§lLEGENDARY SWORD", "§8§m-----------------",
                    "§7Seller: §b[MVP] " + offer[3], "§7Buy it now: §6" + offer[2] + " coins", "", "§7Ends in: §e" + offer[4], "",
                    "§eClick to inspect!"));
        }
        page.setItem(53, SbuClientGameTest.skyblockItem(Items.ARROW, "", "§aNext Page", "§7(1/743)", "", "§eClick to turn page!"));
        menu("Auctions Browser", page);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(25); // past the second at which panels ask again
        shot.accept("auctions");
        slot(11, -1);
        shot.accept("auctions-tip");
        close();
    }

    // ---- editors ----------------------------------------------------------------------------------

    private void waypoints() {
        page("waypoint edit", "waypoints-empty");
        context.runOnClient(c -> POINTS.forEach(p -> mod.kernel().services().get(Waypoints.class).put("hub", p)));
        page("waypoint edit", "waypoints");
        select(1);
        shot.accept("waypoints-chosen");
        context.setScreen(() -> null);
        context.runOnClient(c -> POINTS.forEach(p -> mod.kernel().services().get(Waypoints.class).remove("hub", p.name())));
    }

    private void keys() {
        page("key edit", "keys-empty");
        context.setScreen(() -> null);
        for (String command : List.of("key set 1 warp garden", "key when 1 garden.pest_warp_pests > 0 do plottp {garden.pest_warp}",
                "key when 1 skyblock.island == \"garden\" do sbu settings garden", "key set 2 sbu storage", "key set 3 warp dungeon_hub")) {
            command(command);
        }
        context.runOnClient(c -> {
            settings().set(KeyBook.comboSetting(1), "ctrl+g");
            settings().set(KeyBook.comboSetting(2), "alt+e");
        });
        page("key edit", "keys");
        press("Press keys");
        shot.accept("keys-recording");
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            for (int n = 1; n <= 3; n++) {
                settings().set(KeyBook.commandSetting(n), "");
                settings().set(KeyBook.whenSetting(n), "");
                settings().set(KeyBook.comboSetting(n), "");
            }
        });
    }

    private void lists() {
        context.runOnClient(c -> LISTS.forEach(settings()::reset));
        page("todo edit", "todo-empty");
        context.setScreen(() -> null);
        for (String command : List.of("todo add runs Dungeon runs", "todo count runs 5", "todo on runs dungeon.run_finished floor=F7",
                "todo only runs dungeon_hub", "todo add minions Collect minions", "todo reset minions hours 12",
                "todo chat minions you collected", "todo add crops Harvest every plot, then sell it all",
                "alias add zz warp garden", "alias add ff warp dungeon_hub", "alias off crypts", "nav label pets My pets",
                "tag Moss_Lantern carry, owes 2m", "tag Moss_Lantern colour aqua", "tag Quillfin sells flowers",
                "replace add red apple => &aPear", "replace add Superior Dragon => SUP", "replace off 2")) command(command);
        int[] chosen = {1, 0, 10, 2, 0, 0};
        List<String> words = List.of("todo", "alias", "nav", "radial", "tag", "replace");
        for (int i = 0; i < chosen.length; i++) {
            page(words.get(i) + " edit", null);
            select(chosen[i]);
            shot.accept(words.get(i));
        }
        page("todo edit", null);
        select(2);
        press("Delete");
        shot.accept("todo-delete");
        press("New");
        shot.accept("todo-new");
        page("radial edit", null);
        select(1);
        context.runOnClient(c -> {
            var name = find(c, "Name");
            if (name != null) name.requestFocus();
        });
        context.waitTicks(2);
        for (int i = 0; i < 20; i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.waitTicks(4);
        shot.accept("radial-refused");
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            LISTS.forEach(settings()::reset);
            mod.services().textRewrites().save(List.of());
        });
    }

    /** SkyBlock in another language: an item's card, a menu button, both in English again, and the chat. */
    private void language() {
        var on = Setting.toggle("everyday.game_language.enabled", false);
        var chest = new SimpleContainer(54);
        chest.setItem(11, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "§dWithered Hyperion", "§7Damage: §c+295",
                "§7Strength: §c+150", "§7Crit Damage: §c+70%", "§7Intelligence: §a+392", "", "§7Deals more damage to",
                "§7withers.", "", "§8This item can be reforged!", "§d§lMYTHIC DUNGEON SWORD"));
        chest.setItem(13, SbuClientGameTest.skyblockItem(Items.DIAMOND, "", "§aDiamond", "§7Buy price: §61,234.5 coins",
                "§7Sell price: §61,200.1 coins", "", "§eClick to view details!", "§eRight-Click for stack!"));
        chest.setItem(48, SbuClientGameTest.skyblockItem(Items.ARROW, "", "§aGo Back", "§7To SkyBlock Menu"));
        try {
            context.runOnClient(c -> {
                settings().set(on, true);
                mod.kernel().features().refresh();
            });
            for (String code : List.of("de", "es", "fr")) {
                context.runOnClient(c -> {
                    c.options.languageCode = code + "_" + code;
                    for (String line : List.of("§cThis ability is on cooldown for 3s.", "§cThere are blocks in the way!",
                            "§e[NPC] §bMort§f: You should find it useful if you get lost.")) {
                        c.gui.hud.getChat().addServerSystemMessage(net.minecraft.network.chat.Component.literal(line));
                    }
                });
                context.waitTicks(5);
                shot.accept("language-" + code + "-chat");
                menu("Bazaar", chest);
                for (int slot : new int[] {11, 13, 48}) {
                    hoverSlot(slot);
                    shot.accept("language-" + code + "-" + slot);
                }
                close();
            }
        } finally {
            context.runOnClient(c -> {
                c.options.languageCode = "en_us";
                settings().reset(on);
                mod.kernel().features().refresh();
            });
        }
    }

    private void rooms() {
        context.runOnClient(c -> {
            settings().set(ROOMS, false);
            settings().set(RoomMarks.SAVED, "Andesite|chest|13|-10|18|0|own|Behind the wall|Route|||;"
                    + "Andesite|mark|16|-11|18|0|own|Look here|Route|FF5555|box|normal;"
                    + "Andesite|mark|18|-11|18|0|own|Small|Mine|FFFF55|edges|small;"
                    + "Andesite|etherwarp|19|-9|24|0|own|Ledge|Route|||;Andesite|chest|3|-11|3|4|learned|;"
                    + "Andesite|bat|5|-9|3|2|learned|;pack|Route|use");
            mod.session().accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    List.of(GameText.of("The Catacombs (F5)"), GameText.of("Time Elapsed: 1m 12s"))));
            mod.kernel().features().refresh();
            DungeonRooms.show(mod.kernel().services().get(Values.class),
                    new RoomInfo("Andesite", "normal", "1x1", Set.of(0), new RoomFrame(-200, 160, -200, 0)));
        });
        context.waitTicks(10);
        try {
            page("room edit", null);
            select(1);
            shot.accept("room");
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                DungeonRooms.show(mod.kernel().services().get(Values.class), null);
                settings().reset(RoomMarks.SAVED);
                settings().set(ROOMS, true);
                purse();
            });
            island("hub", "Hub");
        }
    }

    /** Widgets and rules: nothing yet, one of each, what can be picked, and codes from somebody else. */
    private void studio() {
        clearStudio();
        page("widget edit", "studio-widget-empty");
        page("rule edit", "studio-rule-empty");
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            custom().putWidget(new CustomContent.CustomWidget("money", List.of(Template.parse("Purse: {skyblock.purse:short}"),
                    Template.parse("Bank: {skyblock.bank}"), Template.parse("It is {clock.local} and the next contest is not far away")),
                    Optional.of(Expression.parse("skyblock.island == \"hub\"")), Optional.of("My money")));
            custom().putWidget(new CustomContent.CustomWidget("clock", List.of(Template.parse("{clock.time}")), Optional.empty()));
            custom().putRule(RuleSpec.parse("No sales", "matches \"^(?<who>\\w+) is selling \" if skyblock.purse < 1000000"
                    + " do replace \"{who} sells something\" sound ping cooldown 30"));
            custom().putRule(RuleSpec.parse("Boo", "chat \"boo\" do title \"{message}\" sound bell"));
        });
        page("widget edit", "studio-widget");
        if (control("valueline0", 0.5f)) {
            shot.accept("studio-values");
            type("time");
            shot.accept("studio-values-search");
        }
        page("widget edit", null);
        press("Copy code");
        press("New");
        press("Paste code");
        shot.accept("studio-paste-widget");

        page("rule edit", "studio-rule");
        if (control("sound", 0.5f)) {
            context.waitTicks(8);
            shot.accept("studio-rule-sound");
        }
        page("rule edit", null);
        control("when", 0.5f);
        if (control("event", 0.5f)) shot.accept("studio-events");
        context.setScreen(() -> null);
        command("rule share boo");
        page("rule import", "studio-paste-rule");
        page("rule edit", null);
        press("New");
        context.runOnClient(c -> c.keyboardHandler.setClipboard("SBU-RULE9:abc"));
        press("Paste code");
        shot.accept("studio-paste-wrong");
        clearStudio();
    }

    private void clearStudio() {
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            custom().widgets().forEach(w -> custom().removeWidget(w.id()));
            custom().rules().forEach(r -> custom().removeRule(r.name()));
        });
    }

    private void sounds() {
        page("sound", "sounds");
        page("sound find bell", "sounds-search");
        context.getInput().pressKey(InputConstants.KEY_DOWN);
        context.waitTicks(3);
        shot.accept("sounds-chosen");
        page("sound find zzzz", "sounds-none");
        context.setScreen(() -> null);
    }

    /** The saved styles: a friend's code, a name being typed, a full page. Leaves none behind. */
    private void styles(String look) {
        context.runOnClient(c -> c.keyboardHandler.setClipboard("SBU1-UgED4SKA4QS44t3OWmacmDw"));
        openStyles();
        style("Paste a code");
        shot.accept("styles-pasted");
        style("Rename");
        type("farm");
        shot.accept("styles-rename");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        for (String card : List.of("ring", "number", "tiles")) {
            context.runOnClient(c -> settings().set(Appearance.CARD_LOOK, card));
            openStyles();
            style(client(c -> styles(c).hitRect("Save this look").equals(Rect.EMPTY)) ? "Save as new" : "Save this look");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(3);
        }
        openStyles();
        shot.accept("styles-many");
        for (int i = 0; i < 12; i++) {
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            style("Delete");
            if (i == 0) shot.accept("styles-deleted");
        }
        context.setScreen(() -> null);
        context.runOnClient(c -> Looks.choose(settings(), look));
        context.waitTicks(5);
    }

    private void openStyles() {
        context.setScreen(() -> new StylesScreen(mod.hud(), null));
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(10);
        SbuClientGameTest.clearToasts(context);
    }

    private void style(String button) {
        var at = client(c -> styles(c).hitRect(button));
        if (at.equals(Rect.EMPTY)) return;
        point(at);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(4);
    }

    private static StylesScreen styles(Minecraft client) {
        return (StylesScreen) client.gui.screen();
    }

    // ---- commands that answer in chat -------------------------------------------------------------

    private void itemLook() {
        var server = world.getServer();
        var rod = SbuClientGameTest.skyblockItem(Items.STICK, "LOOK_TEST", "§6Real Rod", "§7Damage: §c+20", "", "§6§lLEGENDARY SWORD");
        var tag = new CompoundTag();
        tag.putString("id", "LOOK_TEST");
        tag.putString("uuid", "c3e33642-1d14-4f06-a300-6dbbaa136768");
        rod.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        int hand = client(c -> c.player.getInventory().getSelectedSlot());
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(hand, rod.copy()));
        context.waitTicks(8);
        for (String command : List.of("look name &bBlue Rod", "look glint on", "look model minecraft:diamond")) command(command);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(6);
        double[] at = SbuClientGameTest.slotCentre(context, hand, true);
        if (at != null) context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(4);
        SbuClientGameTest.clearToasts(context);
        shot.accept("look-tip");
        context.setScreen(() -> null);
        context.runOnClient(c -> mod.services().modCommands().run("look reset"));
        answers("answers-items", "/sbu look ", List.of("look", "perk", "profit new Slayer run", "profit list", "diana"));
        answers("answers-find", "/sbu find ", List.of("find diamond"));
        answers("answers-lists", "/sbu ", List.of("waypoint list", "key list", "todo", "tag"));
        answers("answers-nav", "/sbu nav ", List.of("nav"));
        answers("answers-status", "/sbu ", List.of("status"));
        answers("answers-about", "/sbu ", List.of("privacy", "diagnostics", "notes", "cost"));
        server.runOnServer(s -> SbuClientGameTest.fillInventory(s.getPlayerList().getPlayers().getFirst()));
        context.runOnClient(c -> {
            mod.services().modCommands().run("profit delete Slayer run");
            mod.services().modCommands().run("profit delete Slayer run");
            mod.services().modCommands().run("find clear");
            c.gui.hud.getChat().clearMessages(false);
        });
        context.waitTicks(4);
    }

    /** What the commands say, under the word they can be finished with. */
    private void answers(String name, String typed, List<String> commands) {
        context.runOnClient(c -> c.gui.hud.getChat().clearMessages(false));
        commands.forEach(this::command);
        context.setScreen(() -> new ChatScreen(typed, false));
        context.waitTicks(10);
        SbuClientGameTest.clearToasts(context);
        shot.accept(name);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    /** More states of screens the other sheets open once. */
    private void more() {
        page("practice", "practice-choose");
        for (String terminal : List.of("panes", "starts_with", "color", "same_color", "melody")) {
            page("practice " + terminal, "practice-" + terminal.replace('_', '-'));
        }
        page("log necron", "log-search");
        page("log zzzz", "log-none");
        page("settings everyday.todos", "settings-list");
        page("settings waypoint", "settings-search-long");
        close();
    }

    // ---- driving it -------------------------------------------------------------------------------

    private void island(String mode, String name) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, name));
            mod.kernel().features().refresh();
        });
        context.waitTicks(4);
    }

    private void profile(String name, int id) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
            mod.session().accept(new Facts.Chat(GameText.of(String.format(Locale.ROOT,
                    "Profile ID: 00000000-0000-0000-0000-%012d", id)), false));
        });
        context.waitTicks(4);
    }

    private void menu(String title, SimpleContainer items) {
        SbuClientGameTest.open(context, world, items, 6, title);
    }

    private void command(String text) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu " + text));
        context.waitTicks(3);
    }

    /** Opens a page by its command, with the pointer out of the way. Without a name there is no picture. */
    private void page(String command, String name) {
        context.setScreen(() -> null);
        context.waitTicks(2);
        context.runOnClient(c -> c.gui.hud.getChat().clearMessages(false));
        command(command);
        context.waitTicks(6);
        context.getInput().setCursorPos(0, 0); // a screen that opens puts the pointer in the middle
        context.waitTicks(6);
        SbuClientGameTest.clearToasts(context);
        if (name != null) shot.accept(name);
    }

    private void select(int entry) {
        context.runOnClient(c -> {
            if (c.gui.screen() instanceof PageScreen<?> screen && screen.page() instanceof ListPage list) list.select(entry);
        });
        context.waitTicks(4);
    }

    private static Component find(Minecraft client, String label) {
        return client.gui.screen() instanceof PageScreen<?> screen ? screen.page().uiRoot().focusOrder().stream()
                .filter(c -> c.label().equals(label)).findFirst().orElse(null) : null;
    }

    /** Clicks a tab of a ranked page. */
    private void tab(int index) {
        context.runOnClient(c -> {
            var tabs = ((PageScreen<?>) c.gui.screen()).page().uiRoot().focusOrder().stream().filter(TabRow.class::isInstance)
                    .map(TabRow.class::cast).findFirst().orElseThrow();
            var name = tabs.tab(index);
            var at = new PointerEvent(name.centerX(), name.centerY(), PointerEvent.LEFT, 0);
            var root = tabs.uiRoot();
            root.pointerDown(at);
            root.pointerUp(at);
            if (tabs.open() != index) throw new AssertionError("Tab " + index + " did not open");
        });
        context.waitTicks(4);
    }

    private void press(String label) {
        context.runOnClient(c -> {
            var button = find(c, label);
            if (button == null) throw new AssertionError("No " + label + " on " + c.gui.screen());
            var at = new PointerEvent(button.bounds().centerX(), button.bounds().centerY(), PointerEvent.LEFT, 0);
            var root = button.uiRoot();
            root.pointerDown(at);
            root.pointerUp(at);
        });
        context.waitTicks(4);
    }

    /** Clicks a control of the studio with the mouse, at a part of its width, scrolled into view first. */
    private boolean control(String id, float part) {
        boolean there = client(c -> {
            var control = c.gui.screen() instanceof StudioScreen screen ? screen.page().control(id) : null;
            if (control != null) control.requestFocus();
            return control != null;
        });
        if (!there) return false;
        context.waitTicks(2);
        point(client(c -> {
            var at = ((StudioScreen) c.gui.screen()).page().control(id).bounds();
            return new Rect(at.x() + at.width() * part - 1, at.centerY() - 1, 2, 2);
        }));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        return true;
    }

    /** Points at a slot of the open menu and presses a button on it, or -1 for none. */
    private void slot(int index, int button) {
        double[] at = SbuClientGameTest.slotCentre(context, index, false);
        if (at == null) return;
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(4);
        if (button >= 0) context.getInput().pressMouse(button);
        context.waitTicks(4);
    }

    private void point(Rect at) {
        double scale = client(c -> (double) c.getWindow().getGuiScale());
        context.getInput().setCursorPos((at.x() + at.width() / 2) * scale, (at.y() + at.height() / 2) * scale);
        context.waitTicks(4);
    }

    private void hoverSlot(int slot) {
        point(client(c -> SlotWidgets.of((AbstractContainerScreen<?>) c.gui.screen()).stream()
                .filter(w -> !(w.slot().container instanceof Inventory) && w.slot().getContainerSlot() == slot)
                .map(w -> new Rect(w.getX(), w.getY(), 16, 16)).findFirst().orElseThrow()));
        context.waitTicks(6);
    }

    private void type(String letters) {
        for (char letter : letters.toCharArray()) {
            context.getInput().pressKey(InputConstants.KEY_A + letter - 'a');
            context.waitTicks(1);
        }
        context.waitTicks(4);
    }

    private void close() {
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private Settings settings() {
        return mod.kernel().settings();
    }

    private CustomContent custom() {
        return mod.services().custom();
    }

    private <T> T client(Function<Minecraft, T> read) {
        return context.computeOnClient(read::apply);
    }
}
