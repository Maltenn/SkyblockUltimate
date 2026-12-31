package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CollectionLogTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Map<String, Object>> slots = new ArrayList<>();
    private final List<Map<String, Object>> logged = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(CollectionLog.NEW_SLOT, slots::add);
        game.services().triggers().listen(CollectionLog.LOGGED, logged::add);
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void fire(String trigger, Map<String, Object> fields) {
        game.services().triggers().fire(Id.of(trigger), fields);
    }

    private void post(Event event) {
        game.kernel().events().post(event);
    }

    private void later(long millis) {
        now = now.plusMillis(millis);
    }

    private CollectionView.Item item(String source, String name) {
        var view = values.get(CollectionView.VIEW).orElseThrow();
        return view.tabs().stream().flatMap(t -> t.sources().stream()).filter(s -> s.id().equals(source))
                .flatMap(s -> s.items().stream()).filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void pinnedDropsShowOnlyWhereTheyDrop() {
        settings.set(CollectionLog.BANNER, "off");
        fire("collection.edit", Map.of("action", "pin", "slot", "revenant/SCYTHE_BLADE"));
        fire("collection.edit", Map.of("action", "pin", "slot", "revenant/NONSENSE"));
        assertEquals(java.util.Set.of("revenant/SCYTHE_BLADE"), values.get(CollectionView.VIEW).orElseThrow().pins());
        fire("collection.edit", Map.of("action", "kc", "source", "revenant", "value", 340));
        game.ticks(20);
        assertTrue(values.get(CollectionPins.VIEW).isEmpty(), "no Revenant here");
        try (var boss = values.publish(CollectionLog.SLAYER)) {
            boss.set("Revenant Horror V");
            game.ticks(20);
            var pin = values.get(CollectionPins.VIEW).orElseThrow().pins().getFirst();
            assertEquals(340, pin.since());
            // It has an RNG meter: how far along the player is depends on that, so nothing is claimed.
            assertEquals(-1, pin.byNow());
            assertEquals("1 in 500", pin.rate());
            assertTrue(values.get(CollectionPins.VIEW).orElseThrow().content().toString().contains("340 kills"));
            chat("CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)");
            assertEquals(0, values.get(CollectionPins.VIEW).orElseThrow().pins().getFirst().since(), "counts from the last one");
            profile("Banana", 2);
            assertTrue(values.get(CollectionPins.VIEW).isEmpty());
            profile("Apple", 1);
            game.ticks(20);
            assertTrue(values.get(CollectionPins.VIEW).isPresent());
        }
        fire("collection.edit", Map.of("action", "pin", "slot", "revenant/SCYTHE_BLADE"));
        assertTrue(values.get(CollectionView.VIEW).orElseThrow().pins().isEmpty());
    }

    @Test
    void emptySlotsStayEmptyInOldViewsAndOtherProfiles() {
        var empty = item("revenant", "Scythe Blade");
        chat("CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)");
        assertEquals(1, item("revenant", "Scythe Blade").count());
        assertEquals(0, empty.count());
        profile("Banana", 2);
        assertEquals(empty, item("revenant", "Scythe Blade"));
        profile("Apple", 1);
        assertEquals(1, item("revenant", "Scythe Blade").count());
    }

    @Test
    void catalogueIsBuiltAndEverySourceIsNamedOnce() {
        var catalog = CollectionCatalog.bundled();
        assertTrue(catalog.size() > 400, "catalogue size " + catalog.size());
        var ids = new java.util.HashSet<String>();
        for (var tab : catalog.tabs()) {
            for (var source : tab.sources()) {
                assertTrue(ids.add(source.id()), source.id());
                assertFalse(source.items().isEmpty(), source.id());
                var names = new java.util.HashSet<String>();
                for (var item : source.items()) assertTrue(names.add(item.id()), source.id() + " " + item.id());
            }
        }
        assertTrue(ids.containsAll(Set.of("revenant", "f7", "kuudra", "dragons", "pests", "diana")));
        assertEquals(554, catalog.size(), "the catalogue changed: update docs/collection-log.md");
    }

    @Test
    void rareDropFillsItsSlotWithKillCountAndBanner() {
        settings.set(CollectionLog.CHAT, true);
        for (int i = 0; i < 3; i++) fire("slayer.boss_slain", Map.of("boss", "Revenant Horror V", "seconds", 30));
        fire("slayer.boss_slain", Map.of("boss", "Sven Packmaster IV", "seconds", 30));
        chat("CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)");
        assertEquals(1, slots.size());
        var slot = slots.getFirst();
        assertEquals("Scythe Blade", slot.get("item"));
        assertEquals("Revenant Horror", slot.get("source"));
        assertEquals(3L, slot.get("kc"));
        var banner = values.get(CollectionBanner.VIEW).orElseThrow();
        assertEquals("Scythe Blade", banner.item());
        assertTrue(banner.luck().startsWith("At 3 kills · 1 in "), banner.luck());
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Collection log · Scythe Blade")), game.alerts().toString());
        assertTrue(game.alerts().contains("sound LEVEL_UP"), game.alerts().toString());
        var viewed = item("revenant", "Scythe Blade");
        assertEquals(1, viewed.count());
        assertEquals(3, viewed.firstKc());

        // A second one is logged, but is no new slot and shows no banner by default.
        later(10_000);
        chat("CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)");
        assertEquals(1, slots.size());
        assertEquals(2, item("revenant", "Scythe Blade").count());
    }

    @Test
    void theSameDropFromTwoFeaturesIsLoggedOnce() {
        chat("VERY RARE DROP! Summoning Eye");
        fire("zealots.eye_dropped", Map.of("kills_since_previous", 400));
        assertEquals(1, item("the_end", "Summoning Eye").count() + item("voidgloom", "Summoning Eye").count());
    }

    @Test
    void sharedItemsGoToTheSourceThePlayerIsFighting() {
        // Summoning Eye drops from Zealots and from Voidgloom Seraph.
        values.get(CollectionView.VIEW).orElseThrow();
        var catalog = CollectionCatalog.bundled();
        var eye = catalog.find("Summoning Eye", "");
        assertTrue(eye.size() >= 2);
        var fighting = new CollectionLog.Context("the_end", "Voidgloom Seraph IV", "");
        assertEquals("voidgloom", CollectionLog.choose(eye, fighting, new CollectionBook()).source().id());
        var zealots = new CollectionLog.Context("the_end", "", "");
        assertEquals("the_end", CollectionLog.choose(eye, zealots, new CollectionBook()).source().id());
    }

    @Test
    void rewardChestLootIsCreditedToTheFloorOnItsCroesusPage() {
        game.accept(new Facts.MenuOpened(3, GameText.of("Master Catacombs - Floor VII"), 54));
        game.accept(new Facts.MenuClosed(3));
        game.accept(new Facts.MenuOpened(4, GameText.of("Bedrock Chest"), 54));
        game.accept(new Facts.MenuClosed(4));
        later(500);
        post(new ItemGained("NECRON_HANDLE", "NECRON_HANDLE", "Necron's Handle", 1));
        assertEquals("Floor 7 · Necron", slots.getLast().get("source"));
        // Outside a chest window, an item in the inventory is not a drop.
        later(10_000);
        post(new ItemGained("WITHER_SHIELD_SCROLL", "WITHER_SHIELD_SCROLL", "Wither Shield", 1));
        assertEquals(1, slots.size());
    }

    @Test
    void anUnnamedBookIsResolvedByTheBookThatArrives() {
        fire("slayer.boss_slain", Map.of("boss", "Revenant Horror V", "seconds", 30));
        chat("RARE DROP! Enchanted Book");
        later(400);
        post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_SMITE_6", "Enchanted Book", 1));
        assertEquals("Smite VI", slots.getLast().get("item"));
        assertFalse(values.get(CollectionView.VIEW).orElseThrow().tabs().stream().anyMatch(t -> t.name().equals("Discovered")));
    }

    @Test
    void dropsOutsideTheCatalogueAreDiscoveredAndKeptPerProfile() {
        chat("RARE DROP! Mutant Nether Wart x9 (+134)");
        chat("RARE DROP! Totally New Thing");
        var view = values.get(CollectionView.VIEW).orElseThrow();
        var found = view.tabs().getLast();
        assertEquals("Discovered", found.name());
        assertEquals("Totally New Thing", found.sources().getFirst().items().getFirst().name());

        profile("Banana", 2);
        assertNotEquals("Discovered", values.get(CollectionView.VIEW).orElseThrow().tabs().getLast().name());
        profile("Apple", 1);
        assertEquals("Discovered", values.get(CollectionView.VIEW).orElseThrow().tabs().getLast().name());
    }

    @Test
    void killCountsAndEditsSurviveAReload() {
        // Fires for every run, also a failed one: no kill.
        fire("dungeon.run_finished", Map.of("floor", "F7", "score", 104, "rank", "C", "seconds", 400, "best", false));
        fire("dungeon.boss_defeated", Map.of("floor", "M7"));
        fire("dungeon.boss_defeated", Map.of("floor", "F6"));
        fire(CollectionLog.EDIT.value(), Map.of("action", "kc", "source", "revenant", "value", 1500));
        fire(CollectionLog.EDIT.value(), Map.of("action", "add", "item", "Warden Heart"));
        var view = values.get(CollectionView.VIEW).orElseThrow();
        var sources = view.tabs().stream().flatMap(t -> t.sources().stream()).toList();
        assertEquals(1, sources.stream().filter(s -> s.id().equals("f7")).findFirst().orElseThrow().kc());
        assertEquals(1500, sources.stream().filter(s -> s.id().equals("revenant")).findFirst().orElseThrow().kc());
        assertEquals(1500, item("revenant", "Warden Heart").firstKc());
        fire(CollectionLog.EDIT.value(), Map.of("action", "remove", "item", "Warden Heart"));
        assertEquals(0, item("revenant", "Warden Heart").count());
    }

    @Test
    void bannersQueueAndCanBeTurnedOff() {
        chat("RARE DROP! Undead Catalyst");
        later(2000);
        chat("RARE DROP! Revenant Catalyst");
        assertEquals(2, slots.size());
        // The second banner waits for the first.
        assertEquals("Undead Catalyst", values.get(CollectionBanner.VIEW).orElseThrow().item());
        later(6500);
        game.ticks(20);
        assertEquals("Revenant Catalyst", values.get(CollectionBanner.VIEW).orElseThrow().item());
        later(6500);
        game.ticks(20);
        assertTrue(values.get(CollectionBanner.VIEW).isEmpty());
        settings.set(CollectionLog.BANNER, "off");
        chat("RARE DROP! Beheaded Horror");
        assertEquals(3, slots.size());
        assertTrue(values.get(CollectionBanner.VIEW).isEmpty());
    }

    private CollectionBanner banner() {
        return values.get(CollectionBanner.VIEW).orElseThrow();
    }

    @Test
    void aNewDropFallsIntoTheRowOfTheLog() {
        chat("RARE DROP! Undead Catalyst");
        var row = banner().row();
        assertTrue(row.slots().size() <= CollectionBanner.ACROSS);
        assertEquals(banner().itemId(), row.slots().get(row.at()).itemId());
        assertTrue(row.slots().get(row.at()).filled());
        assertEquals(1, row.slots().stream().filter(CollectionBanner.Slot::filled).count());
        assertTrue(banner().content("slot").toString().contains("land:"), banner().content("slot").toString());
        // The window moves with the slot, and a short source shows all it has.
        var items = values.get(CollectionView.VIEW).orElseThrow().tabs().stream().flatMap(t -> t.sources().stream())
                .filter(s -> s.items().size() > CollectionBanner.ACROSS + 2).findFirst().orElseThrow().items();
        for (var item : items) {
            var part = CollectionBanner.Row.of(items, item.id(), 0);
            assertEquals(CollectionBanner.ACROSS, part.slots().size());
            assertEquals(item.id(), part.slots().get(part.at()).itemId());
        }
        assertEquals(2, CollectionBanner.Row.of(items.subList(0, 2), items.get(1).id(), 0).slots().size());
    }

    @Test
    void classicKeepsTheCardAndTheSettingWins() {
        settings.set(Setting.choice("appearance.style.theme", "modern", "modern", "lite", "vanilla"), "vanilla");
        settings.set(CollectionLog.BANNER_LOOK, "look");
        settings.set(CollectionLog.SECONDS, 2.0);
        chat("RARE DROP! Undead Catalyst");
        assertEquals(2000, banner().millis(), "a card: doors would stay long enough for the item to reach its slot");
        settings.set(CollectionLog.BANNER_LOOK, "door");
        later(7000);
        game.ticks(20);
        chat("RARE DROP! Scythe Blade");
        assertEquals(4500, banner().millis());
        settings.set(CollectionLog.SECONDS, 6.0);
        later(7000);
        game.ticks(20);
        settings.set(CollectionLog.BANNER_LOOK, "slot");
        chat("RARE DROP! Revenant Catalyst");
        assertNotNull(banner().row());
        later(7000);
        game.ticks(20);
        settings.set(CollectionLog.BANNER_LOOK, "card");
        chat("RARE DROP! Beheaded Horror");
        assertTrue(banner().content("card").toString().contains("land:"), "also the card ends with the item in its slot");
    }

    @Test
    void partyAndDoorShowTheItemItsNameAndWhereItCameFrom() {
        settings.set(CollectionLog.BANNER_LOOK, "door");
        chat("RARE DROP! Undead Catalyst");
        var door = (Element.Reveal) banner().content("door");
        assertEquals(Element.Reveal.Scene.DOOR, door.scene());
        assertEquals("Undead Catalyst", door.title());
        assertEquals("UNDEAD_CATALYST", door.itemId());
        assertTrue(door.line().startsWith("Revenant Horror 1/"), door.line());
        assertEquals(6000, door.millis(), "it shuts before the banner goes");
        assertEquals("UNDEAD_CATALYST", door.slots().get(door.at()).itemId(), "it flies into its own slot at the end");
        assertEquals(Element.Reveal.Scene.PARTY, ((Element.Reveal) banner().content("party")).scene());
        // One that came with another look still shows, as a card when it has no row.
        assertFalse(banner().content("slot") instanceof Element.Reveal);
    }

    @Test
    void aDropInAFightWaitsForItsEndAlsoOverAWarp() {
        fight("Slay the boss!");
        chat("RARE DROP! Undead Catalyst");
        game.ticks(40);
        assertTrue(values.get(CollectionBanner.VIEW).isEmpty(), "not during the fight");
        fight("Boss slain!");
        game.ticks(20);
        assertEquals("Undead Catalyst", banner().item());
        later(7000);
        game.ticks(20);
        assertTrue(values.get(CollectionBanner.VIEW).isEmpty());

        fight("Slay the boss!");
        chat("RARE DROP! Revenant Catalyst");
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        fight("Purse: 1");
        game.ticks(CollectionLog.SETTLE_TICKS + 20);
        assertEquals("Revenant Catalyst", banner().item());
        later(7000);
        game.ticks(20);
        game.warp("mini3", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(CollectionLog.SETTLE_TICKS + 20);
        assertTrue(values.get(CollectionBanner.VIEW).isEmpty(), "said once");

        chat("RARE DROP! Beheaded Horror");
        game.warp("mini4", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(CollectionLog.SETTLE_TICKS + 20);
        assertEquals("Beheaded Horror", banner().item(), "the warp left no time to read it");
    }

    /** The sidebar of a slayer quest. */
    private void fight(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"), GameText.of("Revenant Horror IV"),
                GameText.of(line))));
        game.ticks(2);
    }

    @Test
    void savedBookRoundTrips() {
        var book = new CollectionBook();
        book.addKill("f7");
        book.record("f7/NECRON_HANDLE", 1, 1000, 1);
        book.discover("Odd Thing", 2, 2000, "hub");
        var copy = CollectionBook.load(book.save()).orElseThrow();
        assertEquals(1, copy.kills("f7"));
        assertEquals(1, copy.slot("f7/NECRON_HANDLE").orElseThrow().count());
        assertEquals(2, copy.discovered().values().iterator().next().count());
        assertTrue(CollectionBook.load("{broken").isEmpty());
        assertEquals(Optional.of(1000L), Optional.of(new CollectionCatalog.Item("X", "X", OptionalDouble.of(0.1), List.of()).oneIn().orElseThrow()));
    }

    @Test
    void aDamagedPinDoesNotCostTheLog() {
        var book = new CollectionBook();
        book.record("f7/NECRON_HANDLE", 1, 1000, 1);
        book.pin("f7/NECRON_HANDLE");
        String saved = book.save();
        for (String pins : new String[] {"[null, {}, \"f7/NECRON_HANDLE\"]", "\"f7/NECRON_HANDLE\"", "null"}) {
            String damaged = saved.replace("[\"f7/NECRON_HANDLE\"]", pins);
            assertFalse(damaged.equals(saved));
            var copy = CollectionBook.load(damaged).orElseThrow();
            assertEquals(1, copy.filled());
            assertEquals(pins.startsWith("[") ? 1 : 0, copy.pins().size());
        }
    }

    @Test
    void namesMatchAcrossTheirSpellings() {
        var catalog = CollectionCatalog.bundled();
        assertFalse(catalog.find("Enchanted Book (Smite VI)", "").isEmpty());
        // The names the game shows, not the ids.
        for (String book : new String[] {"Looting VII", "Woodsplitter VI", "Pyroclasm VI", "Duplex I", "Counter-Strike V"}) {
            assertFalse(catalog.find(book, "").isEmpty(), book);
        }
        assertFalse(catalog.find("◆ Pestilence Rune I", "").isEmpty());
        assertFalse(catalog.find("Pestilence Rune I", "").isEmpty());
        assertFalse(catalog.find("[Lvl 1] Ender Dragon", "").isEmpty());
        assertFalse(catalog.find("Rat", "").isEmpty());
    }

    @Test
    void patternsMatchTheirExamples() {
        for (var pattern : CollectionPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        assertEquals(Optional.of("M2"), CollectionPatterns.runPage("Master Catacombs - Floor II"));
        assertEquals(Optional.of("F5"), CollectionPatterns.runPage("Catacombs - Floor V"));
        assertEquals(Optional.of("K5"), CollectionPatterns.runPage("Kuudra - Infernal"));
        assertTrue(CollectionPatterns.rewardChest("Bedrock Chest"));
        assertFalse(CollectionPatterns.rewardChest("Ender Chest"));
    }

    @Test
    void commandReadsSearchesAndEdits() {
        assertEquals("necron", CollectionCommand.run("necron").search());
        assertEquals("", CollectionCommand.run("").search());
        var kc = CollectionCommand.run("kc revenant 1,532");
        assertEquals(Map.of("action", "kc", "source", "revenant", "value", 1532L), kc.edit());
        assertNull(kc.search());
        assertNull(CollectionCommand.run("kc revenant lots").edit());
        assertEquals(Map.of("action", "remove", "item", "Warden Heart"), CollectionCommand.run("remove Warden Heart").edit());
        assertNull(CollectionCommand.run("add").edit());
        assertEquals("f7", CollectionCommand.run("kc necron 40").edit().get("source"));
        assertEquals("revenant", CollectionCommand.run("kc Revenant Horror 40").edit().get("source"));
        for (String wrong : List.of("kc", "kc nobody 5", "kc floor 5", "kc 5", "add", "add Nothing Like This",
                "remove", "remove Nothing Like This")) {
            var answer = CollectionCommand.run(wrong);
            assertNull(answer.edit(), wrong);
            assertNull(answer.search(), wrong);
            assertTrue(answer.message().length() > 10, wrong);
        }
    }

    /** Saved logs name a book as the drop tables do, the game names the arriving item its own way. */
    @Test
    void aSavedBookSlotJoinsTheBookThatArrives() {
        var saved = new CollectionBook();
        saved.record("revenant/SMITE;6", 3, 500, 40);
        profile("Banana", 2);
        game.services().trackers().tracker(Id.of("collection_log")).setLabel("log", saved.save());
        profile("Apple", 1);
        profile("Banana", 2);
        assertEquals(3, item("revenant", "Smite VI").count());
        chat("RARE DROP! Enchanted Book");
        later(400);
        post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_SMITE_6", "Enchanted Book", 1));
        assertEquals(4, item("revenant", "Smite VI").count());
        assertTrue(slots.isEmpty(), "not a new slot: " + slots);
        assertEquals(1, logged.size());
    }

    @Test
    void aBookIsLoggedOnceWhicheverFeatureTellsFirst() {
        fire("drop.rare", Map.of("item", "Enchanted Book (Smite VI)", "count", 1));
        fire("slayer.drop", Map.of("item", "Enchanted Book", "count", 1));
        later(4000);
        game.ticks(20);
        assertEquals(1, logged.size(), logged.toString());
        fire("slayer.drop", Map.of("item", "Enchanted Book", "count", 1));
        post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_SMITE_6", "Enchanted Book", 1));
        fire("drop.rare", Map.of("item", "Enchanted Book (Smite VI)", "count", 1));
        assertEquals(2, item("revenant", "Smite VI").count());
    }

    @Test
    void twoDifferentBooksFromOneChestAreTwoDrops() {
        game.accept(new Facts.MenuOpened(4, GameText.of("Bedrock Chest"), 54));
        game.accept(new Facts.MenuClosed(4));
        post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_ULTIMATE_ONE_FOR_ALL_1", "Enchanted Book", 1));
        post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_THUNDERLORD_7", "Enchanted Book", 1));
        assertEquals(List.of("One For All I", "Thunderlord VII"), slots.stream().map(s -> s.get("item")).toList());
    }

    /** A kill builds only its own source again and saves only the kill counts anew: nothing may differ from the whole. */
    @Test
    void whatIsBuiltInPartsIsTheSameAsTheWhole() {
        var catalog = CollectionCatalog.bundled();
        var book = new CollectionBook();
        var view = CollectionView.of(catalog, book, name -> "");
        var random = new java.util.Random(7);
        var sources = catalog.tabs().stream().flatMap(t -> t.sources().stream()).toList();
        for (int step = 0; step < 600; step++) {
            var source = sources.get(random.nextInt(sources.size()));
            var slot = catalog.slots(source).get(random.nextInt(catalog.slots(source).size()));
            // From the middle on the item list is known.
            java.util.function.Function<String, String> ids = step < 300 ? name -> "" : name -> "ID_" + name;
            switch (random.nextInt(5)) {
                case 0 -> {
                    book.discover("Odd \"thing\" ◆ <" + random.nextInt(9) + ">\\", 1, step, "hub");
                    view = view.withDiscovered(catalog, book, ids);
                }
                case 1 -> {
                    book.record(slot.key(), 2, step, book.kills(source.id()));
                    view = view.with(catalog, book, ids, source, true);
                }
                case 2 -> {
                    book.clear(slot.key());
                    view = view.with(catalog, book, ids, source, true);
                }
                default -> {
                    book.addKill(source.id());
                    view = view.with(catalog, book, ids, source, false);
                }
            }
            String saved = book.save();
            assertEquals(com.google.gson.JsonParser.parseString(saved).toString(), saved);
            assertEquals(saved, CollectionBook.load(saved).orElseThrow().save());
            assertEquals(CollectionView.of(catalog, book, ids), view, "step " + step);
        }
    }

    private long kills(String source) {
        return values.get(CollectionView.VIEW).orElseThrow().tabs().stream().flatMap(t -> t.sources().stream())
                .filter(s -> s.id().equals(source)).findFirst().orElseThrow().kc();
    }

    /** Marc's live lines of 2026-12-30: the shard had no slot and stayed under Discovered. */
    @Test
    void aShardOfASlayerBossFillsItsSlot() {
        fire("slayer.boss_slain", Map.of("boss", "Revenant Horror V", "seconds", 30));
        chat("VERY RARE DROP! (3x Revenant Shard) (+146\uE01A Magic Find)");
        assertEquals(3, item("revenant", "Revenant Shard").count());
        assertEquals(1, item("revenant", "Revenant Shard").firstKc());
        try (var boss = values.publish(CollectionLog.SLAYER)) {
            boss.set("Sven Packmaster V");
            chat("CRAZY RARE DROP! (Paragon Shard) (+146\uE01A Magic Find)");
        }
        assertEquals(1, item("sven", "Paragon Shard").count());
        assertEquals(0, item("revenant", "Paragon Shard").count());
    }

    /** Order and gap of the recording of 2026-12-30: the drop first, the end of the quest five ticks later. */
    @Test
    void aSlayerDropBelongsToTheBossItCameFrom() {
        fight("Slay the boss!");
        chat("VERY RARE DROP! (3x Revenant Shard) (+146\uE01A Magic Find)");
        fire("slayer.boss_slain", Map.of("boss", "Revenant Horror V", "seconds", 30));
        assertEquals(1, kills("revenant"));
        assertEquals(1, item("revenant", "Revenant Shard").firstKc(), "the first boss, not before it");
        later(400);
        chat("RARE DROP! Undead Catalyst"); // the sidebar still says fight, but this boss is counted
        assertEquals(1, item("revenant", "Undead Catalyst").firstKc());
    }

    @Test
    void aLowerCountTakesItsDropsWithIt() {
        var book = new CollectionBook();
        book.setKills("water", 3000);
        book.record("water/A", 1, 500, 100);
        book.record("water/A", 1, 600, 2900);
        book.setKills("water", 800);
        assertEquals(100, book.slot("water/A").orElseThrow().firstKc());
        assertEquals(800, book.slot("water/A").orElseThrow().lastKc());
        book.correctKills("water", 700);
        assertEquals(0, book.slot("water/A").orElseThrow().firstKc());
        assertEquals(700, book.slot("water/A").orElseThrow().lastKc());
        assertEquals(book.save(), CollectionBook.load(book.save()).orElseThrow().save());
    }

    @Test
    void whatAnOlderVersionFiledWrongIsPutRight() {
        var saved = new CollectionBook();
        saved.record("revenant/UNDEAD_CATALYST", 3, 500, 0);
        saved.discover("Revenant Shard", 9, 600, "hub");
        saved.discover("Paragon Shard", 1, 600, "hub"); // of which boss is not known
        for (String water : List.of("water", "lava", "winter", "sharks", "bayou", "galatea")) saved.setKills(water, 7);
        saved.setKills("spooky", 900);
        profile("Banana", 2);
        var trackers = game.services().trackers();
        var log = trackers.tracker(Id.of("collection_log"));
        log.setLabel("log", saved.save());
        log.setLabel("kills", "");
        trackers.tracker(Id.of("slayer")).add("bosses_revenant_5", 121);
        trackers.tracker(Id.of("sea_creature_species")).add("species.squid", 5);
        trackers.tracker(Id.of("sea_creature_species")).add("species.magma_slug", 2);
        profile("Apple", 1);
        profile("Banana", 2);
        var shard = item("revenant", "Revenant Shard");
        assertEquals(9, shard.count());
        assertEquals(600, shard.firstMs());
        var found = values.get(CollectionView.VIEW).orElseThrow().tabs().getLast();
        assertEquals("Discovered", found.name());
        assertEquals(1, found.size(), "only what several bosses drop is left there");
        assertEquals(121, kills("revenant"));
        assertEquals(121, shard.lastKc(), "the count since the last one starts now");
        assertEquals(5, kills("water"));
        assertEquals(2, kills("lava"));
        assertEquals(0, kills("winter"));
        assertEquals(900, kills("spooky"), "set by the player");
        // Once: a number the player lowers afterwards stays.
        fire(CollectionLog.EDIT.value(), Map.of("action", "kc", "source", "revenant", "value", 50));
        profile("Apple", 1);
        profile("Banana", 2);
        assertEquals(50, kills("revenant"));
        assertEquals(9, item("revenant", "Revenant Shard").count());
    }

    @Test
    void aCatchCountsOnlyInItsOwnWater() {
        fire("fishing.species_caught", Map.of("species", "squid", "count", 1));
        assertEquals(1, kills("water"));
        assertEquals(0, kills("lava"));
        assertEquals(0, kills("winter"));
    }

    @Test
    void giftsAndDragonLootFillTheirSlotsWithoutTheCommonRest() {
        fire("foraging.tree_gift", Map.of("type", "fig", "bonus", "Hummingbird Shard, Fig Log"));
        assertEquals(1, item("tree_gifts", "Hummingbird Shard").count());
        fire("gifts.reward", Map.of("item", "KRAMPUS_HELMET", "amount", 1L));
        fire("gifts.reward", Map.of("item", "ENCHANTED_POTATO", "amount", 3L));
        assertEquals(1, item("gifts", "Krampus Helmet").count());
        fire("dragon.loot", Map.of("item", "Dragon Claw", "id", "DRAGON_CLAW", "count", 1L));
        assertEquals(1, item("dragons", "Dragon Claw").count());
        assertNotEquals("Discovered", values.get(CollectionView.VIEW).orElseThrow().tabs().getLast().name());
    }
}
