package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class WastedClicksTest {
    private ReplayHarness game;
    private long now = 10_000;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        // Without the helpers: this feature must not need them.
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().value().equals("dungeons.wasted_clicks")).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void open(String title) { game.accept(new Facts.MenuOpened(1, GameText.of(title), 36)); }

    private void order(int... done) {
        var items = new ArrayList<SlotItem>();
        for (int slot = 0; slot < 36; slot++) {
            int number = slot - 9;
            boolean pane = number >= 1 && number <= 4;
            String color = !pane ? "black" : Arrays.stream(done).anyMatch(n -> n == number) ? "lime" : "red";
            items.add(new SlotItem(slot, "minecraft:" + color + "_stained_glass_pane", null, pane ? number : 1,
                    GameText.of("Pane"), List.of()));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private void click(int slot) { game.kernel().events().post(new MenuClick(slot, 0, now)); }

    private void pass(long millis) {
        for (long i = 0; i < millis; i += 50) {
            now += 50;
            game.ticks(1);
        }
    }

    private Optional<SlotDecoration> flash(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().guide(slot, menu).map(SlotOverlays.Guide::mark);
    }

    private int alpha(int slot) { return flash(slot).orElseThrow().highlight().orElseThrow() >>> 24; }

    @Test
    void aWrongSlotFadesAndTheRightOneDoesNot() {
        open("Click in order!");
        order();
        click(10);
        click(12);
        assertTrue(flash(10).isEmpty());
        assertEquals(0xC0, alpha(12));
        pass(200);
        assertEquals(0x60, alpha(12));
        pass(200);
        assertTrue(flash(12).isEmpty());
        order(1);
        // Done already, and the frame.
        click(10);
        click(0);
        assertTrue(flash(10).isPresent());
        assertTrue(flash(0).isPresent());
        assertTrue(flash(11).isEmpty());
        pass(1000);
        assertTrue(game.services().slotOverlays().isEmpty(), "nothing is asked while nothing flashes");
    }

    @Test
    void aClickTheServerNeverTookFlashesOnce() {
        open("Click in order!");
        order();
        click(10);
        pass(550);
        assertTrue(flash(10).isEmpty());
        pass(150);
        assertTrue(flash(10).isPresent());
        pass(1000);
        assertTrue(flash(10).isEmpty());
        click(10);
        pass(100);
        order(1);
        pass(1000);
        assertTrue(flash(10).isEmpty(), "it was taken");
    }

    @Test
    void aSlowLineIsNoLostClickButAWrongSlotStillIs() {
        game.session().values().publish(ValueKey.of("connection.ping", Long.class)).set(450L);
        open("Click in order!");
        order();
        click(10);
        pass(700);
        assertTrue(flash(10).isEmpty());
        click(13);
        assertTrue(flash(13).isPresent());
    }

    @Test
    void itStaysOverTheReopeningAndGoesWithAnotherMenu() {
        open("Click in order!");
        order();
        click(10);
        click(13);
        game.accept(new Facts.MenuClosed(1));
        open("Click in order!");
        order(1);
        assertTrue(flash(13).isPresent());
        open("Chest");
        order();
        assertTrue(flash(13).isEmpty());
        click(13);
        assertTrue(flash(13).isEmpty(), "no terminal");
    }

    @Test
    void halfABoardSaysNothing() {
        open("Click in order!");
        var frame = new SlotItem(0, "minecraft:black_stained_glass_pane", null, 1, GameText.of("Pane"), List.of());
        game.accept(new Facts.MenuContents(1, List.of(frame, new SlotItem(12, "minecraft:red_stained_glass_pane", null, 3,
                GameText.of("Pane"), List.of()))));
        click(0);
        assertTrue(flash(0).isEmpty());
    }

    @Test
    void signForSafeColorsAndOff() {
        game.session().values().publish(Comfort.SAFE_COLORS).set(true);
        open("Click in order!");
        order();
        click(12);
        assertEquals("✖", flash(12).orElseThrow().text().orElseThrow());
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.wasted_clicks.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(flash(12).isEmpty());
    }
}
