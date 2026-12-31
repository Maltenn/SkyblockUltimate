package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import static io.github.maltenn.skyblockultimate.features.garden.ContestMedals.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ContestMedalsTest {
    private Instant now = Instant.parse("2026-12-21T12:16:00Z");
    private final List<Map<String, Object>> reached = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.contest_medals.enabled", true);

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "garden");
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab1");
        game.services().triggers().listen(Id.of("garden.contest_bracket_reached"), reached::add);
        settings.set(Setting.toggle("garden.contest_rewards.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(TARGET, "gold");
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void board(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void farm(String count) {
        board("Jacob's Contest", "  Wheat 18m17s", count);
    }

    private void history() {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < 6; i++) {
            items.add(new SlotItem(i + 10, "minecraft:paper", null, 1, GameText.of("Spring 31st, Year " + (470 + i)),
                    List.of(GameText.of("Wheat Contest"), GameText.of("You placed in the SILVER bracket!"),
                            GameText.of(i < 3 ? "GOLD (Top 20%): 100,000" : "GOLD (Top 10%): 123,000"))));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Contests"), 54));
        game.accept(new Facts.MenuContents(1, items));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var contents = new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of());
        if (panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height() == 0) return "";
        var canvas = new TextCanvas(120, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void savedPaceInYourContestsOnly() {
        settings.set(ContestRewards.PANEL, false);
        settings.set(TARGET, "next");
        history();
        assertTrue(panel().contains("Medal targets"));
        assertTrue(panel().contains("Gold ~123k"));
        assertFalse(panel().contains("/min"));
        farm("Collected 100");
        now = now.plusSeconds(60);
        farm("Collected 8,300");
        assertTrue(panel().contains("15m at 8.2k/min"), panel());
        settings.set(PANEL, false);
        assertFalse(panel().contains("Medal targets"));
        settings.set(PANEL, true);
        assertTrue(panel().contains("Medal targets"));
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertFalse(panel().contains("Medal targets"));
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(panel().contains("15m at 8.2k/min"));
        now = now.plusSeconds(60);
        farm("Collected 12,300");
        assertTrue(panel().contains("needs 1.6× pace"), panel());
        game.accept(new Facts.MenuOpened(2, GameText.of("Other"), 54));
        assertFalse(panel().contains("Medal targets"));
    }

    @Test void fortuneNeededForEachMedal() {
        settings.set(Setting.toggle("garden.fortune.enabled", true), false);
        settings.set(Setting.toggle("garden.contest_rewards.enabled", true), true);
        game.kernel().features().refresh();
        try (var fortune = values.publish(Fortune.CROPS.get("Wheat"))) {
            fortune.set(400d);
            history();
            farm("Collected 100");
            now = now.plusSeconds(60);
            farm("Collected 5,100");
            // 5,000 a minute with 400 Fortune is 100k in a contest, the target is 123k: (100 + 400) x 1.23 - 100.
            assertTrue(panel().contains("needs about 515 Fortune (115 more)"), panel());
            assertEquals(515, values.get(ContestMedals.PLAN).orElseThrow().crops().get("Wheat").needed()
                    .get(ContestRead.Bracket.GOLD));
            var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            assertTrue(hover(menu).contains("~515 Fortune (+115)"), hover(menu));
            settings.set(FORTUNE, false);
            assertTrue(panel().contains("needs 1.3× pace"), panel());
            assertFalse(hover(menu).contains("Fortune"), hover(menu));
            settings.set(FORTUNE, true);
            game.accept(new Facts.MenuClosed(1));
            assertTrue(values.get(ContestMedals.PLAN).isEmpty());
        }
    }

    private String hover(Menu menu) {
        var panels = game.services().menuPanels();
        panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 80);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test void quietUntilFarmingWithHistoryAndClears() {
        farm("Collected 1");
        assertTrue(values.get(CARD).isEmpty());
        board("Trapper", "Collected: 2,502 pelts", "GOLD with 5");
        chat("Party > Alice: GOLD with 5");
        history();
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        farm("Collected 100");
        assertEquals(123000, values.get(SCORE).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
        settings.set(SHOW, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(SHOW, true);
        assertTrue(values.get(CARD).isPresent());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(values.get(CARD).isPresent());
        now = now.plusSeconds(1200);
        game.ticks(21);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(CROP).isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void oneCrossingAndFreshBaselines() {
        history();
        farm("Collected 122,000");
        now = now.plusSeconds(10);
        farm("Collected 123,000");
        assertEquals(6000, values.get(PACE).orElseThrow());
        assertEquals(1, reached.size());
        assertEquals(true, reached.getFirst().get("estimated"));
        assertEquals(List.of("Gold reached (~123k)"), lines);
        farm("GOLD with 123,001");
        location("mini2", "garden");
        farm("Collected 123,002");
        location("mini3", "hub");
        location("mini4", "garden");
        farm("Collected 123,003");
        assertTrue(values.get(PACE).isEmpty());
        assertEquals(1, reached.size());
        assertEquals(1, lines.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void confirmedWordAndAlreadyReached() {
        history();
        farm("BRONZE with 124,000");
        assertTrue(reached.isEmpty());
        farm("SILVER with 124,001");
        assertEquals("Silver", values.get(PLACEMENT).orElseThrow());
        assertEquals(false, reached.getFirst().get("estimated"));
        assertEquals(List.of("Silver reached"), lines);
        farm("GOLD with 124,002");
        assertEquals(1, reached.size());
    }

    @Test void sidebarServerChangeStartsFreshBeforeCrossing() {
        history();
        board("12/14/26 m1A", "", "Jacob's Contest", "○ Wheat 18m", "Collected 100");
        assertEquals("m1A", values.get(SkyblockValues.SERVER).orElseThrow());
        now = now.plusSeconds(20);
        board("12/14/26 m10DH", "", "Jacob's Contest", "○ Wheat 17m", "Collected 124,000");
        assertEquals("m10DH", values.get(SkyblockValues.SERVER).orElseThrow());
        assertTrue(values.get(PACE).isEmpty());
        assertTrue(reached.isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test void mayorOrMinister() {
        history();
        var perk = new Election.Perk("GOATed", "");
        for (boolean mayor : List.of(true, false)) {
            game.election(Optional.of(new Election.Snapshot("Mayor", "", mayor ? List.of(perk) : List.of(),
                    mayor ? Optional.empty() : Optional.of(new Election.Minister("Finnegan", perk)),
                    490, now, List.of(), false)));
            farm(mayor ? "Collected 1" : "Collected 2");
            assertEquals(100000, values.get(SCORE).orElseThrow());
        }
    }

    private String card(boolean expanded) {
        var publisher = values.publish(HudWidget.EXPANDED);
        publisher.set(expanded);
        String text = ElementText.of(game.hud().widget(Id.of("garden.contest_medals")).content().apply(values));
        publisher.close();
        return text;
    }

    @Test void theCardSaysWhatThePaceMustBeAndWhereItEnds() {
        assertEquals("", card(true));
        history();
        farm("Collected 100");
        assertEquals("Wheat · 18m 17s left | Gold pace  ~6.7k/min | To Gold  ~122.9k crops", card(false));
        now = now.plusSeconds(60);
        farm("Collected 8,300");
        assertEquals("Wheat · 18m 17s left | Gold pace  8.2k of ~6.3k/min | To Gold  ~114.7k crops | Ends at  ~158.2k · Gold", card(false));
        assertEquals(card(false) + " | Collected  8.3k | Gold ~123k  need ~6.3k/min · safe from ~123k"
                + " | 3 contests · newest 2d ago", card(true).replaceAll("newest \\d+d", "newest 2d"));
        farm("Collected 124,000");
        assertTrue(card(false).startsWith("Wheat · 18m 17s left  ~Gold | Gold  ~123k reached"), card(false));
        farm("GOLD with 124,002");
        assertTrue(card(false).contains("left  Gold | Gold  ~123k reached"), card(false));
        assertFalse(card(true).contains("safe"), "a bracket already held needs no advice");
        settings.set(TARGET, "next");
        farm("DIAMOND with 124,003");
        assertTrue(card(false).contains("left  Diamond | Pace "), "no known score above means no goal: " + card(false));
    }

    @Test void aStandstillSaysPausedAndPromisesNothingMore() {
        history();
        farm("Collected 100");
        now = now.plusSeconds(60);
        farm("Collected 8,300");
        now = now.plusSeconds(20);
        board("Jacob's Contest", "○ Wheat 16m40s", "Collected 8,300");
        assertTrue(card(false).contains("Ends at  ~8.3k | Harvest  Paused"), card(false));
    }

    @Test void oneLineSumsUpTheContestAlsoAfterAWarp() {
        var over = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.contest_over"), over::add);
        int block = 0;
        for (int second = 0; second < 45; second++) {
            now = now.plusSeconds(1);
            for (int i = 0; i < 10; i++) game.kernel().events().post(new BlockBroken("minecraft:wheat",
                    new Vec3(block++, 70, 0), now.toEpochMilli()));
            farm("Collected " + (second + 1) * 100);
            game.ticks(20);
            if (second == 40) {
                location("mini2", "hub");
                location("mini3", "garden");
            }
        }
        assertEquals(List.of(), over);
        now = Instant.parse("2026-12-21T12:35:05Z");
        board("Garden");
        game.ticks(40);
        assertEquals(1, over.size());
        assertEquals("Wheat", over.getFirst().get("crop"));
        assertEquals(4500L, over.getFirst().get("collected"));
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Wheat contest over: 4.5k")), game.alerts().toString());
    }
}
