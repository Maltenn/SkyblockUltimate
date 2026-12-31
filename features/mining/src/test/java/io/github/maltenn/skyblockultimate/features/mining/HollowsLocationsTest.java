package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HollowsLocationsTest {
    private static final String ISLAND = MiningTab.CRYSTAL_HOLLOWS;
    private static final String HEADER = "  ✦ CRYSTAL FOUND (1/5)";
    private ReplayHarness harness;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(450, 100, 560);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = harness.kernel().services().get(Values.class);
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, "crystal_hollows", null));
        board("m1A", "Jungle");
    }

    @AfterEach
    void clean() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void board(String server, String area) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of("⏣ " + area))));
    }

    private void chat(String... lines) {
        for (String line : lines) harness.accept(new Facts.Chat(GameText.of(line), false));
    }

    private List<Waypoint> markers() {
        return harness.services().waypoints().on(ISLAND);
    }

    @Test
    void visitAndWitness() {
        board("m1A", "Fairy Grotto");
        assertEquals("Fairy Grotto, about here", markers().getFirst().name());
        feet = feet.add(20, 0, 0);
        now = 60_000;
        harness.ticks(5);
        feet = feet.add(8, 0, 0);
        now++;
        harness.ticks(5);
        assertEquals(470, markers().getFirst().x());
        board("m1A", "Dragon's Lair");
        chat("[NPC] Golden Dragon: ...", "[NPC] King Yolkar: ...");
        harness.ticks(5);
        assertTrue(markers().stream().anyMatch(w -> w.name().equals("Dragon's Lair")));
        assertEquals(0L, values.get(CrystalNucleus.KNOWN).orElseThrow());
        assertTrue(values.get(HollowsLocations.NAMES).orElseThrow().contains("King Yolkar"));
    }

    @Test
    void gatedCrystal() {
        board("m1A", "Jungle Temple");
        chat(HEADER, "Jade Crystal", "Amethyst Crystal");
        harness.ticks(5);
        assertEquals("Jungle Temple, about here", markers().getFirst().name());
        chat(HEADER, "Amethyst Crystal");
        harness.ticks(5);
        assertEquals("Jungle Temple", markers().getFirst().name());
    }

    @Test
    void corleoneAndSelf() {
        board("m1A", "Mithril Deposits");
        harness.accept(new Facts.Entities("Me", 450, 100, 560, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 453, 100, 560, .6, 1),
                new SeenEntity(101, SeenEntity.NAME_TAG, "[Lv90] Boss Corleone 2,000/2,000❤", 453, 101, 560, 0, 0))));
        chat("Party > Me: Xalx 300 70 600");
        harness.ticks(5);
        assertEquals("", values.get(HollowsLocations.NAMES).orElse(""), "loaded, but not in sight");
        harness.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
        });
        now += 1000;
        harness.accept(new Facts.Entities("Me", 450, 100, 560, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 453, 100, 560, .6, 1),
                new SeenEntity(101, SeenEntity.NAME_TAG, "[Lv90] Boss Corleone 2,000/2,000❤", 453, 101, 560, 0, 0))));
        harness.ticks(5);
        assertEquals("Corleone", values.get(HollowsLocations.NAMES).orElseThrow());
    }

    @Test
    void compass() {
        harness.kernel().settings().set(Setting.toggle("mining.compass.enabled", true), false);
        harness.kernel().features().refresh();
        var target = values.publish(WishingCompass.TARGET);
        var state = values.publish(WishingCompass.STATE);
        values.publish(WishingCompass.X).set(734L);
        values.publish(WishingCompass.Y).set(64L);
        values.publish(WishingCompass.Z).set(712L);
        target.set("Jungle Temple / Odawa");
        state.set("solved");
        harness.ticks(5);
        assertTrue(markers().isEmpty());
        state.clear();
        target.set("Odawa");
        state.set("solved");
        harness.ticks(5);
        assertEquals("Odawa", markers().getFirst().name());
    }

    @Test
    void silentReturn() {
        var learned = new ArrayList<Object>();
        var lines = new ArrayList<String>();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        harness.services().triggers().listen(HollowsLocations.LEARNED, learned::add);
        chat("Party > Bob: grotto 450,100,562", "Party > Alice: grotto 512 70 512", "Party > Bob: Odawa 100 70 512");
        harness.ticks(5);
        assertEquals("Fairy Grotto · 450 100 562 · shared by Bob", values.get(HollowsLocations.DETAILS).orElseThrow());
        assertEquals(2L, values.get(HollowsLocations.DISTANCE).orElseThrow());
        board("m2B", "Jungle");
        assertTrue(markers().isEmpty());
        for (var key : List.of(HollowsLocations.KNOWN, HollowsLocations.NAMES, HollowsLocations.DETAILS,
                HollowsLocations.NEAREST, HollowsLocations.DISTANCE)) assertTrue(values.get(key).isEmpty());
        board("m1A", "Jungle");
        assertEquals(1, markers().size());
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        assertTrue(hint("!ch").isEmpty());
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, "crystal_hollows", null));
        board("m1A", "Jungle");
        harness.ticks(5);
        assertEquals(1, markers().size());
        assertEquals(1, learned.size());
        assertEquals(List.of("Bob shared Fairy Grotto · 2 m"), lines);
    }

    @Test
    void sharedMarkers() {
        edit("add Divan 450 100 562");
        harness.ticks(5);
        assertEquals(1L, values.get(CrystalNucleus.KNOWN).orElseThrow());
        assertEquals(1, markers().size());
        harness.kernel().settings().set(Setting.toggle("mining.nucleus.enabled", true), false);
        harness.kernel().features().refresh();
        harness.ticks(5);
        assertEquals(1, markers().size());
        edit("remove Divan");
        assertTrue(markers().isEmpty());
    }

    private void edit(String args) {
        harness.services().triggers().fire(HollowsLocations.EDIT, HollowsCommand.run(
                values.get(HollowsLocations.DETAILS).orElse(""), Optional.of(feet), args).edit());
    }

    private Optional<TextInputs.Hint> hint(String text) {
        return harness.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    @Test
    void independentNucleusAndPartySwitches() {
        var enabled = Setting.toggle("mining.hollows_locations.enabled", true);
        harness.kernel().settings().set(HollowsLocations.READ_PARTY, false);
        chat("Party > Bob: Divan 700 120 300", "Party > Bob: Grotto 512 70 512");
        harness.ticks(5);
        assertTrue(markers().isEmpty());
        harness.kernel().settings().set(enabled, false);
        harness.kernel().features().refresh();
        chat("[NPC] King Yolkar: ...");
        assertTrue(markers().isEmpty());
        chat("Party > Bob: Divan 700 120 300");
        assertEquals("Mines of Divan, about here", markers().getFirst().name());
        harness.kernel().settings().set(enabled, true);
        harness.kernel().features().refresh();
        harness.ticks(5);
        assertEquals("Mines of Divan, King Yolkar", values.get(HollowsLocations.NAMES).orElseThrow());
        assertEquals(2, markers().size());
    }

    @Test
    void upgradesThenResetInsideArea() {
        board("m1A", "Lost Precursor City");
        chat("Party > [VIP] Carol ✦: City 300 120 700");
        assertTrue(values.get(HollowsLocations.DETAILS).orElseThrow().contains("shared by Carol"));
        chat("[NPC] Professor Robot: You've brought me all of the components!");
        harness.ticks(5);
        assertEquals("Lost Precursor City", markers().getFirst().name());
        assertEquals(450, markers().getFirst().x());
        edit("reset");
        harness.ticks(10);
        assertTrue(markers().isEmpty());
        assertTrue(values.get(HollowsLocations.KNOWN).isEmpty());
    }

    @Test
    void fill() {
        edit("add grotto");
        var filled = new ArrayList<Object>();
        harness.services().triggers().listen(HollowsLocations.FILLED, filled::add);
        String draft = hint("!ch").orElseThrow().replacement().orElseThrow();
        assertEquals("/pc Fairy Grotto: 450, 100, 560", draft);
        assertTrue(filled.isEmpty());
        hint(draft);
        assertEquals(1, filled.size());
        assertEquals("Same as last share: Hypixel may refuse it", hint("!ch").orElseThrow().label());
    }
}
