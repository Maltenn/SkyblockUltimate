package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.*;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.items.AuctionSearch.*;
import static org.junit.jupiter.api.Assertions.*;

class AuctionSearchTest {
    @TempDir Path folder;
    private final Map<String, CompletionSource> commands = new HashMap<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private int container;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(CommandCompletions.class, (command, source) -> {
            commands.put(command, source);
            return () -> commands.remove(command);
        });
        settings = game.kernel().settings();
        game.prices().name("H", "Hyperion").lowestBin("H", 1200);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.ah_search_done"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(++container, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(container, List.of()));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(container));
    }

    private Optional<Hint> sign(String text) {
        return hint(List.of(text, "^^^^", "Enter query", ""), 0);
    }

    private Optional<Hint> hint(List<String> lines, int index) {
        return game.services().textInputs().hint(new Input(Kind.SIGN, lines.get(index), lines, index));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(140, 60);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void onlyAuctionSearchSigns() {
        settings.set(RECENT, "Bow;Hyperion");
        assertTrue(sign("").isEmpty());
        open("Auctions Browser");
        now = now.plusSeconds(20);
        assertEquals("Bow", sign("").orElseThrow().replacement().orElseThrow());
        close();
        assertEquals("Bow", sign("").orElseThrow().replacement().orElseThrow());
        assertEquals("Hyperion", sign("#2").orElseThrow().replacement().orElseThrow());
        assertTrue(hint(List.of("", "^^", "Enter amount", ""), 0).isEmpty());
        assertTrue(game.services().textInputs().hint(new Input(Kind.CHAT, "#2", List.of(), -1)).isEmpty());
        assertTrue(sign("hyperion").orElseThrow().replacement().isEmpty());
        assertTrue(sign("hyperion").orElseThrow().label().contains("lowest BIN"));
        // Typing slowly keeps the help. A sign that opens later is another sign.
        now = now.plusSeconds(40);
        assertTrue(sign("hyperion").isPresent());
        open("Auctions Browser");
        close();
        now = now.plusSeconds(4);
        assertTrue(sign("hyperion").isEmpty());
        open("Auctions Browser");
        close();
        open("Chest");
        close();
        assertTrue(sign("").isEmpty());
    }

    @Test
    void resultPublishesOnce() {
        open("Auctions: \"hyperion\"");
        assertEquals("hyperion", settings.get(RECENT));
        var values = game.session().values();
        assertEquals(Optional.of("hyperion"), values.get(ValueKey.of("items.ah_search_last", String.class)));
        assertEquals(Optional.of(1L), values.get(ValueKey.of("items.ah_search_count", Long.class)));
        assertEquals(List.of(Map.of("source", "title", "query", "hyperion", "item_id", "H",
                "lowest_bin", 1200.0)), events);
        close();
        settings.set(HISTORY, 0L);
        open("Auctions: \"Bow\"");
        assertEquals("hyperion", settings.get(RECENT));
        assertEquals(1, events.size());
    }

    @Test
    void theCountSurvivesAWarp() {
        open("Auctions: \"hyperion\"");
        close();
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(Optional.of(1L), game.session().values().get(ValueKey.of("items.ah_search_count", Long.class)));
    }

    @Test
    void truncatedRequiresFreshMatchingDraft() {
        open("Auctions: \"aspect of");
        assertEquals("", settings.get(RECENT));
        close();
        sign("Aspect of End");
        now = now.plusSeconds(9);
        open("Auctions: \"aspect of");
        assertEquals("Aspect of End", settings.get(RECENT));
        assertEquals("sign", events.getFirst().get("source"));
        close();
        sign("Hyperion");
        now = now.plusSeconds(11);
        open("Auctions: \"Hyp");
        assertEquals(1, events.size());
    }

    @Test
    void continuationAndShortening() {
        settings.set(SAVED, "Aspect of the End;Aspect of the Void");
        open("Auctions Browser");
        close();
        assertTrue(sign("#1").orElseThrow().label().endsWith("shortened"));
        var first = hint(List.of("#2", "", "^^^", "Search"), 0).orElseThrow();
        assertTrue(first.label().endsWith("continues on line 2"));
        assertEquals("Aspect of the", first.replacement().orElseThrow());
        var lines = List.of("Aspect of the", "", "^^^", "Search");
        hint(lines, 0);
        assertEquals("Void", hint(lines, 1).orElseThrow().replacement().orElseThrow());
        assertEquals("Bow ✪✪", sign("Bow 2*").orElseThrow().replacement().orElseThrow());
    }

    @Test
    void learnedNamesAndLiveSettings() {
        open("Auctions Browser");
        game.accept(new Facts.MenuContents(container, List.of(
                new SlotItem(12, "paper", "H", 1, GameText.of("Hyperion"), List.of()))));
        close();
        assertEquals("Hyperion", sign("hyp").orElseThrow().replacement().orElseThrow());
        settings.set(NAMES, false);
        assertTrue(sign("hyp").isEmpty());
        settings.set(SAVED, "Hyperion");
        assertTrue(sign("hyp").orElseThrow().label().contains("saved"));
        settings.set(PRICES, false);
        assertTrue(sign("Hyperion").isEmpty());
        settings.set(SIGN, false);
        assertTrue(sign("#1").isEmpty());
    }

    @Test
    void namesAreLearnedAgainAfterSwitchingBack() {
        var page = new Facts.MenuContents(1, List.of(
                new SlotItem(12, "paper", "H", 1, GameText.of("Hyperion"), List.of())));
        game.accept(new Facts.MenuOpened(1, GameText.of("Auctions Browser"), 54));
        game.accept(page);
        settings.set(NAMES, false);
        assertTrue(sign("hyp").isEmpty());
        settings.set(NAMES, true);
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(1, GameText.of("Auctions Browser"), 54));
        game.accept(page);
        assertEquals("Hyperion", sign("hyp").orElseThrow().replacement().orElseThrow());
    }

    @Test
    void panelCommandsAndDisable() {
        open("Auctions Browser");
        assertFalse(panel().contains("Hyperion"), "off by default: the auction deals have this side");
        close();
        settings.set(PANEL, true);
        settings.set(SAVED, "Hyperion;Aspect of the End");
        open("Auctions Browser");
        String card = panel();
        assertTrue(card.contains("#1 Hyperion"), card);
        assertTrue(card.contains(Format.coins(1200)), card);
        var zero = new CompletionQuery("ahs", 0, "asp", List.of());
        var one = new CompletionQuery("ahs", 1, "o", List.of("ASPECT"));
        assertEquals("Aspect of the End", commands.get("ahs").candidates(zero).getLast().text());
        assertEquals(List.of(new Completion("of the End", Optional.of("Saved"), 3, false)),
                commands.get("ahs").candidates(one));
        assertTrue(commands.containsKey("auctionsearch"));
        close();
        open("Bazaar");
        assertFalse(panel().contains("Searches"));
        close();
        open("Auctions Browser");
        settings.set(Setting.toggle("items.ah_search.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(panel().contains("Searches"));
        assertTrue(sign("").isEmpty());
        assertFalse(commands.containsKey("ahs"));
        assertFalse(commands.containsKey("auctionsearch"));
    }

    private List<Choice> choices(String... lines) {
        return game.services().textInputs().choices(new Input(Kind.SIGN, lines[0], List.of(lines), 0));
    }

    private static List<String> labels(List<Choice> choices) {
        return choices.stream().map(Choice::label).toList();
    }

    @Test
    void rowsToClickFillTheWholeSign() {
        game.prices().name("AOTE", "Aspect of the End").name("AOTD", "Aspect of the Dragons").lowestBin("AOTD", 2e6)
                .name("BOW", "Bow of the Aspects");
        settings.set(SAVED, "Aspect of the Dragons");
        settings.set(RECENT, "Hyperion");
        open("Auctions Browser");
        assertEquals(List.of("Aspect of the Dragons", "Hyperion"), labels(choices("", "^^^^", "Enter query", "")));
        close();
        var rows = choices("dra asp", "", "^^^^", "Enter query");
        assertEquals(List.of("Aspect of the Dragons"), labels(rows));
        assertEquals("2M", rows.getFirst().detail());
        assertEquals(List.of("Aspect of the", "Dragons"), rows.getFirst().lines());
        assertTrue(choices("Aspect of the", "Dragons", "^^^^", "Enter query").isEmpty());
        assertEquals(List.of("Aspect of the Dragons", "Aspect of the End", "Bow of the Aspects"),
                labels(choices("asp", "", "^^^^", "Enter query")));
        assertEquals(List.of(1), choices("asp", "^^^^", "", "Enter query").stream().map(c -> c.lines().size()).distinct().toList());
        assertTrue(choices("asp", "^^^^", "Enter price", "").isEmpty());
        settings.set(CHOICES, false);
        assertTrue(choices("asp", "", "^^^^", "Enter query").isEmpty());
    }

    @Test
    void closerSearchesForStarsAndPetLevels() {
        open("Auctions Browser");
        close();
        assertEquals(List.of("[Lvl 100] Bee", "[Lvl 1] Bee"), labels(choices("bee", "", "^^^^", "Enter query")));
        assertEquals(List.of("[Lvl 100] T-Rex"), labels(choices("t-re", "", "^^^^", "Enter query")));
        assertEquals("[Lvl 100] Iron Golem", labels(choices("golem", "", "^^^^", "Enter query")).getFirst());
        assertEquals("[Lvl 100] Hedgehog", labels(choices("hedgehog", "", "^^^^", "Enter query")).getFirst());
        assertEquals(List.of("[Lvl 200]", "Golden Dragon"),
                choices("golden dr", "", "^^^^", "Enter query").getFirst().lines());
        var stars = new ItemUpgrades() {
            public List<List<UpgradeCost>> starCosts(String id) {
                return java.util.Collections.nCopies(id.equals("H") ? 5 : 10, List.<UpgradeCost>of());
            }
            public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            public Optional<String> previousTier(String id) { return Optional.empty(); }
        };
        game.prices().name("CRIMSON", "Crimson Boots");
        assertEquals(List.of("Hyperion ✪✪✪✪✪", "Hyperion ✪✪✪✪✪➎"), SearchRefine.of("hyperion", game.prices(), stars));
        assertEquals(List.of("Crimson Boots ✪✪✪✪✪"), SearchRefine.of("Crimson Boots", game.prices(), stars));
    }

    @Test
    void theBazaarSignKnowsItsProductsAndRemembers() {
        game.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 5, 4).name("WHEAT_HOE", "Wheat Hoe");
        open("Bazaar ➜ Farming");
        close();
        assertTrue(choices("", "^^^^", "", "Enter query").isEmpty());
        var rows = choices("whe", "^^^^", "", "Enter query");
        assertEquals(List.of("Wheat"), labels(rows));
        assertEquals("5", rows.getFirst().detail());
        assertEquals("Enter: Wheat · buy 5", hint(List.of("whe", "^^^^", "", "Enter query"), 0).orElseThrow().label());
        hint(List.of("Wheat", "^^^^", "", "Enter query"), 0);
        open("Bazaar ➜ \"Wheat\"");
        assertEquals("Wheat", settings.get(RECENT_BAZAAR));
        assertEquals("", settings.get(RECENT));
        assertTrue(events.isEmpty());
        close();
        assertEquals(List.of("Wheat"), labels(choices("", "^^^^", "", "Enter query")));
        settings.set(BAZAAR, false);
        open("Bazaar ➜ Farming");
        close();
        assertTrue(choices("whe", "^^^^", "", "Enter query").isEmpty());
    }

    @Test
    void theMuseumSignHasItsOwnSearches() {
        settings.set(RECENT, "Bow");
        settings.set(RECENT_MUSEUM, "Hyperion");
        open("Your Museum");
        close();
        assertEquals(List.of("Hyperion"), labels(choices("", "^^^^", "", "Enter query")));
        assertEquals("Hyperion", sign("").orElseThrow().replacement().orElseThrow());
    }

    @Test
    void theAuctionSignLeavesOutWhatHypixelNeverAuctions() {
        var names = new io.github.maltenn.skyblockultimate.testkit.FixedPrices().name("AMBER_CRYSTAL", "Amber Crystal")
                .name("ENCHANTED_BOOK", "Enchanted Book").name("CRYSTAL_HELMET", "Crystal Helmet");
        var list = MenuFocusRulesTest.list();
        assertEquals(List.of("Crystal Helmet", "Enchanted Book"), SearchNames.of(SearchPlace.AUCTION, names, list).all());
    }

    @Test
    void goingBackToTheResultsIsNotANewSearch() {
        open("Auctions Browser");
        close();
        open("Auctions: \"hyperion\"");
        open("BIN Auction View");
        open("Auctions: \"hyperion\"");
        assertEquals(1, events.size(), "back from an auction");
        assertEquals(Optional.of(1L), game.session().values().get(ValueKey.of("items.ah_search_count", Long.class)));
        close();
        sign("bow");
        open("Auctions: \"bow\"");
        assertEquals(2, events.size());
        close();
        sign("bow");
        open("Auctions: \"bow\"");
        assertEquals(3, events.size(), "searched again from the sign");
    }

    @Test
    void theHistoryHoldsEachSearchOnceAndDropsTheOldest() {
        settings.set(HISTORY, 2L);
        for (String term : List.of("ligma", "aaa", "LIGMA")) {
            open("Auctions: \"" + term + "\"");
            close();
        }
        assertEquals("LIGMA; aaa", settings.get(RECENT));
        open("Auctions: \"bow\"");
        assertEquals("bow; LIGMA", settings.get(RECENT));
        // Hypixel puts the quotes of an exact search inside its own.
        open("Auctions: \"\"sugoma\"\"");
        assertEquals("sugoma; bow", settings.get(RECENT));
    }

    @Test
    void theHistoryIsThereAfterAWarp() {
        open("Auctions: \"hyperion\"");
        close();
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(sign("").isEmpty(), "a sign without an auction menu before it");
        open("Auctions Browser");
        close();
        assertEquals("hyperion", sign("").orElseThrow().replacement().orElseThrow());
    }

    @Test
    void anUnknownTermOffersNothing() {
        open("Auctions Browser");
        close();
        assertTrue(sign("").isEmpty(), "no search yet");
        assertTrue(choices("", "^^^^", "Enter query", "").isEmpty());
        assertTrue(sign("#1").isEmpty());
        assertTrue(sign("zzz").isEmpty());
        assertTrue(choices("zzz", "^^^^", "Enter query", "").isEmpty());
        assertTrue(hint(List.of("zzz", "^^^^", "Enter query", ""), 3).isEmpty(), "not the query line");
    }

    @Test
    void namesAreFoundByWordsInAnyOrder() {
        var names = SearchNames.of(SearchPlace.AUCTION, new io.github.maltenn.skyblockultimate.testkit.FixedPrices()
                .name("AOTE", "Aspect of the End").name("AOTD", "Aspect of the Dragons").name("BOW", "Bow of the Aspects")
                .name("H", "Hyperion").name("H2", "Hyperion"), MenuFocusRulesTest.list());
        assertEquals(List.of("Aspect of the End"), names.find("end asp", List.of(), 5));
        assertEquals(List.of("Hyperion"), names.find("HYP", List.of("Hyperion"), 5), "one row for one name");
        assertEquals(List.of("Aspect of the End", "Aspect of the Dragons"), names.find("aspect", List.of(), 2),
                "names that start with it first, then the shorter ones");
        assertEquals(List.of("Aspect of the Dragons"), names.find("ragons", List.of(), 5));
        assertEquals(List.of(), names.find("aspect bow hyperion", List.of(), 5));
    }
}
