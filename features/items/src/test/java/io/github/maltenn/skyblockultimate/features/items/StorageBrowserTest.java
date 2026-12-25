package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The storage browser through the real wiring: one memory, the cards beside a menu and /sbu storage. */
class StorageBrowserTest {
    /** Room beside a menu at 480 x 270. */
    private static final float ROOM = 146;
    private static final String PROFILE = "00000000-0000-0000-0000-00000000000";
    private static final long MINUTE = 60_000;
    private static final long HOUR = 60 * MINUTE;

    @TempDir Path folder;
    private ReplayHarness game;
    private ClientMenus.Model screen;
    private long now = 1_000_000_000;
    private int server;

    @BeforeEach
    void start() {
        // The two features that share the memory, and nothing else beside the menu.
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> Set.of("items.storage", "items.storage_preview").contains(f.id().value())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.prices().npc("DIAMOND", 8).lowestBin("ASPECT_OF_THE_VOID", 10_000_000);
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            assertNull(screen);
            screen = opened;
            return Optional.of((Subscription) () -> {
                if (screen == null) return;
                var closing = screen;
                screen = null;
                closing.closed();
            });
        });
        // The list has the most to say; the tests of every page at once switch it on.
        game.kernel().settings().set(StorageBrowser.GRID, false);
        warp("hub", 1);
    }

    private void grid() {
        game.kernel().settings().reset(StorageBrowser.GRID);
    }

    private ItemPages all() {
        return screen.pages().orElseThrow();
    }

    private ItemPages.Page page(String title) {
        return all().pages().stream().filter(page -> page.title().equals(title)).findFirst().orElseThrow();
    }

    @Test
    void theCommandShowsEveryPageAtOnce() {
        grid();
        three();
        open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"), icon(31, "Backpack Slot 5"));
        close();
        command("");
        assertEquals("Storage", screen.title());
        assertEquals("3 pages · 129 free · 1 never opened", all().summary());
        assertEquals(List.of("Ender Chest 2", "Backpack 4", "Rift Storage 1", "Backpack 5"),
                all().pages().stream().map(ItemPages.Page::title).toList(), "never opened ones last");
        var ender = page("Ender Chest 2");
        assertEquals("42 free · 1d", ender.note());
        assertEquals(Tone.WARNING, ender.tone());
        assertEquals(List.of(new ItemPages.Item(0, "DIAMOND|minecraft:diamond", 32), new ItemPages.Item(1, "DIAMOND|minecraft:diamond", 32),
                new ItemPages.Item(11, "ASPECT_OF_THE_VOID|minecraft:diamond_shovel", 1)), ender.items());
        assertTrue(ender.found().isEmpty());
        assertEquals(Tone.NEUTRAL, page("Rift Storage 1").tone());
        var unseen = page("Backpack 5");
        assertEquals("Never opened", unseen.note());
        assertEquals(0, unseen.size());

        var tip = screen.tip(ender.slot(), 11).orElseThrow();
        assertEquals("§6Heroic Aspect of the Void", tip.name());
        has(tip.lore().toString(), "§9Sharpness VI", "Worth §610M");
        assertTrue(screen.tip(ender.slot(), 5).isEmpty());
        assertTrue(screen.tip(unseen.slot(), 0).isEmpty());

        assertEquals("enderchest 2", screen.command(ender.slot()).orElseThrow().command());
        assertEquals("backpack 5", screen.command(unseen.slot()).orElseThrow().command());
        assertTrue(screen.command(page("Rift Storage 1").slot()).isEmpty());
        assertFalse(page("Rift Storage 1").opens());
        long version = screen.version();
        screen.click(page("Rift Storage 1").slot(), 0);
        screen.click(ender.slot(), 1);
        assertEquals(version, screen.version(), "nothing else to click");
    }

    @Test
    void thePersonalVaultIsOneOfThePages() {
        grid();
        open("Personal Vault", diamonds(0, 5), diamonds(20, 6), new SlotItem(49, "minecraft:barrier", null, 1,
                GameText.of("Close"), List.of()));
        close();
        command("");
        var vault = page("Personal Vault");
        assertEquals("1 page · 0 free", all().summary().split(" · 1 never")[0]);
        assertEquals(List.of(0, 20), vault.items().stream().map(ItemPages.Item::place).toList());
        assertEquals("Opens at the Banker", vault.closed());
        assertTrue(screen.command(vault.slot()).isEmpty());
        assertEquals(0L, game.session().values().get(StoragePreview.KNOWN).orElseThrow(), "not one of the Storage pages");
        warp("dynamic", 1);
        command("diamond");
        assertEquals(java.util.Optional.of(Set.of(0, 20)), page("Personal Vault").found());
    }

    /** Recorded 2026-12-14: 45 slots with a Go Back arrow from a player's profile, 27 without a button at the Banker. */
    @Test
    void anotherPlayersVaultIsNotKeptAndAnEmptiedOneIs() {
        grid();
        open("Personal Vault", diamonds(0, 5));
        close();
        open("Personal Vault", diamonds(0, 5), diamonds(3, 9), new SlotItem(39, "minecraft:arrow", null, 1,
                GameText.of("Go Back"), List.of(GameText.of("To Player1's Profile"))));
        close();
        command("");
        assertEquals(1, page("Personal Vault").items().size(), "a visited vault is not ours");
        close(screen);
        open("Personal Vault");
        game.ticks(1);
        close();
        command("");
        assertEquals(1, page("Personal Vault").items().size(), "closed before it could load");
        close(screen);
        open("Personal Vault");
        game.ticks(1);
        now += 2_000;
        close();
        command("");
        assertEquals(0, page("Personal Vault").items().size());
        close(screen);
        open("Personal Vault", diamonds(0, 5));
        game.ticks(1);
        game.accept(new Facts.MenuContents(1, List.of()));
        game.ticks(1);
        close();
        command("");
        assertEquals(0, page("Personal Vault").items().size(), "the last item was taken out");
        close(screen);
    }

    @Test
    void wordsKeepPagesWithMatchesAndSayWhichItemsThoseAre() {
        grid();
        three();
        open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"), icon(31, "Backpack Slot 5"));
        close();
        command("");
        var before = page("Backpack 4").items();
        screen.search("sharp 7");
        assertEquals(List.of("Backpack 4", "Backpack 5"), all().pages().stream().map(ItemPages.Page::title).toList(),
                "it could be in the one never opened");
        assertEquals("1 found · 1d", page("Backpack 4").note());
        assertEquals(Optional.of(Set.of(2)), page("Backpack 4").found());
        assertSame(before, page("Backpack 4").items(), "the pictures are kept");
        has(all().summary(), "1 in 1 page", "10M");
        screen.sent(page("Backpack 4").slot());
        assertEquals("sharp 7", game.services().menuSearch().query());
        screen.search("terminator");
        assertEquals("Not found · 1 never opened", all().summary());
        assertEquals(1, all().pages().size());
    }

    @Test
    void theButtonSwitchesTheViewForGood() {
        grid();
        three();
        command("diamond");
        screen.click(all().other().orElseThrow().slot(), 0);
        assertTrue(screen.pages().isEmpty());
        assertEquals("Stored items", screen.title());
        has(slot(0).name(), "Diamond", "×129");
        close(screen);
        command("");
        assertTrue(screen.pages().isEmpty(), "remembered");
        screen.click(53, 0);
        assertEquals(3, all().pages().size());
        assertTrue(game.kernel().settings().get(StorageBrowser.GRID));
    }

    private void close(ClientMenus.Model open) {
        screen = null;
        open.closed();
    }

    @Test
    void everyPageSaysSoWhenNothingIsKnownOrTheRiftIsAround() {
        grid();
        command("");
        assertEquals("Open your storage once", all().empty());
        assertTrue(all().pages().isEmpty());
        close(screen);
        three();
        warp("rift", 1);
        command("");
        assertFalse(page("Backpack 4").opens());
        assertEquals("Not from the Rift", page("Backpack 4").closed());
        assertTrue(screen.command(page("Backpack 4").slot()).isEmpty());
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String mode, int profile) {
        game.warp("mini" + ++server, mode, profile == 1 ? "Apple" : "Pear", PROFILE + profile);
        game.ticks(20);
    }

    static Slot sword(int index, int level) {
        var tip = List.of("§6Heroic Aspect of the Void", "§7Damage: §c+" + (100 + index), "§7Strength: §c+100", "",
                "§9Sharpness " + Format.roman(level) + ", Critical VI, Looting IV", "§7Increases melee damage dealt by",
                "§a45%§7.", "§9Smite VII, Vampirism VI, Fire Aspect II", "", "§6Ability: Instant Transmission §e§lRIGHT CLICK",
                "§7Teleport §a12 blocks§7 ahead of you and", "§7gain §a+50 §f✦ Speed§7 for §a3 seconds§7.", "",
                "§8Soulbound", "§6§lLEGENDARY SWORD");
        return new Slot(index, "minecraft:diamond_shovel", Optional.of("ASPECT_OF_THE_VOID"), 1,
                "Heroic Aspect of the Void", false, Optional.empty(), tip);
    }

    private static SlotItem item(int slot, Slot from) {
        return new SlotItem(slot, from.itemId(), from.skyblockId().orElse(null), from.count(),
                new GameText(from.name(), from.title()), from.lore().stream()
                        .map(line -> new GameText(line.replaceAll("§.", ""), line)).toList());
    }

    private static SlotItem diamonds(int slot, int count) {
        return new SlotItem(slot, "minecraft:diamond", "DIAMOND", count, GameText.of("Diamond"), List.of());
    }

    private static SlotItem icon(int slot, String name) {
        return new SlotItem(slot, "minecraft:" + (name.startsWith("Locked") ? "red_stained_glass_pane" : "chest"), null, 1,
                GameText.of(name), List.of());
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private Size size() {
        return size(Float.POSITIVE_INFINITY);
    }

    /** As beside a menu: names that do not fit into the room take a second line. */
    private Size size(float room) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        return game.services().menuPanels().update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()), room);
    }

    private String card() {
        size();
        var canvas = new TextCanvas(60, 80);
        game.services().menuPanels().drawList().replay(canvas);
        healthy();
        return canvas.toString();
    }

    /** What the card's parts would send, from top to bottom. */
    private Set<String> commands() {
        var size = size();
        var found = new LinkedHashSet<String>();
        for (float y = 0; y < size.height(); y++) {
            for (float x = 0; x < size.width(); x++) {
                game.services().menuPanels().partAt(x, y).flatMap(PanelPart::click).ifPresent(b -> found.add(b.command()));
            }
        }
        return found;
    }

    private void type(String words) {
        game.services().menuSearch().set(words);
    }

    private void three() {
        open("Ender Chest (2/9)", diamonds(9, 32), diamonds(10, 32), item(20, sword(0, 6)));
        now += 2 * HOUR;
        open("Jumbo Backpack (Slot #4)", diamonds(9, 64), item(11, sword(0, 7)));
        now += 30 * HOUR;
        open("Rift Storage (1/2)", diamonds(12, 1));
        close();
        now += 5 * MINUTE;
    }

    private static void has(String text, String... parts) {
        for (String part : parts) assertTrue(text.contains(part), part + " in\n" + text);
    }

    @Test
    void searchesEveryPageBesideTheMenu() {
        three();
        open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"), icon(31, "Backpack Slot 5"));
        assertTrue(card().isBlank(), "the Storage menu says enough by itself");
        type("diamond");
        has(card(), "129 found", "3 pages", "Ender Chest 2", "Backpack 4", "Rift Storage 1", "×64", "1d", "5m", "1 page never opened");
        assertEquals(Set.of("enderchest 2", "backpack 4"), commands(), "one command a page, none for the Rift");
        type("aotv sharp 7");
        has(card(), "1 found", "1 page", "Backpack 4", "Heroic Aspect");
        assertFalse(card().contains("Ender Chest 2"));
        type("terminator");
        has(card(), "Not found", "1 page never opened");
        type(">5m");
        has(card(), "2 found", "2 pages");
        game.kernel().settings().set(StorageBrowser.PANEL, false);
        game.ticks(20);
        assertTrue(card().isBlank());
    }

    @Test
    void theOpenPageHasNoButtonAndOthersHaveOne() {
        three();
        open("Ender Chest (2/9)", diamonds(9, 32));
        assertEquals(Set.of("backpack 4"), commands());
        type("diamond");
        has(card(), "Here");
        assertEquals(Set.of("backpack 4"), commands());
        type("");
        game.kernel().settings().set(StorageBrowser.BUTTONS, false);
        assertTrue(card().isBlank());
    }

    @Test
    void quietInOtherMenusAndWithoutWords() {
        three();
        type("diamond");
        for (String title : List.of("Chest", "SkyBlock Menu", "Your Bags", "Auctions Browser", "Rift Storage Upgrades")) {
            open(title, diamonds(9, 1));
            assertTrue(card().isBlank(), title);
        }
        close();
        assertTrue(card().isBlank(), "own inventory");
    }

    @Test
    void onlyOnePageNeedsNoButtons() {
        open("Ender Chest (2/9)", diamonds(9, 32));
        assertTrue(card().isBlank());
    }

    @Test
    void theRiftOpensNothing() {
        three();
        warp("rift", 1);
        open("Rift Storage (1/2)", diamonds(12, 1));
        assertTrue(card().isBlank());
        type("diamond");
        has(card(), "Ender Chest 2", "Here");
        assertEquals(Set.of(), commands());
        close();
        type("");
        command("");
        assertTrue(screen.command(1).isEmpty());
        screen.click(1, 0);
        assertEquals("Ender Chest 2", screen.title(), "a left click looks inside instead");
    }

    @Test
    void fitsBesideAMenuAt480By270WithEveryPageFull() {
        fill();
        open("Jumbo Backpack (Slot #18)", item(9, sword(0, 1)));
        for (String words : List.of("", "aspect", "sharpness 3", "damage", "nothing like it")) {
            type(words);
            var size = size(ROOM);
            assertTrue(size.width() > 0 && size.width() <= ROOM, words + " " + size + "\n" + card());
            assertTrue(size.height() <= 170, words + " " + size + "\n" + card());
        }
        type("");
        assertEquals(26, commands().size(), "every page but the open one");
    }

    private void fill() {
        for (int page = 1; page <= 27; page++) {
            var items = new SlotItem[45];
            for (int i = 0; i < 45; i++) items[i] = item(9 + i, sword(i, 1 + (page + i) % 7));
            open(page <= 9 ? "Ender Chest (" + page + "/9)" : "Jumbo Backpack (Slot #" + (page - 9) + ")", items);
        }
        close();
    }

    @Test
    void aKeyPressOnEveryPageAtOnceStaysWithinATick() {
        grid();
        aKeyPressOnFullStorageStaysWithinATick();
    }

    @Test
    void aKeyPressOnFullStorageStaysWithinATick() {
        fill();
        command("");
        String words = "sharpness 7";
        screen.search("warm up");
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 10; round++) {
            long begin = System.nanoTime();
            for (int i = 1; i <= words.length(); i++) screen.search(words.substring(0, i));
            best = Math.min(best, (System.nanoTime() - begin) / words.length());
        }
        assertTrue(best < 15_000_000, best / 1000 + " µs a key");
    }

    @Test
    void yourOwnWordsFindAnItemEverywhere() {
        three();
        open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"), icon(31, "Backpack Slot 5"));
        type("kit");
        has(card(), "Not found");
        var run = game.services().modCommands();
        assertEquals("Hold the item to tag, or use /sbu storage tags", run.run("storage tag kit fast").text());
        var held = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                .publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.HELD_ITEM);
        held.set(io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(java.util.Map.of("id", "ASPECT_OF_THE_VOID"),
                "Heroic Aspect of the Void", List.of(), 1).orElseThrow());
        assertEquals("Heroic Aspect of the Void is found by: kit fast", run.run("storage tag Kit, Fast!").text());
        assertEquals("ASPECT_OF_THE_VOID=kit fast", game.kernel().settings().get(StorageBrowser.TAGS));
        assertTrue(game.services().tooltips().lines(io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(
                java.util.Map.of("id", "ASPECT_OF_THE_VOID"), "Heroic Aspect of the Void", List.of(), 1).orElseThrow())
                .stream().anyMatch(line -> line.text().equals("Tags: kit fast")));
        has(card(), "2 found", "2 pages", "Ender Chest 2", "Backpack 4");
        var sword = game.session().values().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.HELD_ITEM).orElseThrow();
        var slots = game.services().slotOverlays();
        assertTrue(slots.decoration(sword, java.util.Optional.empty()).isEmpty(), "off until asked for");
        game.kernel().settings().set(StorageBrowser.TAG_MARK, true);
        assertEquals("#", slots.decoration(sword, java.util.Optional.empty()).orElseThrow().corner().orElseThrow());
        type("kit sharp 7");
        has(card(), "1 found", "Backpack 4");
        type("kit -fast");
        has(card(), "Not found");
        type("diamond");
        has(card(), "129 found");

        var tags = new StorageTags(game.kernel().settings(), game.prices());
        assertEquals(List.of("kit fast"), tags.entries().stream().map(e -> e.detail()).toList());
        tags.set("ASPECT_OF_THE_VOID", "words", "warp");
        type("kit");
        has(card(), "Not found");
        type("warp");
        has(card(), "2 found");
        assertThrows(IllegalArgumentException.class, () -> tags.set("ASPECT_OF_THE_VOID", "words", " ,= "));
        assertEquals("No tags on Heroic Aspect of the Void now", run.run("storage tag").text());
        assertEquals("", game.kernel().settings().get(StorageBrowser.TAGS));
        assertTrue(slots.decoration(sword, java.util.Optional.empty()).isEmpty());
        has(card(), "Not found");
        assertEquals(java.util.Map.of("A_B", "one two"), StorageTags.parse("a_b= One,,two=,=x,A_B=one  TWO"));
        healthy();
    }

    private void command(String input) {
        var reply = game.services().modCommands().run("storage " + input);
        assertTrue(reply.done(), reply.text());
        assertEquals("", reply.text());
        game.ticks(2);
        assertNotNull(screen);
    }

    private MenuItem slot(int slot) {
        return screen.items().stream().filter(item -> item.slot() == slot).findFirst().orElseThrow();
    }

    @Test
    void theCommandShowsPagesResultsAndInsides() {
        three();
        open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"), icon(31, "Backpack Slot 5"));
        close();
        command("");
        assertEquals("§fEnder Chest 2", slot(1).name());
        assertEquals(Optional.of("JUMBO_BACKPACK"), slot(12).skyblockId());
        has(slot(12).lore().toString(), "43 of 45 free", "Seen 1d ago", "Left click: open");
        has(slot(13).lore().toString(), "Never opened");
        assertFalse(slot(27).lore().toString().contains("Left click"), "Rift Storage has no command");
        has(slot(49).lore().toString(), "Oldest: Ender Chest 2, 1d ago", "1 page never opened");
        assertEquals("backpack 5", screen.command(13).orElseThrow().command());

        screen.click(12, 1);
        assertEquals("Backpack 4", screen.title());
        assertEquals("§6Heroic Aspect of the Void", slot(2).name());
        has(slot(2).lore().toString(), "§9Sharpness VII");
        assertEquals("backpack 4", screen.command(53).orElseThrow().command());
        assertTrue(screen.command(2).isEmpty());
        screen.click(48, 0);
        assertEquals("Ender Chest 2", screen.title());
        screen.click(45, 0);
        assertEquals("Stored items", screen.title());

        screen.search("diamond");
        has(slot(0).name(), "Diamond", "×129");
        assertEquals(64, slot(0).count());
        has(slot(0).lore().toString(), "Ender Chest 2 §f×64", "Backpack 4 §f×64", "Rift Storage 1 §f×1", "(5m ago)",
                "Left click: open Ender Chest 2");
        assertEquals("enderchest 2", screen.command(0).orElseThrow().command());
        screen.sent(0);
        assertEquals("diamond", game.services().menuSearch().query(), "found again in the page that opens");
        screen.search("terminator");
        assertEquals("§fNot found", slot(22).name());
    }

    @Test
    void theCommandTakesWordsAndSuggestsNames() {
        three();
        command("sharpness 6");
        assertEquals(Optional.of("sharpness 6"), screen.searchText());
        assertEquals("enderchest 2", screen.command(0).orElseThrow().command());
        assertEquals(List.of("storage Diamond"), game.services().modCommands().suggest("storage dia"));
        long version = screen.version();
        game.ticks(1);
        screen.tick();
        assertEquals(version, screen.version());
        now += MINUTE;
        screen.tick();
        assertNotEquals(version, screen.version(), "ages go on");
    }

    @Test
    void pagesStayThroughWarpAndRestartAndApartByProfile() {
        three();
        warp("hub", 1);
        command("");
        has(slot(1).lore().toString(), "1d ago");
        warp("dynamic", 1);
        assertNull(screen, "a warp closes the screen");
        warp("hub", 2);
        command("diamond");
        assertEquals("§fNot found", slot(22).name());
        screen.closed();
        screen = null;
        // Looking again without changing anything still counts as seen, also after a restart.
        warp("hub", 1);
        open("Ender Chest (2/9)", diamonds(9, 32), diamonds(10, 32), item(20, sword(0, 6)));
        close();
        game.services().flush();
        start();
        now += HOUR;
        command("");
        has(slot(1).lore().toString(), "Seen 1h ago");
        has(slot(12).lore().toString(), "Seen 1d ago");
        screen.search("sharpness 6");
        assertEquals("enderchest 2", screen.command(0).orElseThrow().command());
    }

    @Test
    void pagesSavedByTheLastVersionStillLoad() {
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("items.storage_preview"));
        tracker.setLabel("backpack.4", "v2\nJumbo Backpack (Slot #4)|45|" + (now - 3 * HOUR)
                + "\n0|minecraft:diamond|DIAMOND|32|Diamond|0|DIAMOND|");
        tracker.setLabel("ender.1", "v1\nEnder Chest|45|" + (now - HOUR) + "\n0|minecraft:diamond|DIAMOND|5|Diamond");
        tracker.setLabel("visits", "damaged;ender.99=5;ender.1=x");
        game.services().flush();
        start();
        open("Storage", icon(9, "Ender Chest Page 1"), icon(30, "Backpack Slot 4"));
        type("diamond");
        has(card(), "37 found", "2 pages", "1h", "3h", "2 pages: names only");
        open("Storage", icon(9, "Locked Page"), icon(30, "Backpack Slot 4"));
        has(card(), "32 found", "1 page");
    }

    @Test
    void oneMemoryForBothFeatures() {
        var saved = new ArrayList<Object>();
        game.services().triggers().listen(Id.of("items.storage_page_saved"), saved::add);
        three();
        assertEquals(3, saved.size(), "told once, not once a feature");
        assertEquals(2L, game.session().values().get(StoragePreview.KNOWN).orElseThrow(), "Rift Storage is counted apart");
        // Each works without the other.
        game.kernel().settings().set(Setting.toggle("items.storage_preview.enabled", true), false);
        game.kernel().features().refresh();
        open("Small Backpack (Slot #7)", diamonds(9, 3));
        type("diamond");
        has(card(), "132 found", "4 pages");
        game.kernel().settings().set(Setting.toggle("items.storage_preview.enabled", true), true);
        game.kernel().settings().set(Setting.toggle("items.storage.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(3L, game.session().values().get(StoragePreview.KNOWN).orElseThrow());
        assertTrue(card().isBlank());
        assertFalse(game.services().modCommands().run("storage").done());
    }

    @Test
    void lockedSlotsAreNoPagesWhateverItemShowsThem() {
        three();
        for (String item : List.of("gray_dye", "red_dye")) {
            open("Storage", icon(10, "Ender Chest Page 2"), icon(30, "Backpack Slot 4"),
                    new SlotItem(31, "minecraft:" + item, null, 1, GameText.of("Locked Backpack Slot 5"), List.of()));
            type("terminator");
            assertFalse(card().contains("never opened"), card());
            open("Ender Chest (2/9)", diamonds(9, 32));
            type("");
            assertEquals(Set.of("backpack 4"), commands());
        }
    }

    @Test
    void alphaKeepsItsOwnPagesOfTheSameProfile() {
        three();
        for (String network : List.of("ALPHA", "PRODUCTION")) {
            game.accept(new Facts.Connection(true));
            game.accept(new Facts.HypixelHello(network));
            game.accept(new Facts.Location("mini" + ++server, "SKYBLOCK", null, "hub", null));
            game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
            game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE + 1), false));
            game.ticks(20);
            command("");
            assertEquals(network.equals("ALPHA") ? "§fNothing seen yet" : "§fEnder Chest 2",
                    screen.items().getFirst().name());
            screen.closed();
            screen = null;
            if (network.equals("ALPHA")) {
                open("Ender Chest (2/9)", diamonds(9, 1));
                close();
            }
        }
        type("diamond");
        open("Storage", icon(10, "Ender Chest Page 2"));
        has(card(), "129 found");
    }
}
