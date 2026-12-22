package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraPerks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraPerksTest {
    @TempDir Path dir;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    private void start(boolean enable) {
        game = ReplayHarness.withServices(dir, InstantSource.system(),
                feature -> feature.id().value().equals("combat.kuudra_perks") && (enable || feature.enabledByDefault()),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private Menu contents() {
        game.accept(new Facts.MenuContents(1, List.of(item(10, "Steady Hands"), item(11, "Mining Frenzy"),
                item(12, "Fresh Tools"), item(13, "Bomberman"), item(14, " "),
                new SlotItem(15, "minecraft:black_stained_glass_pane", null, 1, GameText.of("Bomberman"), List.of()))));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private static SlotItem item(int slot, String name) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name), List.of());
    }

    private Menu open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        return contents();
    }

    private Optional<SlotDecoration> mark(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void offByDefaultAndCatalogued() {
        start(false);
        assertTrue(mark(open("Perk Menu"), 10).isEmpty());
        assertFalse(game.services().slotOverlays().hasMenuSlotProviders());
        assertTrue(values.get(DIMMED).isEmpty());
        for (var pattern : List.of(KuudraPerkPatterns.TITLE, KuudraPerkPatterns.PERK)) {
            var entry = game.session().patterns().entries().stream()
                    .filter(e -> e.declared().key().equals(pattern.key())).findFirst().orElseThrow();
            assertEquals(Confidence.OBSERVED, entry.confidence());
            assertEquals("Odin RemovePerks.kt", entry.source());
        }
    }

    @Test
    void lateContentsAndLiveSettings() {
        start(true);
        game.accept(new Facts.MenuOpened(1, GameText.of("Perk Menu"), 54));
        assertEquals(Optional.of(0L), values.get(DIMMED));
        var menu = contents();
        assertEquals(Optional.of(3L), values.get(DIMMED));
        for (int slot : List.of(10, 11, 13)) assertEquals(Optional.of(SlotDecoration.highlight(0x8C000000)), mark(menu, slot));
        for (int slot : List.of(12, 14, 15)) assertTrue(mark(menu, slot).isEmpty());
        settings.set(STRENGTH, 20L);
        assertEquals(Optional.of(SlotDecoration.highlight(0x33000000)), mark(menu, 10));
        settings.set(STUN, false);
        assertTrue(mark(menu, 11).isEmpty());
        settings.set(KEEP, "Steady Hands");
        assertTrue(mark(menu, 10).isEmpty());
        settings.set(ALSO_DIM, "Fresh Tools");
        assertTrue(mark(menu, 12).isPresent());
        assertEquals(Optional.of(2L), values.get(DIMMED));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(DIMMED).isEmpty());
    }

    @Test
    void onlyInPerkMenuInKuudra() {
        start(true);
        assertTrue(mark(open("Perk Menu 2"), 10).isEmpty());
        assertTrue(values.get(DIMMED).isEmpty());
        for (String island : List.of("crimson_isle", "hub")) {
            location(island);
            assertTrue(mark(open("Perk Menu"), 10).isEmpty());
            assertTrue(values.get(DIMMED).isEmpty());
        }
    }

    @Test
    void warpDropsOpenMenu() {
        start(true);
        var old = open("Perk Menu");
        assertTrue(mark(old, 10).isPresent());
        game.warp("mini2B", "kuudra", "Apple", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        assertTrue(mark(old, 10).isEmpty());
        assertTrue(values.get(DIMMED).isEmpty());
        assertTrue(mark(open("Perk Menu"), 10).isPresent());
        assertEquals(Optional.of(3L), values.get(DIMMED));
    }
}
