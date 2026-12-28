package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class BeaconTunerTest {
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.EPOCH;
    private int watches;
    private final List<Alerts.Sound> alerts = new ArrayList<>();
    private final List<Map<String, Object>> tuned = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.beacon"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void chat(String text) {}
            @Override public void sound(Alerts.Sound sound) { alerts.add(sound); }
        });
        game.services().triggers().listen(Id.of("foraging.beacon_tuned"), tuned::add);
        game.services().triggers().listen(Id.of("foraging.beacon_ready"), ready::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("galatea");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Tune Frequency"), 54));
        change(1, 10, "White");
    }

    private void change(int target, int own, String color) {
        var items = BeaconBoardTest.layout(0, false, color).stream().map(i ->
                new SlotItem(i.slot() == 1 ? target : i.slot() == 10 ? own : i.slot(),
                        i.itemId(), null, 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList())).toList();
        game.accept(new Facts.MenuContents(1, items));
    }

    private Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private void beat(int target, int own) {
        now = now.plusMillis(250);
        change(target, own, "White");
        game.kernel().events().post(new SoundHeard("minecraft:block.note_block.bass",
                0.9f, 1, new Vec3(0, 0, 0), false, now.toEpochMilli()));
        now = now.plusMillis(150);
        game.ticks(3);
    }

    private void play() {
        for (int i = 2; i <= 4; i++) {
            beat(i - 1, i + 9);
            beat(i, i + 9);
        }
    }

    @Test
    void liveContentsDriveValuesOverlaysAndSingleCompletion() {
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                assertEquals(Set.of("minecraft:block.note_block.bass"), ids);
                watches++;
                return () -> watches--;
            }
        });
        open();
        assertEquals(1, watches);
        assertEquals(3L, values.get(BeaconTuner.COLOR).orElseThrow());
        assertEquals("3→", overlay(18).orElseThrow().text().orElseThrow());
        assertTrue(overlay(1).orElseThrow().highlight().isPresent());
        play();
        assertEquals(2L, values.get(BeaconTuner.MATCHED).orElseThrow());
        assertEquals("Light Blue 3 Normal", values.get(BeaconTuner.TARGET).orElseThrow());
        change(4, 13, "Light Blue");
        assertEquals("✓", overlay(18).orElseThrow().text().orElseThrow());
        assertEquals(0L, values.get(BeaconTuner.COLOR).orElseThrow());
        assertEquals("tuned", values.get(BeaconTuner.STATE).orElseThrow());
        game.kernel().services().get(Settings.class).set(BeaconTuner.SLOT_TEXT, false);
        assertTrue(overlay(18).orElseThrow().text().isEmpty());
        change(5, 13, "Light Blue");
        assertEquals(1, tuned.size());
        assertEquals("plain", tuned.getFirst().get("set"));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(0, watches);
        assertTrue(values.get(BeaconTuner.MATCHED).isEmpty());
        assertTrue(values.get(BeaconTuner.PITCH).isEmpty());
    }

    @Test
    void unavailableSoundsAndIslandScope() {
        location("foraging_2");
        open();
        play();
        assertEquals(0L, values.get(BeaconTuner.SPEED).orElseThrow());
        assertEquals("listening", values.get(BeaconTuner.STATE).orElseThrow());
        assertTrue(values.get(BeaconTuner.PITCH).isEmpty());
        location("hub");
        open();
        assertTrue(values.get(BeaconTuner.COLOR).isEmpty());
        assertTrue(overlay(18).isEmpty());
    }

    private void tab(String text) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("Info"),
                GameText.of("Moonglade Beacon:"), GameText.of(" Cooldown: " + text))));
    }

    @Test
    void firstReadingTravelAndThrottle() {
        tab("AVAILABLE");
        assertTrue(ready.isEmpty());
        tab("1h 2m");
        assertEquals(3720L, values.get(BeaconTuner.COOLDOWN).orElseThrow());
        tab("AVAILABLE");
        assertTrue(values.get(BeaconTuner.COOLDOWN).isEmpty());
        assertEquals(List.of(Alerts.Sound.PING), alerts);
        tab("45s");
        tab("AVAILABLE");
        assertEquals(1, ready.size());
        location("hub");
        location("galatea");
        tab("10s");
        tab("AVAILABLE");
        assertEquals(1, ready.size());
        now = now.plusSeconds(600);
        tab("30s");
        tab("AVAILABLE");
        assertEquals(2, ready.size());
        location("hub");
        now = now.plusSeconds(600);
        tab("1s");
        tab("AVAILABLE");
        location("galatea");
        assertEquals(2, alerts.size());
    }

    /** The Moonglade and the Torrhus Beacon cool down apart, so each says once that it is ready. */
    @Test
    void oneBeaconDoesNotSilenceTheOther() {
        tab("45s");
        tab("AVAILABLE");
        assertEquals(1, ready.size());
        location("torrhus_canyon");
        now = now.plusSeconds(120);
        tab("30s");
        tab("AVAILABLE");
        assertEquals(2, ready.size());
        tab("5s");
        tab("AVAILABLE");
        assertEquals(2, ready.size(), "the same beacon again within ten minutes");
    }

    @Test
    void staleCooldownFromAnotherIslandDoesNotPrimeTheAlert() {
        location("hub");
        tab("12m 30s");
        location("galatea");
        tab("AVAILABLE");
        assertTrue(values.get(BeaconTuner.READY).orElseThrow());
        assertTrue(ready.isEmpty());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void rowsDistinguishDoneStepsDirectionsAndMissing() {
        assertEquals(Ui.row("Colour", "Red · done", Tone.SUCCESS),
                new BeaconTuner.Dial("Colour", 1, "Red", 0, "").row());
        assertEquals(Ui.row("Speed", "4 · 2 forward"),
                new BeaconTuner.Dial("Speed", 2, "4", 2, "").row());
        assertEquals(Ui.row("Speed", "faster"),
                new BeaconTuner.Dial("Speed", 2, "?", null, "faster").row());
        assertEquals(Ui.row("Pitch", "Listening"),
                new BeaconTuner.Dial("Pitch", 3, "?", null, "").row());
    }

    @Test
    void aClickOnAMatchedButtonIsStoppedOnce() {
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
        });
        open();
        var button = game.kernel().services().get(SkyblockState.class).menu().orElseThrow().item(18).orElseThrow();
        var item = ItemReader.read(Map.of("id", "BUTTON"), button.name(), List.of(), 1).orElseThrow();
        var guard = game.services().itemGuard();
        assertTrue(guard.check(item, ItemGuard.Action.MENU).isEmpty(), "still to turn");
        play();
        change(4, 13, "Light Blue");
        game.kernel().services().get(Settings.class).set(BeaconTuner.STOP_DONE, false);
        assertTrue(guard.check(item, ItemGuard.Action.MENU).isEmpty());
        game.kernel().services().get(Settings.class).set(BeaconTuner.STOP_DONE, true);
        assertEquals(Optional.of("already right"), guard.check(item, ItemGuard.Action.MENU));
        assertTrue(guard.check(item, ItemGuard.Action.MENU).isEmpty(), "the second click passes");
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(10);
        assertTrue(guard.check(item, ItemGuard.Action.MENU).isEmpty());
    }
}
