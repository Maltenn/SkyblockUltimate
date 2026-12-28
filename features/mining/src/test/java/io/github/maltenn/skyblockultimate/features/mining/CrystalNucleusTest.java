package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    private void withoutLocations() {
        harness.kernel().settings().set(Setting.toggle("mining.hollows_locations.enabled", true), false);
        harness.kernel().features().refresh();
    }

    @Test
    void areaAndSharesStillWorkWithoutTheLocationsFeature() {
        withoutLocations();
        board("m1A", "Goblin Queen's Den");
        harness.ticks(5);
        assertEquals("Goblin Queen's Den, about here", markers().getFirst().name());
        assertEquals(450, markers().getFirst().x());
        feet = feet.add(20, 0, 0);
        harness.ticks(5);
        assertEquals(470, markers().getFirst().x(), "deeper inside is a better guess");
        feet = feet.add(-10, 0, 0);
        harness.ticks(5);
        assertEquals(470, markers().getFirst().x(), "walking back out is not");
        chat("Party > [MVP+] name: Khazad-dum 734 64 712");
        assertEquals(List.of("Goblin Queen's Den, about here", "Khazad-dûm, about here"),
                markers().stream().map(Waypoint::name).sorted().toList());
        harness.kernel().settings().set(CrystalNucleus.PARTY_COORDS, false);
        chat("Party > name: x: 234, y: 64, z: 712 Jungle Temple");
        assertEquals(2, markers().size());
    }

    @Test
    void anNpcThatSpeaksMarksItsPlaceWithoutTheLocationsFeature() {
        withoutLocations();
        feet = new Vec3(700, 64, 320);
        chat("[NPC] King Yolkar: ...");
        assertTrue(markers().isEmpty(), "Yolkar's crystal is the Queen's");
        chat("[NPC] Keeper of Gold: ...");
        assertEquals("Mines of Divan", markers().getFirst().name());
        assertEquals(700, markers().getFirst().x());
    }

    private static final String ALL = "Jungle Key · Goblin Egg · Precursor Apparatus";

    private void inventory(String... ids) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (String id : ids) {
            slots.put(slots.size(), new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "",
                    false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        }
        harness.kernel().events().post(new InventorySnapshot(slots));
    }

    private SackStock sacks(String... stocked) {
        var ids = new ArrayList<>(List.of("JUNGLE_KEY", "GOBLIN_EGG", "GOBLIN_EGG_GREEN", "GOBLIN_EGG_YELLOW",
                "GOBLIN_EGG_RED", "GOBLIN_EGG_BLUE", "PRECURSOR_APPARATUS"));
        ids.addAll(RobotParts.IDS.values());
        return new SackStock(ids.stream().map(id -> new SackStock.Entry(id, Optional.of(id),
                List.of(stocked).contains(id) ? 1 : 0, true, now)).toList());
    }

    private void expectBring(String expected) {
        assertEquals(expected, values.get(CrystalNucleus.BRING).orElseThrow());
        String card = panel(false);
        if (expected.isEmpty()) assertFalse(card.contains("Still to bring"), card);
        else assertTrue(card.contains("Still to bring " + expected), card);
    }

    @Test
    void onlyKnownShortagesDuringARun() {
        var stock = values.publish(SackStock.STOCK);
        stock.set(sacks("JUNGLE_KEY"));
        chat(HEADER, "Jade Crystal");
        expectBring("");
        stock.clear();
        inventory();
        expectBring("");
        stock.set(new SackStock(List.of(new SackStock.Entry("Jungle Key", Optional.empty(), 0, false, now),
                new SackStock.Entry("Goblin Egg", Optional.of("GOBLIN_EGG"), 0, true, now))));
        expectBring("");
        stock.set(sacks());
        expectBring(ALL);
        stock.set(sacks("JUNGLE_KEY", "GOBLIN_EGG_GREEN", "PRECURSOR_APPARATUS"));
        expectBring("Jungle Key from sacks");
        assertTrue(panel(true).contains("Goblin Egg ready"));
        inventory("JUNGLE_KEY");
        expectBring("");
        stock.set(sacks());
        inventory("GOBLIN_EGG_BLUE", "PRECURSOR_APPARATUS");
        expectBring("Jungle Key");
        assertTrue(panel(true).contains("Precursor Apparatus ready"));
        chat("✦ You placed the Amethyst Crystal! Keep exploring the Crystal Hollows to find the rest!");
        expectBring("");
    }

    @Test
    void distinctRobotPartsIncludeSacksAndNamedHandIns() {
        values.publish(SackStock.STOCK).set(sacks("SYNTHETIC_HEART"));
        inventory("CONTROL_SWITCH", "CONTROL_SWITCH", "FTX_3070", "ELECTRON_TRANSMITTER");
        expectBring("");
        chat("✦ You placed the Jade Crystal! Keep exploring the Crystal Hollows to find the rest!");
        expectBring("Jungle Key · Goblin Egg · 2 robot parts");
        chat("[NPC] Professor Robot: Thanks for bringing me the FTX 3070! Bring me 5 more components to fix the giant!");
        inventory("CONTROL_SWITCH", "ELECTRON_TRANSMITTER", "ROBOTRON_REFLECTOR");
        expectBring("Jungle Key · Goblin Egg · 1 robot part");
        inventory("CONTROL_SWITCH", "ELECTRON_TRANSMITTER", "ROBOTRON_REFLECTOR", "SUPERLITE_MOTOR");
        expectBring("Jungle Key · Goblin Egg");
        assertTrue(panel(true).contains("Robot parts ready"));
        chat("[NPC] Professor Robot: You've brought me all of the components!");
        inventory();
        expectBring("Jungle Key · Goblin Egg");
    }

    @Test
    void handInsSurviveAMapReset() {
        values.publish(SackStock.STOCK).set(sacks());
        inventory("JUNGLE_KEY", "GOBLIN_EGG", "PRECURSOR_APPARATUS");
        harness.services().triggers().fire(HollowsLocations.EDIT, Map.of("action", "reset"));
        chat("[NPC] Professor Robot: Wait a minute. This will work just fine.");
        inventory("JUNGLE_KEY", "GOBLIN_EGG");
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, ISLAND, null));
        inventory("JUNGLE_KEY", "GOBLIN_EGG");
        board("m1A", "Jungle");
        chat(HEADER, "Topaz Crystal");
        expectBring("");
        assertTrue(panel(true).contains("Professor Robot ready"));
    }

    @Test
    void theEggIsNeededAgainOnceTheScentIsGone() {
        values.publish(SackStock.STOCK).set(sacks());
        inventory("JUNGLE_KEY", "PRECURSOR_APPARATUS");
        board("m1A", "Jungle");
        chat(HEADER, "Topaz Crystal");
        scent("King's Scent I");
        expectBring("");
        scent("");
        expectBring("");
        scent("Ranks, Boosters & MORE! STORE.HYPIXEL.NET");
        expectBring("");
        scent("Active Effects\nHaste II 4m");
        expectBring("Goblin Egg");
    }

    private void scent(String footer) {
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.of(footer),
                List.of(GameText.of("               Info"), GameText.of("Area: Crystal Hollows"))));
        harness.ticks(5);
    }

    @Test
    void handInsSurviveOnlyThisLobbyAndRun() {
        values.publish(SackStock.STOCK).set(sacks());
        inventory("JUNGLE_KEY", "GOBLIN_EGG", "PRECURSOR_APPARATUS");
        board("m1A", "Jungle Temple");
        inventory("GOBLIN_EGG", "PRECURSOR_APPARATUS");
        chat(HEADER, "Topaz Crystal");
        expectBring("");
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.of("King's Scent I"),
                List.of(GameText.of("               Info"), GameText.of("Area: Crystal Hollows"))));
        harness.ticks(5);
        inventory("PRECURSOR_APPARATUS");
        expectBring("");
        chat("[NPC] Professor Robot: Wait a minute. This will work just fine.");
        inventory();
        expectBring("");
        assertTrue(panel(true).contains("Jungle Key used"));
        assertTrue(panel(true).contains("Goblin Egg used"));
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        inventory();
        assertTrue(values.get(CrystalNucleus.BRING).isEmpty());
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, ISLAND, null));
        inventory();
        board("m1A", "Jungle");
        chat(HEADER, "Topaz Crystal");
        expectBring("");
        assertTrue(panel(true).contains("Professor Robot ready"));
        chat("  CRYSTAL NUCLEUS LOOT BUNDLE");
        expectBring("");
        chat(HEADER, "Topaz Crystal");
        expectBring(ALL);
        board("m1A", "Jungle Temple");
        inventory("JUNGLE_KEY");
        inventory();
        expectBring("Goblin Egg · Precursor Apparatus");
        board("m2B", "Jungle");
        inventory();
        chat(HEADER, "Topaz Crystal");
        expectBring(ALL);
    }

    private String panel(boolean expanded) {
        var details = values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED);
        details.set(expanded);
        String text = MiningTest.plain(MiningHud.content(values));
        details.close();
        return text;
    }

    @Test
    void thePanelNamesTheNextStopAndEveryCrystal() {
        board("m1A", "Goblin Queen's Den");
        harness.ticks(5);
        feet = feet.add(0, 0, 30);
        harness.ticks(5);
        feet = feet.add(0, 0, -12);
        harness.ticks(5);
        chat(HEADER, "Topaz Crystal", "✦ You placed the Sapphire Crystal! Keep exploring the Crystal Hollows to find the rest!");
        String normal = panel(false);
        assertTrue(normal.contains("Nucleus crystals 2/5"), normal);
        assertTrue(normal.contains("Next stop Goblin Queen's Den · 12 m"), normal);
        assertFalse(normal.contains("place known"), normal);
        String all = panel(true);
        for (String row : List.of("Topaz Found", "Sapphire Placed", "Amber Missing · place known", "Jade Missing · place not found"))
            assertTrue(all.contains(row), row + "\n" + all);
        chat(HEADER, "Amber Crystal", HEADER, "Jade Crystal", HEADER, "Amethyst Crystal");
        assertTrue(panel(false).contains("Next stop Nucleus"), panel(false));
    }
}
