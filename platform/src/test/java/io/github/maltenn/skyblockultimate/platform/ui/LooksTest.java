package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

    @Test
    void aCodeHoldsEverySettingOfTheTourButThePlayersComfort() {
        assertEquals(List.of(), Styles.table().check(Looks.tourKnown()));
        Set<String> all = new HashSet<>(Looks.tourKnown().keySet());
        all.remove(Appearance.REDUCE_MOTION.id().value());
        Looks.INVENTORY_SETTINGS.forEach(setting -> all.remove(setting.id().value())); // a feature, not a style
        MenuSounds.SETTINGS.forEach(setting -> all.remove(setting.id().value()));
        assertEquals(all, new HashSet<>(Styles.table().settings()));
        assertEquals(all.size(), Styles.table().settings().size());
    }

    @Test
    void everyOptionOfEveryLookComesBackFromItsCode() throws BadCode {
        for (String look : Looks.LEVELS) {
            for (StyleCatalog.Part part : Looks.catalog().parts()) {
                for (StyleCatalog.Control control : part.controls()) {
                    if (control instanceof StyleCatalog.Choice choice) {
                        for (StyleCatalog.Option option : choice.options()) {
                            SettingsStore store = from(look);
                            StyleCatalog.keep(option.values(), store, Looks.tourKnown());
                            comesBack(store);
                        }
                    }
                }
            }
        }
    }

    private static void comesBack(SettingsStore store) throws BadCode {
        String code = Styles.code(store);
        var style = Styles.read("look at this: " + code);
        assertTrue(Styles.wears(store, style), code);
        assertEquals(code, Styles.table().write(style));
        assertTrue(code.length() < 40, code);
    }

    /**
     * Codes players have must keep meaning the same. The launcher's test reads this file too
     * ({@code tools/launcher/test/style.test.mjs}). When the table grows, add a code here; never change one.
     */
    @Test
    void theCodesOutThereStillRead() throws Exception {
        try (var in = LooksTest.class.getResourceAsStream("/style-codes.json")) {
            var codes = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonArray();
            assertEquals(4, codes.size());
            for (var element : codes) {
                var one = element.getAsJsonObject();
                var style = Styles.read(one.get("code").getAsString());
                assertEquals(one.get("look").getAsString(), style.look());
                one.getAsJsonObject("values").asMap().forEach((id, value) ->
                        assertEquals(value.getAsString(), style.values().get(id).getAsString(), id));
            }
        }
    }

    /** The launcher cannot ask the mod what a look starts from, so it ships the codes of the three. */
    @Test
    void theLauncherStartsFromTheSameLooks() throws Exception {
        var shipped = JsonParser.parseString(Files.readString(Path.of("../launcher/ui/style/looks.json"))).getAsJsonObject();
        for (String look : Looks.LEVELS) {
            assertEquals(Styles.code(from(look)), shipped.get(look).getAsString(), "launcher/ui/style/looks.json: " + look);
        }
    }
}
