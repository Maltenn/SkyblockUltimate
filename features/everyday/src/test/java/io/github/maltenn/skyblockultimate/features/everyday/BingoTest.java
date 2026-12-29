package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BingoTest {
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    private static final String SECOND = "00000000-0000-0000-0000-000000000002";
    private static final Instant START = Instant.parse("2026-12-05T12:00:00Z");

    private ReplayHarness game;
    private Instant now = START;
    private final List<Map<String, Object>> finished = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().value().equals("everyday.bingo")).toList()))
                .toArray(ModuleDescriptor[]::new));
        game.services().triggers().listen(Bingo.GOAL, finished::add);
        warp("hub", FIRST);
        sidebar("Ⓑ Bingo");
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void warp(String mode, String id) {
        game.warp("mini1", mode, "Apple", id);
    }

    private void sidebar(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line))));
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem goal(int slot, String name, String text, boolean done) {
        return item(slot, name, "Personal Goal", "", text, "", "Reward", "1 Bingo Point", "",
                done ? "GOAL REACHED" : "You have not reached this", done ? "" : "goal!");
    }

    private static SlotItem community(String top) {
        return item(2, "Goblin Slayer", "Community Goal", "", "Kill 2M Goblins.", "", "Progress to Goblin Slayer V: 45.2%",
                "-------------------- 1.1M/2M", "", "Contribution Rewards", "Top 1% - 5 Bingo Points",
                "Top 5% - 4 Bingo Points", "", "Your contribution", top);
    }

    /** Row 1: a community goal, two personal ones. Row 2 starts with two more. */
    private static List<SlotItem> card(String top, boolean minerDone) {
        return List.of(community(top),
                goal(3, "Miner", "Obtain level 5 in the Mining Skill.", minerDone),
                item(4, "Bone Collector", "Personal Goal", "", "Reach 60,000 Bone", "Collection.", "", "Reward", "1 Bingo Point"),
                goal(11, "Healthy", "Reach 500 Health.", true),
                item(12, "Someone New", "Personal Goal", "", "Secret. The next hint will unlock in 3h 12m 5s", "", "Reward"),
                item(7, "Row #1", "Bonus Reward", "5 Bingo Points", "", "INCOMPLETE"),
                item(10, "Row #2", "Bonus Reward", "5 Bingo Points", "", "INCOMPLETE"),
                item(46, "Diagonal", "Bonus Reward", "10 Bingo Points", "", "COMPLETE"),
                item(49, "Close"));
    }

    private void open(List<SlotItem> items) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Bingo Card"), 54));
        game.accept(new Facts.MenuContents(1, items));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private Values values() {
        return game.session().values();
    }

    private Optional<BingoCard> hud() {
        return values().get(Bingo.CARD);
    }

    private List<String> goals() {
        return hud().orElseThrow().open().stream().map(BingoCard.Open::text).toList();
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu());
    }

    private String tip(int slot) {
        return game.services().tooltips().menuLines(menu(), menu().item(slot).orElseThrow()).stream()
                .map(l -> l.line().text()).collect(Collectors.joining("\n"));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, layout).height() == 0) return "";
        var canvas = new TextCanvas(200, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private List<Runnable> buttons() {
        panel();
        var actions = new LinkedHashSet<Runnable>();
        IntStream.range(0, 200).mapToObj(y -> game.services().menuPanels().partAt(20, y))
                .flatMap(Optional::stream).flatMap(p -> p.local().stream()).forEach(actions::add);
        return List.copyOf(actions);
    }

    @Test void listsOpenGoalsFromTheMenu() {
        assertEquals(BingoCard.UNREAD, hud().orElseThrow());
        open(card("  Top 5%", false));
        assertEquals(1L, values().get(Bingo.DONE).orElseThrow());
        assertEquals(3L, values().get(Bingo.LEFT).orElseThrow());
        assertEquals(Set.of("Obtain level 5 in the Mining Skill", "Reach 60,000 Bone Collection", "Someone New (secret)"),
                Set.copyOf(goals()));
        assertEquals("Someone New (secret)", goals().getLast());
        assertEquals(193, hud().orElseThrow().hintMinutes());
        assertEquals("", hud().orElseThrow().bonus(), "rows with goals we did not read are no advice");
        now = now.plusSeconds(3600);
        game.ticks(20);
        assertEquals(133, hud().orElseThrow().hintMinutes());
    }

    /** All 25 goals: community ones from top left to bottom right, every personal one done but these slots. */
    private static List<SlotItem> whole(String tier, Integer... open) {
        var items = new ArrayList<SlotItem>();
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 5; column++) {
                int slot = row * 9 + column + 2;
                items.add(row == column ? item(slot, "Shared " + row, "Community Goal", "", "Kill Goblins.", "",
                        tier.isEmpty() ? "Another wording" : "Progress to Shared " + row + " " + tier + ": 5%")
                        : goal(slot, "Goal " + slot, "Do it.", !List.of(open).contains(slot)));
            }
            items.add(line(row * 9 + 1, "Row #" + (row + 1), 5));
            items.add(line(row * 9 + 7, "Row #" + (row + 1), 5));
            items.add(line(47 + row, "Column #" + (row + 1), 5));
        }
        items.add(line(46, "Diagonal", 10));
        return items;
    }

    private static SlotItem line(int slot, String name, int points) {
        return item(slot, name, "Complete all of the goals", "", "Bonus Reward", points + " Bingo Points", "", "INCOMPLETE");
    }

    private static String nearest(List<SlotItem> items, java.util.function.Function<List<SlotItem>, Menu> menu) {
        return BingoSheet.read(menu.apply(items), 0).nearest().map(n -> n.line().label() + " · " + Bingo.bonus(n)).orElse("");
    }

    private Menu shown(List<SlotItem> items) {
        close();
        open(items);
        return menu();
    }

    @Test void nearestBonusCountsTheCommunityGoalToo() {
        // Two each in rows 1 and 3, columns 2 and 4. Slot 38: bottom left, on row 5, column 1 and the diagonal.
        assertEquals("Row 1 · 2 goals left, +5", nearest(whole("V", 3, 5, 21, 23), this::shown));
        assertEquals("Diagonal · 1 goal left, +10", nearest(whole("V", 38), this::shown));
        assertEquals("Row 1 · 1 goal + community, +5", nearest(whole("I", 3), this::shown));
        assertEquals("Diagonal · 1 goal + community, +10", nearest(whole("I", 38), this::shown), "the middle one is on it");
    }

    @Test void aCardWeReadWronglyGivesNoBonus() {
        assertEquals("", nearest(whole("", 3), this::shown), "unknown state of the community goal");
        var moved = new ArrayList<>(whole("V", 3));
        moved.removeIf(i -> i.slot() == 1 || i.slot() == 7 || i.slot() >= 45);
        moved.add(line(19, "Row #1", 5));
        moved.add(line(51, "Column #2", 5));
        assertEquals("", nearest(moved, this::shown), "a pane that is not beside its line");
        var twice = new ArrayList<>(whole("V", 3));
        twice.removeIf(i -> i.slot() == 1 || i.slot() == 7 || i.slot() >= 45);
        twice.add(item(1, "Row #1", "5 Bingo Points", "20 Bingo Points", "INCOMPLETE"));
        assertEquals("Row 1 · 1 goal left", nearest(twice, this::shown), "two amounts are no amount");
        var words = new ArrayList<>(whole("V", 3));
        words.removeIf(i -> i.slot() % 9 == 1 || i.slot() % 9 == 7 || i.slot() >= 45);
        words.add(item(1, "Row #1", "5 Bingo Points", "Not done yet"));
        assertEquals("", nearest(words, this::shown));
    }

    @Test void aHintTimeInOtherWordsIsStillASecret() {
        open(List.of(item(3, "Someone New", "Personal Goal", "", "The next hint will unlock in 5 hours", "", "Reward")));
        assertEquals(List.of("Someone New (secret)"), goals());
        assertEquals(-1, hud().orElseThrow().hintMinutes());
    }

    @Test void marksTipsAndPanel() {
        open(card("  Top 5%", false));
        assertEquals(Optional.of("✔"), mark(11).orElseThrow().corner());
        assertTrue(mark(11).orElseThrow().cornerOnly());
        assertEquals(Optional.of("5%"), mark(2).orElseThrow().text());
        assertTrue(mark(4).orElseThrow().highlight().isPresent());
        assertTrue(mark(12).isEmpty(), "no guide knows this one");
        assertTrue(tip(4).contains("tip from"), tip(4));
        assertEquals("", tip(11));
        assertEquals("", tip(49));
        String panel = panel();
        assertTrue(panel.contains("1/4"), panel);
        assertTrue(panel.contains("Top 5%"), panel);
        game.kernel().settings().set(Bingo.MARKS, false);
        game.kernel().settings().set(Bingo.TIPS, false);
        game.kernel().settings().set(Bingo.PANEL, false);
        assertTrue(mark(11).isEmpty());
        assertEquals("", tip(4));
        assertEquals("", panel());
    }

    @Test void aTierBehindACommunityGoalKeepsItsTip() {
        var shared = item(2, "Goblin Slayer V", "Community Goal", "", "Kill 2M Goblins.", "", "Contribution Rewards");
        open(List.of(shared, goal(3, "Miner", "Obtain level 5 in the Mining Skill.", false)));
        assertTrue(tip(2).contains("tip from"), tip(2));
    }

    @Test void communityPlaceAgainstTheLastLook() {
        open(card("  Top 12.5%", false));
        assertFalse(panel().contains("was"), panel());
        close();
        open(card("  Top 5%", false));
        assertTrue(panel().contains("Top 5%, was 12.5%"), panel());
        // The game paints the open menu again.
        game.accept(new Facts.MenuContents(1, card("  Top 5%", true)));
        assertTrue(panel().contains("Top 5%, was 12.5%"), panel());
        close();
        open(card("  Top 5%", true));
        assertFalse(panel().contains("was"), panel());
    }

    @Test void aGoalFinishedInChatLeavesTheCard() {
        open(card("  Top 5%", false));
        close();
        game.accept(new Facts.Chat(GameText.of("BINGO GOAL COMPLETE! Miner"), false));
        game.accept(new Facts.Chat(GameText.of("Steve: BINGO GOAL COMPLETE! Bone Collector"), false));
        assertEquals(List.of(Map.of("goal", "Miner")), finished);
        assertEquals(2L, values().get(Bingo.DONE).orElseThrow());
        assertEquals(List.of("Reach 60,000 Bone Collection", "Someone New (secret)"), goals());
    }

    @Test void pinnedGoalsComeFirstAndStay() {
        open(card("  Top 5%", false));
        var buttons = buttons();
        assertEquals(3, buttons.size());
        buttons.getLast().run();
        assertEquals("Someone New (secret)", goals().getFirst());
        assertTrue(hud().orElseThrow().open().getFirst().pinned());
        game.kernel().settings().set(Bingo.PINNED, true);
        assertEquals(List.of("Someone New (secret)"), goals());
        close();
        warp("mining_1", FIRST);
        sidebar("Ⓑ Bingo");
        assertEquals(List.of("Someone New (secret)"), goals());
        open(card("  Top 5%", false));
        buttons().getFirst().run();
        assertTrue(hud().isEmpty(), "nothing pinned, nothing to say");
    }

    @Test void progressWhereTheModKnowsIt() {
        open(card("  Top 5%", false));
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), Stream.of("Info", "Skills:", " Mining 3: 45.2%")
                .map(GameText::of).toList()));
        assertEquals("3/5", hud().orElseThrow().open().stream().filter(g -> g.text().contains("Mining"))
                .findFirst().orElseThrow().progress());
    }

    @Test void onlyOnABingoProfile() {
        sidebar("♲ Ironman");
        assertTrue(hud().isEmpty());
        open(card("  Top 5%", false));
        assertTrue(hud().isEmpty());
        assertTrue(values().get(Bingo.LEFT).isEmpty());
        assertTrue(mark(11).isEmpty());
        assertEquals("", tip(4));
        assertEquals("", panel());
        game.accept(new Facts.Chat(GameText.of("BINGO GOAL COMPLETE! Miner"), false));
        assertEquals(List.of(), finished);
    }

    @Test void otherMenusSayNothing() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Bingo Shop"), 54));
        game.accept(new Facts.MenuContents(1, card("  Top 5%", false)));
        assertEquals(BingoCard.UNREAD, hud().orElseThrow());
        assertTrue(mark(11).isEmpty());
    }

    @Test void eachProfileHasItsCardAndAnOldOneIsForgotten() {
        open(card("  Top 5%", false));
        close();
        warp("hub", SECOND);
        sidebar("Ⓑ Bingo");
        assertEquals(BingoCard.UNREAD, hud().orElseThrow());
        warp("dungeon", FIRST);
        sidebar("Ⓑ Bingo");
        assertTrue(hud().isEmpty(), "a dungeon has its own cards");
        warp("hub", FIRST);
        sidebar("Ⓑ Bingo");
        assertEquals(3, goals().size());
        now = now.plusSeconds(17 * 86400);
        game.ticks(20);
        assertEquals(BingoCard.UNREAD, hud().orElseThrow());
    }

    @Test void savedTextSurvivesAndDamageIsNoCard() {
        open(card("  Top 5%", false));
        var sheet = BingoSheet.read(menu(), 5000);
        assertEquals(sheet, BingoSheet.decode(sheet.encode()));
        for (String bad : List.of("", "x", "1\nG", "1\nG\t99\ta\tb\t\t0\t0\t0\t", "1\nZ\t1", "1\nG\t3\ta\tb\t\t0\tNaN\t0\t")) {
            assertTrue(BingoSheet.decode(bad).empty(), bad);
        }
    }

    @Test void hiddenCommunityGoalAndTexts() {
        open(List.of(item(2, "Secret", "Community Goal", "", "This goal will be revealed", "when it hits Tier IV.", ""),
                item(3, "Sharp", "Personal Goal", "", "Deal damage.")));
        var sheet = BingoSheet.read(menu(), 0);
        assertTrue(sheet.at(2).orElseThrow().hidden());
        assertEquals("Deal damage.", sheet.at(3).orElseThrow().text());
        assertEquals(1, sheet.total());
        assertTrue(mark(2).isEmpty());
    }

    private static BingoGoal personal(String name, String text, boolean hidden) {
        return new BingoGoal(11, name, text, false, false, hidden, 0, -1, -1, "");
    }

    /** Pet Hoarder asks for 3 pets on some cards and for 12 on others (docs/game/guides/bingo.md): the tip is for 3. */
    @Test void aTipForAnotherAmountClaimsNoDifficulty() {
        var three = BingoGuides.find(personal("Pet Hoarder", "Obtain 3 unique pets.", false)).orElseThrow();
        assertFalse(three.otherAmount());
        assertEquals(BingoGuides.Difficulty.EASY, three.rank());
        var twelve = BingoGuides.find(personal("Pet Hoarder", "Obtain 12 unique pets.", false)).orElseThrow();
        assertTrue(twelve.otherAmount());
        assertEquals(BingoGuides.Difficulty.MEDIUM, twelve.rank());
        assertEquals("3 unique pets", twelve.was());
        assertFalse(BingoGuides.find(personal("Exterminator", "Kill 2,500 mobs.", false)).orElseThrow().otherAmount(), "2.5k");
        assertTrue(BingoGuides.find(personal("Exterminator", "Kill 15,000 mobs.", false)).orElseThrow().otherAmount());
        assertFalse(BingoGuides.find(personal("Pet Hoarder", "???", true)).orElseThrow().otherAmount(), "a secret goal names nothing");
        assertEquals(List.of(2_500d, 3d, 2_000_000d), BingoGuides.amounts("Kill 2.5k mobs with 3 minions, 2M in all"));
        // The Bottle of Sand takes about 76,800 sand since 0.28.
        assertEquals(BingoGuides.Difficulty.HARD, BingoGuides.load().get("personal dirty reforger").difficulty());
    }

    private static final String MAGICAL = "Consume a Magical Mushroom Soup.", MYSTICAL = "Consume a Mystical Mushroom Soup.";

    /** Hypixel's card of January 2027 asks for two soups under one name, and for a better pet than the cards before. */
    @Test void aTipKnowsWhatTheGoalAsksFor() {
        String magical = BingoGuides.find(personal("Taking Flight", MAGICAL, false)).orElseThrow().how();
        String mystical = BingoGuides.find(personal("Taking Flight", MYSTICAL, false)).orElseThrow().how();
        assertTrue(magical.contains("Mushroom Collection 4"), magical);
        assertTrue(mystical.contains("10k Mushroom"), mystical);
        assertEquals(mystical, BingoGuides.find(personal("Taking Flight", "???", true)).orElseThrow().how());
        assertTrue(BingoGuides.find(personal("Rock Solid", "Equip an Uncommon or higher tiered Rock Pet.", false)).orElseThrow().how().contains("Kat"));
        assertFalse(BingoGuides.find(personal("Rock Solid", "Equip a Common or higher tiered Rock Pet.", false)).orElseThrow().how().contains("Kat"));
    }

    private static List<SlotItem> soups(boolean magicalDone) {
        return List.of(goal(3, "Taking Flight", MAGICAL, magicalDone), goal(4, "Taking Flight", MYSTICAL, false),
                goal(5, "Miner", "Obtain level 5 in the Mining Skill.", false));
    }

    @Test void twoGoalsOfOneNameArePinnedApart() {
        open(soups(false));
        buttons().getLast().run();
        assertEquals(List.of("Consume a Mystical Mushroom Soup"),
                hud().orElseThrow().open().stream().filter(BingoCard.Open::pinned).map(BingoCard.Open::text).toList());
        close();
        warp("mining_1", FIRST);
        sidebar("Ⓑ Bingo");
        assertEquals("Consume a Mystical Mushroom Soup", goals().getFirst(), "kept over a warp");
        open(soups(true));
        assertTrue(hud().orElseThrow().open().getFirst().pinned(), "the other one is done, this one is still open");
    }

    @Test void theChatDoesNotSayWhichOfTwoIsDone() {
        open(soups(false));
        close();
        game.accept(new Facts.Chat(GameText.of("BINGO GOAL COMPLETE! Taking Flight"), false));
        assertEquals(List.of(Map.of("goal", "Taking Flight")), finished);
        assertEquals(3, goals().size(), "no guess: an open goal must not vanish");
        open(soups(true));
        close();
        assertEquals(2, goals().size());
        game.accept(new Facts.Chat(GameText.of("BINGO GOAL COMPLETE! Taking Flight"), false));
        assertEquals(List.of("Obtain level 5 in the Mining Skill"), goals(), "only one is left, so it is that one");
    }

    @Test void guides() {
        var guides = BingoGuides.load();
        assertTrue(guides.size() > 150);
        for (var guide : guides.values()) {
            assertTrue(guide.month().matches("[A-Z][a-z]{2} 20\\d\\d"), guide::month);
            assertFalse(guide.how().isBlank());
            assertFalse(guide.how().contains("SkyHanni"), guide::how);
            // Gone with 0.28 or before: tools/bingo/guide_fixes.py.
            for (String old : List.of("Mining 12", "Mining Level 12", "Fishing Minion", "fishing minion", "Dirt Bottle", "Sunder", "opper",
                    "Gravel Skeleton", "Gold Mine", "Gardening Hoe", "2.5k Ore Blocks", "in graveyard do count", "Farm Suit", "all 6 Talismans", "1920 Redstone", "160 Dark Oak", "Luck 5+ and Looting 3+"))
                assertFalse((guide.was() + guide.how()).contains(old), guide::how);
        }
        assertEquals(List.of("one two", "three"), BingoGuides.wrap("one two three", 7, 9));
        assertEquals(List.of("one two …"), BingoGuides.wrap("one two three", 7, 1));
        assertEquals(List.of(), BingoGuides.wrap("", 7, 9));
    }
}
