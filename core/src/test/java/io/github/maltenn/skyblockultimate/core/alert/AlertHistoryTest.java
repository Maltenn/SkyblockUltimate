package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlertHistoryTest {
    private static final Setting<Boolean> TOTAL = Setting.toggle("garden.pests.total", true);
    private static final Setting<Boolean> SOUND = Setting.toggle("garden.pests.sound", true);
    private static final Setting<Long> AT = Setting.wholeNumber("garden.pests.alert_at", 4, 0, 8);
    private static final Setting<Boolean> PESTS = Setting.toggle("garden.pests.enabled", true);

    private final ClientThread thread = new ClientThread();
    private long now = 1_000_000;
    private final AlertLog log = new AlertLog(() -> now);
    private final SettingsStore settings;
    private final AlertHistory list;
    private int refreshed;

    AlertHistoryTest() {
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
        var pests = new FeatureDescriptor(Id.of("garden.pests"), Scope.always(), RulesRating.SAFE, true,
                () -> ctx -> { }, () -> List.of(TOTAL, AT, SOUND));
        var catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(pests))),
                (key, fallback) -> fallback);
        list = new AlertHistory(log, catalog, settings, () -> refreshed++, () -> now);
    }

    private static List<String> fields(EditList.Entry entry) {
        return entry.fields().stream().map(EditList.Field::id).toList();
    }

    @Test
    void newestFirstWithItsAgeAndFeature() {
        assertEquals(List.of(), list.entries());
        log.add("garden.pests", "notice", "4 pests on plot 7");
        now += 3 * 60_000;
        log.add("", "chat", "Update ready");
        var entries = list.entries();
        assertEquals(List.of("Update ready", "4 pests on plot 7"), entries.stream().map(EditList.Entry::name).toList());
        assertEquals("just now · the mod or your own rule", entries.getFirst().detail());
        assertEquals(List.of(), fields(entries.getFirst()));
        assertEquals("3m ago · Pests", entries.getLast().detail());
        now += 60 * 60_000;
        assertEquals("1h 3m ago · Pests", list.entries().getLast().detail());
    }

    @Test
    void aSoundStandsAloneOnlyWithoutWords() {
        log.add("garden.pests", "notice", "4 pests on plot 7");
        now += 50;
        log.add("garden.pests.chime", "sound", "ping");
        assertEquals(1, list.entries().size());
        now += 5_000;
        log.add("garden.pests.chime", "sound", "ping");
        assertEquals(List.of("A sound", "4 pests on plot 7"), list.entries().stream().map(EditList.Entry::name).toList());
        assertEquals("just now · Pests", list.entries().getFirst().detail());
    }

    @Test
    void theFeaturesSwitchesStandBesideItThoseAboutAlertsFirst() {
        log.add("garden.pests", "notice", "4 pests on plot 7");
        var entry = list.entries().getFirst();
        assertEquals(List.of("garden.pests.enabled", "garden.pests.sound", "garden.pests.total"), fields(entry));
        list.set(entry.id(), "garden.pests.sound", "false");
        assertFalse(settings.get(SOUND));
        assertTrue(settings.get(PESTS));
        list.set(entry.id(), "garden.pests.enabled", "false");
        assertFalse(settings.get(PESTS));
        assertEquals(2, refreshed);
        var off = list.entries().getFirst();
        assertEquals(entry.id(), off.id());
        assertFalse(off.on());
        assertEquals(List.of("garden.pests.enabled"), fields(off));
        assertFalse(list.removable(off.id()));
    }
}
