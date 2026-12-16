package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LookPresetTest {
    private static final Setting<String> THEME = Setting.choice("appearance.style.theme", "modern", "modern", "lite",
            "vanilla");
    private static final Setting<Boolean> MENUS = Setting.toggle("appearance.style.vanilla_menus", true);
    private static final Setting<Boolean> TINT = Setting.toggle("appearance.style.rarity_tint", true);
    private static final Setting<Long> OPACITY = Setting.wholeNumber("appearance.style.card_opacity", 92, 80, 100);
    private static final Map<String, Setting<?>> KNOWN = Map.of(THEME.id().value(), THEME, MENUS.id().value(), MENUS,
            TINT.id().value(), TINT, OPACITY.id().value(), OPACITY);

    private static final String FILE = """
            {"area": "appearance", "levels": {
              "overhaul": {},
              "lite": {"settings": {"appearance.style.theme": "lite", "appearance.style.vanilla_menus": false}},
              "classic": {"settings": {"appearance.style.theme": "vanilla", "appearance.style.vanilla_menus": false,
                                       "appearance.style.card_opacity": 100}}
            }}""";

    private final ClientThread thread = new ClientThread();
    private SettingsStore store;

    @BeforeEach
    void setUp() {
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
    }

    @Test
    void readsTheLevelsInOrder() {
        LookPreset preset = LookPreset.parse(FILE);
        assertEquals("appearance", preset.area());
        assertEquals(List.of("overhaul", "lite", "classic"), preset.levels());
        assertTrue(preset.level("overhaul").isEmpty());
        assertTrue(preset.check(KNOWN).isEmpty(), () -> preset.check(KNOWN).toString());
    }

    @Test
    void applyingALevelSetsItsValuesAndResetsTheOthers() {
        LookPreset preset = LookPreset.parse(FILE);
        assertEquals(3, preset.apply(store, KNOWN, "classic"));
        assertEquals("vanilla", store.get(THEME));
        assertFalse(store.get(MENUS));
        assertEquals(100L, store.get(OPACITY));

        // Lite does not name the opacity: Classic's 100 goes back to the default.
        preset.apply(store, KNOWN, "lite");
        assertEquals("lite", store.get(THEME));
        assertEquals(92L, store.get(OPACITY));

        // Overhaul has no entries: everything back to the defaults, which are Overhaul.
        preset.apply(store, KNOWN, "overhaul");
        assertEquals("modern", store.get(THEME));
        assertTrue(store.get(MENUS));
    }

    @Test
    void aSettingNoLevelNamesIsNeverTouched() {
        LookPreset preset = LookPreset.parse(FILE);
        store.set(TINT, false);
        preset.apply(store, KNOWN, "classic");
        preset.apply(store, KNOWN, "overhaul");
        assertFalse(store.get(TINT));
    }

    @Test
    void theCurrentLookIsReadBackFromTheValues() {
        LookPreset preset = LookPreset.parse(FILE);
        assertEquals(Optional.of("overhaul"), preset.current(store, KNOWN));
        preset.apply(store, KNOWN, "lite");
        assertEquals(Optional.of("lite"), preset.current(store, KNOWN));
        preset.apply(store, KNOWN, "classic");
        assertEquals(Optional.of("classic"), preset.current(store, KNOWN));
        store.set(OPACITY, 85L);
        assertEquals(Optional.empty(), preset.current(store, KNOWN), "a mixed setup is no look");
    }

    @Test
    void badEntriesAreReportedAndSkipped() {
        LookPreset preset = LookPreset.parse("""
                {"area": "appearance", "levels": {"x": {"settings": {
                  "appearance.style.theme": "neon",
                  "appearance.style.enabled": false,
                  "appearance.style.missing": true,
                  "appearance.style.vanilla_menus": false}}}}""");
        List<String> problems = preset.check(KNOWN);
        assertEquals(3, problems.size(), problems.toString());
        preset.apply(store, KNOWN, "x");
        assertEquals("modern", store.get(THEME));
        assertFalse(store.get(MENUS));
    }

    @Test
    void aBrokenFileIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> LookPreset.parse("{\"area\": \"appearance\"}"));
        assertThrows(IllegalArgumentException.class, () -> LookPreset.parse("not json"));
    }
}
