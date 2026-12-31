package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftCrafting.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftCraftingTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = new Vec3(-111, 54, -110);
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> punches = new ArrayList<>(), fills = new ArrayList<>(),
            repeats = new ArrayList<>();

    @BeforeEach
    void boot(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.rift_crafting"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only).showNotices();
        game.showEveryCard();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().triggers().listen(PUNCHED, punches::add);
        game.services().triggers().listen(FILLED, fills::add);
        game.services().triggers().listen(REPEAT, repeats::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void punch(String name) {
        chat("PUNCHCARD! You punched [VIP+] " + name + " and both regained +25\uE020 Rift Time!");
    }

    private void tab(String... names) {
        var rows = new ArrayList<GameText>();
        rows.add(GameText.of("Players (" + names.length + ")"));
        for (String name : names) rows.add(GameText.of("[218] " + name));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, rows)).ticks(20);
    }

    private String hud(boolean expanded) {
        var canvas = new TextCanvas(200, 100);
        game.hud().setExpanded(expanded);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void fresh() {
        for (var key : List.of(PunchCard.CARD, COUNT, SECONDS, LEFT, FULL))
            assertTrue(values.get(key).isEmpty(), key.toString());
        assertTrue(lines.isEmpty());
    }

    @Test
    void othersGoOnlyInTheCraftRoom() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 Mirrorverse"))));
        game.ticks(10);
        assertEquals(Set.of(CraftRoom.ROOM), hidden());
        game.kernel().settings().set(RiftCrafting.HIDE_PLAYERS, false);
        assertTrue(hidden().isEmpty());
        game.kernel().settings().set(RiftCrafting.HIDE_PLAYERS, true);
        feet = new Vec3(-60, 54, -110);
        game.ticks(10);
        assertTrue(hidden().isEmpty());
        feet = new Vec3(-111, 54, -110);
        game.ticks(10);
        assertEquals(1, hidden().size());
        location("hub");
        assertTrue(hidden().isEmpty());
    }

    private Set<Box> hidden() { return game.services().renderLimits().current().local().players(); }

    private static List<SeenEntity> player(int id, String name, double x, boolean real) {
        return List.of(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", x, 64, 0, 1, 2, real ? "real" : "npc", null),
                new SeenEntity(id, SeenEntity.PLAYER_PROFILE, name, x, 64, 0, 1, 2, new UUID(0x4000, Long.MIN_VALUE + id).toString(), null));
    }

    private void crowd() {
        var rows = new ArrayList<SeenEntity>();
        rows.addAll(player(1, "Me", 0, true));
        rows.addAll(player(2, "Bob", 3, true));
        rows.addAll(player(3, "Sue", 9, true));
        rows.addAll(player(4, "Ann", 6, true));
        rows.addAll(player(5, "Guard", 2, false));
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private List<Double> outlined() {
        return game.services().worldShapes().shapes().stream().map(s -> ((Shape.Outline) s).box().center().x()).toList();
    }

    @Test
    void outlinesWhoIsLeftOnceTheCardWasBegun() {
        crowd();
        assertFalse(game.session().mobs().wanted());
        punch("Bob");
        crowd();
        assertEquals(List.of(6.0, 9.0), outlined());
        punch("Ann");
        crowd();
        assertEquals(List.of(9.0), outlined());
        assertTrue(game.services().worldShapes().shapes().stream().noneMatch(s -> ((Shape.Outline) s).throughWalls()));
        settings.set(OUTLINE, false);
        assertTrue(outlined().isEmpty());
        assertFalse(game.session().mobs().wanted());
        settings.set(OUTLINE, true);
        crowd();
        assertEquals(1, outlined().size());
        location("hub");
        assertTrue(outlined().isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void visitCardAndNames() {
        settings.set(OUTLINE, false);
        fresh();
        assertFalse(game.session().mobs().wanted());
        punch("Bob");
        punch("bOB");
        assertEquals(List.of(Map.of("name", "Bob", "count", 1L, "max", 20L, "seconds", 25L)), punches);
        assertTrue(game.session().mobs().wanted());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertFalse(game.session().mobs().wanted());
        tab("Me", "Bob", "Sue");
        assertEquals(1L, values.get(LEFT).orElseThrow());
        String compact = hud(false);
        for (String text : List.of("Punchcard", "1/20", "Rift Time", "+25s", "Left to punch"))
            assertTrue(compact.contains(text), compact);
        assertFalse(compact.contains("Sue"));
        chat(PunchPatterns.REPEAT.examples().getFirst());
        assertEquals(List.of(Map.of("count", 1L)), repeats);
        assertTrue(hud(true).contains("Sue"));
        assertTrue(hud(true).contains("Punched again"));
        tab("Me", "bob");
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertFalse(hud(true).contains("Left here"));
        assertTrue(hud(true).contains("Everyone here punched"));
        tab("???");
        assertTrue(values.get(LEFT).isEmpty());
        assertFalse(hud(true).contains("Everyone here punched"));
        assertFalse(hud(true).contains("Left here"));
        tab("Me", "Sue");
        settings.set(LEFT_HERE, false);
        assertTrue(values.get(LEFT).isEmpty());
        settings.set(CARD, false);
        assertTrue(values.get(PunchCard.CARD).isEmpty());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    @Test
    void detailsLimitAndVariableGain() {
        chat("PUNCHCARD! You punched Bob and both regained +30s Rift Time!");
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        tab("Me", "Bob", "Aaa", "Bbb", "Ccc", "Ddd", "Eee", "Fff", "Ggg", "Hhh", "Iii", "Jjj", "Kkk");
        assertEquals(30L, values.get(SECONDS).orElseThrow());
        assertEquals(11L, values.get(LEFT).orElseThrow());
        String details = hud(true);
        assertTrue(details.contains("Jjj"), details);
        assertFalse(details.contains("Kkk"));
        assertTrue(details.contains("and 1 more"), details);
    }

    @Test
    void fullOnce() {
        for (int i = 0; i < 20; i++) punch("Player" + i);
        chat(PunchPatterns.LIMIT.examples().getFirst());
        assertEquals(List.of("Punchcard full · +8m 20s Rift Time"), lines);
        assertEquals(List.of(Map.of("count", 20L, "seconds", 500L)), fills);
        assertTrue(values.get(FULL).orElseThrow());
        assertTrue(values.get(PunchCard.CARD).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void midVisitLimit() {
        chat(PunchPatterns.LIMIT.examples().getFirst());
        chat(PunchPatterns.LIMIT.examples().getFirst());
        assertEquals(List.of("Punchcard full"), lines);
        assertEquals(1, fills.size());
        assertEquals(20L, values.get(COUNT).orElseThrow());
        assertTrue(values.get(PunchCard.CARD).isEmpty());
    }

    @Test
    void mutedStillFires() {
        settings.set(FULL_LINE, false);
        chat(PunchPatterns.LIMIT.examples().getFirst());
        assertTrue(lines.isEmpty());
        assertEquals(List.of(Map.of("count", 20L, "seconds", 0L)), fills);
    }

    @Test
    void resetsWithoutAnnouncements() {
        punch("Bob");
        scoreboard("12/17/26 mini2B");
        fresh();
        punch("Bob");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        fresh();
        punch("Bob");
        location("hub");
        punch("Ann");
        location("rift");
        fresh();
        assertEquals(3, punches.size());
    }

    private void scoreboard(String row) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(row))));
    }

    private void room() {
        scoreboard("\u23e3 Mirrorverse");
        game.ticks(12);
        assertEquals(CraftRoom.WATCH, game.session().mobs().watchedBodies());
        game.accept(new Facts.Entities("Me", -111, 54, -110, List.of(
                new SeenEntity(3, SeenEntity.BODY, "minecraft:zombie", -111, 54, -120, .6, 1, "", 1L, 45., 50.))));
        game.ticks(2);
        assertEquals(1L, values.get(MARKED).orElseThrow());
        assertEquals(List.of(new Shape.Outline(Box.around(new Vec3(-111, 54, -113), .6, 1),
                0xC055D8F0, false, false),
                new Shape.Label(new Vec3(-111, 55.5, -113), "Zombie · 45❤", 0xFFFFFFFF, false, false)),
                game.services().worldShapes().shapes());
    }

    private void outside() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(MARKED).isEmpty());
    }

    @Test
    void roomDemandAndSettings() {
        outside();
        room();
        settings.set(CRAFT_NAMES, false);
        settings.set(CRAFT_HEALTH, false);
        assertEquals(1, game.services().worldShapes().shapes().size());
        settings.set(CRAFT_NAMES, true);
        settings.set(CRAFT_HEALTH, true);
        feet = feet.add(10, 0, 0);
        game.ticks(12);
        outside();
        feet = feet.add(-10, 0, 0);
        room();
        scoreboard("\u23e3 Living Cave");
        outside();
        room();
        settings.set(CRAFT_ROOM, false);
        outside();
        settings.set(CRAFT_ROOM, true);
        assertEquals(CraftRoom.WATCH, game.session().mobs().watchedBodies());
        room();
        game.session().mobs().bodiesAvailable(false);
        game.ticks(2);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(MARKED).isEmpty());
        game.session().mobs().bodiesAvailable(true);
        room();
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        outside();
        assertTrue(lines.isEmpty());
    }

    @Test
    void offClearsEverything() {
        room();
        punch("Bob");
        settings.set(Setting.toggle("world.rift_crafting.enabled", true), false);
        game.kernel().features().refresh();
        punch("Sue");
        fresh();
        outside();
        assertTrue(values.get(MAX).isEmpty());
        assertEquals(1, punches.size());
    }
}
