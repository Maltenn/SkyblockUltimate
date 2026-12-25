package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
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

class CrystalNucleusTest {
    private static final String ISLAND = MiningTab.CRYSTAL_HOLLOWS;
    private static final String HEADER = "  ✦ CRYSTAL FOUND (1/5)";
    private ReplayHarness harness;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(450, 100, 560);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, ISLAND, null));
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

    private void tab(String jade) {
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Crystal Hollows", " Server: mini12B", "Crystals:", " Jade: " + jade,
                " Amber: ✖ Not Found", " Topaz: ✔ Found").stream().map(GameText::of).toList()));
    }

    @Test
    void chatWindowAndKeeper() {
        chat("Jade Crystal", HEADER, "a", "b", "Amber Crystal", HEADER);
        now = 1001;
        chat("Sapphire Crystal");
        assertEquals(0L, values.get(CrystalNucleus.FOUND).orElseThrow());
        chat(HEADER, "a", "   Sapphire Crystal", "Amber Crystal",
                "✦ You placed the Sapphire Crystal! Keep exploring the Crystal Hollows to find the rest!",
                "[NPC] Keeper of Lapis: You found all of the items! Behold... the Jade Crystal!");
        assertEquals(2L, values.get(CrystalNucleus.FOUND).orElseThrow());
        assertEquals(1L, values.get(CrystalNucleus.PLACED).orElseThrow());
        assertEquals(1L, values.get(CrystalNucleus.KNOWN).orElseThrow());
        assertTrue(markers().isEmpty());
        tab("Not Found");
        assertEquals("Mines of Divan", markers().getFirst().name());
    }

    @Test
    void tabCorrectsChatAndReportsUnknownOnce() {
        chat(HEADER, "Amber Crystal", HEADER, "Jade Crystal");
        tab("Maybe");
        assertEquals(2L, values.get(CrystalNucleus.FOUND).orElseThrow());
        tab("✔ Placed");
        tab("Maybe");
        assertEquals(1L, values.get(CrystalNucleus.PLACED).orElseThrow());
        assertEquals(1, harness.session().unparsed().entries().stream().filter(e -> e.text().equals("Maybe")).count());
    }

    @Test
    void areaAndSettings() {
        board("m1A", "Goblin Queen's Den");
        assertEquals(450, markers().getFirst().x());
        feet = feet.add(20, 0, 0);
        harness.ticks(5);
        assertEquals(470, markers().getFirst().x());
        feet = feet.add(-4, 0, 0);
        harness.ticks(5);
        assertEquals(4L, values.get(CrystalNucleus.NEXT_DISTANCE).orElseThrow());
        harness.kernel().settings().set(CrystalNucleus.WAYPOINTS, false);
        harness.kernel().settings().set(CrystalNucleus.HUD, false);
        assertTrue(markers().isEmpty());
        assertTrue(MiningTest.plain(MiningHud.content(values)).isEmpty());
        harness.kernel().settings().set(CrystalNucleus.WAYPOINTS, true);
        assertEquals(470, markers().getFirst().x());
        chat(HEADER, "Amber Crystal");
        assertTrue(markers().isEmpty());
    }

    @Test
    void lowestPointForOneMinute() {
        board("m1A", "Khazad-dûm");
        feet = feet.add(3, -15, 0);
        harness.ticks(5);
        now = 60001;
        feet = feet.add(0, -20, 0);
        harness.ticks(5);
        assertEquals(85, markers().getFirst().y());
    }

    @Test
    void observedBundleBannerClearsTheRun() {
        for (Crystal c : Crystal.values()) chat(HEADER, c.display + " Crystal");
        chat("  CRYSTAL NUCLEUS LOOT BUNDLE");
        assertEquals(1L, values.get(CrystalNucleus.RUNS).orElseThrow());
        assertEquals(0L, values.get(CrystalNucleus.FOUND).orElseThrow());
    }

    @Test
    void crystalsFoundBeforeArrivingAreNotAnnounced() {
        List<Id> fired = new ArrayList<>();
        harness.services().triggers().listenAll((id, fields) -> fired.add(id));
        crystals("✔ Found");
        assertEquals(5L, values.get(CrystalNucleus.FOUND).orElseThrow());
        assertTrue(fired.stream().noneMatch(id -> id.toString().contains("nucleus_crystal")
                || id.equals(Id.of("mining.nucleus_ready"))), fired.toString());
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, ISLAND, null));
        crystals("✖ Not Found");
        crystals("✔ Found");
        assertEquals(1, fired.stream().filter(Id.of("mining.nucleus_ready")::equals).count());
    }

    @Test
    void crystalInTheInventoryIsNotMissing() {
        crystals("✖ Not Found");
        assertEquals(4L, values.get(CrystalNucleus.FOUND).orElseThrow());
        crystals("✖ Not Placed");
        assertEquals(5L, values.get(CrystalNucleus.FOUND).orElseThrow());
    }

    private void crystals(String jade) {
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Crystal Hollows", " Server: mini12B", "Crystals:", " Jade: " + jade,
                " Amber: ✔ Found", " Topaz: ✔ Found", " Amethyst: ✔ Found", " Sapphire: ✔ Found")
                .stream().map(GameText::of).toList()));
    }

    @Test
    void readyThenBundle() {
        List<Id> fired = new ArrayList<>();
        harness.services().triggers().listenAll((id, fields) -> fired.add(id));
        for (Crystal c : Crystal.values()) chat(HEADER, c.display + " Crystal");
        chat(HEADER, "Topaz Crystal");
        assertEquals(1, fired.stream().filter(Id.of("mining.nucleus_ready")::equals).count());
        assertEquals("Nucleus", markers().getFirst().name());
        assertEquals("", values.get(CrystalNucleus.MISSING).orElseThrow());
        harness.kernel().settings().set(CrystalNucleus.NUCLEUS_WAYPOINT, false);
        assertTrue(markers().isEmpty());
        chat("You've earned a Crystal Loot Bundle!");
        assertEquals(1L, values.get(CrystalNucleus.RUNS).orElseThrow());
        assertEquals(0L, values.get(CrystalNucleus.FOUND).orElseThrow());
        assertTrue(fired.contains(Id.of("mining.nucleus_completed")));
    }

    @Test
    void partyOnlyAndLobbyIsolation() {
        String share = "[MVP+] name: Khazad-dum 734 64 712";
        chat(share, "Party > name: 734 64 712");
        assertTrue(markers().isEmpty());
        chat("Party > " + share);
        assertEquals("Khazad-dûm, about here", markers().getFirst().name());
        assertEquals(734, markers().getFirst().x());
        chat(HEADER, "Jade Crystal");
        board("m2B", "Jungle");
        assertEquals(0L, values.get(CrystalNucleus.FOUND).orElseThrow());
        assertTrue(markers().isEmpty());
        harness.kernel().settings().set(CrystalNucleus.PARTY_COORDS, false);
        chat("Party > " + share);
        assertTrue(markers().isEmpty());
        harness.kernel().settings().set(CrystalNucleus.PARTY_COORDS, true);
        chat("Party > name: x: 234, y: 64, z: 712 Jungle Temple");
        assertEquals(234, markers().getFirst().x());
        board("m1A", "Jungle");
        assertEquals(734, markers().getFirst().x());
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        assertTrue(markers().isEmpty());
        assertTrue(values.get(CrystalNucleus.FOUND).isEmpty());
    }

    @Test
    void compassWithoutItsOwnMarker() {
        harness.kernel().settings().set(Setting.toggle("mining.compass.enabled", true), false);
        harness.kernel().features().refresh();
        values.publish(WishingCompass.TARGET).set("Khazad-dûm");
        values.publish(WishingCompass.X).set(734L);
        values.publish(WishingCompass.Y).set(64L);
        values.publish(WishingCompass.Z).set(712L);
        values.publish(WishingCompass.STATE).set("solved");
        harness.ticks(5);
        assertEquals("Khazad-dûm", markers().getFirst().name());
        assertEquals(712, markers().getFirst().z());
    }
}
