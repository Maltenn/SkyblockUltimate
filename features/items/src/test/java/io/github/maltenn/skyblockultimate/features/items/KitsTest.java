package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SavedKits;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** /sbu kit from saving what is carried to fetching it again out of backpacks, sacks, the wardrobe and chests. */
class KitsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-00000000000";
    private static final long HOUR = 3_600_000, DAY = 24 * HOUR;
    private static final SkyblockItem ROD = gear("ROD_OF_THE_SEA", "Rod of the Sea", "rod", "FISHING ROD");
    private static final SkyblockItem AXE = gear("DAEDALUS_AXE", "Daedalus Axe", "axe", "SWORD");
    private static final SkyblockItem STAR = stack("SKYBLOCK_MENU", "SkyBlock Menu (Click)", 1, null, "");

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;
    private long now = 1_000 * DAY;
    private int server;
    private List<SkyblockItem> held = List.of();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().filter(f ->
                Set.of("items.kits", "items.island_chests").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.services().setInventory(match -> held.stream().anyMatch(match));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        warp(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(int profile) {
        game.warp("mini" + ++server, "hub", profile == 1 ? "Apple" : "Pear", PROFILE + profile);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(20);
    }

    static SkyblockItem stack(String id, String name, int count, String uuid, String type, String... lore) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), name, List.of(lore), count, Optional.empty(), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private static SkyblockItem gear(String id, String name, String uuid, String type) {
        return stack(id, name, 1, uuid, type);
    }

    private static SkyblockItem bait(int count) { return stack("WHALE_BAIT", "Whale Bait", count, null, "BAIT", "Fishing Bait"); }

    private void carry(SkyblockItem... items) {
        held = new ArrayList<>(List.of(items));
        held.add(STAR);
        game.ticks(20);
    }

    private String kit(String input) {
        var reply = game.services().modCommands().run(("kit " + input).strip());
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private String wrong(String input) {
        var reply = game.services().modCommands().run("kit " + input);
        assertFalse(reply.done(), reply.text());
        return reply.text();
    }

    /** Opens a menu whose contents begin at a slot, and lets the panels read it as the game does. */
    private Menu open(String title, int first, SkyblockItem... items) {
        var slots = new ArrayList<SlotItem>();
        for (int i = 0; i < items.length; i++) {
            slots.add(new SlotItem(first + i, "minecraft:stick", items[i].id(), items[i].count(), GameText.of(items[i].name()), List.of()));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, slots));
        panel(items);
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    @Test void exactRodInDoubleChestBeatsCarriedTwin() {
        game.warp("miniHome", "dynamic", "Apple", PROFILE + 1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        carry(ROD);
        kit("save fishing");
        var at = new Vec3(2, 64, 0);
        game.kernel().events().post(new BlockUsed("minecraft:chest", at, now, Optional.of(at.add(1, 0, 0))));
        open("Large Chest", 1, ROD);
        close();
        carry(gear("ROD_OF_THE_SEA", "Rod of the Sea", "twin", "FISHING ROD"));
        has(kit("fishing"), "1 missing", "Island chest");
        kit("");
        assertEquals("Another one is with you", page.rows(0).getFirst().note());
    }

    private void close() { game.accept(new Facts.MenuClosed(1)); }

    private String panel(SkyblockItem... items) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        game.services().menuPanels().update(new MenuContents(menu, List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()), 146);
        var canvas = new TextCanvas(60, 80);
        game.services().menuPanels().drawList().replay(canvas);
        healthy();
        return canvas.toString();
    }

    private Set<String> commands() {
        var found = new LinkedHashSet<String>();
        for (float y = 0; y < 200; y++) {
            for (float x = 0; x < 146; x += 4) game.services().menuPanels().partAt(x, y).flatMap(PanelPart::click)
                    .ifPresent(b -> found.add(b.command()));
        }
        return found;
    }

    private Set<Integer> marked(Menu menu) {
        var slots = new LinkedHashSet<Integer>();
        for (var item : menu.items()) {
            if (game.services().slotOverlays().menuSlotDecoration(item, menu).flatMap(d -> d.outline().isPresent()
                    ? Optional.of(d) : Optional.<SlotDecoration>empty()).isPresent()) slots.add(item.slot());
        }
        return slots;
    }

    private static void has(String text, String... parts) {
        for (String part : parts) assertTrue(text.contains(part), part + " in\n" + text);
    }

    @Test
    void savesWhatIsUsedAndLeavesOutWhatWasPickedUp() {
        assertEquals("No kits yet. Carry and wear what you need, then type /sbu kit save fishing", kit(""));
        carry();
        has(wrong("save fishing"), "Nothing to save");
        carry(ROD, bait(40), bait(24), stack("RAW_FISH", "Raw Cod", 64, null, ""), stack("ENCHANTED_BOOK", "Enchanted Book", 1, "b", ""),
                stack("ENDER_PEARL", "Ender Pearl", 16, null, ""));
        assertEquals("Saved fishing: 3 items. Left out Raw Cod, Enchanted Book. Change it: /sbu kit", kit("save fishing"));
        assertEquals("fishing: you have it all", kit("fishing"));
        assertEquals(List.of("fishing"), game.session().values().get(SavedKits.SAVED).orElseThrow().names());
        carry(ROD, bait(32), stack("ENDER_PEARL", "Ender Pearl", 8, null, ""));
        assertEquals("fishing: you have it all", kit("fishing"), "half of a stack is still enough");
        carry(ROD, bait(31), stack("ENDER_PEARL", "Ender Pearl", 8, null, ""));
        assertEquals("fishing: 1 missing. Not found: Whale Bait (31 of 64).", kit("fish"));
    }

    @Test
    void sortsRealKindsOfItems() {
        assertTrue(KitSort.belongs(ROD));
        assertTrue(KitSort.belongs(stack("SPIRIT_LEAP", "Spirit Leap", 16, null, "DUNGEON ITEM", "Ability: Spirit Leap RIGHT CLICK")));
        assertTrue(KitSort.belongs(stack("GOD_POTION_2", "God Potion", 1, null, "", "Consumable", "Right-click to consume!")));
        assertFalse(KitSort.belongs(stack("SUPERIOR_FRAGMENT", "Superior Dragon Fragment", 8, null, "", "Right-click to view recipes!")));
        assertFalse(KitSort.belongs(new SkyblockItem("PET", Optional.of("p"), "[Lvl 1] Squid", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.of(new PetInfo("SQUID", Rarity.RARE, java.util.OptionalInt.of(1), 0, Optional.empty(), Optional.empty())), Map.of())));
        assertFalse(KitSort.belongs(drop(0)), "salvage");
        assertTrue(KitSort.belongs(drop(3)), "somebody put stars on it");
    }

    private static SkyblockItem drop(int stars) {
        return new SkyblockItem("SKELETON_GRUNT_HELMET", Optional.of("d"), "Skeleton Grunt Helmet", List.of(), 1, Optional.of(Rarity.RARE),
                "DUNGEON HELMET", false, Optional.of("fierce"), stars, 0, false, Map.of("growth", 4), Map.of(), List.of(), Optional.empty(),
                Map.of("baseStatBoostPercentage", 31));
    }

    @Test
    void fetchesFromABackpackAndStops() {
        carry(ROD, AXE, bait(64));
        kit("save fishing");
        open("Large Backpack (Slot #3)", 9, gear("DAEDALUS_AXE", "Another Axe", "other", "SWORD"), ROD);
        open("Storage", 0);
        close();
        carry(AXE, bait(64));
        assertEquals("fishing: 1 missing. Backpack 3: Rod of the Sea.", kit("fishing"));
        assertEquals("fishing", game.session().values().get(Kits.KIT).orElseThrow());
        has(panel(), "fishing", "1 missing", "Backpack 3", "Rod of the Sea", "Stop");
        assertEquals(Set.of("backpack 3"), commands());
        // The Storage menu: backpack 3 is the third of the second block.
        game.accept(new Facts.MenuOpened(1, GameText.of("Storage"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(29, "minecraft:player_head", null, 3, GameText.of("Backpack Slot 3"), List.of()),
                new SlotItem(30, "minecraft:player_head", null, 4, GameText.of("Backpack Slot 4"), List.of()))));
        panel();
        assertEquals(Set.of(29), marked(game.kernel().services().get(SkyblockState.class).menu().orElseThrow()));
        var backpack = open("Large Backpack (Slot #3)", 9, gear("DAEDALUS_AXE", "Another Axe", "other", "SWORD"), ROD);
        assertEquals(Set.of(10), marked(backpack), "not the axe: the kit's own is with the player");
        has(panel(gear("DAEDALUS_AXE", "Another Axe", "other", "SWORD"), ROD), "Here");
        assertEquals(Set.of(), commands());
        var auctions = open("Auctions Browser", 9, ROD);
        assertEquals(Set.of(), marked(auctions));
        close();
        carry(AXE, bait(64), ROD);
        assertTrue(game.said().stream().anyMatch(line -> line.contains("fishing: you have it all")), game.said().toString());
        assertTrue(game.session().values().get(Kits.KIT).isEmpty());
        assertTrue(panel().isBlank());
    }

    @Test
    void theVeryItemCountsHoweverItIsCalledNow() {
        carry(gear("CRIMSON_HELMET", "Loving Crimson Helmet", "h1", "HELMET"), gear("CRIMSON_HELMET", "Fierce Crimson Helmet", "h2", "HELMET"));
        kit("save nether");
        var upgraded = gear("HOT_CRIMSON_HELMET", "Loving Hot Crimson Helmet", "h1", "HELMET");
        open("Ender Chest (2/9)", 9, upgraded);
        close();
        carry(gear("CRIMSON_HELMET", "Fierce Crimson Helmet", "h2", "HELMET"));
        assertEquals("nether: 1 missing. Ender Chest 2: Loving Hot Crimson Helmet.", kit("nether"));
        kit("stop");
        // Sold and bought again: another id of its own, the same item.
        carry(upgraded, gear("CRIMSON_HELMET", "Pure Crimson Helmet", "h3", "HELMET"));
        assertEquals("nether: you have it all", kit("nether"));
        // The saved one is in the chest again, its twin does not stand in for it.
        open("Ender Chest (2/9)", 9, gear("CRIMSON_HELMET", "Fierce Crimson Helmet", "h2", "HELMET"));
        close();
        has(kit("nether"), "1 missing. Ender Chest 2: Fierce Crimson Helmet");
        kit("");
        var row = page.rows(0).getFirst();
        assertEquals("Another one is with you", row.note());
        assertEquals("Ender Chest 2", row.group());
        game.session().values().publish(SkyblockValues.HELD_ITEM).set(gear("CRIMSON_HELMET", "Pure Crimson Helmet", "h3", "HELMET"));
        assertEquals("Added Pure Crimson Helmet to nether", kit("add nether"));
        assertEquals("nether: you have it all", kit("nether"));
        assertEquals(2, page.rows(0).size());
    }

    @Test
    void saysHowOldAReadingIsAndTakesFromSacks() {
        carry(ROD, bait(64));
        kit("save fishing");
        open("Large Backpack (Slot #3)", 9, ROD);
        close();
        now += 5 * DAY;
        carry(bait(4));
        game.accept(new Facts.MenuOpened(1, GameText.of("Fishing Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:cod", "WHALE_BAIT", 1, GameText.of("Whale Bait"),
                List.of(GameText.of("Stored: 640/20.1k"))))));
        close();
        assertEquals("fishing: 2 missing. Backpack 3 (seen 5d ago): Rod of the Sea. Fishing Sack: Whale Bait (4 of 64).", kit("fishing"));
        panel();
        assertEquals(Set.of("backpack 3", "sacks", "gfs WHALE_BAIT 60"), commands());
        kit("");
        assertEquals(List.of("Backpack 3", "Fishing Sack"), page.rows(0).stream().map(RankedPage.Row::group).toList());
        var action = page.actions(page.rows(0).get(1).id()).getLast();
        assertTrue(action.main());
        assertEquals("gfs WHALE_BAIT 60", action.command().orElseThrow().command());
        page.actions(page.rows(0).get(1).id()).stream().filter(a -> a.label().equals("One is enough")).findFirst().orElseThrow()
                .local().orElseThrow().run();
        assertEquals("fishing: 1 missing. Backpack 3 (seen 5d ago): Rod of the Sea.", kit("fishing"));
    }

    @Test
    void whatIsLeftOutStaysOutAndTheKitIsPerProfile() {
        var talisman = gear("SPEED_TALISMAN", "Speed Talisman", "t", "ACCESSORY");
        carry(ROD, talisman, stack("RAW_FISH", "Raw Cod", 5, null, ""));
        kit("save Lava Fishing");
        kit("");
        assertEquals(List.of("With you", "With you", "Left out"), page.rows(0).stream().map(RankedPage.Row::group).toList());
        long version = page.version();
        page.actions(page.rows(0).get(1).id()).getFirst().local().orElseThrow().run();
        assertNotEquals(version, page.version());
        has(kit("save lava fishing"), "Saved Lava Fishing again: 1 item.", "Speed Talisman");
        page.actions(page.rows(0).getLast().id()).getFirst().local().orElseThrow().run();
        warp(2);
        has(wrong("lava"), "No kit called \"lava\"");
        assertEquals(List.of(), page.rows(0));
        warp(1);
        carry(ROD);
        assertEquals("Lava Fishing: 1 missing. Not found: Raw Cod (0 of 5).", kit("lava fishing"));
        assertEquals("Lava Fishing is now Trophy", kit("rename lava to Trophy"));
        assertEquals("Trophy", game.session().values().get(Kits.KIT).orElseThrow());
        assertEquals("Deleted Trophy", kit("delete trophy"));
        assertTrue(game.session().values().get(Kits.KIT).isEmpty());
        has(wrong("save delete all"), "can't begin with");
        has(wrong("rename x"), "For example");
        has(wrong("add"), "Which kit?");
    }

    @Test
    void aFetchGoesOnAfterAWarpAndEndsWhenNothingMoreIsKnown() {
        carry(ROD, AXE);
        kit("save dig");
        open("Large Backpack (Slot #3)", 9, ROD);
        close();
        carry();
        assertEquals("dig: 2 missing. Backpack 3: Rod of the Sea. Not found: Daedalus Axe.", kit("dig"));
        warp(1);
        assertEquals(2L, game.session().values().get(Kits.MISSING).orElseThrow());
        open("Large Backpack (Slot #3)", 9, stack("RAW_FISH", "Raw Cod", 5, null, ""));
        close();
        carry(ROD);
        game.ticks(100);
        assertTrue(game.said().stream().anyMatch(line -> line.contains("dig: all but Daedalus Axe")), game.said().toString());
        assertTrue(game.session().values().get(Kits.KIT).isEmpty());
        carry();
        kit("dig");
        now += HOUR;
        game.ticks(20);
        assertTrue(game.session().values().get(Kits.KIT).isEmpty(), "forgotten");
    }

    @Test
    void theSummonedPetBelongsToTheKit() {
        var name = game.session().values().publish(ValueKey.of("pet.name", String.class));
        var rarity = game.session().values().publish(ValueKey.of("pet.rarity", String.class));
        name.set("Flying Fish");
        rarity.set("LEGENDARY");
        carry(ROD);
        assertEquals("Saved fishing: 2 items.", kit("save fishing"));
        name.set("Griffin");
        assertEquals("fishing: 1 missing. Pets: Flying Fish.", kit("fishing"));
        var pets = open("Pets (1/2)", 10, gear("PET", "[Lvl 100] Griffin", "g", ""), gear("PET", "[Lvl 100] Flying Fish", "f", ""));
        assertEquals(Set.of(11), marked(pets));
        close();
        name.set("Flying Fish");
        game.ticks(20);
        assertTrue(game.session().values().get(Kits.KIT).isEmpty());
        name.clear();
        assertEquals("fishing: you have it all", kit("fishing"), "nobody knows which pet is out");
    }

    @Test
    void theWardrobeHoldsWhatIsNotWorn() {
        var helmet = gear("DIVER_HELMET", "Diver Helmet", "dh", "HELMET");
        carry(ROD, helmet);
        kit("save fishing");
        game.session().values().publish(KeptItems.WARDROBE).set(new KeptItems(List.of(new KeptItems.Item("DIVER_HELMET", "Diver Helmet",
                List.of(), Optional.of(StorageStock.fingerprint("dh")), "Set 12", 2, true, false, now)), 0));
        carry(ROD);
        assertEquals("fishing: 1 missing. Wardrobe, set 12: Diver Helmet.", kit("fishing"));
        panel();
        assertEquals(Set.of("wd 2"), commands());
        assertEquals(Set.of(2), marked(open("(2/3) Armor Sets", 2, helmet)));
    }

    @Test
    void savedTextSurvivesDamage() {
        var book = new KitBook();
        book.put(new Kit("a b", 5, List.of(new Kit.Item("X", "X", "Tab\tName", "X", Optional.of("p"), 3, true, true))));
        book.put(new Kit("c", 6, List.of()));
        var again = KitBook.load(book.save());
        assertEquals(List.of("a b", "c"), again.names().names());
        assertEquals(new Kit.Item("X", "X", "Tab Name", "X", Optional.of("p"), 3, true, true), again.kits().getFirst().items().getFirst());
        assertEquals(List.of("c"), KitBook.load("junk\ni\t1\nk\tz\n" + book.save().replace("k\ta b\t5", "k\t\t")).names().names());
        assertEquals(0, KitBook.load("").kits().size());
    }
}
