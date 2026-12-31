package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CarriesTest {
    private static final String PEAR = "691d6a3b-23ea-4541-80b5-771facc73b11", PLUM = "0f3c1a77-5a0e-4c2f-9a53-1c0de2b7a911";
    private static final Setting<Boolean> ON = Setting.toggle("combat.carry.enabled", false);
    private static final Setting<Boolean> STREAMER = Setting.toggle("everyday.streamer_mode.enabled", false);
    private static final String SERAPH = "[Lv655] ☠ Voidgloom Seraph IV 143.2M/210M❤";

    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Set<String> lobby = new HashSet<>();
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> counted = new ArrayList<>(), finished = new ArrayList<>();
    private int server;

    @BeforeEach
    void setup(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("combat.carry"))).toList())).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Me"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { throw new AssertionError("Unexpected request"); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return lobby.contains(name) ? Optional.of(name) : Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("carry.counted"), counted::add);
        game.services().triggers().listen(Id.of("carry.finished"), finished::add);
        settings.set(ON, true);
        warp("combat_3", PEAR);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server + "A", mode, profile.equals(PEAR) ? "Pear" : "Plum", profile);
    }

    private String carry(String input) {
        return game.services().modCommands().run(("carry " + input).strip()).text();
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void wait(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now += 1000;
            game.ticks(20);
        }
    }

    private void entities(SeenEntity... all) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(all)));
        game.ticks(1);
    }

    /** A boss with its owner under it. */
    private void boss(int id, String name, String owner) {
        entities(new SeenEntity(id, SeenEntity.MOB, null, 3, 64, 0, .6, 1.95),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, name, 3, 67.4, 0, .5, 2),
                new SeenEntity(id + 2, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, .5, 2));
    }

    private void dies(int id) {
        entities(new SeenEntity(id, SeenEntity.DEAD, null, 3, 64, 0, .6, 1.95));
    }

    private void kill(int id, String name, String owner) {
        boss(id, name, owner);
        dies(id);
    }

    private String card() {
        return Carries.content(values).toString();
    }

    @Test
    void offUntilThePlayerWantsIt() {
        settings.reset(ON);
        game.kernel().features().refresh();
        assertFalse(new GeneratedModule().modules().getFirst().features().stream()
                .filter(f -> f.id().equals(Id.of("combat.carry"))).findFirst().orElseThrow().enabledByDefault());
        assertFalse(carry("").contains("No carries yet"), carry(""));
        settings.set(ON, true);
        game.kernel().features().refresh();
        assertTrue(carry("").startsWith("No carries yet"));
        assertTrue(values.get(Carries.OPEN).isEmpty());
    }

    @Test
    void aCustomersBossCountsOnceAndOnlyTheirs() {
        carry("add Steve eman4 2 1m");
        lines.clear();
        kill(10, SERAPH, "Steve");
        assertEquals(List.of("Steve · Voidgloom IV 1/2"), lines);
        assertEquals(List.of(Map.of("type", "Voidgloom IV", "done", 1L, "wanted", 2L)), counted);
        assertTrue(card().contains("Voidgloom IV 1/2"));
        // The same death read twice.
        kill(20, SERAPH, "Steve");
        assertEquals(1, counted.size());
        wait(6);
        kill(30, SERAPH, "Other");
        kill(40, "[Lv655] ☠ Voidgloom Seraph III 40M/50M❤", "Steve");
        kill(50, "☠ Voidgloom Seraph 143M❤", "Steve");
        assertEquals(1, counted.size());
        kill(60, SERAPH, "Steve");
        assertEquals(2, counted.size());
        assertEquals(1, finished.size());
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Carries done · Steve · Voidgloom IV 2/2 · 2M to pay")),
                game.alerts().toString());
        assertTrue(values.get(Carries.OPEN).isEmpty());
        wait(6);
        kill(70, SERAPH, "Steve");
        assertEquals(2, counted.size());
    }

    @Test
    void aBossThatLeavesIsNoCarry() {
        carry("add Steve eman4 2");
        boss(10, SERAPH, "Steve");
        entities();
        wait(3);
        assertTrue(counted.isEmpty());
    }

    @Test
    void tierFiveBossesWithTwoStagesCountOnce() {
        carry("add Steve tara5 3");
        kill(10, "☠ Tarantula Broodfather V 6.3M/10M❤", "Steve");
        assertTrue(counted.isEmpty());
        wait(20);
        kill(20, "☠ Conjoined Brood 10M/10M❤", "Steve");
        assertEquals(1, counted.size());
    }

    @Test
    void aSoulThatComesBackOutOfAWolfIsNotDead() {
        carry("add Steve sven5 3");
        kill(10, "☠ Packmaster Soul 9M/10M❤", "Steve");
        wait(2);
        boss(20, "☠ Packmaster Soul 6M/10M❤", "Steve");
        wait(8);
        assertTrue(counted.isEmpty());
        dies(20);
        assertTrue(counted.isEmpty());
        wait(6);
        assertEquals(1, counted.size());
    }

    @Test
    void aWonRunCountsForWhoWasThere() {
        carry("add Steve f7 2");
        carry("add Alex f7 2");
        carry("add Steve k5 1");
        var triggers = game.services().triggers();
        lobby.add("Steve");
        warp("dungeon", PEAR);
        wait(2);
        lobby.clear();
        wait(30);
        triggers.fire(Id.of("dungeon.boss_defeated"), Map.of("floor", "M7"));
        assertTrue(counted.isEmpty());
        triggers.fire(Id.of("dungeon.boss_defeated"), Map.of("floor", "F7"));
        triggers.fire(Id.of("dungeon.boss_defeated"), Map.of("floor", "F7"));
        assertEquals(1, counted.size());
        assertTrue(carry("list").contains("Steve: F7 1/2"));
        assertTrue(carry("list").contains("Alex: F7 0/2"));
        lobby.add("Steve");
        warp("kuudra", PEAR);
        triggers.fire(Id.of("kuudra.run_done"), Map.of("tier", 5));
        assertEquals(1, finished.size());
        triggers.fire(Id.of("dungeon.boss_defeated"), Map.of("floor", "E"));
        assertEquals(2, counted.size());
    }

    @Test
    void coinsOfATradeCountForACustomerOnly() {
        carry("add Steve eman4 5 1m");
        lines.clear();
        chat(" + 500k coins");
        chat("Trade completed with [VIP] Other!");
        chat(" + 500k coins");
        assertEquals("Steve: Voidgloom IV 0/5 · 5M to pay", carry("list"));
        chat("Trade completed with [MVP+] Steve!");
        chat(" + 2.5M coins");
        assertEquals(List.of("Steve paid 2.5M · 2.5M to pay"), lines);
        chat(" - 500k coins");
        assertEquals("Steve: Voidgloom IV 0/5 · paid 2M · 3M to pay", carry("list"));
        wait(3);
        chat(" + 1M coins");
        settings.set(Carries.PAYMENTS, false);
        chat("Trade completed with Steve!");
        chat(" + 1M coins");
        assertEquals("Steve: Voidgloom IV 0/5 · paid 2M · 3M to pay", carry("list"));
    }

    @Test
    void theBookStaysOverAWarpAndBelongsToItsProfile() {
        carry("add Steve eman4 2");
        kill(10, SERAPH, "Steve");
        lines.clear();
        warp("hub", PEAR);
        assertEquals("Steve: Voidgloom IV 1/2", carry("list"));
        assertTrue(lines.isEmpty());
        assertFalse(card().contains("Steve"));
        assertEquals("Took back the last change", carry("undo"));
        assertEquals("Steve: Voidgloom IV 0/2", carry("list"));
        warp("hub", PLUM);
        assertTrue(carry("list").startsWith("No carries yet"));
        assertEquals("Nothing to undo", carry("undo"));
        warp("hub", PEAR);
        assertEquals("Steve: Voidgloom IV 0/2", carry("list"));
    }

    @Test
    void theCardLeavesAfterAMoment() {
        carry("add Steve eman4 2");
        assertTrue(card().contains("Steve"));
        wait(25);
        assertFalse(card().contains("Steve"));
        boss(10, SERAPH, "Steve");
        assertTrue(card().contains("Steve"));
    }

    @Test
    void undoAndDeletingForGood() {
        carry("add Steve eman4 2");
        carry("remove Steve");
        carry("undo");
        assertEquals("Steve: Voidgloom IV 0/2", carry("list"));
        assertTrue(carry("clear").contains("clear confirm"));
        assertEquals("Steve: Voidgloom IV 0/2", carry("list"));
        assertEquals("Deleted all carries", carry("clear confirm"));
        assertEquals("Nothing to undo", carry("undo"));
        assertTrue(carry("list").startsWith("No carries yet"));
        assertFalse(card().contains("Steve"));
    }

    @Test
    void streamerModeShowsNumbersForNames() {
        carry("add Steve eman4 2 1m");
        settings.set(STREAMER, true);
        lines.clear();
        assertFalse(card().contains("Steve"), card());
        assertTrue(card().contains("Customer 1"), card());
        assertEquals("Customer 1: Voidgloom IV 0/2 · 2M to pay", carry("list"));
        kill(10, SERAPH, "Steve");
        wait(4); // The second line waits for the first.
        chat("Trade completed with Steve!");
        chat(" + 1M coins");
        assertEquals(List.of("Customer 1 · Voidgloom IV 1/2", "Customer 1 paid 1M · 1M to pay"), lines);
        assertTrue(game.services().modCommands().suggest("carry done ").stream().noneMatch(s -> s.contains("Steve")));
        wait(6);
        kill(20, SERAPH, "Steve");
        assertTrue(game.alerts().stream().noneMatch(a -> a.contains("Steve")), game.alerts().toString());
    }

    /** A widget, a rule and Discord read values and events: none of them may hold a name. */
    @Test
    void noValueOrEventHoldsAName() {
        carry("add Steve eman4 2");
        kill(10, SERAPH, "Steve");
        assertEquals(1L, values.get(Carries.OPEN).orElseThrow());
        assertEquals(1L, values.get(Carries.LEFT).orElseThrow());
        assertEquals(Set.of("type", "done", "wanted"), counted.getFirst().keySet());
        assertFalse(counted.toString().contains("Steve"));
        assertFalse(values.get(Carries.DISPLAY).orElseThrow().toString().contains("Steve"));
    }

    @Test
    void quietLinesCanBeTurnedOff() {
        carry("add Steve eman4 2");
        settings.set(Carries.LINES, false);
        lines.clear();
        kill(10, SERAPH, "Steve");
        assertTrue(lines.isEmpty());
        assertEquals(1, counted.size());
    }
}
