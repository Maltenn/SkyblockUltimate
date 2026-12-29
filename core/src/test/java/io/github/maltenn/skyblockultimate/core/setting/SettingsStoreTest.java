package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SettingsStoreTest {
    @Test
    void sessionOnlyChangesAreObservableButNeverSavedOrRestored() {
        store.sessionOnly(SOUND);
        store.loadJson("""
                {"_version":1,"garden.timer.sound":false,"addon.other":3}
                """);
        assertTrue(store.get(SOUND));
        var changes = new ArrayList<Boolean>();
        var saves = new ArrayList<String>();
        store.onChange(SOUND, changes::add);
        store.onUserChange(() -> saves.add(store.toJson()));
        store.set(SOUND, false);
        assertFalse(store.get(SOUND));
        assertEquals("{\"_version\":1,\"_defaults\":2,\"addon.other\":3}", store.toJson());
        store.override(SOUND, true);
        store.clearOverride(SOUND);
        store.reset(SOUND);
        assertEquals(List.of(false, true, false, true), changes);
        assertTrue(saves.isEmpty());
        store.set(SECONDS, 60L);
        assertEquals(List.of("{\"_version\":1,\"_defaults\":2,\"addon.other\":3,\"garden.timer.seconds\":60}"), saves);
    }

    private static final Setting<Boolean> SOUND = Setting.toggle("garden.timer.sound", true);
    private static final Setting<Long> SECONDS = Setting.wholeNumber("garden.timer.seconds", 30, 5, 600);
    private static final Setting<Double> SCALE = Setting.number("garden.timer.scale", 1.0, 0.5, 3.0);
    private static final Setting<String> STYLE = Setting.choice("garden.timer.style", "compact", "compact", "full");

    private final ClientThread thread = new ClientThread();
    private SettingsStore store;

    @BeforeEach
    void setUp() {
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
    }

    private static final Setting<String> LOOK = Setting.choice("appearance.look", "full", "full", "plain", "bare");

    private void looks() {
        store.looks(LOOK, java.util.Map.of("plain", java.util.Map.of("garden.timer.sound", new com.google.gson.JsonPrimitive(false),
                "garden.timer.seconds", new com.google.gson.JsonPrimitive(45)), "full", java.util.Map.of()), Runnable::run);
    }

    /** Whoever chose a look in an older version has nothing stored for what it got since. */
    @Test
    void aSettingNewerThanTheChosenLookReadsAsThatLookHasIt() {
        looks();
        store.loadJson("{\"_version\":1,\"appearance.look\":\"plain\"}");
        assertFalse(store.get(SOUND));
        assertEquals(45L, store.own(SECONDS));
        assertFalse(store.isStored(SECONDS), "it is read so, not written");
        assertFalse(store.isChanged(SECONDS), "and no change of the player's");
        assertEquals("compact", store.get(STYLE), "the look says nothing of it");
        assertEquals("{\"_version\":1,\"_defaults\":2,\"appearance.look\":\"plain\"}", store.toJson());
    }

    @Test
    void whatThePlayerStoredWinsOverTheLookAlsoWhenItIsTheDefault() {
        looks();
        store.loadJson("{\"_version\":1,\"appearance.look\":\"plain\",\"garden.timer.sound\":true,\"garden.timer.seconds\":60}");
        assertTrue(store.get(SOUND));
        assertEquals(60L, store.get(SECONDS));
        assertTrue(store.isChanged(SOUND));
        store.reset(SECONDS);
        assertEquals(45L, store.get(SECONDS), "Reset goes back to the look");
        store.set(SECONDS, 45L);
        assertTrue(store.isStored(SECONDS));
    }

    @Test
    void onlyAKnownStoredLookCounts() {
        looks();
        for (String look : List.of("", ",\"appearance.look\":\"next year\"", ",\"appearance.look\":7", ",\"appearance.look\":\"full\"")) {
            store.loadJson("{\"_version\":1" + look + "}");
            assertTrue(store.get(SOUND), look);
            assertEquals(30L, store.get(SECONDS), look);
        }
    }

    @Test
    void aLookLiesOverThePresetAndChangesWithTheChoice() {
        looks();
        store.preset(java.util.Map.of(SECONDS.id(), new com.google.gson.JsonPrimitive(90)));
        var heard = new ArrayList<Long>();
        store.onChange(SECONDS, heard::add);
        store.set(LOOK, "plain");
        assertEquals(45L, store.get(SECONDS));
        store.set(SECONDS, 90L);
        assertTrue(store.isStored(SECONDS), "the preset's value is a choice where the look has another");
        store.reset(SECONDS);
        store.set(LOOK, "full");
        assertEquals(90L, store.get(SECONDS));
        store.set(LOOK, "plain");
        store.reset(LOOK);
        assertEquals(List.of(45L, 90L, 45L, 90L, 45L, 90L), heard);
    }

    @Test
    void defaultsApplyUntilTheUserChooses() {
        assertEquals(30L, store.get(SECONDS));
        store.set(SECONDS, 90L);
        assertEquals(90L, store.get(SECONDS));
        store.reset(SECONDS);
        assertEquals(30L, store.get(SECONDS));
    }

    @Test
    void everyChangeShowsInAReadDoneBefore() {
        Setting<Long> twin = Setting.wholeNumber(SECONDS.id().value(), 30, 0, 1000);
        assertEquals(30L, store.get(SECONDS));
        assertEquals(30L, store.get(twin));
        store.override(SECONDS, 60L);
        assertEquals(60L, store.get(twin));
        store.clearOverride(SECONDS);
        assertEquals(30L, store.get(SECONDS));
        store.loadJson("{\"_version\":1,\"" + SECONDS.id().value() + "\":45}");
        assertEquals(45L, store.get(SECONDS));
        assertEquals(45L, store.get(twin));
    }

    @Test
    void invalidValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> store.set(SECONDS, 2L));
        assertThrows(IllegalArgumentException.class, () -> store.set(STYLE, "huge"));
        assertThrows(IllegalArgumentException.class, () -> Setting.wholeNumber("a.b", 0, 1, 5));
    }

    @Test
    void savedValuesSurviveARoundTrip() {
        store.set(SOUND, false);
        store.set(SECONDS, 45L);
        store.set(SCALE, 1.5);
        store.set(STYLE, "full");

        SettingsStore reloaded = new SettingsStore(thread);
        reloaded.loadJson(store.toJson());
        assertEquals(false, reloaded.get(SOUND));
        assertEquals(45L, reloaded.get(SECONDS));
        assertEquals(1.5, reloaded.get(SCALE));
        assertEquals("full", reloaded.get(STYLE));
    }

    @Test
    void unknownIdsArePreservedAndBadStoredValuesFallBackToDefault() {
        store.loadJson("{\"_version\":1,\"addon.removed.thing\":{\"x\":[1,2]},"
                + "\"garden.timer.seconds\":99999,\"garden.timer.style\":\"gone\",\"garden.timer.sound\":\"yes\"}");
        assertEquals(30L, store.get(SECONDS));
        assertEquals("compact", store.get(STYLE));
        assertEquals(true, store.get(SOUND));
        assertTrue(store.toJson().contains("\"addon.removed.thing\":{\"x\":[1,2]}"));
    }

    @Test
    void unreadableFilesAreRecognised() {
        assertFalse(SettingsStore.isReadable("{\"_version\":1,\"a.b\":tr"));
        assertFalse(SettingsStore.isReadable("[]"));
        assertFalse(SettingsStore.isReadable("{\"a.b\":true}"));
        assertFalse(SettingsStore.isReadable("{\"_version\":999}"));
        assertTrue(SettingsStore.isReadable("{\"_version\":1}"));
    }

    @Test
    void listenersHearEffectiveChangesOnly() {
        List<Long> heard = new ArrayList<>();
        Subscription subscription = store.onChange(SECONDS, heard::add);
        store.set(SECONDS, 60L);
        store.set(SECONDS, 60L);
        store.override(SECONDS, 10L);
        store.set(SECONDS, 120L);
        store.clearOverride(SECONDS);
        subscription.close();
        store.set(SECONDS, 5L);
        assertEquals(List.of(60L, 10L, 120L), heard);
    }

    @Test
    void listenersOfOneSettingKeepTheirOrderWhoeverLeaves() {
        List<String> heard = new ArrayList<>();
        List<Subscription> all = new ArrayList<>();
        for (String name : List.of("a", "b", "c", "d")) {
            all.add(store.onChange(SECONDS, v -> heard.add(name + v)));
        }
        all.get(1).close();
        all.get(1).close();
        store.set(SECONDS, 60L);
        assertEquals(List.of("a60", "c60", "d60"), heard);
        all.get(3).close();
        all.get(0).close();
        heard.clear();
        all.add(store.onChange(SECONDS, v -> heard.add("e" + v)));
        store.set(SECONDS, 61L);
        assertEquals(List.of("c61", "e61"), heard);
        all.forEach(Subscription::close);
        store.set(SECONDS, 62L);
        assertEquals(List.of("c61", "e61"), heard);
    }

    @Test
    void aChangeReachesThoseWhoListenedWhenItCame() {
        List<String> heard = new ArrayList<>();
        List<Subscription> later = new ArrayList<>();
        store.onChange(SECONDS, v -> {
            heard.add("first");
            later.getFirst().close();
            store.onChange(SECONDS, w -> heard.add("added"));
        });
        later.add(store.onChange(SECONDS, v -> heard.add("leaving")));
        store.set(SECONDS, 60L);
        assertEquals(List.of("first", "leaving"), heard);
    }

    @Test
    void overridesWinButAreNeverSaved() {
        int[] saves = {0};
        store.onUserChange(() -> saves[0]++);
        store.set(SOUND, true);
        store.override(SOUND, false);
        assertEquals(false, store.get(SOUND));
        assertTrue(store.toJson().contains("\"garden.timer.sound\":true"));
        assertEquals(1, saves[0]);
    }

    @Test
    void killSwitchTurnsAFeatureOffWithoutTouchingTheUsersChoice() {
        FeatureDescriptor feature = new FeatureDescriptor(
                Id.of("garden.timer"), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { });
        SettingsFeatureToggles toggles = new SettingsFeatureToggles(store);
        assertTrue(toggles.isEnabled(feature));

        toggles.kill(feature);
        assertFalse(toggles.isEnabled(feature));
        assertTrue(toggles.isKilled(feature));
        assertFalse(store.toJson().contains("garden.timer.enabled"));

        toggles.unkill(feature);
        store.set(toggles.toggleOf(feature), false);
        assertFalse(toggles.isEnabled(feature));
    }

    @Test
    void aStoredValueOfTheWrongTypeOrSizeIsTheDefault() {
        for (String odd : List.of("null", "[]", "{}", "\"60\"", "true", "60.5", "1e999", "-1e999", "1e99999", "18446744073709551676", "1e19", "4")) {
            store.loadJson("{\"_version\":1,\"garden.timer.seconds\":" + odd + "}");
            assertEquals(30L, store.get(SECONDS), odd);
            assertTrue(store.toJson().contains("garden.timer.seconds"), "and stays in the file");
        }
        for (String odd : List.of("null", "\"1\"", "false", "1e999", "1e99999", "\"NaN\"", "-1")) {
            store.loadJson("{\"_version\":1,\"garden.timer.scale\":" + odd + ",\"garden.timer.sound\":1,\"garden.timer.style\":3}");
            assertEquals(1.0, store.get(SCALE), odd);
            assertTrue(store.get(SOUND));
            assertEquals("compact", store.get(STYLE));
        }
        store.loadJson("{\"_version\":1,\"garden.timer.seconds\":6e1}");
        assertEquals(60L, store.get(SECONDS));
    }

    @Test
    void onlyAFileThatSaysItsVersionIsOurs() {
        for (String odd : List.of("", "null", "[]", "7", "{", "{}", "{\"_version\":null}", "{\"_version\":\"1\"}",
                "{\"_version\":[1]}", "{\"_version\":2}", "{\"_version\":1}x")) {
            assertFalse(SettingsStore.isReadable(odd), odd);
        }
        store.set(SECONDS, 60L);
        assertThrows(IllegalArgumentException.class, () -> store.loadJson("{\"_version\":2}"));
        assertEquals(60L, store.get(SECONDS), "a refused file changes nothing");
    }
}
