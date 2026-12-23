package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GardenStereoTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", ONE);
        values = game.session().values();
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private SlotItem slot(int index, String id, String name, String... lore) {
        return new SlotItem(index, "minecraft:clay", id, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static final String WINGS = "Wings of Harmony (Moth)";
    private static final String FLY = "Pretty Fly (Fly)";

    private SkyblockItem vacuum(String disc) {
        return VacuumReadTest.item("HOOVERIUS", "VACUUM", "a", "Vacuum Bag: 10 Pests", "Now Playing: " + disc);
    }

    private void inventory(String disc, boolean first) {
        var basic = VacuumReadTest.item("INFINI_VACUUM", "VACUUM", "b", "Vacuum Bag: 3 Pests");
        game.kernel().events().post(new InventorySnapshot(Map.of(first ? 1 : 2, vacuum(disc), first ? 2 : 1, basic)));
    }

    private List<Map<String, Object>> changes() {
        List<Map<String, Object>> changes = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden.disc_changed"), changes::add);
        return changes;
    }

    @Test void everyDiscHasItsOwnDropAndCrop() throws Exception {
        var drops = java.nio.file.Files.readAllLines(Path.of("../items/src/main/resources/data/items/sources.tsv"));
        assertEquals(13, GardenDisc.ALL.stream().map(GardenDisc::id).distinct().count());
        for (var disc : GardenDisc.ALL) {
            assertTrue(drops.stream().anyMatch(line -> line.startsWith("M\t" + disc.pest() + "\t")
                    && line.contains(disc.id() + ":")), disc.id());
            assertSame(disc, GardenDisc.named(disc.name()));
            assertFalse(disc.picture().isBlank());
            assertSame(disc, GardenDisc.forPest(disc.pest()));
        }
        assertEquals("Melon", GardenDisc.forPest("Earthworm").crop());
    }

    @Test void twoVacuumsHeldPriorityNoneAndUnknown() {
        var events = changes();
        inventory(WINGS, true);
        inventory(WINGS, false);
        var hand = values.publish(SkyblockValues.HELD_ITEM);
        hand.set(VacuumReadTest.bag("b", 1));
        assertEquals("Wings of Harmony", values.get(GardenStereo.DISC).orElseThrow());
        assertEquals("Moth", values.get(GardenStereo.PEST).orElseThrow());
        assertEquals("Cocoa Beans", values.get(GardenStereo.CROP).orElseThrow());
        assertTrue(VacuumTracker.widget().content().apply(values).toString().contains("Wings of Harmony"));
        assertTrue(events.isEmpty());
        hand.set(vacuum(FLY));
        inventory(WINGS, true);
        assertEquals("Pretty Fly", values.get(GardenStereo.DISC).orElseThrow());
        assertEquals(List.of(Map.of("disc", "Pretty Fly", "pest", "Fly", "crop", "Wheat")), events);
        hand.set(vacuum("None"));
        assertEquals("None", values.get(GardenStereo.DISC).orElseThrow());
        assertTrue(values.get(GardenStereo.PEST).isEmpty());
        hand.set(vacuum("New tune (Spider)"));
        assertEquals("New tune", values.get(GardenStereo.DISC).orElseThrow());
        assertTrue(values.get(GardenStereo.CROP).isEmpty());
        assertTrue(values.get(GardenStereo.FITS).isEmpty());
        assertEquals(1, game.session().unparsed().entries().stream().filter(e -> e.source().equals("garden.stereo")).count());
    }

    private Menu stereo(String name) {
        game.accept(new Facts.MenuContents(1, List.of(slot(4, null, "Stereo Harmony", "Now Playing: " + name),
                slot(10, "VINYL_WINGS_OF_HARMONY", "Wings", "When playing, this vinyl attracts", "Moth Pests."),
                slot(12, "VINYL_PRETTY_FLY", "Fly", "When playing, this vinyl attracts Fly", "Pests."),
                slot(14, null, "Cricket Choir", "When playing, Cricket Pests..."))));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    @Test void slotFourAndAimChangesReplaceGuides() {
        var events = changes();
        var settings = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.setting.Settings.class);
        settings.set(Sprays.AIM, "");
        game.accept(new Facts.MenuOpened(1, GameText.of("Stereo Harmony"), 54));
        var menu = stereo(WINGS);
        assertTrue(events.isEmpty());
        assertTrue(values.get(GardenStereo.FITS).isEmpty());
        var slots = game.services().slotOverlays();
        var wings = slots.guide(10, menu).orElseThrow();
        assertEquals("INK_SACK:3", wings.picture());
        assertTrue(wings.mark().highlight().isPresent());
        assertTrue(slots.guide(12, menu).orElseThrow().mark().highlight().isEmpty());
        assertTrue(slots.guide(14, menu).isPresent());
        settings.set(Sprays.AIM, "Fly");
        assertFalse(values.get(GardenStereo.FITS).orElseThrow());
        assertTrue(GardenHud.content(values).toString().contains("Pretty Fly"));
        var aim = slots.guide(12, menu).orElseThrow().mark().highlight();
        assertTrue(aim.isPresent());
        assertNotEquals(aim, wings.mark().highlight());
        stereo(FLY);
        assertTrue(values.get(GardenStereo.FITS).orElseThrow());
        assertEquals(1, events.size());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(slots.guide(10, menu).isEmpty());
    }

    @Test void sharedAimsAndActiveVariants() {
        assertEquals("Moth", SprayAdvice.target("farming", "Cocoa Beans", "Wheat").orElseThrow().pest());
        assertEquals("Fly", SprayAdvice.target("contest", "Melon", "Wheat, Carrot").orElseThrow().pest());
        assertEquals("Earthworm", SprayAdvice.target("Melon", "", "").orElseThrow().pest());
        assertTrue(SprayAdvice.target("", "Melon", "Wheat").isEmpty());
        for (String line : List.of("PLAYING", "Click to stop playing!")) {
            assertTrue(GardenDisc.active(new MenuItem(11, "item", Optional.empty(), 1, "", List.of(line))));
        }
    }

    @Test void menuChangeSupersedesOldVacuumAndBasicVacuumIsSilent() {
        var events = changes();
        inventory(WINGS, true);
        game.accept(new Facts.MenuOpened(1, GameText.of("Stereo Harmony"), 54));
        stereo(WINGS);
        stereo(FLY);
        game.accept(new Facts.MenuClosed(1));
        assertEquals("Pretty Fly", values.get(GardenStereo.DISC).orElseThrow());
        assertTrue(GardenHud.content(values).toString().contains("Pretty Fly"));
        game.kernel().events().post(new InventorySnapshot(Map.of(2, VacuumReadTest.bag("b", 3))));
        assertFalse(GardenHud.content(values).toString().contains("Pretty Fly"));
        assertEquals("Pretty Fly", values.get(GardenStereo.DISC).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void vacuumReadBeforeTheProfileIdStays() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        var events = changes();
        inventory(WINGS, true);
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ONE), false));
        assertEquals("Wings of Harmony", values.get(GardenStereo.DISC).orElseThrow());
        assertEquals(10L, values.get(VacuumTracker.PESTS).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + TWO), false));
        assertTrue(values.get(GardenStereo.DISC).isEmpty());
        assertTrue(values.get(VacuumTracker.PESTS).isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void freshBaselineOnWarpAndProfileChange() {
        var events = changes();
        inventory(FLY, true);
        game.warp("mini2", "garden", "Apple", ONE);
        assertTrue(values.get(GardenStereo.DISC).isEmpty());
        inventory(WINGS, false);
        game.warp("mini3", "garden", "Pear", TWO);
        assertTrue(values.get(GardenStereo.DISC).isEmpty());
        inventory("None", false);
        assertTrue(events.isEmpty());
    }
}
