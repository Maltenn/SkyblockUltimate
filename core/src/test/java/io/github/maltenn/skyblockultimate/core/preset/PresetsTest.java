package io.github.maltenn.skyblockultimate.core.preset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence.LoadResult;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The preset under the player's settings, and that nobody's screen changes because presets arrived. */
class PresetsTest {
    private static final Setting<Boolean> SHOPS = Setting.toggle("garden.shops.enabled", true);
    private static final Setting<Boolean> MANTID = Setting.toggle("garden.mantid.enabled", false);
    private static final Setting<Long> AT = Setting.wholeNumber("garden.pests.at", 4, 0, 8);
    private static final Setting<Boolean> GUARD = Setting.toggle("garden.pests.guard", true);
    private static final Setting<Boolean> PESTS = Setting.toggle("garden.pests.enabled", true);
    private static final Id CARD = Id.of("garden.vacuum");
    private static final String FILE = """
            {"minimal": {"settings": {"garden.shops.enabled": false}, "cards": {"garden.stock": false}},
             "everything": {"settings": {"garden.mantid.enabled": true, "garden.pests.at": 2, "gone.long_ago": 5},
                            "cards": {"garden.vacuum": true}}}""";

    @TempDir
    Path folder;
    private final List<String> problems = new ArrayList<>();
    private SettingsStore store;
    private Presets presets;
    private int switched;

    @BeforeEach
    void setUp() {
        make();
    }

    private void make() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
        presets = new Presets(store, List.of(new ModuleDescriptor(Id.of("garden"), Set.of(),
                List.of(feature("garden.shops", true), feature("garden.mantid", false), feature("garden.pests", true, AT, GUARD)))),
                () -> switched++);
    }

    private static FeatureDescriptor feature(String id, boolean on, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, on, () -> ctx -> { }, () -> List.of(settings));
    }

    private PresetCatalog catalog() {
        return PresetCatalog.of("garden", FILE, problems::add);
    }

    @Test
    void aNewPlayerStartsOnEverythingAndTheirOwnChoicesStayOnTop() {
        presets.begin(true, catalog());
        assertEquals("everything", presets.global());
        assertTrue(store.get(MANTID));
        assertEquals(2L, store.get(AT));
        assertFalse(store.isChanged(AT));

        store.set(AT, 6L);
        assertTrue(store.isChanged(AT));
        presets.pick("minimal");
        assertEquals(6L, store.get(AT), "a switch keeps what the player set");
        assertFalse(store.get(MANTID));
        assertFalse(store.get(SHOPS));
        presets.pick("balanced");
        assertTrue(store.get(SHOPS));
        assertFalse(store.get(MANTID));
        store.reset(AT);
        assertEquals(4L, store.get(AT));
        presets.pick("everything");
        assertEquals(2L, store.get(AT));
    }

    @Test
    void theDefaultPickedOverThePresetIsAChoiceToo() {
        presets.begin(true, catalog());
        store.set(MANTID, false);
        assertTrue(store.isChanged(MANTID));
        presets.pick("minimal");
        presets.pick("everything");
        assertFalse(store.get(MANTID), "switched off stays off");
        // Back at what the preset says is no choice any more.
        store.set(MANTID, true);
        assertFalse(store.isStored(MANTID));
        presets.pick("balanced");
        assertFalse(store.get(MANTID));
    }

    @Test
    void listenersHearOfWhatReadsDifferentlyAndOnlyOfThat() {
        presets.begin(false, catalog());
        assertEquals(0, switched, "at the start the features are not there yet");
        var heard = new ArrayList<Object>();
        store.onChange(AT, heard::add);
        store.onChange(SHOPS, heard::add);
        store.onChange(MANTID, heard::add);
        presets.pick("everything");
        assertEquals(Set.of(2L, true), Set.copyOf(heard));
        assertEquals(2, heard.size());
        heard.clear();
        store.set(AT, 7L);
        heard.clear();
        int before = switched;
        presets.pick("balanced");
        assertEquals(List.of(false), heard, "the player's own 7 did not move");
        assertEquals(before + 1, switched);
    }

    @Test
    void anAreaMayGoItsOwnWay() {
        presets.begin(true, catalog());
        assertFalse(presets.apart("garden"));
        presets.pick("garden", "minimal");
        assertTrue(presets.apart("garden"));
        assertEquals("minimal", presets.level("garden"));
        assertEquals("everything", presets.level("mining"));
        assertFalse(store.get(MANTID));
        assertFalse(store.get(SHOPS));
        presets.pick("garden", "everything");
        assertFalse(presets.apart("garden"), "the same as everywhere follows it");
        presets.pick("balanced");
        assertEquals("balanced", presets.level("garden"));
        assertThrows(IllegalArgumentException.class, () -> presets.pick("performance", "minimal"));
    }

    @Test
    void offLeavesWhatGuardsThePlayersItems() {
        presets.begin(false, catalog());
        presets.pick("garden", "off");
        assertFalse(store.get(SHOPS));
        assertTrue(store.get(PESTS), "a guard would go with it");
        assertTrue(store.get(GUARD));
        store.set(SHOPS, true);
        assertTrue(store.get(SHOPS), "one of them on again");
    }

    @Test
    void cardsComeAndGoAlsoWhenTheHudIsThereLater() {
        presets.begin(true, catalog());
        var layout = new HudLayout();
        presets.setLayout(layout);
        assertEquals(Optional.of(true), layout.preset(CARD));
        presets.pick("minimal");
        assertEquals(Optional.empty(), layout.preset(CARD));
        assertEquals(Optional.of(false), layout.preset(Id.of("garden.stock")));
        assertEquals(new HudLayout(), layout, "none of it is the player's");
    }

    @Test
    void badEntriesAreLeftOutAndSaid() {
        var read = PresetCatalog.of("garden", """
                {"everything": {"settings": {"Not An Id": true, "garden.a": [1], "garden.b": true}, "cards": {"garden.c": "yes"}}}""",
                problems::add).entries("garden", "everything");
        assertEquals(Set.of(Id.of("garden.b")), read.settings().keySet());
        assertEquals(Set.of(), read.cards().keySet());
        assertEquals(3, problems.size(), problems.toString());
        PresetCatalog.of("garden", "{\"everything\":", problems::add);
        assertEquals(4, problems.size());
        // A value the setting cannot take is as if it were not there.
        presets.begin(true, PresetCatalog.of("garden", "{\"everything\": {\"settings\": {\"garden.pests.at\": 99}}}", problems::add));
        assertEquals(4L, store.get(AT));
    }

    // ---- files from before there were presets ----------------------------------------------------

    private Path file() {
        return folder.resolve("settings.json");
    }

    /** One start of the game, as SkyblockUltimateClient does it. */
    private LoadResult start() {
        make();
        var persistence = new SettingsPersistence(store, file(), Runnable::run, problems::add);
        LoadResult loaded = persistence.load();
        presets.begin(loaded == LoadResult.FRESH, catalog());
        persistence.flush();
        return loaded;
    }

    private void nothingChanged(String old) throws Exception {
        Files.writeString(file(), old);
        start();
        assertEquals("balanced", presets.global(), old);
        assertTrue(store.get(SHOPS), old);
        assertTrue(Files.readString(file()).contains("\"preset.global\""), "written once: " + Files.readString(file()));
    }

    @Test
    void filesFromBeforeKeepWhatTheyShow() throws Exception {
        nothingChanged("{\"_version\":1}");
        assertFalse(store.get(MANTID));
        assertEquals(4L, store.get(AT));

        nothingChanged("{\"_version\":1,\"garden.pests.at\":6,\"garden.mantid.enabled\":true,\"performance.preset\":\"strong\",\"a.gone.setting\":3}");
        assertEquals(6L, store.get(AT));
        assertTrue(store.get(MANTID));
        String kept = Files.readString(file());
        assertTrue(kept.contains("a.gone.setting") && kept.contains("performance.preset") && kept.contains("strong"), kept);

        java.nio.file.Files.delete(file());
        folder = Files.createDirectory(folder.resolve("other"));
        nothingChanged("not json at all");
        assertFalse(store.get(MANTID));
    }

    @Test
    void aFreshStartIsRememberedAndNeverDecidedAgain() throws Exception {
        assertEquals(LoadResult.FRESH, start());
        assertEquals("everything", presets.global());
        assertTrue(store.get(MANTID));
        assertFalse(Files.readString(file()).contains("garden.mantid"), "the preset's values are not the player's");
        assertEquals(LoadResult.LOADED, start());
        assertEquals("everything", presets.global());
        presets.pick("minimal");
        assertEquals("minimal", presets.global());
    }

    @Test
    void untilItBeginsEverythingIsAsTheCodeSays() {
        var kernel = new Kernel(List.of(), (owner, during, error) -> { });
        assertEquals("balanced", kernel.presets().global());
        presets.begin(false, catalog());
        assertThrows(IllegalStateException.class, () -> presets.begin(false, catalog()));
    }

    @Test
    void everyAreaHasItsFile() {
        var all = PresetCatalog.builtIn(problems::add);
        assertEquals(List.of(), problems);
        for (String area : PresetCatalog.AREAS) {
            assertFalse(all.entries(area, "minimal").settings().isEmpty(), area);
            assertTrue(all.entries(area, "everything").cards().isEmpty(), "every helper, but no card on top: " + area);
            assertTrue(all.entries(area, "balanced").settings().isEmpty(), area);
        }
    }
}
