package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Teammates.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeammatesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> lows = new ArrayList<>();
    private final List<Map<String, Object>> deaths = new ArrayList<>();
    private final List<Map<String, Object>> revives = new ArrayList<>();
    private final List<Object> alerts = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.teammate_low"), lows::add);
        game.services().triggers().listen(Id.of("dungeon.teammate_died"), deaths::add);
        game.services().triggers().listen(Id.of("dungeon.teammate_revived"), revives::add);
        values.observe(Id.of("sbu.alert.line"), value -> value.ifPresent(alerts::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void tab(String role) {
        var lines = List.of("Dungeon Info", "Party (4)", "[312] [MVP+] Ash ♲ (Mage XLII)",
                " Ult Cooldown: READY", " Revives: 2", "[VIP] Bay (Tank XL)",
                "Sun (" + role + ")", "[88] Oak (Archer)", "", "Dungeon: Catacombs", "Opened Rooms: 3");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void score(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(lines).stream().map(GameText::of).toList()));
    }

    private void hp(String amount) {
        score("The Catacombs (F3)", "Time Elapsed: 1m 12s", "[M] Ash " + amount, "[T] Bay 24,180❤", "[A] Oak 12k");
    }

    private void chat(String message) {
        game.accept(new Facts.Chat(GameText.of(message), false));
    }

    private static String text(Element e) {
        return switch (e) {
            case Element.Text t -> t.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box b -> text(b.child());
            case Element.Columns row -> text(row.label()) + " " + row.cells().stream().map(TeammatesTest::text)
                    .collect(Collectors.joining(" | "));
            case Element.Flow f -> f.children().stream().map(TeammatesTest::text).collect(Collectors.joining(" "));
            default -> "";
        };
    }

    private String card() {
        return text(TeamCard.render(values));
    }

    @Test
    void lobbySettingsAndScope() {
        assertEquals(Element.EMPTY, TeamCard.render(values));
        var widget = TeamCard.widget();
        assertTrue(text(widget.content().apply(widget.previewReader())).contains("Dead 14s"));
        assertTrue(text(widget.content().apply(widget.previewReader())).contains("| 9 m"));
        assertFalse(widget.activity().contains(TeamSight.SEEN.id()), "walking about does not wake the card");
        tab("Mage XL");
        score("The Catacombs (F3)", "[M] Ash [Lvl42]", "[T] Bay [Lv40]", "[A] Oak");
        assertEquals(4L, values.get(SIZE).orElseThrow());
        assertEquals("berserk,healer", values.get(MISSING_CLASSES).orElseThrow());
        assertTrue(card().contains("Missing: Berserk, Healer"), card());
        assertTrue(card().contains("Twice: Mage ×2"));
        assertEquals(45L, values.get(MAGE_REDUCTION).orElseThrow(), "two Mages, level 40");
        assertTrue(card().contains("Sun"));
        assertTrue(card().contains("Ultimate ready"));
        settings.set(SHOW_SELF, false);
        assertFalse(card().contains("Sun"));
        hp("10k");
        assertFalse(card().contains("Twice"));
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, TeamCard.render(values));
        assertTrue(values.get(SIZE).isPresent());
        settings.set(HUD, true);
        assertTrue(card().contains("Ash"));
        settings.set(Setting.toggle("dungeons.teammates.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(Element.EMPTY, TeamCard.render(values));
        assertEquals(4L, values.get(SIZE).orElseThrow(), "the map and the Next card still know the team");
        location("hub");
        settings.set(Setting.toggle("dungeons.teammates.enabled", true), true);
        game.kernel().features().refresh();
        tab("Healer");
        hp("20k");
        assertTrue(values.get(SIZE).isEmpty());
        assertEquals(Element.EMPTY, TeamCard.render(values));
    }

    private static List<SeenEntity> player(int id, String name, int x) {
        return List.of(new SeenEntity(id, SeenEntity.PLAYER, null, x, 64, 0, .6, 1.8),
                new SeenEntity(id, SeenEntity.BODY, "minecraft:player", x, 64, 0, .6, 1.8, "real", null),
                new SeenEntity(id, SeenEntity.PLAYER_PROFILE, name, x, 64, 0, .6, 1.8,
                        "00000000-0000-4000-8000-00000000000" + id, null));
    }

    @SafeVarargs
    private void around(List<SeenEntity>... players) {
        var rows = new ArrayList<SeenEntity>();
        for (var one : players) rows.addAll(one);
        // The number follows every second read.
        for (int i = 0; i < 2; i++) game.accept(new Facts.Entities("Sun", 0, 64, 0, rows));
    }

    private List<Integer> outlines() {
        return game.services().worldShapes().shapes().stream().map(s -> {
            var outline = (Shape.Outline) s;
            assertFalse(outline.throughWalls());
            return outline.argb();
        }).toList();
    }

    @Test
    void outlinesTeammatesAndMeasuresOnlyThoseInSight() {
        var walls = new HashSet<Double>(Set.of(20.0));
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                return walls.contains(points.getLast().x())
                        ? Optional.of(new PathHit(0, points.getFirst(), new Vec3(1, 64, 0))) : Optional.empty();
            }
        });
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:player"));
        tab("Healer");
        hp("20k");
        assertTrue(game.session().mobs().watchedBodies().contains("minecraft:player"));
        around(player(1, "Ash", 7), player(2, "Bay", 20), player(3, "Stranger", 3));
        assertEquals(List.of(0xFF000000 | DungeonClass.MAGE.tint, 0xFF000000 | DungeonClass.TANK.tint), outlines());
        assertTrue(card().contains("| 7 m"), card());
        var quiet = values.get(TeamCard.KEY).orElseThrow();
        assertFalse(card().contains("20 m"), card());
        assertFalse(card().contains("Stranger"), card());
        walls.clear();
        around(player(1, "ASH", 8), player(2, "Bay", 20));
        assertTrue(card().contains("| 8 m") && card().contains("| 20 m"), card());
        assertEquals(quiet, values.get(TeamCard.KEY).orElseThrow());
        chat(" ☠ Bay was killed by Zombie and became a ghost.");
        around(player(1, "Ash", 8), player(2, "Bay", 20));
        assertEquals(1, outlines().size());
        assertFalse(card().contains("20 m"), card());
        settings.set(Teammates.OUTLINE, false);
        around(player(1, "Ash", 9));
        assertTrue(outlines().isEmpty());
        assertTrue(card().contains("| 9 m"), card());
        settings.set(Teammates.DISTANCE, false);
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:player"));
        assertFalse(card().contains(" m"), card());
        location("hub");
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:player"));
    }

    @Test
    void healerWarningsAndRuleEdges() {
        tab("Healer");
        hp("10k");
        assertEquals("healer", values.get(MY_CLASS).orElseThrow());
        var needed = TeamCard.widget().happening();
        assertFalse(needed.test(values), "a Healer sees the card when somebody needs help, too");
        assertEquals(4L, values.get(ALIVE).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("500/1000\uE010"), true));
        assertTrue(card().contains("500 HP · 50%"), card());
        hp("2200");
        assertEquals(1L, values.get(LOW).orElseThrow());
        assertTrue(needed.test(values));
        assertEquals("Ash", values.get(LOWEST).orElseThrow());
        assertEquals(22L, values.get(LOWEST_PERCENT).orElseThrow());
        assertEquals(List.of(Map.of("player", "Ash", "health", 2200L, "percent", 22L, "class", "mage")), lows);
        assertEquals(List.of("Ash low · 22%"), alerts);
        hp("4400");
        assertEquals(1L, values.get(LOW).orElseThrow());
        hp("4500");
        assertEquals(0L, values.get(LOW).orElseThrow());
        hp("2300");
        now = now.plusSeconds(9);
        hp("2000");
        assertEquals(1, lows.size());
        assertEquals(1, alerts.size());
        hp("5000");
        settings.set(LOW_SOUND, true);
        hp("2100");
        assertEquals(2, lows.size());
        assertEquals(2, alerts.size());
        assertTrue(game.alerts().contains("sound PING"));
    }

    @Test
    void rulesRemainActiveInEveryAlertMode() {
        tab("Berserk");
        hp("10k");
        hp("2000");
        assertTrue(alerts.isEmpty());
        now = now.plusSeconds(9);
        settings.set(LOW_ALERT, "always");
        hp("10k");
        hp("2500");
        assertEquals(List.of("Ash low · 25%"), alerts);
        now = now.plusSeconds(9);
        settings.set(LOW_ALERT, "off");
        hp("10k");
        hp("3000");
        assertEquals(1, alerts.size());
        assertEquals(3, lows.size());
    }

    @Test
    void deathTimerReviveAndFloorChange() {
        tab("Healer");
        hp("10k");
        settings.set(DEATH_ALERT, true);
        chat(" ☠ Ash was killed by Crypt Lurker and became a ghost.");
        hp("DEAD");
        assertEquals(List.of("Ash died · Mage"), alerts);
        assertEquals(List.of(Map.of("player", "Ash", "class", "mage", "self", false,
                "seconds", 72L, "deaths", 1L)), deaths);
        assertEquals(1L, values.get(DEAD).orElseThrow());
        assertEquals(3L, values.get(ALIVE).orElseThrow());
        now = now.plusSeconds(14);
        game.ticks(20);
        assertTrue(card().contains("Dead 14s | 1 death"), card());
        chat("❣ Ash was revived by Sun!");
        hp("5000");
        assertEquals(List.of(Map.of("player", "Ash", "class", "mage", "self", false,
                "dead_seconds", 14L, "by", "Sun")), revives);
        assertEquals(1L, values.get(TEAM_DEATHS).orElseThrow());
        assertTrue(card().contains("1 revive"));
        score("The Catacombs (F4)", "Time Elapsed: 4s", "[T] Bay 1234");
        assertEquals(0L, values.get(TEAM_DEATHS).orElseThrow());
        assertTrue(values.get(MY_CLASS).isEmpty());
    }
}
