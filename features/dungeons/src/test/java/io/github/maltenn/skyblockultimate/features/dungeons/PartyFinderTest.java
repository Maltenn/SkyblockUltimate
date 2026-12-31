package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.PartyFinderPatterns.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.PartyVerdict.Status.DUPLICATE;
import static io.github.maltenn.skyblockultimate.features.dungeons.PartyVerdict.Status.MATCH;
import static io.github.maltenn.skyblockultimate.features.dungeons.PartyVerdict.Status.NEUTRAL;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerNotes;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartyFinderTest {
    private static final String HOST = "JohnRealNoob's Party";
    private static final String CATA = "Dungeon: The Catacombs";
    private static final String ARCHER = " 4sn_: Archer (29)";
    private static final String MAGE = " Skept1x: Mage (35)";

    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        assertEquals("catacombs_gate", MenuTypes.recognise(catalog, "Catacombs Gate").orElseThrow().type());
        catalog.observed("SkyHanni DungeonFinderFeatures.kt", PARTY, DUNGEON, FLOOR, MEMBER, NOTE,
                BLOCKED, CARRY, PRICE, NONPUG, SELECTOR, SELECTED);
        catalog.observed("Skyblocker PartyEntry.java", REQUIREMENT);
        for (var entry : catalog.entries()) {
            var pattern = entry.declared();
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }
        for (String name : List.of("Refresh", "Create Party")) assertFalse(PARTY.compiled().matcher(name).matches());
        for (String line : List.of("Members:", " Empty", "Note: Mage (40)")) {
            assertFalse(MEMBER.compiled().matcher(line).matches());
        }
        assertFalse(BLOCKED.compiled().matcher(" Requires: x").matches());
        assertTrue(PartyFinderLore.selected(List.of("Currently Selected: Mage")).isEmpty());
        assertTrue(PartyFinderLore.parse(HOST, List.of("Dungeon: Kuudra", ARCHER)).isEmpty());
        assertTrue(PartyFinderLore.parse(HOST, List.of("Floor: Floor VII", ARCHER)).isEmpty());
    }

    private static PartyListing listing(String... lines) {
        var lore = new ArrayList<>(List.of(CATA, "Floor: Floor VII", ARCHER));
        lore.addAll(List.of(lines));
        return PartyFinderLore.parse(HOST, lore).orElseThrow();
    }

    @Test
    void floorsAndRoster() {
        var members = MEMBER.examples();
        for (int count = 1; count <= 5; count++) {
            var lore = new ArrayList<>(List.of("Dungeon: Master Mode The Catacombs", "Floor: Floor 5", "Members:"));
            lore.addAll(members.subList(0, count));
            while (lore.size() < 8) lore.add(" Empty");
            var party = PartyFinderLore.parse(HOST, lore).orElseThrow();
            assertEquals(count, party.members().size());
            assertEquals(count < 5, party.open());
            assertEquals("M5", party.floor());
            assertTrue(party.master());
        }
        assertEquals("F7", listing().floor());
        assertEquals("E", listing("Floor: Entrance").floor());
        assertEquals("JohnRealNoob", listing().leader());
        assertEquals(29, listing().members().getFirst().level());
    }

    @Test
    void noteNeedsBothSignals() {
        assertTrue(listing("Note: 250k comp carry").carry());
        assertTrue(listing("Note: 3m comp carry").carry());
        assertFalse(listing("Note: free carry").carry());
        assertFalse(listing("Note: 3m completion").carry());
        assertTrue(listing("Note: perm VC").nonPug());
        assertFalse(listing("Note: permission").nonPug());
    }

    @Test
    void verdictPriority() {
        var own = new OwnClasses();
        assertEquals(NEUTRAL, PartyVerdict.assess(listing(), own).status());
        own.select(DungeonClass.MAGE);
        assertEquals(MATCH, PartyVerdict.assess(listing(), own).status());
        var restricted = listing("Class Level Required: 20");
        assertEquals(NEUTRAL, PartyVerdict.assess(restricted, own).status());
        own.learn(DungeonClass.MAGE, 19);
        assertEquals(NEUTRAL, PartyVerdict.assess(restricted, own).status());
        own.learn(DungeonClass.MAGE, 20);
        assertEquals(MATCH, PartyVerdict.assess(restricted, own).status());
        assertEquals(NEUTRAL, PartyVerdict.assess(listing("Dungeon Level Required: 24"), own).status());
        var duplicate = PartyVerdict.assess(listing(MAGE, " Another: Mage (41)"), own);
        assertEquals(DUPLICATE, duplicate.status());
        assertEquals(2, duplicate.copies());
        assertFalse(duplicate.missing().contains(DungeonClass.MAGE));
        assertEquals(PartyVerdict.Status.BLOCKED,
                PartyVerdict.assess(listing(MAGE, "Requires a Class at Level 25!"), own).status());
        assertEquals(NEUTRAL, PartyVerdict.assess(listing(ARCHER, ARCHER, ARCHER, ARCHER), own).status());
    }

    @Test
    void remembersOnlyOwnLevels() {
        var own = new OwnClasses();
        own.select(DungeonClass.TANK);
        assertFalse(own.tab("Empa", "[319] Empa_ α (Mage XXXIV)"));
        assertTrue(own.tab("Empa_", "[319] Empa_ α (Mage XXXIV)"));
        assertFalse(own.tab("Empa_", "Empa_ (DEAD)"));
        own.learn(DungeonClass.TANK, 13);
        var restored = OwnClasses.decode(own.encode());
        assertEquals(DungeonClass.TANK, restored.selected().orElseThrow());
        assertEquals(34, restored.level(DungeonClass.MAGE));
        assertEquals(13, restored.level(DungeonClass.TANK));
        assertEquals(-1, restored.level(DungeonClass.HEALER));
        assertTrue(OwnClasses.decode("v2:mage").selected().isEmpty());
        assertEquals(-1, OwnClasses.decode("v1:mage:mage=oops").level(DungeonClass.MAGE));
    }

    private ReplayHarness game;
    private Values values;

    private void start(Path folder) {
        game = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("dungeon_hub");
        profile(1);
    }

    private void travel(String island) {
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, island, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id), false));
    }

    private static SlotItem icon(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lines).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        contents(items);
    }

    private void contents(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void gate() {
        open("Catacombs Gate", icon(45, "Class", "View and select a dungeon class.", "Currently Selected: Mage"));
    }

    @Test
    void profilesAndGate(@TempDir Path folder) {
        start(folder);
        gate();
        assertEquals("Mage", values.get(PartyFinder.SELECTED).orElseThrow());
        profile(2);
        assertTrue(values.get(PartyFinder.SELECTED).isEmpty());
        travel("hub");
        gate();
        assertTrue(values.get(PartyFinder.SELECTED).isEmpty());
        profile(1);
        assertEquals("Mage", values.get(PartyFinder.SELECTED).orElseThrow());
    }

    @Test
    void localNameFlowsThroughServicesWithoutRequests(@TempDir Path folder) {
        start(folder);
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Skept1x"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { throw new AssertionError("Unexpected request"); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        gate();
        var level = ValueKey.of("dungeons.class_level_mage", Long.class);
        var restricted = icon(13, HOST, CATA, ARCHER, "Class Level Required: 35");
        open("Party Finder", restricted, icon(12, "Self's Party", CATA, MAGE));
        assertEquals(35L, values.get(level).orElseThrow());
        assertEquals(1L, values.get(PartyFinder.MATCHES).orElseThrow());
        assertTrue(panel(13).contains("Class 35 ✓"));
        assertTrue(values.get(ValueKey.of("dungeons.class_level_archer", Long.class)).isEmpty());
        travel("dungeon");
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("[319] Skept1x α (Mage XXXVI)"))));
        game.ticks(21);
        assertEquals(36L, values.get(level).orElseThrow());
        profile(2);
        assertTrue(values.get(level).isEmpty());
        profile(1);
        assertEquals(36L, values.get(level).orElseThrow());
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String panel(int slot) {
        var panels = game.services().menuPanels();
        panels.hover(menu(), menu().item(slot).orElseThrow(), false, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 80);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void aLeaderAmongTheMembersIsNamedOnce(@TempDir Path folder) {
        start(folder);
        travel("hub");
        open("Party Finder", icon(12, "4sn_'s Party", CATA, "Floor: Floor VII", ARCHER));
        String card = panel(12);
        assertEquals(card.indexOf("4sn_"), card.lastIndexOf("4sn_"), card);
        assertTrue(card.contains("F7") && card.contains("1/5"), card);
    }

    @Test
    void theHoverSaysWhoYouKnow(@TempDir Path folder) {
        start(folder);
        travel("hub");
        profile(2);
        open("Party Finder", icon(12, "4sn_'s Party", CATA, "Floor: Floor VII", ARCHER, MAGE));
        assertFalse(panel(12).contains("together"));
        profile(1);
        game.kernel().services().get(Trackers.class).tracker(Id.of("dungeons.run_log")).setLabel("runs",
                "1\n5 F7 300 300 S+ 1 -1 0 -1 M 4sn_\n4 F7 300 300 S+ 1 -1 0 -1 M 4sn_");
        profile(2);
        profile(1);
        open("Party Finder", icon(12, "4sn_'s Party", CATA, "Floor: Floor VII", ARCHER, MAGE));
        values.publish(PlayerNotes.KEY).set(new PlayerNotes(Map.of("skept1x", "good healer")));
        String card = panel(12);
        assertTrue(card.contains("2 runs together · last F7 S+") && card.contains("good healer"), card);
        values.publish(DisplayMasks.STREAMER).set(true);
        card = panel(12);
        assertFalse(card.contains("together") || card.contains("healer"), card);
    }

    @Test
    void replay(@TempDir Path folder) {
        start(folder);
        gate();
        travel("hub");
        List<Map<String, Object>> events = new ArrayList<>();
        game.kernel().services().get(Triggers.class).listen(PartyFinder.MATCH, events::add);
        var one = icon(12, HOST, CATA, "Floor: Floor VII", ARCHER, "Note: 3m comp carry");
        var two = icon(13, "Next's Party", CATA, "Floor: Floor V", ARCHER);
        var kuudra = icon(14, "Other's Party", "Dungeon: Kuudra", ARCHER);
        open("Party Finder", one, kuudra);
        assertTrue(values.get(PartyFinder.OPEN).orElseThrow());
        assertEquals(1L, values.get(PartyFinder.MATCHES).orElseThrow());
        var slots = game.services().slotOverlays();
        var mark = slots.menuSlotDecoration(menu().item(12).orElseThrow(), menu()).orElseThrow();
        assertEquals("F7", mark.text().orElseThrow());
        assertEquals(MATCH.tint, mark.highlight().orElseThrow());
        assertTrue(slots.menuSlotDecoration(menu().item(14).orElseThrow(), menu()).isEmpty());
        String card = panel(12);
        for (String word : List.of("JohnRealNoob", "Missing", "Carry")) {
            assertTrue(card.contains(word), card);
        }
        assertFalse(card.contains("29"), "the game's own tooltip lists the members");
        assertTrue(events.isEmpty());
        contents(one, two);
        contents(two, one);
        assertEquals(List.of(Map.of("leader", "Next", "floor", "F5")), events);
        open("Party Finder", two, one);
        assertEquals(1, events.size());
        travel("dungeon");
        open("Party Finder", one, two);
        assertEquals(1, events.size());
        open("Party Finder", icon(12, HOST, CATA, MAGE, "Dungeon Level Required: 24"));
        assertTrue(panel(12).contains("2× Mage"));
        assertTrue(panel(12).contains("Catacombs 24"));
        game.kernel().services().get(Settings.class).set(PartyFinder.PANEL, false);
        assertFalse(panel(12).contains("Mage"));
        open("Other", one);
        assertFalse(values.get(PartyFinder.OPEN).orElseThrow());
        assertTrue(slots.menuSlotDecoration(menu().item(12).orElseThrow(), menu()).isEmpty());
    }

    @Test
    void ownLevelsFromTheDungeoneeringMenu(@TempDir Path folder) {
        start(folder);
        gate();
        var restricted = icon(13, HOST, CATA, ARCHER, "Dungeon Level Required: 24", "Class Level Required: 20");
        open("Party Finder", restricted);
        assertEquals(0L, values.get(PartyFinder.MATCHES).orElseThrow());
        assertFalse(panel(13).contains("Catacombs 24 ✓"));
        open("Dungeoneering", icon(12, "Catacombs XXX"), icon(30, "Mage XX ✯"), icon(31, "Archer 19"));
        open("Party Finder", restricted);
        assertEquals(1L, values.get(PartyFinder.MATCHES).orElseThrow());
        assertTrue(panel(13).contains("Catacombs 24 ✓"), panel(13));
        open("Party Finder", icon(13, HOST, CATA, ARCHER, "Dungeon Level Required: 31"));
        assertEquals(0L, values.get(PartyFinder.MATCHES).orElseThrow());
        assertTrue(panel(13).contains("Catacombs 31 ✗"));
        profile(2);
        gate();
        open("Party Finder", restricted);
        assertFalse(panel(13).contains("Catacombs 24 ✓"), "another profile has its own level");
    }

    @Test
    void catacombsLevelIsKept() {
        var own = new OwnClasses();
        own.select(DungeonClass.MAGE);
        assertTrue(own.menu("The Catacombs 24"));
        assertFalse(own.menu("Catacombs 24"));
        assertFalse(own.menu("Catacombs Gate"));
        assertEquals(24, OwnClasses.decode(own.encode()).catacombs());
        assertEquals(-1, OwnClasses.decode("v1:mage:mage=30").catacombs());
    }

    @Test
    void aPartyThatIsNotRedProvesTheLevel(@TempDir Path folder) {
        start(folder);
        gate();
        var fits = icon(13, HOST, CATA, ARCHER, "Dungeon Level Required: 24");
        // Only "Requires a Class at Level 25!" is proven. That a level lock starts the same way is assumed.
        var red = icon(14, "Next's Party", CATA, ARCHER, "Dungeon Level Required: 36", "Requires Catacombs Level 36!");
        open("Party Finder", fits, icon(14, "Next's Party", CATA, ARCHER, "Dungeon Level Required: 36", "Requires a Class at Level 25!"));
        assertEquals(0L, values.get(PartyFinder.MATCHES).orElseThrow(), "a class lock says nothing about Catacombs");
        open("Party Finder", fits);
        assertEquals(0L, values.get(PartyFinder.MATCHES).orElseThrow(), "no red party yet, so nothing is proven");
        open("Party Finder", fits, red);
        assertEquals(1L, values.get(PartyFinder.MATCHES).orElseThrow());
        assertTrue(panel(13).contains("Catacombs 24 ✓"), panel(13));
        assertTrue(panel(14).contains("Catacombs 36 ✗"), panel(14));
        open("Party Finder", icon(13, HOST, CATA, ARCHER, "Dungeon Level Required: 20"), red);
        assertTrue(panel(13).contains("Catacombs 20 ✓"), "a lower party takes nothing back");
        profile(2);
        gate();
        open("Party Finder", fits);
        assertEquals(0L, values.get(PartyFinder.MATCHES).orElseThrow());
    }

    @Test
    void theNextFloorCardSharesItsLevel(@TempDir Path folder) {
        start(folder);
        gate();
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.next_floor.enabled", true), false);
        game.kernel().features().refresh();
        values.publish(CataProgress.KEY).set(new CataProgress(30, -1, -1, "", 0, 5, ""));
        open("Party Finder", icon(13, HOST, CATA, ARCHER, "Dungeon Level Required: 24"));
        assertTrue(panel(13).contains("Catacombs 24 ✓"), panel(13));
    }
}
