package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DojoReplayTest {
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.parse("2026-12-22T14:00:00Z");
    private final List<String> events = new ArrayList<>();
    private final List<String> alerts = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("combat.dojo_")) events.add(id.value());
        });
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> alerts.add(text.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("crimson_isle");
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11");
        board("Dojo");
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void visit(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void board(String area, String... lines) {
        var rows = new ArrayList<GameText>();
        rows.add(GameText.of("⏣ " + area));
        for (var line : lines) rows.add(GameText.of(line));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), rows));
    }

    private void mastery(int points) {
        board("Dojo", "Challenge: Mastery", "Points: " + points + " (+32)", "Time: 1m 10s");
    }

    private Object value(String key) { return values.get(Id.of("combat.dojo_" + key)).orElse(null); }

    private void start() {
        chat(DojoPatterns.START.examples().getFirst());
        chat("  Test of Mastery OBJECTIVES");
        mastery(590);
    }

    @Test void liveAndResult() {
        start();
        shows(Ui.row("Points", "590 · rank C"));
        shows(Ui.row("To rank B", "10 points"));
        assertEquals(70L, value("time_seconds"));
        mastery(622);
        assertEquals("B", value("rank"));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Faction Quests:"), GameText.of(" ✖ Mastery Rank A"))));
        shows(Ui.row("Quest", "Rank A at 800"));
        mastery(599);
        mastery(622);
        chat("CHALLENGE COMPLETED");
        assertEquals(List.of("combat.dojo_test_started", "combat.dojo_rank_up", "combat.dojo_test_ended"), events);
        shows(Ui.header("Mastery", Ui.value("Completed", Tone.SUCCESS)));
        shows(Ui.row("Points", "622 · rank B"));
        assertEquals(true, value("recent"));
        now = now.plusSeconds(8);
        game.ticks(4);
        assertNull(value("card"));
        assertNull(value("recent"));
        start();
        assertEquals(622L, value("best"));
    }

    @Test void warpBaseline() {
        start();
        mastery(640);
        events.clear();
        alerts.clear();
        visit("hub");
        assertNull(value("card"));
        visit("crimson_isle");
        mastery(640);
        game.ticks(4);
        assertEquals(640L, value("points"));
        assertFalse(events.contains("combat.dojo_test_started"), events::toString);
        assertFalse(events.contains("combat.dojo_rank_up"), events::toString);
        assertTrue(alerts.isEmpty(), alerts::toString);
    }

    @Test void isolatedProfilesAndLeaving() {
        start();
        chat("CHALLENGE FAILED");
        board("Dragontail");
        assertEquals(1, Collections.frequency(events, "combat.dojo_test_ended"));
        board("Dojo");
        start();
        assertEquals(590L, value("best"));
        board("Dragontail");
        assertEquals(2, Collections.frequency(events, "combat.dojo_test_ended"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b12");
        board("Dojo");
        start();
        assertNull(value("best"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11");
        assertEquals(590L, value("best"));
    }

    @Test void questReplacesRankLine() {
        start();
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Faction Quests:"), GameText.of(" ✖ Mastery Rank A"))));
        mastery(800);
        assertTrue(alerts.toString().contains("Quest rank reached"), alerts::toString);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Faction Quests:"), GameText.of(" ✔ Mastery Rank A"))));
        assertNull(value("quest_goal"));
    }

    @Test void quietAndScoped() {
        for (String key : List.of("test", "card", "points", "rank", "total", "belt", "recent")) assertNull(value(key));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (String island : List.of("hub", "dynamic")) {
            visit(island);
            start();
            assertNull(value("card"));
            assertTrue(events.isEmpty());
        }
    }

    @Test void visibleForceMarksFollowSettingAndTest() {
        chat("Test of Force OBJECTIVES");
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.NAME_TAG, "-10 pts", 1, 66, 0, 0, 0),
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 1, 64, 0, .6, 2))));
        game.ticks(4);
        var shapes = game.services().worldShapes();
        assertEquals(2, shapes.shapes().size());
        var settings = game.kernel().services().get(Settings.class);
        settings.set(Dojo.FORCE, false);
        assertTrue(shapes.shapes().isEmpty());
        settings.set(Dojo.FORCE, true);
        game.ticks(4);
        assertEquals(2, shapes.shapes().size());
        chat("Test of Tenacity OBJECTIVES");
        assertTrue(shapes.shapes().isEmpty());
    }

    private void challenges(int points) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Challenges"), 54));
        var items = new ArrayList<SlotItem>();
        for (var test : DojoTest.values()) {
            int score = test == DojoTest.Force ? points : 600;
            items.add(new SlotItem(10 + items.size(), "minecraft:paper", null, 1, GameText.of("Test of " + test),
                    List.of(GameText.of("Your Rank: " + DojoRanks.rank(score).name() + " (" + score + ")"))));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    @Test void menuAndBelt() {
        challenges(300);
        assertTrue(panel().contains("Force300 · rank D"), this::panel);
        assertEquals(3900L, value("total"));
        assertTrue(events.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        start();
        chat("CHALLENGE FAILED");
        challenges(610);
        assertNull(value("card"));
        assertTrue(panel().contains("Total points4,210 · Blue belt"), this::panel);
        assertTrue(panel().contains("To Brown belt1,790 points"), this::panel);
        assertEquals(1, Collections.frequency(events, "combat.dojo_belt_changed"));
        game.accept(new Facts.MenuClosed(1));
        visit("hub");
        board("Village");
        challenges(610);
        assertFalse(panel().contains("Blue belt"));
    }

    private void shows(Element row) {
        String card = String.valueOf(value("card"));
        assertTrue(card.contains(row.toString()), card);
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var text = new StringBuilder();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) { text.append(s); }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return text.toString();

    }
}
