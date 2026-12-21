package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The shipped looks and the setup tour's file against the real settings. */
class LooksTest {
    private static SettingsStore from(String look) {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore store = new SettingsStore(thread);
        StyleCatalog.keep(Looks.start(look), store, Looks.tourKnown());
        return store;
    }

    @Test
    void theFilesNameOnlyRealSettingsAndValues() {
        assertEquals(List.of(), Looks.preset().check(Looks.known()));
        assertEquals(List.of(), Looks.catalog().check(Looks.tourKnown()));
        assertEquals(Set.copyOf(Looks.LEVELS), Set.copyOf(Looks.preset().levels()));
    }

    @Test
    void everyLookStartsWithOneOptionOfEachChoicePicked() {
        for (String look : Looks.LEVELS) {
            SettingsStore store = from(look);
            for (StyleCatalog.Part part : Looks.catalog().parts()) {
                for (StyleCatalog.Control control : part.controls()) {
                    if (control instanceof StyleCatalog.Choice choice) {
                        long picked = choice.options().stream()
                                .filter(option -> StyleCatalog.chosen(option, store, Looks.tourKnown())).count();
                        assertEquals(1, picked, look + ": " + part.id() + ", " + choice.name());
                    }
                }
            }
        }
    }

    @Test
    void everythingTheLooksDifferInCanBeChangedInTheTour() {
        Set<String> tour = new HashSet<>();
        Looks.catalog().parts().forEach(part -> tour.addAll(part.settings()));
        for (String look : Looks.LEVELS) {
            var changed = new HashSet<>(Looks.preset().level(look).keySet());
            changed.removeAll(tour);
            // What stays in the settings: the theme itself, and pieces the tour does not cover yet.
            changed.removeAll(Set.of("appearance.style.theme", "appearance.style.vanilla_menus",
                    "appearance.style.filler_panes", "appearance.style.text_only", "appearance.chat.smooth_font",
                    "appearance.game_ui.tab_list", "appearance.game_ui.boss_bar", "appearance.game_ui.original_colors"));
            assertTrue(changed.isEmpty(), () -> look + " also sets " + changed);
        }
    }
}
