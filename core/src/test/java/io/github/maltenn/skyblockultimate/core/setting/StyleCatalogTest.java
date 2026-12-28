package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Choice;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog.Slider;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The setup tour's catalogue: reading it, trying an option on, and keeping it. */
class StyleCatalogTest {
    private static final Setting<String> FONT = Setting.choice("a.font", "smooth", "smooth", "game");
    private static final Setting<Boolean> OURS = Setting.toggle("a.ours", true);
    private static final Setting<Long> SOLID = Setting.wholeNumber("a.solid", 70, 0, 100);
    private static final Map<String, Setting<?>> KNOWN = Map.of("a.font", FONT, "a.ours", OURS, "a.solid", SOLID);
    private static final String FILE = """
            {"parts": [{"id": "text", "name": "Text", "controls": [
              {"name": "Show me", "view": ["Playing", "Typing"]},
              {"name": "Font", "picture": "font", "only": {"setting": "a.ours", "is": [true]}, "options": [
                {"name": "Smooth", "set": {"a.font": "smooth"}},
                {"name": "Game", "set": {"a.font": "game", "a.solid": 100}}]},
              {"name": "Solid", "setting": "a.solid", "min": 0, "max": 100, "step": 5, "unit": "%"},
              {"name": "Ours", "setting": "a.ours"}]}]}""";

    private final StyleCatalog catalog = StyleCatalog.parse(FILE);
    private final Choice font = (Choice) catalog.parts().getFirst().controls().get(1);
    private SettingsStore store;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
    }

    @Test
    void readsPartsAndTheSettingsTheyChange() {
        assertEquals(4, catalog.parts().getFirst().controls().size());
        assertEquals(Set.of("a.font", "a.solid", "a.ours"), catalog.parts().getFirst().settings());
        assertEquals(List.of(), catalog.check(KNOWN));
        assertThrows(IllegalArgumentException.class, () -> StyleCatalog.parse("{}"));
    }

    @Test
    void reportsUnknownSettingsAndBadValues() {
        List<String> problems = StyleCatalog.parse(FILE.replace("\"a.font\": \"game\"", "\"a.font\": \"comic\"")
                .replace("\"setting\": \"a.solid\"", "\"setting\": \"a.liquid\"")).check(KNOWN);
        assertTrue(problems.stream().anyMatch(p -> p.contains("comic")), problems::toString);
        assertTrue(problems.stream().anyMatch(p -> p.contains("a.liquid")), problems::toString);
    }

    @Test
    void tryingAnOptionOnStoresNothingAndDoesNotCountAsChosen() {
        Map<String, com.google.gson.JsonElement> game = font.options().get(1).values();
        StyleCatalog.show(game, store, KNOWN);
        assertEquals("game", store.get(FONT));
        assertEquals("smooth", store.own(FONT));
        assertTrue(StyleCatalog.chosen(font.options().getFirst(), store, KNOWN));
        assertFalse(StyleCatalog.chosen(font.options().get(1), store, KNOWN));

        StyleCatalog.hide(game.keySet(), store, KNOWN);
        assertEquals("smooth", store.get(FONT));
        StyleCatalog.keep(game, store, KNOWN);
        assertEquals("game", store.own(FONT));
        assertEquals(100L, store.own(SOLID));
        assertTrue(StyleCatalog.chosen(font.options().get(1), store, KNOWN));
    }

    @Test
    void aControlWorksOnlyWhileItsConditionHolds() {
        assertTrue(font.only().met(store, KNOWN));
        store.set(OURS, false);
        assertFalse(font.only().met(store, KNOWN));
    }

    @Test
    void aSliderStopsOnItsStepsAndEnds() {
        Slider solid = (Slider) catalog.parts().getFirst().controls().get(2);
        assertEquals(0, solid.at(-1));
        assertEquals(50, solid.at(0.51));
        assertEquals(100, solid.at(2));
    }

    @Test
    void aSliderAlsoStopsWhereTheLookHasIt() {
        Slider solid = new Slider("Opacity", "a.solid", 0, 100, 5, "%", null);
        assertEquals(71, solid.at(0.712, 71));
        assertEquals(70, solid.at(0.70, 71));
        assertEquals(75, solid.at(0.735, 71));
        assertEquals(List.of(75L, 71L, 70L), List.of(solid.next(71, 1, 71), solid.next(70, 1, 71), solid.next(71, -1, 71)));
        assertEquals(List.of(71L, 80L, 0L, 100L), List.of(solid.next(75, -1, 71), solid.next(75, 1, 71),
                solid.next(0, -1, 71), solid.next(100, 1, 71)));
        // The end of a slider that its steps miss, and a look's value outside it.
        Slider uneven = new Slider("Width", "a.width", 160, 401, 4, "", null);
        assertEquals(List.of(401L, 400L), List.of(uneven.next(400, 1, 0), uneven.next(401, -1, 900)));
        assertEquals(160, uneven.at(0, 0));
    }
}
