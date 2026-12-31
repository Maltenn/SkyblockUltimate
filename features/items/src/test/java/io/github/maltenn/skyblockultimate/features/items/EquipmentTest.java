package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.WornReaderTest.*;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EquipmentTest {
    private static final MenuContents INVENTORY = new MenuContents(Optional.empty(), List.of());
    @TempDir Path folder;
    private ReplayHarness game;
    private Equipment feature;
    private long now;
    private final List<Map<String, Object>> swaps = new ArrayList<>();

    private void start() {
        // Keep the generated registration and capture the active instance for exact panel assertions.
        var modules = new GeneratedModule().modules().stream().map(module -> new ModuleDescriptor(
                module.id(), module.dependsOn(), module.features().stream().map(this::capture).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // They read the same worn equipment, which would go on without this feature.
        game.kernel().settings().set(Setting.toggle("items.compare.enabled", true), false);
        game.kernel().settings().set(Setting.toggle("items.clean_out.enabled", true), false);
        game.kernel().features().refresh();
        location("hub");
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.equipment_changed")) swaps.add(fields);
        });
    }

    private FeatureDescriptor capture(FeatureDescriptor descriptor) {
        if (!descriptor.id().value().equals("items.equipment")) return descriptor;
        return new FeatureDescriptor(descriptor.id(), descriptor.scope(), descriptor.rating(),
                descriptor.enabledByDefault(), () -> feature = (Equipment) descriptor.factory().get(), descriptor.settings());
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void open(Menu menu) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        game.accept(new Facts.MenuContents(1, menu.items().stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                i.skyblockId().orElse(null), 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList()))
                .toList()));
        game.accept(new Facts.MenuClosed(1));
    }

    private Object value(String slot) {
        return game.session().values().get(Id.of("items.equipment_" + slot)).orElse(null);
    }

    private Size panelSize() {
        return game.services().menuPanels().update(INVENTORY, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void onlyMenuEvidenceFollowsTheProfileAcrossWarps() {
        start();
        profile("Apple", 1);
        now = 12345;
        open(stats());
        assertEquals("MOLTEN_NECKLACE", value("necklace_id"));
        assertEquals(now, value("necklace_seen_ms"));
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("MOLTEN_NECKLACE", value("necklace_id"));
        profile("Banana", 2);
        assertNull(value("necklace_id"));
        assertNull(value("necklace_seen_ms"));
        assertNull(value("snapshot"));
    }

    @Test
    void inventoryOnlyAndOldestReadingControlsAge() {
        start();
        profile("Apple", 1);
        assertEquals(0L, value("known"));
        assertEquals(Element.EMPTY, feature.panel(INVENTORY));
        open(stats());
        assertEquals(4L, value("known"));
        assertEquals("Strengthened Molten Necklace", value("necklace"));
        assertEquals("Strengthened David's Cloak", value("cloak"));
        assertEquals("Strengthened Implosion Belt", value("belt"));
        assertEquals("Strengthened Manticore Claw", value("gloves"));
        assertTrue(swaps.isEmpty());
        assertEquals(Element.EMPTY, feature.panel(new MenuContents(Optional.of(stats()), List.of())));
        var card = feature.panel(INVENTORY).toString();
        for (String kind : List.of("necklace", "cloak", "belt", "gloves")) {
            assertTrue(card.contains(value(kind).toString()));
        }
        assertTrue(card.contains(Ui.chip("now", Tone.NEUTRAL).toString()));
        now = 3 * 3_600_000L;
        var partial = with(List.of(item(18, "CAPE", "Cape", "EPIC CLOAK")));
        open(partial);
        open(partial);
        assertEquals(List.of(Map.of("slot", "cloak", "source", "menu", "from", "Strengthened David's Cloak",
                "to", "Cape", "item_id", "CAPE", "context", "main")), swaps);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.chip("3h ago", Tone.NEUTRAL).toString()));
        game.kernel().settings().set(Equipment.STALE_HOURS, 2L);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.chip("3h ago", Tone.WARNING).toString()));
        game.kernel().settings().set(Equipment.PANEL, false);
        assertEquals(Element.EMPTY, feature.panel(INVENTORY));
        game.kernel().settings().set(Equipment.PANEL, true);
        game.kernel().settings().set(Setting.toggle("items.equipment.enabled", true), false);
        game.kernel().settings().set(Setting.toggle("items.damage.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(Size.ZERO, panelSize());
        assertNull(value("known"));
    }

    @Test
    void chatRequiresExactInventoryEvidenceAndSetting() {
        start();
        profile("Apple", 1);
        open(stats());
        chat("You equipped a Missing Cloak!");
        game.kernel().events().post(EquipCatchTest.snapshot("NEW", "Ice Cape", "DUNGEON CLOAK"));
        chat("You equipped an Ice Cape!");
        assertEquals("Ice Cape", value("cloak"));
        assertEquals("DAVIDS_CLOAK", value("cloak_id"), "HUD evidence stays menu-only");
        assertEquals(1, swaps.size());
        assertEquals("chat", swaps.getFirst().get("source"));
        game.kernel().events().post(EquipCatchTest.snapshot("OTHER", "Other Cloak", ""));
        chat("You equipped an Other Cloak!");
        assertEquals("Other Cloak", value("cloak"));
        game.kernel().settings().set(Equipment.FROM_CHAT, false);
        game.kernel().events().post(EquipCatchTest.snapshot("OLD", "Old Cloak", "CLOAK"));
        chat("You equipped an Old Cloak!");
        assertEquals("Other Cloak", value("cloak"));
        assertEquals(2, swaps.size());
    }

    @Test
    void firstObservationIsSilentPerSlotAndEquippedSetCanClearIt() {
        start();
        profile("Apple", 1);
        open(with(List.of(item(17, "OLD", "Old Belt", "RARE BELT"))));
        assertEquals(1L, value("known"));
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.row("Cloak", "Not read", Tone.NEUTRAL).toString()));
        open(sets("Ready"));
        assertEquals("Old Belt", value("belt"));
        open(sets("Equipped"));
        assertEquals(List.of(Map.of("slot", "belt", "source", "equipment_sets", "from", "Old Belt",
                "to", "Empty", "item_id", "", "context", "main")), swaps);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.row("Belt", "Empty", Tone.NEUTRAL).toString()));
    }

    @Test
    void separateProfilesIslandsAndRestart() {
        start();
        open(stats());
        profile("Apple", 1);
        location("rift");
        assertNull(value("cloak"));
        assertEquals(0L, value("known"));
        assertEquals(Element.EMPTY, feature.panel(INVENTORY));
        open(sets("Equipped"));
        assertTrue(feature.panel(INVENTORY).toString().contains("Equipment · Rift"));
        assertEquals("Cape", value("cloak"));
        assertEquals("Empty", value("belt"));
        assertTrue(feature.panel(INVENTORY).toString().contains("Bracelet"));
        location("hub");
        assertEquals("Strengthened David's Cloak", value("cloak"));
        game.kernel().settings().set(Equipment.SEPARATE_ISLANDS, " RIFT,  hub hub ");
        assertNull(value("cloak"));
        game.kernel().settings().set(Equipment.SEPARATE_ISLANDS, "rift");
        profile("Banana", 2);
        assertNull(value("cloak"));
        open(sets("Equipped"));
        profile("Apple", 1);
        assertEquals("Strengthened David's Cloak", value("cloak"));
        profile("Banana", 2);
        assertEquals("Cape", value("cloak"));
        game.services().flush();
        healthy();
        start();
        profile("Apple", 1);
        assertEquals("Strengthened David's Cloak", value("cloak"));
        location("rift");
        assertEquals("Cape", value("cloak"));
        assertTrue(swaps.isEmpty());
    }

    @Test
    void rowsAnswerWithTheSavedTooltipAndOneCommand() {
        start();
        profile("Apple", 1);
        open(with(List.of(item(18, "CAPE", "Cape", "EPIC CLOAK"))));
        var size = panelSize();
        var parts = new java.util.LinkedHashSet<io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        for (int y = 0; y < size.height(); y++) {
            game.services().menuPanels().partAt(size.width() / 2, y).ifPresent(parts::add);
        }
        var tips = parts.stream().flatMap(p -> p.tip().stream()).toList();
        assertEquals(1, tips.size());
        assertEquals("CAPE", tips.getFirst().itemId());
        assertEquals("Cape", tips.getFirst().name());
        assertTrue(tips.getFirst().lore().contains("EPIC CLOAK"));
        assertTrue(parts.stream().allMatch(p -> p.click().orElseThrow().command().equals("equipment")));
        assertTrue(game.services().menuPanels().partAt(size.width() / 2, 1).isEmpty());
        game.kernel().settings().set(Equipment.TOOLTIP, false);
        game.kernel().settings().set(Equipment.CLICK, false);
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        panelSize();
        for (int y = 0; y < size.height(); y++) {
            assertTrue(game.services().menuPanels().partAt(size.width() / 2, y).isEmpty());
        }
    }

    @Test
    void piecesShowWhatTheyAreWorth() throws Exception {
        start();
        profile("Apple", 1);
        game.prices().lowestBin("CAPE", 2_000_000).lowestBin("MOLTEN_NECKLACE", 1_000_000).lowestBin("RECOMBOBULATOR_3000", 6_000_000);
        var menu = with(List.of(item(10, "MOLTEN_NECKLACE", "Necklace", "EPIC NECKLACE"), item(18, "CAPE", "Cape", "EPIC CLOAK")));
        open(menu);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.row("Value", "3M").toString()), "plain copies at first");
        assertTrue(feature.pieces().getFirst().part().tip().orElseThrow().lore().contains("§72 pieces §63M"), "two of them, not all four");
        // The menu's own stacks know the upgrades.
        feature.panel(new MenuContents(Optional.of(menu), List.of(
                ItemReader.read(Map.of("id", "MOLTEN_NECKLACE"), "Necklace", List.of("EPIC NECKLACE"), 1).orElseThrow(),
                ItemReader.read(Map.of("id", "CAPE", "rarity_upgrades", 1), "Cape", List.of("EPIC CLOAK"), 1).orElseThrow())));
        double coins = ItemValue.estimate(ItemReader.read(Map.of("id", "CAPE", "rarity_upgrades", 1), "Cape", List.of(), 1).orElseThrow(),
                game.prices(), null).orElseThrow();
        assertTrue(coins > 2_000_000);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.row("Value", Format.coins(1_000_000 + coins)).toString()));
        open(menu);
        game.services().flush();
        healthy();
        start();
        profile("Apple", 1);
        game.prices().lowestBin("CAPE", 2_000_000);
        assertTrue(feature.panel(INVENTORY).toString().contains(Ui.row("Value", Format.coins(1_000_000 + coins)).toString()), "kept");
        game.kernel().settings().set(Equipment.VALUES, false);
        assertFalse(feature.panel(INVENTORY).toString().contains("Value"));
    }

    /** The inventory card, the farming tool check and the ready check read the same pieces. */
    @Test
    void othersStillKnowThePiecesWithoutThePanel() {
        start();
        profile("Apple", 1);
        game.kernel().settings().set(Setting.toggle("items.equipment.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        open(stats());
        var worn = game.session().values().get(EquipmentSnapshot.KEY).orElseThrow();
        assertEquals("MOLTEN_NECKLACE", worn.ids().get("necklace"));
        assertEquals("MANTICORE_CLAW", worn.ids().get("gloves"));
        assertEquals(Size.ZERO, panelSize());
    }

    /** Marc, 2026-12-30: two swaps in the Loadouts menu, and the inventory still showed the first equipment. */
    @Test
    void aLoadoutSwapChangesWhatIsShown() {
        start();
        profile("Apple", 1);
        open(stats());
        open(loadouts(1));
        assertEquals("Marshy Honeycomb Necklace", value("necklace"));
        assertEquals("VEILSHROOM_BRACELET", value("gloves_id"));
        assertEquals(4, swaps.size());
        assertEquals("loadouts", swaps.getFirst().get("source"));
        open(loadouts(3));
        assertEquals("Strengthened Molten Necklace", value("necklace"));
        assertEquals(List.of("MOLTEN_NECKLACE", "DAVIDS_CLOAK", "IMPLOSION_BELT", "MANTICORE_CLAW"),
                feature.pieces().stream().map(InventoryColumn.Piece::itemId).toList());
    }

    @Test
    void slotsStandInForTheCard() {
        start();
        profile("Apple", 1);
        var unseen = feature.pieces();
        assertEquals(InventoryColumn.SIZE, unseen.size());
        assertTrue(unseen.stream().allMatch(p -> p.itemId().isEmpty()));
        assertEquals("§fNecklace", unseen.getFirst().part().tip().orElseThrow().name());
        open(stats());
        assertEquals(unseen.size(), game.services().inventoryColumn().pieces().size());
        assertNotEquals(Element.EMPTY, feature.panel(INVENTORY), "the game cannot draw the slots");
        game.services().inventoryColumn().report(true);
        assertEquals(Element.EMPTY, feature.panel(INVENTORY));
        var cloak = feature.pieces().get(1);
        assertEquals(Optional.of(Rarity.MYTHIC), cloak.rarity());
        assertEquals("equipment", cloak.part().click().orElseThrow().command());
        assertEquals("Strengthened David's Cloak", cloak.part().tip().orElseThrow().name());
        assertFalse(cloak.part().tip().orElseThrow().lore().toString().contains("ago"));
        now = 3 * 86_400_000L;
        assertTrue(feature.pieces().get(1).part().tip().orElseThrow().lore().contains("§eSeen 3d ago"));
        game.kernel().settings().set(Equipment.SLOTS, false);
        assertTrue(feature.pieces().isEmpty());
        assertNotEquals(Element.EMPTY, feature.panel(INVENTORY));
    }
}
