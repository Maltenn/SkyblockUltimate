package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardSwitchesTest {
    private static final Id CARD = Id.of("garden.weight");
    private static final Setting<Boolean> HUD = Setting.toggle("garden.weight.hud", true);
    private static final Setting<Boolean> OTHER = Setting.toggle("garden.weight.sound", false);

    private final HudLayout layout = new HudLayout();
    private final AtomicInteger saves = new AtomicInteger();
    private SettingsStore store;
    private HudRuntime hud;
    private CardSwitches switches;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
        hud = new HudRuntime(new ValueRegistry(thread), layout, new FixedWidthMeasurer(), Themes.VANILLA,
                (owner, during, error) -> { }, thread);
        switches = new CardSwitches(store, hud, saves::incrementAndGet);
    }

    @SuppressWarnings("unchecked")
    private static Setting<Boolean> toggle(Setting<?> setting) {
        return (Setting<Boolean>) setting;
    }

    @Test
    void theSwitchTellsWhetherTheCardIsThereAndBringsItBack() {
        hud.add(HudWidget.builder(CARD.value()).hiddenByDefault().content(v -> Element.text("a")).build());
        List<Setting<?>> rows = switches.options(feature(OTHER, HUD));
        Setting<Boolean> row = toggle(rows.get(1));
        assertEquals(HUD.id(), row.id());
        assertFalse(row.defaultValue());
        assertFalse(switches.get(row)); // its own switch says on, the card is hidden

        switches.set(row, true);
        assertTrue(switches.get(row));
        assertFalse(layout.at(null, CARD).orElseThrow().hidden());
        assertEquals(1, saves.get());

        // Hidden in the HUD editor: the settings say so too.
        layout.put(null, CARD, layout.at(null, CARD).orElseThrow().withHidden(true));
        assertFalse(switches.get(row));

        store.set(HUD, false);
        switches.set(row, true);
        assertTrue(store.get(HUD));
        assertTrue(switches.get(row));
        switches.reset(row);
        assertFalse(switches.get(row));
    }

    @Test
    void aFeatureWithoutASwitchGetsOneAlsoWhileItSleeps() {
        hud.add(HudWidget.builder(CARD.value()).hiddenByDefault().content(v -> Element.text("a")).build()).close();
        List<Setting<?>> rows = switches.options(feature(OTHER));
        assertEquals("garden.weight.show_card", rows.get(0).id().value());
        assertSame(OTHER, rows.get(1));
        Setting<Boolean> row = toggle(rows.get(0));
        assertFalse(switches.get(row));
        switches.set(row, true);
        assertTrue(switches.get(row));
        switches.set(OTHER, true);
        assertTrue(store.get(OTHER));
    }

    @Test
    void anIslandWithItsOwnPlaceFollowsAndTheHeldCardsDoNot() {
        hud.add(HudWidget.builder(CARD.value()).content(v -> Element.text("a")).build());
        WidgetLayout own = WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 9, 9));
        layout.put(Id.of("hub"), CARD, own);
        layout.put(HeldLayer.GLOBAL, CARD, own);
        Setting<Boolean> row = toggle(switches.options(feature()).get(0));
        assertTrue(row.defaultValue() && switches.get(row));
        switches.set(row, false);
        assertFalse(switches.get(row));
        assertTrue(layout.at(Id.of("hub"), CARD).orElseThrow().hidden());
        assertFalse(layout.at(HeldLayer.GLOBAL, CARD).orElseThrow().hidden());
    }

    @Test
    void theCardsOfAPresetAreNoChoiceOfThePlayers() {
        hud.add(HudWidget.builder(CARD.value()).hiddenByDefault().content(v -> Element.text("a")).build());
        Setting<Boolean> row = toggle(switches.options(feature()).get(0));
        layout.preset(java.util.Map.of(CARD, true));
        assertTrue(switches.get(row));
        assertTrue(switches.presetValue(row));
        assertFalse(switches.isChanged(row));
        assertEquals(new HudLayout(), layout, "nothing of the player's");

        switches.set(row, false);
        assertTrue(switches.isChanged(row));
        assertFalse(switches.get(row));
        layout.preset(java.util.Map.of());
        layout.preset(java.util.Map.of(CARD, true));
        assertFalse(switches.get(row), "hidden by hand stays hidden");
        switches.reset(row);
        assertTrue(switches.get(row));
        assertTrue(layout.at(null, CARD).isEmpty());
        layout.preset(java.util.Map.of());
        assertFalse(switches.get(row), "it went with the preset");
    }

    @Test
    void aSharedLayoutHoldsTheCardsOfItsPreset() {
        layout.preset(java.util.Map.of(CARD, true));
        HudLayout sent = layout.whole();
        assertFalse(sent.at(null, CARD).orElseThrow().hidden());
        assertTrue(sent.at(null, CARD).orElseThrow().atDefault(), "where its feature puts it");
        // The other way round: somebody without the preset sends theirs to one who has it.
        HudLayout theirs = new HudLayout();
        theirs.undoPreset(layout);
        assertTrue(theirs.at(null, CARD).orElseThrow().hidden());
    }

    @Test
    void aFeatureWithoutACardIsLeftAlone() {
        assertEquals(List.of(OTHER, HUD), switches.options(feature(OTHER, HUD)));
        assertTrue(switches.get(HUD));
    }

    private static FeatureDescriptor feature(Setting<?>... settings) {
        return new FeatureDescriptor(CARD, Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }
}
