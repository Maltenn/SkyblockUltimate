package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ProfileViewerTest {
    private ReplayHarness game;
    private Values values;
    private ClientMenus.Model model;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("everyday.profile"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(2000), only);
        values = game.session().values();
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            model = opened;
            return Optional.of(() -> { opened.closed(); model = null; });
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        join("Apple");
    }

    private void join(String name) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
    }

    private void show(String name) {
        game.services().triggers().fire(ProfileViewer.OPEN, Map.of("profile", name));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test void nothingAndUnknownStayInChat() {
        show("");
        assertNull(model);
        assertTrue(game.alerts().getFirst().contains("/skills"));
        show("Pear");
        assertNull(model);
        assertTrue(game.alerts().getLast().contains("Unknown profile"));
    }

    @Test void lateIdKeepsEarlyReadingsAndSeparatesTwoIds() {
        var widget = new TabWidget("Skills", "Skills", List.of(" Farming 60: MAX"), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(1L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        join("Pear");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(0L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        join("Apple");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.SECTIONS).orElseThrow());
    }

    private static final String ID = "00000000-0000-0000-0000-000000000001";

    private void skills(String line) {
        var widget = new TabWidget("Skills", "Skills", List.of(line), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
    }

    private boolean shows(int tab, String name) {
        show("");
        model.click(tab, 0);
        boolean found = model.items().stream().anyMatch(i -> i.name().equals(name));
        model.click(49, 0);
        return found;
    }

    /** The tab list and worn items can come before the profile name, and nothing repeats them. */
    @Test void readsWhatCameBeforeTheProfileName() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        var level = values.publish(ValueKey.of("skyblock.gems", Long.class));
        level.set(30L);
        join("Apple");
        assertTrue(shows(0, "Gems 30"));
        level.close();
    }

    /** Readings kept under the bare name from an earlier join must not replace newer ones at each warp. */
    @Test void anOldNameOnlySheetDoesNotReturn() {
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        join("Apple");
        skills(" Farming 40: 10%");
        game.ticks(700); // saved under the name, the ID line came late
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        skills(" Farming 45: 10%");
        game.ticks(700);
        game.warp("mini2", "garden", "Apple", ID);
        assertTrue(shows(1, "Farming 45"));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        join("Apple");
        assertFalse(values.get(ProfileViewer.SECTIONS).orElseThrow() > 1, "name-only sheet starts empty");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        assertTrue(shows(1, "Farming 45"));
    }

    @Test void aWarpDoesNotPushOutASavedProfile() {
        game.kernel().settings().set(ProfileViewer.KEPT, 2L);
        game.warp("mini2", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        game.warp("mini3", "hub", "Apple", ID);
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        game.warp("mini4", "hub", "Apple", ID);
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
    }

    @Test void capturesPersistsAndSwitches() {
        var widget = new TabWidget("Skills", "Skills", List.of(" Mining 14: 22,922/75k"), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
        var level = values.publish(ValueKey.of("slayer.level.zombie", Long.class));
        level.set(7L);
        show("");
        assertTrue(values.get(ProfileViewer.ACTIVE).orElseThrow());
        assertEquals(3L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        assertEquals("Apple · Overview", model.title());
        var skills = model.items().stream().filter(i -> i.name().equals("Skills")).findFirst().orElseThrow();
        model.click(skills.slot(), 0);
        assertEquals("Apple · Skills", model.title());
        assertTrue(model.items().stream().anyMatch(i -> i.name().equals("Mining 14")));
        game.ticks(601);
        var saved = game.kernel().settings().get(ProfileViewer.SHEETS);
        assertTrue(saved.contains("Mining"));
        join("Pear");
        assertNull(model);
        assertEquals(0L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        show("apple");
        model.click(2, 0);
        assertTrue(model.items().stream().anyMatch(i -> i.name().equals("Zombie Slayer 7")));
        level.close();
    }
}
