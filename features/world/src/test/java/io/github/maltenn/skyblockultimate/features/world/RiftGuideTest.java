package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftGuide.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftGuideTest {
    private static final Id CARD = Id.of("world.rift_guide");
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now = 1000;
    private final List<Map<String, Object>> completed = new ArrayList<>();
    private final List<Map<String, Object>> changes = new ArrayList<>();

    @BeforeEach
    void boot() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(OBJECTIVE_DONE, changes::add);
        triggers.listen(COMPLETE, completed::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        profile(1);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void island(String name) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null)); }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test
    void snapshotsMarksHudAndTransitions() {
        assertTrue(values.get(DONE).isEmpty());
        assertTrue(game.hud().widgets().contains(CARD));
        var main = open("Rift Guide", slot(3, "First Steps (0/8)", "Progress: 0/8"),
                slot(5, "Other", "2/2"), slot(7, "Enigma Souls", "1/52"));
        assertEquals(10L, values.get(TOTAL).orElseThrow());
        assertEquals("8", mark(main, 3).orElseThrow().text().orElseThrow());
        assertTrue(mark(main, 5).isEmpty());
        assertTrue(mark(main, 7).isEmpty());
        area("Wyld Woods");
        var first = slot(1, "✔ Start", "Completed!", "Reward");
        var sub = open("Rift Guide ➜ First Steps", first,
                slot(2, "Explore", "Visit Wyld Woods", "Completed", "✗ Not yet complete", "Reward"));
        assertTrue(mark(sub, 1).isEmpty());
        assertEquals("!", mark(sub, 2).orElseThrow().text().orElseThrow());
        assertEquals(0x50BB9AF7, mark(sub, 2).orElseThrow().highlight().orElseThrow());
        assertEquals(3L, values.get(DONE).orElseThrow());
        assertEquals(4L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals(1L, values.get(CATEGORIES_LEFT).orElseThrow());
        assertEquals(1L, values.get(LEFT_HERE).orElseThrow());
        assertEquals("Explore", values.get(NEXT).orElseThrow());
        String text = hud();
        assertTrue(text.contains("3/4") && text.contains("Explore"), text);
        area("Dreadfarm");
        assertTrue(values.get(LEFT_HERE).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(changes.isEmpty());
        var last = slot(2, "✔ Explore", "Visit Wyld Woods", "Completed");
        open("First Steps ➜ Rift Guide", first, last);
        game.accept(new Facts.MenuContents(1, List.of(first, last)));
        assertEquals(List.of(Map.of("category", "First Steps", "name", "Explore", "zone", "Wyld Woods",
                "done", 4L, "total", 4L)), changes);
        assertEquals(List.of(Map.of("total", 4L)), completed);
        assertTrue(values.get(NEXT).isEmpty());
        area("Wyld Woods");
        assertEquals(0L, values.get(LEFT_HERE).orElseThrow());
    }

    @Test
    void groupsNoticesAndCyclesOverflowLocally() {
        List<Alerts.Sound> sounds = new ArrayList<>();
        game.services().setOutput(new ClientOutput() {
            @Override public void chat(String text) {
                // The settings check after each test pastes nonsense into the imports, and they answer.
                if (!text.contains("in that text")) fail(text);
            }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        var line = ValueKey.of("sbu.alert.line", String.class);
        open("Rift Guide", slot(1, "Story", "0/2"), slot(2, "History", "0/1"), slot(3, "More", "0/1"));
        area("Dreadfarm");
        open("Story ➜ Rift Guide", slot(1, "Visit Dreadfarm", "Incomplete"), slot(2, "Explore", "Incomplete"));
        assertTrue(values.get(line).isEmpty());
        assertTrue(hud().contains("1/2"));
        assertTrue(game.hud().click(CARD));
        String second = hud();
        assertTrue(second.contains("History") && second.contains("More"), second);
        open("Story ➜ Rift Guide", slot(1, "Visit Dreadfarm", "Done"), slot(2, "Explore", "Done"));
        assertEquals("Rift Guide: 2 done (2/4)", values.get(line).orElseThrow());
        assertEquals(List.of(Alerts.Sound.PING), sounds);
        assertEquals(2, changes.size());
        assertEquals("", changes.getLast().get("zone"));
        assertTrue(completed.isEmpty());
    }

    @Test
    void navigationAndStorage() {
        var objective = slot(2, "Explore", "Not completed yet!");
        open("SkyBlock Menu", objective);
        assertTrue(values.get(TOTAL).isEmpty());
        open("Story", objective, slot(37, "Go Back", "To Rift Guide"));
        game.accept(new Facts.MenuClosed(1));
        profile(2);
        assertTrue(values.get(NEXT).isEmpty());
        profile(1);
        assertEquals("Explore", values.get(NEXT).orElseThrow());
        game.services().flush();
        clean();
        now += 90_000_000;
        boot();
        assertEquals("Explore", values.get(NEXT).orElseThrow());
        assertTrue(hud().contains("Read 25h ago"));
        assertTrue(changes.isEmpty());
        assertTrue(completed.isEmpty());
    }

    @Test
    void tickInTheNameMarksAnEntryDone() {
        open("Rift Guide", slot(1, "Story", "0/2"));
        var page = open("Story ➜ Rift Guide", slot(1, "✔ Visit Dreadfarm", "Reward"),
                slot(2, "Explore", "✖ Not completed yet!"));
        assertTrue(mark(page, 1).isEmpty());
        assertEquals("!", mark(page, 2).orElseThrow().text().orElseThrow());
    }

    @Test
    void enigmaOwnsItsPages() {
        var souls = open("Rift Guide ➜ Enigma Souls", slot(1, "Enigma: Hidden", "Incomplete"),
                slot(9, "Back to Rift Guide"));
        assertEquals("?", mark(souls, 1).orElseThrow().text().orElseThrow());
        settings.set(EnigmaSouls.MENU_MARKS, false);
        assertTrue(mark(souls, 1).isEmpty());
        assertTrue(values.get(TOTAL).isEmpty());
    }

    @Test
    void liveSettingsIslandAndDisable() {
        var overview = open("Rift Guide", slot(1, "Story", "25%"));
        assertEquals("75%", mark(overview, 1).orElseThrow().text().orElseThrow());
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        var page = open("Story ➜ Rift Guide", slot(1, "Visit", "Incomplete"));
        settings.set(COLOR, "44112233");
        assertEquals(0x44112233, mark(page, 1).orElseThrow().highlight().orElseThrow());
        settings.set(MENU_MARKS, false);
        settings.set(HUD, false);
        assertTrue(mark(page, 1).isEmpty());
        assertFalse(game.hud().widgets().contains(CARD));
        settings.set(HUD, true);
        settings.set(MENU_MARKS, true);
        assertTrue(mark(page, 1).isPresent());
        island("hub");
        assertFalse(game.hud().widgets().contains(CARD));
        assertTrue(mark(page, 1).isEmpty());
        island("rift");
        var again = open("Story ➜ Rift Guide", slot(1, "Visit", "Incomplete"));
        settings.set(Setting.toggle("world.rift_guide.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(mark(again, 1).isEmpty());
        assertFalse(game.hud().widgets().contains(CARD));
        assertTrue(values.get(TOTAL).isEmpty());
    }

    @Test
    void anObjectiveIsSentOnlyWhereItSaysSo() {
        assertEquals("Roy", RiftGuidePlaces.find("Talk to Roy", List.of()).orElseThrow().name());
        assertEquals("Roy", RiftGuidePlaces.find("A lonely man", List.of("Speak with", "Roy in the Black Lagoon.")).orElseThrow().name());
        assertEquals("Wizard Tower", RiftGuidePlaces.find("Visit the Wizard Tower", List.of()).orElseThrow().name());
        assertEquals("Stillgore Château", RiftGuidePlaces.find("Enter Stillgore Chateau!", List.of()).orElseThrow().name());
        assertEquals("The Prince", RiftGuidePlaces.find("Find the Prince", List.of()).orElseThrow().name());
        assertEquals("Bacte", RiftGuidePlaces.find("Defeat Bacte", List.of()).orElseThrow().name());
        for (String none : List.of("Visit the Wizard", "Roy", "Roy's favour", "Talk to Roy's dog", "Press the Button",
                "Find a Mole", "Find deer", "Talk to Royal", "Talk to Roy and visit Village Plaza",
                "Talk to Detective Amog", "Talk to Ubik Von Neumann", "Earn 500 Motes"))
            assertTrue(RiftGuidePlaces.find(none, List.of()).isEmpty(), none);
    }

    @Test
    void aClickLeadsToAnOpenObjective() {
        game.services().setPlayerPosition(new io.github.maltenn.skyblockultimate.api.world.PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> feet() {
                return Optional.of(new io.github.maltenn.skyblockultimate.api.world.Vec3(-50, 122, 72));
            }
        });
        area("Wizard Tower");
        var menu = open("Rift Guide ➜ First Steps", slot(1, "✔ Talk to Reed", "Completed!"),
                slot(2, "Talk to Roy", "✗ Not yet complete"), slot(3, "Talk to Tel Kar", "✗ Not yet complete"),
                slot(4, "Visit the Wizard Tower", "✗ Not yet complete"), slot(5, "Earn Motes", "✗ Not yet complete"));
        String panel = panel(menu).toString();
        assertTrue(panel.contains("Roy") && panel.contains("Tel Kar"), panel);
        assertFalse(panel.contains("Reed") || panel.contains("Wizard Tower") || panel.contains("Motes"), panel);
        assertTrue(panel.indexOf("Tel Kar") < panel.indexOf("Roy"), "nearest first: " + panel);
        var target = ValueKey.of("world.area_target", String.class);
        click(menu, 1);
        assertEquals("Roy", values.get(target).orElseThrow());
        assertTrue(panel(menu).toString().contains("On the way"));
        settings.set(PLACES, false);
        assertFalse(panel(menu).toString().contains("Click for the way"));
        settings.set(PLACES, true);
        // A warp ends the line and the list.
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(values.get(target).isEmpty());
        game.warp("mini3C", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        menu = open("Rift Guide ➜ First Steps", slot(2, "Earn Motes", "✗ Not yet complete"));
        assertFalse(panel(menu).toString().contains("Click for the way"));
        assertTrue(values.get(target).isEmpty());
    }

    private String panel(Menu menu) {
        var panels = game.services().menuPanels();
        panels.refresh();
        var size = panels.update(new io.github.maltenn.skyblockultimate.api.item.MenuContents(Optional.of(menu), List.of()),
                io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN,
                new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer()));
        var canvas = new TextCanvas((int) size.width() + 1, (int) size.height() + 1);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    /** Presses the line of the list with this number. */
    private void click(Menu menu, int line) {
        panel(menu);
        var seen = new java.util.LinkedHashSet<io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        for (int y = 0; y < 200; y++) game.services().menuPanels().partAt(20, y).ifPresent(seen::add);
        List.copyOf(seen).get(line).local().orElseThrow().run();
    }
}
