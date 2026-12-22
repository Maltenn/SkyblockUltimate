package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TabWidgetsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private final List<Object> discoveries = new ArrayList<>();

    @BeforeEach
    void setup() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listen(TabWidgets.NEW, fields -> discoveries.add(fields.get("key")));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void tab(String... lines) {
        var entries = new ArrayList<GameText>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private Id id(String key) { return Id.of("everyday.tab_widgets." + key); }

    private String content(String key) {
        return game.hud().widget(id(key)).content().apply(game.session().values()).toString();
    }

    private void frame() {
        game.hud().frame(new DrawList(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
    }

    @Test
    void fireSalesPointsToDedicatedCard() {
        location("hub");
        tab("Fire Sales: (1)", " Starts in: 45h");
        var sales = game.hud().widget(id("fire_sales"));
        assertTrue(sales.content().apply(sales.previewReader()).toString().contains("Also shown by Fire Sale card"));
    }

    @Test
    void replayWarpAndSilentBaseline() {
        location("hub");
        tab("Skills: 55.3", " Farming: 50", "Profile: Apple", "Bank: 25M");
        assertTrue(content("skills").contains("Farming"));
        assertTrue(content("group_profile").contains("Apple"));
        assertEquals(3L, game.session().values().get(TabWidgets.SECTIONS).orElseThrow());
        location("mining_3");
        tab("Commissions:", " Goblin Slayer: 40%", "Mining Event: Goblin Raid", "Ends in: 5m 30s");
        assertTrue(content("commissions").contains("Goblin Slayer"));
        assertTrue(content("mining_event").contains("5m 30s"));
        assertEquals("Empty[]", content("skills"));
        assertTrue(discoveries.isEmpty(), discoveries.toString());
        tab("Moonlit Rites: 1");
        tab("Moonlit Rites: 2");
        tab("Skills: 55.3");
        tab("Moonlit Rites: 3");
        assertEquals(List.of("moonlit_rites"), discoveries);
        assertEquals(1L, game.session().values().get(TabWidgets.UNKNOWN).orElseThrow());
        location("mining_3");
        tab("Commissions:", " Goblin Slayer: 40%", "Mining Event: Goblin Raid");
        location("garden");
        assertEquals("Empty[]", content("mining_event"));
        tab("Pest Traps: 2/3", "Full Traps: None", "No Bait: None");
        assertEquals(List.of("moonlit_rites"), discoveries);
        assertTrue(content("group_traps").contains("2/3"));
        game.kernel().settings().set(TabWidgets.GROUPS, false);
        assertFalse(game.hud().widgets().contains(id("group_traps")));
        game.kernel().settings().set(TabWidgets.GROUPS, true);
        assertTrue(content("group_traps").contains("2/3"));
        assertEquals(1, game.hud().widgets().stream().filter(id("moonlit_rites")::equals).count());
    }

    @Test
    void hiddenQuietAndCached() {
        location("hub");
        tab("Full Traps: None", "Commissions:", "Skills: 55.3");
        assertEquals("Empty[]", content("full_traps"));
        assertEquals("Empty[]", content("group_traps"));
        assertEquals("Empty[]", content("commissions"));
        var hud = game.hud();
        var key = id("skills");
        frame();
        assertFalse(hud.onScreen(key));
        hud.layout().put(null, key, hud.defaultLayout(key).withHidden(false));
        frame();
        assertTrue(hud.onScreen(key));
        assertEquals(1L, game.session().values().get(TabWidgets.SHOWN).orElseThrow());
        long builds = hud.builds();
        tab("Full Traps: None", "Commissions:", "Skills: 55.3");
        frame();
        assertEquals(builds, hud.builds());
        hud.layout().put(null, key, hud.defaultLayout(key));
        hud.layout().put(Id.of("held"), key, hud.defaultLayout(key).withHidden(false));
        frame();
        assertTrue(game.session().values().get(TabWidgets.SHOWN).isEmpty());
        hud.setHeld(true, false);
        frame();
        assertTrue(hud.onScreen(key));
        assertEquals(1L, game.session().values().get(TabWidgets.SHOWN).orElseThrow());
        hud.setHeld(false, false);
        frame();
        assertFalse(hud.onScreen(key));
    }

    @Test
    void restoreAndCap() {
        var settings = game.kernel().settings();
        settings.set(TabWidgets.SEEN, "pet|Pet;invalid key|Bad");
        settings.set(TabWidgets.MAX_SECTIONS, 16L);
        location("hub");
        var pet = game.hud().widget(id("pet"));
        String preview = pet.content().apply(pet.previewReader()).toString();
        assertTrue(preview.contains("Not in your tab here") && preview.contains("Also shown by Pet card"));
        for (int i = 0; i < 20; i++) tab("Unknown " + i + ":", " NeverSave");
        String seen = settings.get(TabWidgets.SEEN);
        assertEquals(16, seen.split(";").length);
        assertFalse(seen.contains("NeverSave") || seen.contains("pet|"));
        assertTrue(seen.contains("unknown_19|Unknown 19"));
        discoveries.clear();
        tab("Unknown 1: back");
        assertTrue(discoveries.isEmpty());
        assertFalse(settings.get(TabWidgets.RETIRED).contains("Unknown"));
    }

    @Test
    void duplicateOnlyUpdateAndCommand() {
        location("hub");
        tab("Moonlit Rites: 1", "Moonlit Rites: 2");
        tab("Moonlit Rites: 1", "Moonlit Rites: 3");
        assertTrue(content("moonlit_rites_2").contains("text=3"));
        tab("Powders:", " Mithril: 20", " Gemstone: 30");
        game.services().triggers().fire(TabWidgets.COMMAND, Map.of("args", "lines powders gemstone"));
        assertFalse(content("powders").contains("Mithril"));
        assertTrue(content("powders").contains("Gemstone"));
        game.services().triggers().fire(TabWidgets.COMMAND, Map.of("args", "lines nope all"));
        assertTrue(game.alerts().toString().contains("No tab section \"nope\" seen yet."));
    }

    @Test
    void partyNamesStayLocalAndMasked() {
        location("hub");
        tab("Party (4)", " PrivateName", "Dungeon Player 1: PrivateName", " PrivateName");
        try (var mode = game.session().values().publish(DisplayMasks.STREAMER)) {
            mode.set(true);
            for (String key : List.of("party", "dungeon_player_1", "group_dungeon_party"))
                assertFalse(content(key).contains("PrivateName"));
            game.services().triggers().fire(TabWidgets.COMMAND, Map.of("args", ""));
            assertFalse(game.alerts().toString().contains("PrivateName"));
        }
        assertFalse(game.kernel().settings().get(TabWidgets.SEEN).contains("PrivateName"));
    }
}
