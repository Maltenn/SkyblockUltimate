package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeleportPadsTest {
    private static final String LINKED = "✦ Warp To Blue";
    private static final String EMPTY = "✦ No Destination";
    private ReplayHarness harness;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        island();
    }

    private void island() {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dynamic", "Private Island"));
    }

    @AfterEach
    void healthy() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private Optional<Edit> edit(String text) {
        return harness.services().nameTagText().edit(new Tag(1, text, List.of(new Span(text, 5, true))));
    }

    private void open(String title) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void contents(String... names) {
        List<SlotItem> items = new ArrayList<>();
        for (String name : names) {
            items.add(new SlotItem(items.size(), "minecraft:stone", null, 1,
                    GameText.of(name + " Teleport Pad"), List.of()));
        }
        harness.accept(new Facts.MenuContents(1, items));
    }

    private Menu menu() {
        return harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> label(Menu menu, int slot) {
        return harness.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void tagSettings() {
        assertEquals(List.of(new Span("→ Blue", 5, true)), edit(LINKED).orElseThrow().spans());
        settings.set(TeleportPads.ARROW, false);
        assertEquals(List.of(new Span("Blue", 5, true)), edit(LINKED).orElseThrow().spans());
        assertEquals("Not set", edit(EMPTY).orElseThrow().spans().getFirst().text());
        settings.set(TeleportPads.EMPTY, "hide");
        assertTrue(edit(EMPTY).orElseThrow().hidden());
        settings.set(TeleportPads.EMPTY, "game");
        assertTrue(edit(EMPTY).isEmpty());
        settings.set(TeleportPads.TAGS, false);
        assertTrue(edit(LINKED).isEmpty());
    }

    @Test
    void labelsFollowContentsAndSettingsImmediately() {
        open("Set Destination");
        assertTrue(menu().items().isEmpty());
        contents("Base", "One", "1", "Iron Minions");
        Menu original = menu();
        assertEquals(SlotDecoration.text("Bas", 0x55FFFF), label(original, 0).orElseThrow());
        for (int slot : List.of(1, 2)) {
            assertEquals(SlotDecoration.text("1", 0xFFFFFF), label(original, slot).orElseThrow());
        }
        settings.set(TeleportPads.MENU_LABELS, false);
        assertTrue(label(original, 0).isEmpty());
        settings.set(TeleportPads.MENU_LABELS, true);
        assertTrue(label(original, 0).isPresent());
        contents("House", "Base", "Basin");
        // Drawing the new snapshot invalidates the registry's cache for the old menu.
        assertEquals(SlotDecoration.text("Hou", 0x55FFFF), label(menu(), 0).orElseThrow());
        assertTrue(label(original, 0).isEmpty());
        assertTrue(label(menu(), 1).isEmpty());
        assertTrue(label(menu(), 2).isEmpty());
        open("Other");
        contents("Base");
        assertTrue(label(menu(), 0).isEmpty());
    }

    @Test
    void lifecycleAndRules() {
        List<Map<String, Object>> warped = new ArrayList<>();
        List<Map<String, Object>> unset = new ArrayList<>();
        harness.services().triggers().listen(Id.of("world.pad_warped"), warped::add);
        harness.services().triggers().listen(Id.of("world.pad_unset"), unset::add);
        chat();
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", "Hub"));
        open("Set Destination");
        contents("One");
        assertTrue(edit(LINKED).isEmpty());
        assertTrue(label(menu(), 0).isEmpty());
        chat();
        island();
        open("Set Destination");
        contents("One");
        assertTrue(edit(LINKED).isPresent());
        assertTrue(label(menu(), 0).isPresent());
        var enabled = Setting.toggle("world.teleport_pads.enabled", true);
        settings.set(enabled, false);
        harness.kernel().features().refresh();
        assertTrue(edit(LINKED).isEmpty());
        assertTrue(label(menu(), 0).isEmpty());
        chat();
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        assertTrue(label(menu(), 0).isPresent());
        assertEquals(List.of(Map.of("from", "Base", "to", "Minion")), warped);
        assertEquals(List.of(Map.of()), unset);
    }

    private void chat() {
        harness.accept(new Facts.Chat(GameText.of("Warped from the Base Teleport Pad to the Minion Teleport Pad!"), false));
        harness.accept(new Facts.Chat(GameText.of("This Teleport Pad does not have a destination set!"), false));
    }
}
