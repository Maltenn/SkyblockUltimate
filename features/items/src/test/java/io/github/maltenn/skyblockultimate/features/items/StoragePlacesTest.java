package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** /sbu storage with words: sacks, chests, the wardrobe, accessories and what the player has, next to the storage pages. */
class StoragePlacesTest {
    private static final String PROFILE = "00000000-0000-0000-0000-00000000000";
    private static final long HOUR = 3_600_000;

    @TempDir Path folder;
    private ReplayHarness game;
    private ClientMenus.Model screen;
    private long now = 1_000 * HOUR;
    private Vec3 feet = new Vec3(0.5, 64.5, 0.5);
    private int server;
    private List<SkyblockItem> held = List.of();
    private ValuePublisher<SackStock> sacks;
    private ValuePublisher<KeptItems> wardrobe, bag;

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().filter(f ->
                Set.of("items.storage", "items.storage_preview", "items.island_chests").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.prices().npc("DIAMOND", 8).lowestBin("ASPECT_OF_THE_VOID", 10_000_000).name("DIAMOND_RING", "Diamond Ring");
        game.services().setInventory(match -> held.stream().anyMatch(match));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            screen = opened;
            return Optional.of((Subscription) () -> {
                if (screen == null) return;
                var closing = screen;
                screen = null;
                closing.closed();
            });
        });
        warp("dynamic");
        publish();
    }

    /** What the features that read these places publish. */
    private void publish() {
        var values = game.session().values();
        sacks = values.publish(SackStock.STOCK);
        wardrobe = values.publish(KeptItems.WARDROBE);
        bag = values.publish(KeptItems.ACCESSORIES);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String mode) {
        game.warp("mini" + ++server, mode, "Apple", PROFILE + 1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(20);
    }

    private static SkyblockItem stack(String id, String name, int count, String uuid, String... lore) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), name, List.of(lore), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private static SlotItem diamonds(int slot, int count) {
        return new SlotItem(slot, "minecraft:diamond", "DIAMOND", count, GameText.of("Diamond"), List.of());
    }

    private static KeptItems.Item piece(String id, String name, String uuid, int set, boolean worn, long seen) {
        return new KeptItems.Item(id, name, List.of(), Optional.ofNullable(uuid).map(StorageStock::fingerprint),
                "Set " + set, (set + 8) / 9, true, worn, seen);
    }

    private void menu(String title, int size, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), size));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void chest(Vec3 at, SlotItem... items) {
        game.kernel().events().post(new BlockUsed("minecraft:chest", at, now, Optional.empty()));
        menu("Chest", 27, items);
        close();
    }

    private void search(String words) {
        var reply = game.services().modCommands().run("storage " + words);
        assertTrue(reply.done(), reply.text());
        game.ticks(2);
        assertNotNull(screen);
    }

    private ItemPages all() {
        return screen.pages().orElseThrow();
    }

    private List<String> titles() {
        return all().pages().stream().map(ItemPages.Page::title).toList();
    }

    private ItemPages.Page page(String title) {
        return all().pages().stream().filter(page -> page.title().equals(title)).findFirst().orElseThrow();
    }

    private List<String> lines(String title) {
        return page(title).rows().stream()
                .map(row -> String.join("|", row.name(), row.count(), row.where(), row.age(), row.press())).toList();
    }

    private void everywhere() {
        menu("Ender Chest (2/9)", 54, diamonds(9, 32), diamonds(10, 32));
        close();
        now += 2 * HOUR;
        chest(new Vec3(12, 64, 0), diamonds(0, 5));
        now += 24 * 8 * HOUR;
        chest(new Vec3(3, 64, 0), diamonds(0, 64), diamonds(4, 6));
        held = List.of(stack("DIAMOND", "Diamond", 10, null), stack("DIAMOND", "Diamond", 3, null),
                stack("SKYBLOCK_MENU", "SkyBlock Menu (Diamond)", 1, null));
        sacks.set(new SackStock(List.of(new SackStock.Entry("Diamond", Optional.of("DIAMOND"), 640, false, now - 3 * HOUR, "Mining Sack"),
                new SackStock.Entry("Coal", Optional.of("COAL"), 900, true, now, "Mining Sack"))));
        wardrobe.set(new KeptItems(List.of(piece("DIAMOND_HELMET", "Diamond Helmet", "u1", 12, false, -1)), 0));
        bag.set(new KeptItems(List.of(new KeptItems.Item("DIAMOND_RING", "", List.of(), Optional.empty(), "Page 2", 2,
                false, false, now - 30 * HOUR)), 1));
        now -= HOUR;
        menu("Your Equipment and Stats", 54, new SlotItem(19, "minecraft:player_head", "DIAMOND_CLOAK", 1,
                GameText.of("§6Diamond Cloak"), List.of(GameText.of("§7Warm"), GameText.of("§6LEGENDARY CLOAK"))));
        close();
        now += HOUR;
    }

    @Test
    void oneSearchSaysWhereEverythingIsHowManyAndHowOld() {
        everywhere();
        search("");
        assertEquals(List.of("Ender Chest 2"), titles(), "without words the view is the storage pages");
        screen.search("diamond");
        assertEquals(List.of("With you", "Sacks", "Wardrobe", "Accessory Bag", "Island chests", "Ender Chest 2", "Accessory Bag"),
                titles(), "the bag's page nobody looked at stands at the end");
        var unread = all().pages().getLast();
        assertEquals("1 unopened", unread.note());
        assertEquals("accessories", screen.command(unread.slot()).orElseThrow().command());
        assertEquals("~795 in 7 places · 6.3k · 1 never opened", all().summary());
        assertEquals(List.of("Diamond|×13|Inventory|now|", "Diamond Cloak||Equipment|1h|Open Equipment"), lines("With you"));
        assertEquals(List.of("Diamond|×~640|Mining Sack|3h|Open Sacks"), lines("Sacks"));
        assertEquals(List.of("Diamond Helmet||Set 12|age unknown|Open Wardrobe page 2"), lines("Wardrobe"));
        assertEquals(List.of("Diamond Ring||Page 2|1d|Open Accessory Bag"), lines("Accessory Bag"));
        assertEquals(List.of("Diamond|×70|3 blocks away|now|Outline the chest", "Diamond|×5|12 blocks away|8d|Outline the chest"),
                lines("Island chests"), "the nearest first");
        assertEquals("×75", page("Island chests").note());
        assertEquals(List.of(Tone.NEUTRAL, Tone.WARNING), page("Island chests").rows().stream().map(ItemPages.Row::tone).toList());
        assertEquals(Tone.WARNING, page("Wardrobe").rows().getFirst().tone());

        var sack = screen.tip(page("Sacks").slot(), 0).orElseThrow();
        assertEquals("[§bSacks §8(Mining Sack), §7Seen 3h ago, §6The count can be off, open the sack to be sure, §7Worth §65.1k]",
                sack.lore().toString());
        assertEquals("§6Diamond Cloak", screen.tip(page("With you").slot(), 1).orElseThrow().name());
        assertTrue(screen.tip(page("Sacks").slot(), 5).isEmpty());
        screen.search("diamond >5k");
        assertEquals(List.of("Sacks", "Accessory Bag"), titles(), "worth of the stack; it could also be in the unread page");
    }

    @Test
    void onePressIsOneCommandOrTheOutlineAndNothingElse() {
        everywhere();
        search("diamond");
        assertEquals("sacks", command("Sacks", 0));
        assertEquals("wd 2", command("Wardrobe", 0));
        assertEquals("accessories", command("Accessory Bag", 0));
        assertEquals("equipment", command("With you", 1));
        assertEquals("", command("With you", 0));
        assertEquals("sacks", screen.command(page("Sacks").slot()).orElseThrow().command());
        assertFalse(page("With you").opens());
        assertEquals("", command("Island chests", 0), "a chest sends nothing");
        assertEquals(0, outlines());
        screen.click(page("Island chests").rows().get(1).slot(), 0);
        assertNull(screen, "the view makes way for the outline");
        assertEquals(List.of(new Vec3(12, 64, 0)), marked());
        search("diamond");
        screen.click(page("Island chests").slot(), 0);
        assertEquals(2, outlines(), "the title is for all of them");
        now += 61_000;
        game.ticks(20);
        assertEquals(0, outlines());
    }

    private String command(String title, int row) {
        return screen.command(page(title).rows().get(row).slot()).map(b -> b.command()).orElse("");
    }

    private long outlines() { return marked().size(); }

    private List<Vec3> marked() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(shape -> ((Shape.Outline) shape).box().min()).toList();
    }

    @Test
    void awayFromHomeAChestSaysWhereItStandsButNotOnAStream() {
        everywhere();
        warp("hub");
        search("diamond");
        assertEquals(List.of("Diamond|×70|At 3 64 0|now|", "Diamond|×5|At 12 64 0|8d|"), lines("Island chests"));
        assertEquals("Outlined at home", page("Island chests").closed());
        screen.click(page("Island chests").rows().getFirst().slot(), 0);
        assertNotNull(screen);
        assertEquals(0, outlines());
        game.session().values().publish(DisplayMasks.STREAMER).set(true);
        screen.search("diamon");
        assertTrue(lines("Island chests").getFirst().contains("On your island"));
        assertFalse(all().toString().contains("64 0"));
        // On someone else's island chests are neither read nor marked.
        warp("dynamic");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        search("diamond");
        assertFalse(page("Island chests").opens());
    }

    @Test
    void theRiftOpensNothingAndKeepsTheOtherSetInTheWardrobe() {
        var helmet = game.session().values().publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(stack("RIFT_HAT", "Rift Hat", 1, null));
        wardrobe.set(new KeptItems(List.of(piece("CROWN", "Crown", null, 1, true, now)), 0));
        search("crown");
        assertTrue(all().pages().isEmpty(), "the worn set is what the player wears, and that is no crown");
        assertEquals("Not in anything you have opened so far", all().empty());
        warp("rift");
        helmet.set(stack("RIFT_HAT", "Rift Hat", 1, null));
        wardrobe.set(new KeptItems(List.of(piece("CROWN", "Crown", null, 1, true, now)), 0));
        search("crown");
        assertEquals("Not from the Rift", page("Wardrobe").closed());
        assertEquals("", command("Wardrobe", 0));
    }

    @Test
    void chestAndBackpackCompeteByTimeIncludingAfterAWarp() {
        var slot = new SlotItem(9, "minecraft:diamond_shovel", "ASPECT_OF_THE_VOID", 1, GameText.of("Aspect of the Void"), List.of());
        var copy = stack("ASPECT_OF_THE_VOID", "Aspect of the Void", 1, "aotv");
        for (boolean island : List.of(false, true, false)) {
            now += HOUR;
            if (island) game.kernel().events().post(new BlockUsed("minecraft:chest", new Vec3(1, 64, 0), now, Optional.empty()));
            menu(island ? "Chest" : "Jumbo Backpack (Slot #4)", island ? 27 : 54, slot);
            var menu = game.kernel().services().get(SkyblockState.class).menu();
            game.services().menuPanels().update(new MenuContents(menu, List.of(copy)), Themes.MODERN,
                    new ElementLayout(new FixedWidthMeasurer()));
            close();
            search("aspect");
            assertEquals(List.of(island ? "Island chests" : "Backpack 4"), titles());
            screen.closed();
        }
        warp("hub");
        search("aspect");
        assertEquals(List.of("Backpack 4"), titles());
    }

    @Test
    void anItemWithItsOwnIdCountsOnlyWhereItWasSeenLast() {
        var sword = new SlotItem(9, "minecraft:diamond_shovel", "ASPECT_OF_THE_VOID", 1, GameText.of("Aspect of the Void"), List.of());
        menu("Jumbo Backpack (Slot #4)", 54, sword, diamonds(10, 1));
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        game.services().menuPanels().update(new MenuContents(menu, List.of(stack("ASPECT_OF_THE_VOID", "Aspect of the Void", 1, "aotv"),
                stack("DIAMOND", "Diamond", 1, null))), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        close();
        search("aspect");
        assertEquals(List.of("Backpack 4"), titles());
        held = List.of(stack("ASPECT_OF_THE_VOID", "Heroic Aspect of the Void", 1, "aotv", "Damage: +100"));
        wardrobe.set(new KeptItems(List.of(piece("ASPECT_OF_THE_VOID", "Aspect of the Void", "aotv", 2, false, now - HOUR)), 0));
        game.ticks(1);
        for (int i = 0; i < 20; i++) screen.tick();
        assertEquals(List.of("With you"), titles(), "the older sightings are the same sword");
        assertEquals("1 in 1 place · 10M", all().summary());
        screen.search("damage");
        assertEquals(List.of("With you"), titles());
        held = List.of();
        for (int i = 0; i < 20; i++) screen.tick();
        screen.search("aspect");
        assertEquals(List.of("Backpack 4"), titles(), "gone from the inventory: the last sighting counts again");
    }

    @Test
    void manyChestsShowTheNearestAndTheRestOnAPress() {
        for (int i = 0; i < 9; i++) chest(new Vec3(i * 2, 64, 0), diamonds(0, 1));
        search("diamond");
        var rows = page("Island chests").rows();
        assertEquals(7, rows.size());
        assertEquals("+3 more", rows.getLast().name());
        assertEquals("×9", page("Island chests").note());
        screen.click(rows.getLast().slot(), 0);
        assertEquals(9, page("Island chests").rows().size());
        screen.search("diamon");
        assertEquals(7, page("Island chests").rows().size(), "other words start short again");
    }

    @Test
    void theSameWordsAgainMeasureFromWhereThePlayerStandsNow() {
        everywhere();
        search("diamond");
        assertTrue(lines("Island chests").getFirst().contains("|3 blocks away|"));
        screen.closed();
        feet = new Vec3(12.5, 64.5, 0.5);
        search("diamond");
        assertEquals(List.of("Diamond|×5|0 blocks away|8d|Outline the chest", "Diamond|×70|9 blocks away|now|Outline the chest"),
                lines("Island chests"));
    }

    @Test
    void newPricesDoNotEmptyTheOpenView() {
        everywhere();
        search("diamond");
        var before = titles();
        game.prices().npc("DIAMOND", 16);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        for (int i = 0; i < 20; i++) {
            screen.tick();
            assertEquals(before, titles(), "tick " + i);
        }
        assertTrue(all().summary().contains("12.7k"), all().summary());
    }

    @Test
    void theListMergesEveryPlace() {
        everywhere();
        game.kernel().settings().set(StorageBrowser.GRID, false);
        search("diamond");
        var first = screen.items().stream().filter(item -> item.slot() == 0).findFirst().orElseThrow();
        assertEquals("Diamond §7×~792", first.name());
        String lore = first.lore().toString();
        for (String part : List.of("Ender Chest 2 §f×64", "With you, Inventory §f×13 §8(now)", "Sacks, Mining Sack §f×~640 §8(3h)",
                "Island chest, 3 blocks away §f×70", "Left click: open Ender Chest 2")) assertTrue(lore.contains(part), part + lore);
        var ring = screen.items().stream().filter(item -> item.name().equals("Diamond Ring")).findFirst().orElseThrow();
        assertTrue(ring.lore().contains("§eLeft click: open Accessory Bag"), ring.lore().toString());
        assertEquals("accessories", screen.command(ring.slot()).orElseThrow().command());
    }

    @Test
    void besideAMenuOneLineSaysThereIsMoreElsewhere() {
        everywhere();
        menu("Ender Chest (3/9)", 54, diamonds(9, 1));
        game.services().menuSearch().set("diamond");
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = game.services().menuPanels().update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(size.width() <= 146, size.toString());
        var canvas = new TextCanvas(60, 40);
        game.services().menuPanels().drawList().replay(canvas);
        assertTrue(canvas.toString().contains("Elsewhere") && canvas.toString().contains("×~718"), canvas.toString());
    }

    @Test
    void findKeepsItsAnswerAndNamesTheView() {
        everywhere();
        String text = game.services().modCommands().run("find diamond").text();
        assertTrue(text.startsWith("139 found\nChest 3 blocks away"), text);
        assertTrue(text.endsWith("\nEvery place: /sbu storage diamond"), text);
    }

    @Test
    void aKeyPressOverFullStorageChestsAndSacksStaysWithinATick() {
        for (int page = 1; page <= 27; page++) {
            var items = new SlotItem[45];
            for (int i = 0; i < 45; i++) {
                var slot = StorageBrowserTest.sword(i, 1 + (page + i) % 7);
                items[i] = new SlotItem(9 + i, slot.itemId(), "ASPECT_OF_THE_VOID", 1, new GameText(slot.name(), slot.title()),
                        slot.lore().stream().map(GameText::of).toList());
            }
            menu(page <= 9 ? "Ender Chest (" + page + "/9)" : "Jumbo Backpack (Slot #" + (page - 9) + ")", 54, items);
        }
        close();
        for (int chest = 0; chest < 256; chest++) {
            int n = chest;
            chest(new Vec3(chest * 2, 64, 0), IntStream.range(0, 27).mapToObj(i -> new SlotItem(i, "minecraft:stone",
                    "THING_" + (n * 7 + i) % 900, 64, GameText.of("Sharp Thing " + (n * 7 + i) % 900), List.of())).toArray(SlotItem[]::new));
        }
        var entries = new ArrayList<SackStock.Entry>();
        for (int i = 0; i < 600; i++) {
            entries.add(new SackStock.Entry("Sharp Thing " + i, Optional.of("THING_" + i), 20_000, true, now, "Sack " + i % 12));
        }
        sacks.set(new SackStock(entries));
        search("");
        String words = "sharp thing 7";
        // Fresh code takes ten times as long, and a busy runner stays at that for many rounds (20 ms after ten, 1.2 ms
        // once warm): each key counts with its best round.
        long[] best = new long[words.length()];
        Arrays.fill(best, Long.MAX_VALUE);
        for (int round = 0; round < 60; round++) {
            screen.search("warm up");
            for (int i = 0; i < best.length; i++) {
                long begin = System.nanoTime();
                screen.search(words.substring(0, i + 1));
                best[i] = Math.min(best[i], System.nanoTime() - begin);
            }
        }
        long key = Arrays.stream(best).sum() / best.length;
        System.out.println("A key over 27 pages, 256 chests and 600 sack items: " + key / 1000 + " µs");
        assertFalse(titles().isEmpty());
        assertTrue(key < 15_000_000, key / 1000 + " µs a key");
    }
}
