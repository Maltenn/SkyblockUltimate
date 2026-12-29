package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Garden module through the real wiring, fed with the tab-list text of a live recording. */
class GardenTest {
    @Test
    void compactRoundsHalfUpAndMovesToTheNextUnit() {
        assertEquals("−1k", GardenHud.compact(-1000));
        assertEquals("999", GardenHud.compact(999));
        assertEquals("1k", GardenHud.compact(1049));
        assertEquals("1.1k", GardenHud.compact(1050));
        assertEquals("1M", GardenHud.compact(999950));
        assertEquals("1M", GardenHud.compact(1000000));
        assertEquals("1.1M", GardenHud.compact(1050000));
        assertEquals("9223372T", GardenHud.compact(Long.MAX_VALUE));
    }

    /** The scrubbed live recording from 2026-12-14, which visits the Garden. */
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz");

    @TempDir
    Path folder;

    private Instant time = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> time,
                modules.toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.kernel().settings().set(ContestWatch.REMIND, true);
    }

    private void enterGarden() {
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
    }

    /** The tab list as the live recording shows it in the Garden, with some lines replaced. */
    private static Facts.TabList tab(String alive, String visitorsHeader, List<String> visitors, String timeLeft,
            String startsIn) {
        List<String> entries = new ArrayList<>(List.of("          Coop (3)", "Player15", "", "               Info",
                "Area: Garden", " Server: mini70CE", " Garden Level: XV",
                "Composter:", " Organic Matter: 2k", " Fuel: 220k", " Time Left: " + timeLeft, " Stored Compost: 60",
                "Jacob's Contest:", " Starts in: " + startsIn, " ○ Mushroom", " ○ Carrot ◆ Top 1.5%", "  Pumpkin",
                "Pests:", " Alive: " + alive, " Plots: 3, 5, 6, 7, 13, 15, 16", " Spray: None", " Repellent: None",
                " Bonus: INACTIVE ", " Cooldown: MAX PESTS",
                "Pest Traps: 1/3", " Full Traps: #1", " No Bait: #1",
                visitorsHeader));
        visitors.forEach(v -> entries.add(" " + v));
        entries.add(" Next Visitor: " + (visitorsHeader.equals("Visitors: (4)") ? "4m 12s" : "Queue Full!"));
        return new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList());
    }

    private static String plain(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.ItemIcon icon -> "[" + icon.itemId() + "]";
            case Element.Flow flow -> flow.children().stream().map(GardenTest::plain)
                    .filter(part -> !part.isEmpty()).collect(Collectors.joining(flow.horizontal() ? " " : "\n"));
            default -> "";
        };
    }

    @Test
    void readsTheGardenWidgets() {
        enterGarden();
        harness.accept(tab("8", "Visitors: (5)",
                List.of("Pearl Dealer", "Cartographer Jamie", "Resident Snooty", "Banker Broadjaw", "Odawa"), "INACTIVE",
                "9m"));
        assertEquals(Optional.of(8L), values.get(Pests.ALIVE));
        assertEquals(Optional.of("3, 5, 6, 7, 13, 15, 16"), values.get(Pests.PLOTS));
        assertEquals(Optional.of("MAX PESTS"), values.get(Pests.COOLDOWN));
        assertEquals(Optional.of("1/3"), values.get(Pests.TRAPS));
        assertEquals(Optional.of(5L), values.get(Visitors.COUNT));
        assertEquals(Optional.of("Queue Full!"), values.get(Visitors.NEXT));
        assertEquals(Optional.of(2_000L), values.get(Composter.ORGANIC_MATTER));
        assertEquals(Optional.of(220_000L), values.get(Composter.FUEL));
        assertEquals(Optional.of(60L), values.get(Composter.STORED));
        assertEquals(Optional.of("Mushroom, Carrot, Pumpkin"), values.get(ContestWatch.CROPS));
        assertEquals(Optional.of(540L), values.get(ContestWatch.STARTS_IN));
        String panel = plain(GardenHud.content(values));
        assertTrue(panel.startsWith("[" + GardenHud.PEST_ICON + "] Pests 8 · −75% Fortune\nVisitors 5 · full\nPests in plots 3, 5, 6, 7, 13, 15, 16"), panel);
        assertTrue(panel.contains("Composter INACTIVE\nOrganic matter 2k\nCompost fuel 220k"), panel);
        assertTrue(GardenHud.happening(values), "pests alive: the card is happening");
    }

    @Test
    void theGardenCardIsHappeningOnlyWithSomethingToDo() {
        java.util.Map<io.github.maltenn.skyblockultimate.api.value.ValueKey<?>, Object> map = new java.util.HashMap<>();
        io.github.maltenn.skyblockultimate.api.value.ValueReader reader = new io.github.maltenn.skyblockultimate.api.value.ValueReader() {
            @Override
            public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                return Optional.ofNullable(map.get(key)).map(key.type()::cast);
            }

            @Override
            public Optional<Object> get(Id id) {
                return map.entrySet().stream().filter(e -> e.getKey().id().equals(id)).map(e -> e.getValue()).findFirst();
            }
        };
        map.put(Pests.ALIVE, 0L);
        map.put(Visitors.COUNT, 2L);
        assertFalse(GardenHud.happening(reader), "idle on the Garden");
        assertFalse(plain(GardenHud.content(reader)).contains(GardenHud.PEST_ICON), "no Pests 0 row");
        map.put(FarmingRate.CROP, "Wheat");
        map.put(FarmingRate.PER_HOUR, 77_000L);
        assertFalse(GardenHud.happening(reader), "breaking crops needs no card");
        var details = io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED;
        map.put(details, false);
        assertEquals("", plain(GardenHud.content(reader)), "quiet farming");
        map.put(Visitors.FULL, true);
        assertTrue(GardenHud.happening(reader), "a full queue");
        assertEquals("Visitors 2 · full", plain(GardenHud.content(reader)));
        map.put(details, true);
        assertTrue(plain(GardenHud.content(reader)).startsWith("Wheat/h 77k\n"), plain(GardenHud.content(reader)));
        map.remove(details);
        map.remove(Visitors.FULL);
        map.put(ContestWatch.RUNNING, true);
        assertTrue(plain(GardenHud.content(reader)).startsWith("Wheat/h 77k\nContest Now"),
                plain(GardenHud.content(reader)));
        // Round 5: the crop as its symbol, the profit named per hour, its price source on hover.
        map.put(FarmingRate.CROP_ICON, "wheat");
        map.put(FarmingRate.COINS_PER_HOUR, 462_000L);
        map.put(FarmingRate.SOURCE, "sell_order");
        assertTrue(plain(GardenHud.content(reader)).startsWith("[wheat] Wheat/h 77k\n[sbu:coin] Profit/h 462k\nContest Now"),
                plain(GardenHud.content(reader)));
        map.put(io.github.maltenn.skyblockultimate.api.hud.HudWidget.HOVERED, true);
        assertTrue(plain(GardenHud.content(reader)).contains("Profit/h 462k\nInsta Order NPC\n"),
                plain(GardenHud.content(reader)));
        map.remove(io.github.maltenn.skyblockultimate.api.hud.HudWidget.HOVERED);
        map.remove(FarmingRate.CROP_ICON);
        map.remove(FarmingRate.CROP);
        assertFalse(plain(GardenHud.content(reader)).contains("Contest"), "a contest the player is not farming in");
        map.put(Pests.ALIVE, 1L);
        assertTrue(GardenHud.happening(reader), "a pest");
        map.put(PestFinder.NEXT_PLOT, "5");
        map.put(PestFinder.NEXT_DISTANCE, 48L);
        map.put(Fortune.PENALTY, 5L);
        String pests = plain(GardenHud.content(reader));
        assertTrue(pests.startsWith("[" + GardenHud.PEST_ICON + "] Pests 1 · plot 5, 48 m · −5% Fortune"), pests);
        assertFalse(pests.contains("Next pests"), "said once");
        map.put(PestFinder.NEXT_DISTANCE, 0L);
        assertTrue(plain(GardenHud.content(reader)).contains("Pests 1 · plot 5, here"));
        map.remove(Pests.ALIVE);
        assertTrue(plain(GardenHud.content(reader)).contains("Next pests plot 5, here"), "the pest row is off");
    }

    @Test
    void aRunningContestShowsWhatTheMedalStillTakes() {
        var map = new java.util.HashMap<io.github.maltenn.skyblockultimate.api.value.ValueKey<?>, Object>();
        var reader = new io.github.maltenn.skyblockultimate.api.value.ValueReader() {
            @Override
            public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                return Optional.ofNullable(map.get(key)).map(key.type()::cast);
            }

            @Override
            public Optional<Object> get(Id id) {
                return Optional.empty();
            }
        };
        map.put(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED, false);
        map.put(FarmingRate.CROP, "Wheat");
        map.put(ContestMedals.CARD, ContestPaceCards.PREVIEW);
        assertFalse(GardenHud.happening(reader), "no contest runs");
        map.put(ContestWatch.RUNNING, true);
        assertTrue(GardenHud.happening(reader));
        String card = plain(GardenHud.content(reader));
        assertTrue(card.matches("To \\w+ ~\\S+ crops"), card);
        assertFalse(GardenHud.happening(reader, true), "the contest card of its own says it");
        assertEquals("", plain(GardenHud.content(reader, true)));
        map.remove(FarmingRate.CROP);
        assertFalse(GardenHud.happening(reader), "not farming in it");
    }

    @Test
    void alertsOnPestsQueueComposterAndContest() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(ContestWatch.WANTED, "carrot");
        List<Map<String, Object>> soon = new ArrayList<>();
        harness.services().triggers().listen(Id.of("garden.contest_soon"), soon::add);
        enterGarden();
        harness.accept(tab("2", "Visitors: (4)", List.of("A", "B", "C", "D"), "1h 2m", "9m"));
        List<String> before = harness.alerts();
        assertTrue(before.contains("chat [SBU] Pest trap full: #1"), before.toString());
        assertTrue(before.contains("chat [SBU] Pest trap needs bait: #1"), before.toString());

        harness.accept(tab("4", "Visitors: (5)", List.of("A", "B", "C", "D", "E"), "INACTIVE", "2m"));
        List<String> alerts = harness.alerts().subList(before.size(), harness.alerts().size());
        assertTrue(alerts.contains("title 4 pests · −5% Fortune"), alerts.toString());
        assertTrue(alerts.contains("title Visitor queue full"), alerts.toString());
        assertTrue(alerts.contains("title Composter stopped"), alerts.toString());
        assertTrue(alerts.contains("title Jacob's contest in 2m · Mushroom, Carrot, Pumpkin"), alerts.toString());
        assertEquals(1, soon.size());

        int seen = harness.alerts().size();
        harness.accept(tab("5", "Visitors: (5)", List.of("A", "B", "C", "D", "E"), "INACTIVE", "1m"));
        assertEquals(seen, harness.alerts().size(), "each alert once");
    }

    private String pests(int count, String... stats) {
        var lines = new ArrayList<>(List.of("Info", "Area: Garden", "Pests:", " Alive: " + count));
        lines.addAll(List.of(stats));
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
        return plain(GardenHud.content(values)).lines().findFirst().orElse("");
    }

    @Test
    void costChangesWithTheCountWithoutWaitingForATick() {
        enterGarden();
        String row = "[" + GardenHud.PEST_ICON + "] Pests ";
        assertEquals(row + "6 · −30% Fortune", pests(6));
        var layout = new ElementLayout(new FixedWidthMeasurer()).forNarrowPanels();
        var node = layout.layout(GardenHud.content(values), Constraints.loose(160, 100));
        assertTrue(node.width() <= 160);
        var draw = new DrawList();
        layout.paint(node, 0, 0, Themes.VANILLA, draw);
        var canvas = new TextCanvas(32, 10);
        draw.replay(canvas);
        String text = canvas.toString();
        assertTrue(text.contains("Pests") && text.contains("6 · −30% Fortune"), text);
        assertEquals(List.of(), harness.alerts());
        assertEquals(row + "3", pests(3));
        assertEquals(row + "4 · −5% Fortune", pests(4));
        assertEquals(List.of("title 4 pests · −5% Fortune", "sound BELL"), harness.alerts());
        harness.kernel().settings().set(Setting.toggle("garden.fortune.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(values.get(Fortune.PENALTY).isEmpty());
        assertTrue(plain(GardenHud.content(values)).startsWith(row + "4"));
        assertFalse(plain(GardenHud.content(values)).contains("% Fortune"));
        assertEquals(row + "3", pests(3));
        assertEquals(row + "6", pests(6));
        assertTrue(harness.alerts().contains("title 6 pests!"));
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void chanceInTheSameUpdateMovesTheNoticeAndFollowsOnlyThatProfile() {
        String apple = "12345678-1234-1234-1234-123456789ab1";
        harness.warp("mini1", "garden", "Apple", apple);
        pests(3);
        assertTrue(pests(6, "Stats:", " Farming Fortune: \uE051297", " Bonus Pest Chance: \uE019118")
                .endsWith("6 · −15% Fortune"));
        assertEquals(List.of("title 6 pests · −15% Fortune", "sound BELL"), harness.alerts());
        assertTrue(pests(4).endsWith("Pests 4"));
        harness.warp("mini2", "hub", "Apple", apple);
        assertTrue(values.get(Fortune.PENALTY).isEmpty());
        harness.warp("mini3", "garden", "Apple", apple);
        assertTrue(pests(6).endsWith("6 · −15% Fortune"));
        harness.warp("mini4", "garden", "Pear", "12345678-1234-1234-1234-123456789ab2");
        assertTrue(pests(6).endsWith("6 · −30% Fortune"));
        assertEquals(2, harness.alerts().size());
        assertEquals(List.of(), harness.errors());
    }

    private void queue(int waiting, String next) {
        List<String> lines = new ArrayList<>(List.of("               Info", "Area: Garden", "Visitors: (" + waiting + ")"));
        for (int i = 0; i < waiting; i++) lines.add(" Visitor " + (char) ('A' + i));
        lines.add(" Next Visitor: " + next);
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    /** SkyMart's Max Occupancy lets up to ten wait: only the tab list knows when the queue is full. */
    @Test
    void theQueueIsFullWhenTheGameSaysSo() {
        enterGarden();
        queue(4, "2m");
        queue(5, "11m");
        assertEquals(List.of(), harness.alerts());
        assertEquals(Optional.of(false), values.get(Visitors.FULL));
        assertTrue(plain(GardenHud.content(values)).contains("Visitors 5\nNext visitor in 11m"));
        queue(7, "Queue Full!");
        assertTrue(harness.alerts().contains("title Visitor queue full"), harness.alerts().toString());
        assertTrue(plain(GardenHud.content(values)).contains("Visitors 7 · full"));
        int seen = harness.alerts().size();
        queue(7, "Queue Full!");
        assertEquals(seen, harness.alerts().size());
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("               Info"),
                GameText.of("Area: Garden"), GameText.of("Visitors: (7)"), GameText.of(" Visitor A"))));
        queue(7, "Queue Full!");
        assertEquals(seen, harness.alerts().size(), "the line was only missing for a moment");
        queue(6, "11m");
        queue(7, "Queue Full!");
        assertTrue(harness.alerts().size() > seen, "a place was free in between");
        queue(0, "Not Unlocked!");
        assertFalse(plain(GardenHud.content(values)).contains("Not Unlocked"));
    }

    @Test
    void lockedVisitorsAreNoCountdown() {
        enterGarden();
        queue(0, "Not Unlocked!");
        assertEquals(Optional.empty(), values.get(Visitors.NEXT));
        assertFalse(plain(GardenHud.content(values)).contains("Next visitor"));
        queue(1, "11m");
        assertEquals(Optional.of("11m"), values.get(Visitors.NEXT));
    }

    @Test
    void contestCropsFilter() {
        assertTrue(ContestWatch.wanted("", List.of("Wheat")));
        assertTrue(ContestWatch.wanted("Wheat, Carrot", List.of("Mushroom", "Carrot")));
        assertEquals(false, ContestWatch.wanted("Cactus", List.of("Mushroom", "Carrot")));
    }

    @Test
    void readsTheLiveRecording() {
        List<Long> pests = new ArrayList<>();
        List<Long> visitors = new ArrayList<>();
        List<String> crops = new ArrayList<>();
        values.observe(Pests.ALIVE, v -> v.ifPresent(pests::add));
        values.observe(Visitors.COUNT, v -> v.ifPresent(visitors::add));
        values.observe(ContestWatch.CROPS, v -> v.ifPresent(crops::add));
        harness.play(Recording.read(LIVE));
        // The recording leaves the Garden later on, so check what was seen while there.
        assertTrue(pests.contains(8L), pests.toString());
        assertTrue(visitors.contains(5L), visitors.toString());
        assertTrue(crops.contains("Mushroom, Carrot, Pumpkin"), crops.toString());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void theNextVisitorBehindAFullQueueHasATime() {
        enterGarden();
        queue(3, "10m");
        queue(4, "2m");
        queue(5, "Queue Full!");
        harness.ticks(20);
        assertTrue(plain(GardenHud.content(values)).contains("Next one due in"), plain(GardenHud.content(values)));
        assertEquals(120L, values.get(Visitors.BEHIND_IN).orElse(-1L).longValue());
    }

    /** Whoever is due behind a full queue comes at once, often before the tab list shows a free place. */
    @Test
    void somebodyNewInAQueueThatStayedFullStartsTheWaitAgain() {
        enterGarden();
        queue(3, "10m");
        queue(4, "2m");
        queue(5, "Queue Full!");
        harness.ticks(20);
        var timer = values.get(Visitors.BEHIND_IN);
        time = time.plusSeconds(121);
        harness.ticks(20);
        assertEquals(Optional.of(0L), values.get(Visitors.BEHIND_IN));
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("               Info"),
                GameText.of("Area: Garden"), GameText.of("Visitors: (5)"), GameText.of(" Visitor B"),
                GameText.of(" Visitor C"), GameText.of(" Visitor D"), GameText.of(" Visitor E"),
                GameText.of(" Visitor Z"), GameText.of(" Next Visitor: Queue Full!"))));
        harness.ticks(20);
        assertEquals(timer, values.get(Visitors.BEHIND_IN));
    }

    /** The names of the widget: Skyblocker JacobsContestWidget.java. The running header: SkyHanni GardenNextJacobContest.kt. */
    @Test
    void aMelonContestWarnsAMelonFarmer() {
        harness.kernel().services().get(Settings.class).set(ContestWatch.WANTED, "Melon");
        enterGarden();
        harness.accept(contest("Jacob's Contest:", " Starts in: 2m", " ○ Melon Slice", " ○ Cactus", " ○ Wheat"));
        assertEquals(Optional.of("Melon, Cactus, Wheat"), values.get(ContestWatch.CROPS));
        assertTrue(harness.alerts().contains("title Jacob's contest in 2m · Melon, Cactus, Wheat"), harness.alerts().toString());
        assertTrue(ContestWatch.wanted("Melon Slice", List.of("Melon")));
        assertEquals("Earthworm", SprayAdvice.target("contest", "", values.get(ContestWatch.CROPS).orElseThrow())
                .orElseThrow().pest());
    }

    @Test
    void theCropsOfARunningContestAreNotTheNextOnes() {
        enterGarden();
        try (var running = values.publish(ContestWatch.RUNNING)) {
            running.set(false);
            harness.accept(contest("Jacob's Contest:", " Starts in: 2m", " ○ Carrot", " ○ Cactus", " ○ Wheat"));
            String crops = List.of("Carrot", "Cactus", "Wheat").stream().map(c -> "[" + FeastRead.ICONS.get(c) + "]")
                    .collect(Collectors.joining(" "));
            assertTrue(plain(GardenHud.content(values)).contains("Next contest " + crops), plain(GardenHud.content(values)));
            running.set(true);
            harness.accept(contest("Jacob's Contest: 19m left", " ○ Carrot", " ○ Cactus", " ○ Wheat"));
            String panel = plain(GardenHud.content(values));
            assertTrue(panel.contains("Contest crops " + crops), panel);
            assertFalse(panel.contains("Next contest"), panel);
        }
    }

    private static Facts.TabList contest(String... widget) {
        List<String> entries = new ArrayList<>(List.of("               Info", "Area: Garden"));
        entries.addAll(List.of(widget));
        return new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList());
    }
}
